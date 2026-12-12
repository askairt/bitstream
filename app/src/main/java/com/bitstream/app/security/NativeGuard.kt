package com.bitstream.app.security

/**
 * Thin JNI bridge to the native tamper guard. All validation logic, reference
 * constants and score thresholds live in `guard.cpp`; this class only forwards
 * raw inputs and never decides anything itself.
 */
object NativeGuard {
    private val available: Boolean = runCatching {
        System.loadLibrary("bitstreamguard")
    }.isSuccess

    private external fun nativeDexReset()
    private external fun nativeDexAdd(dex: ByteArray): Boolean
    private external fun nativeEvaluate(
        signingCert: ByteArray?,
        classLoaderChain: String?,
        debuggable: Boolean
    ): Int

    fun dexReset() {
        if (available) runCatching { nativeDexReset() }
    }

    fun dexAdd(dex: ByteArray): Boolean =
        available && runCatching { nativeDexAdd(dex) }.getOrDefault(false)

    /**
     * Returns the native suspicion score. 0 means clean. Any failure to reach
     * the native side returns 0 so a broken build never degrades by accident.
     */
    fun evaluate(
        signingCert: ByteArray?,
        classLoaderChain: String?,
        debuggable: Boolean
    ): Int = if (!available) 0 else runCatching {
        nativeEvaluate(signingCert, classLoaderChain, debuggable)
    }.getOrDefault(0)
}