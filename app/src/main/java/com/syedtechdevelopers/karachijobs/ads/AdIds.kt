package com.syedtechdevelopers.karachijobs.ads

import com.syedtechdevelopers.karachijobs.BuildConfig

/**
 * Release builds use the real AdMob units (owner approved real ads for 1.0.3).
 * Debug builds keep Google's official test units, so testing never earns invalid clicks.
 */
object AdIds {
    private val real = !BuildConfig.DEBUG

    /** KJ_Banner_Home */
    val BANNER = if (real) "ca-app-pub-7604050653942088/7149269103" else "ca-app-pub-3940256099942544/9214589741"
    /** KJ_AppOpen */
    val APP_OPEN = if (real) "ca-app-pub-7604050653942088/5205632048" else "ca-app-pub-3940256099942544/9257395921"
    /** KJ_Interstitial_Apply */
    val INTERSTITIAL = if (real) "ca-app-pub-7604050653942088/1266387032" else "ca-app-pub-3940256099942544/1033173712"
    /** Native advanced */
    val NATIVE = if (real) "ca-app-pub-7604050653942088/1074815341" else "ca-app-pub-3940256099942544/2247696110"

    /** A native ad after every 8 jobs in the list. */
    const val NATIVE_EVERY = 8

    /** Interstitial after every 5 applies. */
    const val APPLIES_PER_INTERSTITIAL = 5

    /** App open ad at most once every 4 hours. */
    const val APP_OPEN_GAP_MS = 4 * 60 * 60 * 1000L
}
