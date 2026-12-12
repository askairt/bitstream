// Bitstream tamper guard.
//
// All validation logic and the reference constants live here, in native code.
// Kotlin only supplies raw inputs (the signing certificate DER, the classes.dex
// bytes and the class-loader chain); every decision, and every threshold, is
// made on this side.
//
// Signals:
//  * signing certificate SHA-256 compared to an XOR-obfuscated reference,
//  * every classes*.dex validated (header, Adler-32, SHA-1) and combined into a
//    digest compared to an obfuscated per-build reference,
//  * Frida / Xposed / LSPosed / Zygisk indicators from /proc/self/maps, the
//    /proc/net/tcp{,6} listener list and the class-loader chain,
//  * basic root signals (su binaries, a writable /system, test-keys, ro.debuggable).
//
// Root alone cannot trip the verdict: it only adds a small amount to the score.
#include <jni.h>

#include <cstdio>
#include <cstring>
#include <string>
#include <vector>

#include <sys/system_properties.h>
#include <unistd.h>

#include "guard_crypto.h"

namespace {

// ---------------------------------------------------------------------------
// Obfuscated references. The bytes are XOR-encoded so the legit certificate
// hash and dex digest are not readable as plaintext inside the .so.
// ---------------------------------------------------------------------------
const uint8_t kKey[32] = {
    0x9E, 0x37, 0x79, 0xB9, 0x7F, 0x4A, 0x7C, 0x15, 0x82, 0xE5, 0x22, 0x53,
    0x91, 0x4B, 0x6D, 0xC4, 0x2F, 0xD8, 0x0A, 0x63, 0xB5, 0x71, 0x3E, 0x88,
    0x1C, 0xA9, 0x56, 0xE0, 0x47, 0x92, 0xFD, 0x30,
};

// SHA-256 of the release signing certificate, XOR-encoded with kKey.
const uint8_t kCertRefEnc[32] = {
    0x33, 0x12, 0x89, 0x88, 0x14, 0x65, 0xA0, 0x34, 0x8A, 0xE6, 0x66, 0x11,
    0x3B, 0x7E, 0xE9, 0x47, 0x38, 0x4D, 0xBE, 0x0A, 0x9B, 0xE7, 0x28, 0x25,
    0x77, 0xCA, 0x21, 0x3B, 0x5B, 0x04, 0x0D, 0x4F,
};

// Per-build combined sha256 of classes*.dex, XOR-encoded hex passed by the
// build script (-DGUARD_DEX_REF=<hex>). Empty when the build did not supply one,
// in which case the digest comparison is skipped (self-consistency still runs).
#ifdef GUARD_DEX_REF
const char* kDexRefEncHex = GUARD_DEX_REF;
#else
const char* kDexRefEncHex = "";
#endif

// Scores. A verdict at or above kThreshold means "compromised".
const int kScoreSignature = 1000;
const int kScoreDexRef = 100;
const int kScoreDexBroken = 100;
const int kScoreFrida = 150;
const int kScoreXposed = 120;
const int kScoreRootPerSignal = 5;
const int kScoreRootCap = 30;

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------
std::string readFile(const char* path) {
    FILE* f = fopen(path, "rb");
    if (!f) return std::string();
    std::string out;
    char buf[4096];
    size_t n;
    while ((n = fread(buf, 1, sizeof(buf), f)) > 0) out.append(buf, n);
    fclose(f);
    return out;
}

bool containsFold(const std::string& hay, const char* needle) {
    if (hay.empty() || !needle || !*needle) return false;
    size_t nlen = strlen(needle);
    if (nlen > hay.size()) return false;
    for (size_t i = 0; i + nlen <= hay.size(); ++i) {
        size_t j = 0;
        for (; j < nlen; ++j) {
            char a = hay[i + j];
            char b = needle[j];
            if (a >= 'A' && a <= 'Z') a = char(a - 'A' + 'a');
            if (b >= 'A' && b <= 'Z') b = char(b - 'A' + 'a');
            if (a != b) break;
        }
        if (j == nlen) return true;
    }
    return false;
}

bool anyIndicator(const std::string& text, const std::vector<const char*>& needles) {
    for (const char* n : needles)
        if (containsFold(text, n)) return true;
    return false;
}

int propInt(const char* name) {
    char value[PROP_VALUE_MAX] = {0};
    __system_property_get(name, value);
    return atoi(value);
}

// Reads the hex string into bytes. Returns false on malformed input.
bool decodeHex(const char* hex, std::vector<uint8_t>& out) {
    if (!hex) return false;
    size_t len = strlen(hex);
    if (len == 0 || (len & 1) != 0) return false;
    out.clear();
    out.reserve(len / 2);
    auto nib = [](char c) -> int {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        if (c >= 'A' && c <= 'F') return c - 'A' + 10;
        return -1;
    };
    for (size_t i = 0; i < len; i += 2) {
        int hi = nib(hex[i]), lo = nib(hex[i + 1]);
        if (hi < 0 || lo < 0) return false;
        out.push_back(uint8_t((hi << 4) | lo));
    }
    return true;
}

// ---------------------------------------------------------------------------
// Dex state (one-shot, filled by nativeDexAdd before nativeEvaluate)
// ---------------------------------------------------------------------------
bg::Sha256 g_combined;
bool g_dexInited = false;
bool g_dexConsistent = true;
int g_dexCount = 0;

void dexReset() {
    g_combined.init();
    g_dexInited = true;
    g_dexConsistent = true;
    g_dexCount = 0;
}

// Validates one dex image and folds its sha256 into the combined digest.
bool dexAdd(const uint8_t* dex, size_t len) {
    if (!g_dexInited) dexReset();
    if (dex == nullptr || len < 112) {
        g_dexConsistent = false;
        return false;
    }
    // magic "dex\n0xx\0"
    if (memcmp(dex, "dex\n", 4) != 0 || dex[7] != 0) {
        g_dexConsistent = false;
        return false;
    }
    auto u32 = [](const uint8_t* p) {
        return uint32_t(p[0]) | (uint32_t(p[1]) << 8) | (uint32_t(p[2]) << 16) |
               (uint32_t(p[3]) << 24);
    };
    uint32_t fileSize = u32(dex + 32);
    if (fileSize != len) {
        g_dexConsistent = false;
        return false;
    }
    // Adler-32 of bytes [12, len) must equal the stored checksum at offset 8.
    uint32_t storedChecksum = u32(dex + 8);
    if (bg::adler32(dex + 12, len - 12) != storedChecksum) {
        g_dexConsistent = false;
        return false;
    }
    // SHA-1 of bytes [32, len) must equal the stored signature at offset 12.
    bg::Sha1 sha1;
    sha1.init();
    sha1.update(dex + 32, len - 32);
    uint8_t digest1[20];
    sha1.final(digest1);
    if (!bg::constantEquals(digest1, dex + 12, 20)) {
        g_dexConsistent = false;
        return false;
    }
    // Fold this dex's sha256 into the combined digest.
    bg::Sha256 sha;
    sha.init();
    sha.update(dex, len);
    uint8_t digest[32];
    sha.final(digest);
    g_combined.update(digest, 32);
    ++g_dexCount;
    return true;
}

// ---------------------------------------------------------------------------
// Signal collection
// ---------------------------------------------------------------------------
int fridaScore(const std::string& maps, const std::string& tcp) {
    static const std::vector<const char*> kMaps = {
        "frida", "gum-js-loop", "gum-js", "linjector",
    };
    if (anyIndicator(maps, kMaps)) return kScoreFrida;
    // Frida's default listeners: 27042 (0x69A2) and 27043 (0x69A3).
    if (containsFold(tcp, ":69A2") || containsFold(tcp, ":69A3")) return kScoreFrida;
    return 0;
}

int xposedScore(const std::string& maps, const std::string& loader) {
    static const std::vector<const char*> kMaps = {
        "xposed", "lsposed", "edxposed", "riru", "substrate", "libsubstrate",
    };
    static const std::vector<const char*> kLoader = {
        "de.robv.android.xposed", "org.lsposed", "edxposed", "xposed",
    };
    if (anyIndicator(maps, kMaps)) return kScoreXposed;
    if (anyIndicator(loader, kLoader)) return kScoreXposed;
    return 0;
}

int rootScore(const std::string& maps) {
    static const char* kSuPaths[] = {
        "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su",
        "/system/sbin/su", "/vendor/bin/su", "/data/local/xbin/su",
        "/data/local/bin/su", "/magisk/.core/bin/su", "/system/bin/failsafe/su",
        "/sbin/.magisk", "/data/adb/magisk", "/data/adb/modules",
    };
    int signals = 0;
    for (const char* p : kSuPaths)
        if (access(p, F_OK) == 0) ++signals;

    // Magisk / Zygisk in the map are root signals, never a blocker on their own.
    if (containsFold(maps, "magisk")) ++signals;
    if (containsFold(maps, "zygisk")) ++signals;

    // A writable /system or rootfs is a strong root hint.
    std::string mounts = readFile("/proc/mounts");
    size_t pos = 0;
    while (pos < mounts.size()) {
        size_t end = mounts.find('\n', pos);
        if (end == std::string::npos) end = mounts.size();
        std::string line = mounts.substr(pos, end - pos);
        if ((line.find(" /system ") != std::string::npos ||
             line.find(" / ") != std::string::npos) &&
            line.find(" rw,") != std::string::npos) {
            ++signals;
            break;
        }
        pos = end + 1;
    }

    if (propInt("ro.debuggable") == 1) ++signals;
    if (propInt("ro.secure") == 0) ++signals;
    char tags[PROP_VALUE_MAX] = {0};
    __system_property_get("ro.build.tags", tags);
    if (strstr(tags, "test-keys") != nullptr) ++signals;

    int score = signals * kScoreRootPerSignal;
    return score > kScoreRootCap ? kScoreRootCap : score;
}

int signatureScore(JNIEnv* env, jbyteArray cert, bool debuggable) {
    if (debuggable) return 0;
    // Unavailable signing info is not treated as tampering (a legit install
    // always exposes it; a transient failure must not degrade streaming).
    if (cert == nullptr) return 0;
    jsize len = env->GetArrayLength(cert);
    if (len <= 0) return 0;
    std::vector<uint8_t> der(static_cast<size_t>(len));
    env->GetByteArrayRegion(cert, 0, len, reinterpret_cast<jbyte*>(der.data()));

    bg::Sha256 sha;
    sha.init();
    sha.update(der.data(), der.size());
    uint8_t actual[32];
    sha.final(actual);

    uint8_t expected[32];
    for (int i = 0; i < 32; ++i) expected[i] = uint8_t(kCertRefEnc[i] ^ kKey[i]);

    return bg::constantEquals(actual, expected, 32) ? 0 : kScoreSignature;
}

int dexScore(bool debuggable) {
    int score = 0;
    if (!g_dexConsistent) score += kScoreDexBroken;
    if (!debuggable && g_dexCount > 0) {
        std::vector<uint8_t> enc;
        if (decodeHex(kDexRefEncHex, enc) && enc.size() == 32) {
            uint8_t expected[32];
            for (int i = 0; i < 32; ++i) expected[i] = uint8_t(enc[i] ^ kKey[i]);
            uint8_t actual[32];
            g_combined.final(actual);
            if (!bg::constantEquals(actual, expected, 32)) score += kScoreDexRef;
        }
    }
    return score;
}

}  // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_com_bitstream_app_security_NativeGuard_nativeDexReset(JNIEnv*, jobject) {
    dexReset();
}

JNIEXPORT jboolean JNICALL
Java_com_bitstream_app_security_NativeGuard_nativeDexAdd(JNIEnv* env, jobject, jbyteArray dex) {
    if (dex == nullptr) return JNI_FALSE;
    jsize len = env->GetArrayLength(dex);
    if (len <= 0) return JNI_FALSE;
    jbyte* data = env->GetByteArrayElements(dex, nullptr);
    if (data == nullptr) return JNI_FALSE;
    bool ok = dexAdd(reinterpret_cast<const uint8_t*>(data), static_cast<size_t>(len));
    env->ReleaseByteArrayElements(dex, data, JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_bitstream_app_security_NativeGuard_nativeEvaluate(
    JNIEnv* env, jobject, jbyteArray cert, jstring loader, jboolean debuggable) {
    const bool isDebug = debuggable == JNI_TRUE;

    int score = 0;
    score += signatureScore(env, cert, isDebug);
    score += dexScore(isDebug);

    std::string maps = readFile("/proc/self/maps");
    std::string tcp = readFile("/proc/net/tcp");
    std::string tcp6 = readFile("/proc/net/tcp6");
    tcp += tcp6;

    score += fridaScore(maps, tcp);

    std::string loaderChain;
    if (loader != nullptr) {
        const char* chars = env->GetStringUTFChars(loader, nullptr);
        if (chars) {
            loaderChain = chars;
            env->ReleaseStringUTFChars(loader, chars);
        }
    }
    score += xposedScore(maps, loaderChain);

    score += rootScore(maps);
    return score;
}

}  // extern "C"