package com.syedtechdevelopers.karachijobs.ads

import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.syedtechdevelopers.karachijobs.R
import com.syedtechdevelopers.karachijobs.ui.theme.KJ

/** Adaptive anchored banner that fills the screen width. */
@Composable
fun BannerAd(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().background(KJ.Surface), contentAlignment = Alignment.Center) {
        val context = LocalContext.current
        val widthDp = maxWidth.value.toInt()
        val size = remember(widthDp) { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp) }
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(size.height.dp),
            factory = { ctx ->
                AdView(ctx).apply {
                    setAdSize(size)
                    adUnitId = AdIds.BANNER
                    loadAd(AdRequest.Builder().build())
                }
            },
            onRelease = { it.destroy() },
        )
    }
}

/** Native ad styled like a job card. */
@Composable
fun NativeAdCard(ad: NativeAd, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(KJ.card)
            .background(KJ.Surface)
            .border(1.dp, KJ.Line, KJ.card),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { ctx ->
                LayoutInflater.from(ctx).inflate(R.layout.native_ad_card, null, false) as NativeAdView
            },
            update = { view -> bind(view, ad) },
        )
    }
}

private fun bind(view: NativeAdView, ad: NativeAd) {
    val headline = view.findViewById<TextView>(R.id.ad_headline)
    val body = view.findViewById<TextView>(R.id.ad_body)
    val cta = view.findViewById<Button>(R.id.ad_cta)
    val icon = view.findViewById<ImageView>(R.id.ad_icon)
    val advertiser = view.findViewById<TextView>(R.id.ad_advertiser)
    val media = view.findViewById<MediaView>(R.id.ad_media)

    headline.text = ad.headline
    view.headlineView = headline

    body.text = ad.body
    body.visibility = if (ad.body.isNullOrBlank()) View.GONE else View.VISIBLE
    view.bodyView = body

    cta.text = ad.callToAction
    cta.visibility = if (ad.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE
    view.callToActionView = cta

    val img = ad.icon?.drawable
    icon.setImageDrawable(img)
    icon.visibility = if (img == null) View.GONE else View.VISIBLE
    view.iconView = icon

    advertiser.text = ad.advertiser ?: "Sponsored"
    view.advertiserView = advertiser

    media.mediaContent = ad.mediaContent
    media.visibility = if (ad.mediaContent?.hasVideoContent() == true || ad.mediaContent?.mainImage != null) View.VISIBLE else View.GONE
    view.mediaView = media

    view.setNativeAd(ad)
}
