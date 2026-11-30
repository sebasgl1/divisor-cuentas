package io.github.sebasgl1.divisorcuentas.ads

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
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

/**
 * Banner pequeño, fijo en el borde de abajo de la pantalla: nunca encima de la lista ni del resultado.
 * Con el teclado abierto se quita: quedaría pegado al campo donde se escribe (toques por error).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdBanner() {
    val data by Store.data.collectAsState()
    val typing = WindowInsets.isImeVisible
    if (typing || !Ads.ready || AdPolicy.adsPaused(System.currentTimeMillis(), data.settings.noAdsUntil)) return
    val width = LocalConfiguration.current.screenWidthDp
    AndroidView(
        // Un poco de aire entre el banner y los botones de arriba, para evitar toques por error.
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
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
