package io.github.sebasgl1.divisorcuentas.ads

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import io.github.sebasgl1.divisorcuentas.core.AdPolicy
import io.github.sebasgl1.divisorcuentas.data.Store

/** Banner pequeño, fijo en el borde de abajo de la pantalla: nunca encima de la lista ni del resultado. */
@Composable
fun AdBanner() {
    val data by Store.data.collectAsState()
    if (!Ads.ready || AdPolicy.adsPaused(System.currentTimeMillis(), data.settings.noAdsUntil)) return
    val width = LocalConfiguration.current.screenWidthDp
    AndroidView(
        modifier = Modifier.fillMaxWidth(),
        factory = { context ->
            AdView(context).apply {
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, width))
                adUnitId = Ads.BANNER_ID
                loadAd(AdRequest.Builder().build())
            }
        },
        onRelease = { it.destroy() },
    )
}
