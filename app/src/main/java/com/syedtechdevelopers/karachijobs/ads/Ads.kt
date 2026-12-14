package com.syedtechdevelopers.karachijobs.ads

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** All ad logic in one place. Uses TEST ad units only (see AdIds). */
object Ads : DefaultLifecycleObserver, Application.ActivityLifecycleCallbacks {
    private lateinit var app: Application
    private val prefs by lazy { app.getSharedPreferences("ads", Context.MODE_PRIVATE) }
    private var ready = false
    private var currentActivity: Activity? = null
    private var fullScreenShowing = false

    /** Set before leaving the app on purpose (file picker, Google sign-in, apply link) so no app open ad greets the user on return. */
    var skipNextAppOpen = false

    private var startedAt = 0L

    fun init(application: Application) {
        app = application
        startedAt = SystemClock.elapsedRealtime()
        application.registerActivityLifecycleCallbacks(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        prefs.edit().putInt("launches", prefs.getInt("launches", 0) + 1).apply()
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(application) {
                ready = true
                CoroutineScope(Dispatchers.Main).launch {
                    loadAppOpen()
                    loadInterstitial()
                    loadNative()
                }
            }
        }
    }

    private fun request() = AdRequest.Builder().build()

    // ---------------- App open ----------------

    private var appOpenAd: AppOpenAd? = null
    private var appOpenLoadedAt = 0L
    private var appOpenLoading = false

    private fun loadAppOpen() {
        if (!ready || appOpenLoading || appOpenAd != null) return
        appOpenLoading = true
        AppOpenAd.load(app, AdIds.APP_OPEN, request(), object : AppOpenAd.AppOpenAdLoadCallback() {
            override fun onAdLoaded(ad: AppOpenAd) {
                appOpenAd = ad
                appOpenLoadedAt = SystemClock.elapsedRealtime()
                appOpenLoading = false
                // Cold start: show if it arrives within a few seconds of opening the app
                if (appOpenLoadedAt - startedAt < 5000) showAppOpenIfAllowed()
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                appOpenLoading = false
            }
        })
    }

    override fun onStart(owner: LifecycleOwner) {
        // App came to the foreground
        if (skipNextAppOpen) {
            skipNextAppOpen = false
            return
        }
        showAppOpenIfAllowed()
    }

    private fun showAppOpenIfAllowed() {
        val activity = currentActivity ?: return
        if (fullScreenShowing || interstitialPending) return
        if (prefs.getInt("launches", 0) <= 1) return // never on the very first launch
        val last = prefs.getLong("app_open_last", 0L)
        if (System.currentTimeMillis() - last < AdIds.APP_OPEN_GAP_MS) return
        val ad = appOpenAd
        // Cached ads expire after 4 hours
        if (ad == null || SystemClock.elapsedRealtime() - appOpenLoadedAt > AdIds.APP_OPEN_GAP_MS) {
            appOpenAd = null
            loadAppOpen()
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                fullScreenShowing = false
                appOpenAd = null
                loadAppOpen()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                fullScreenShowing = false
                appOpenAd = null
                loadAppOpen()
            }
        }
        fullScreenShowing = true
        prefs.edit().putLong("app_open_last", System.currentTimeMillis()).apply()
        ad.show(activity)
    }

    // ---------------- Interstitial (after every 5 applies) ----------------

    private var interstitial: InterstitialAd? = null
    private var interstitialLoading = false
    private var interstitialPending = false

    private fun loadInterstitial() {
        if (!ready || interstitialLoading || interstitial != null) return
        interstitialLoading = true
        InterstitialAd.load(app, AdIds.INTERSTITIAL, request(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                interstitial = ad
                interstitialLoading = false
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                interstitialLoading = false
            }
        })
    }

    /** Call once per apply. Every 5th apply arms an interstitial for when the user comes back. */
    fun onApplied() {
        val n = prefs.getInt("applies", 0) + 1
        prefs.edit().putInt("applies", n).apply()
        if (n % AdIds.APPLIES_PER_INTERSTITIAL == 0) interstitialPending = true
        loadInterstitial()
    }

    /** Shows the armed interstitial, if any. Call when the user returns to the app after applying. */
    fun showInterstitialIfPending(activity: Activity?) {
        if (!interstitialPending || activity == null || fullScreenShowing) return
        val ad = interstitial ?: run {
            loadInterstitial()
            return
        }
        interstitialPending = false
        interstitial = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                fullScreenShowing = false
                loadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                fullScreenShowing = false
                loadInterstitial()
            }
        }
        fullScreenShowing = true
        ad.show(activity)
    }

    // ---------------- Native (job list) ----------------

    private val _natives = MutableStateFlow<List<NativeAd>>(emptyList())
    val natives: StateFlow<List<NativeAd>> = _natives.asStateFlow()
    private var nativeLoading = false

    fun loadNative() {
        if (!ready || nativeLoading || _natives.value.size >= 3) return
        nativeLoading = true
        val collected = mutableListOf<NativeAd>()
        lateinit var loader: AdLoader
        loader = AdLoader.Builder(app, AdIds.NATIVE)
            .forNativeAd { ad ->
                collected += ad
                if (!loader.isLoading) {
                    _natives.value = _natives.value + collected
                    nativeLoading = false
                }
            }
            .withAdListener(object : com.google.android.gms.ads.AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    if (!loader.isLoading) nativeLoading = false
                }
            })
            .withNativeAdOptions(NativeAdOptions.Builder().setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT).build())
            .build()
        loader.loadAds(request(), 3)
    }

    // ---------------- Activity tracking ----------------

    override fun onActivityStarted(activity: Activity) {
        if (!fullScreenShowing) currentActivity = activity
    }

    override fun onActivityResumed(activity: Activity) {
        if (!fullScreenShowing) currentActivity = activity
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (currentActivity === activity) currentActivity = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
