package com.jijascuas.cryptop.ads

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/**
 * Google AdMob Manager — Exclusively configured with Google's official TEST ad unit IDs.
 * No account registration or in-app purchases required.
 */
object AdMobManager {
    // Official Google AdMob Test Ad Unit IDs
    const val TEST_BANNER_ID = "ca-app-pub-3940256099942544/6300978111"
    const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"

    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false
    private var navActionCount = 0
    private var nextInterstitialThreshold = (15..20).random()

    /**
     * Tracks section changes and coin switches; displays a full-screen interstitial
     * every 15 to 20 navigation actions.
     */
    fun trackNavigationAction(activity: Activity?) {
        navActionCount++
        if (navActionCount >= nextInterstitialThreshold) {
            navActionCount = 0
            nextInterstitialThreshold = (15..20).random()
            showInterstitial(activity)
        }
    }

    fun preloadInterstitial(context: Context) {
        if (interstitialAd != null || isLoading) return
        isLoading = true
        val request = AdRequest.Builder().build()
        InterstitialAd.load(
            context.applicationContext,
            TEST_INTERSTITIAL_ID,
            request,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                    isLoading = false
                }
            }
        )
    }

    fun showInterstitial(activity: Activity?, onComplete: () -> Unit = {}) {
        val ad = interstitialAd
        if (activity != null && ad != null) {
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    interstitialAd = null
                    preloadInterstitial(activity)
                    onComplete()
                }

                override fun onAdFailedToShowFullScreenContent(p0: com.google.android.gms.ads.AdError) {
                    interstitialAd = null
                    preloadInterstitial(activity)
                    onComplete()
                }
            }
            ad.show(activity)
        } else {
            activity?.let { preloadInterstitial(it) }
            onComplete()
        }
    }
}

@Composable
fun TestBannerAd(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            AdView(ctx).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = AdMobManager.TEST_BANNER_ID
                loadAd(AdRequest.Builder().build())
            }
        }
    )
}
