package com.bitstream.app.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.bitstream.app.BuildConfig
import com.bitstream.app.engine.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.zip.ZipFile

/**
 * Runs the native tamper check once per process and exposes the verdict as
 * [compromised]. When true, streaming is quietly degraded: the resolver stops
 * producing links, so playback fails with the ordinary "no playable link"
 * message instead of pointing at the guard.
 *
 * Debug builds skip the check entirely so development on a rooted or
 * instrumented device is unaffected; release builds are signed with the real
 * key and are the ones this protects.
 */
object TamperGuard {
    /** Native scores at or above this are treated as tampered. */
    private const val THRESHOLD = 100

    private val DEX_NAME = Regex("^classes(\\d*)\\.dex$")

    @Volatile
    var compromised: Boolean = false
        private set

    private var started = false

    fun start(context: Context) {
        if (BuildConfig.DEBUG || started) return
        started = true
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val score = runCatching { evaluate(app) }.getOrDefault(0)
            compromised = score >= THRESHOLD
            if (compromised) AppLog.w("Guard", "degraded mode (score=$score)")
        }
    }

    private fun evaluate(context: Context): Int {
        feedDex(context)
        return NativeGuard.evaluate(
            signingCert = signingCert(context),
            classLoaderChain = classLoaderChain(context),
            debuggable = BuildConfig.DEBUG
        )
    }

    /**
     * Streams each classes*.dex from the installed APK into the native guard one
     * at a time, so at most one dex image is held in memory.
     */
    private fun feedDex(context: Context) {
        runCatching {
            ZipFile(context.applicationInfo.sourceDir).use { zip ->
                NativeGuard.dexReset()
                zip.entries()
                    .asSequence()
                    .filter { it.name.matches(DEX_NAME) }
                    .sortedBy { dexIndex(it.name) }
                    .forEach { entry ->
                        val bytes = zip.getInputStream(entry).use { it.readBytes() }
                        NativeGuard.dexAdd(bytes)
                    }
            }
        }
    }

    /** classes.dex -> 1, classes2.dex -> 2, ... so the order is deterministic. */
    private fun dexIndex(name: String): Int =
        name.removeSuffix(".dex").removePrefix("classes").toIntOrNull() ?: 1

    private fun signingCert(context: Context): ByteArray? = runCatching {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
            val signing = info.signingInfo
            val current = signing?.apkContentsSigners?.firstOrNull()?.toByteArray()
            if (current != null) return@runCatching current
            val historic = signing?.signingCertificateHistory?.firstOrNull()?.toByteArray()
            if (historic != null) return@runCatching historic
        }
        @Suppress("DEPRECATION")
        pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            .signatures?.firstOrNull()?.toByteArray()
    }.getOrNull()

    private fun classLoaderChain(context: Context): String {
        val sb = StringBuilder()
        var loader: ClassLoader? = context.classLoader
        var depth = 0
        while (loader != null && depth < 8) {
            sb.append(loader.javaClass.name).append('\n')
            loader = loader.parent
            depth++
        }
        return sb.toString()
    }
}