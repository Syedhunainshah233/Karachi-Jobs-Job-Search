package com.syedtechdevelopers.karachijobs.ads

/**
 * Google's official TEST ad unit IDs.
 * Closed testing uses these only. The real IDs (KJ_Banner_Home, KJ_AppOpen,
 * KJ_Interstitial_Apply, Native advanced) go in only when the owner says so.
 */
object AdIds {
    const val BANNER = "ca-app-pub-3940256099942544/9214589741"
    const val APP_OPEN = "ca-app-pub-3940256099942544/9257395921"
    const val INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    const val NATIVE = "ca-app-pub-3940256099942544/2247696110"

    /** A native ad after every 8 jobs in the list. */
    const val NATIVE_EVERY = 8

    /** Interstitial after every 5 applies. */
    const val APPLIES_PER_INTERSTITIAL = 5

    /** App open ad at most once every 4 hours. */
    const val APP_OPEN_GAP_MS = 4 * 60 * 60 * 1000L
}
