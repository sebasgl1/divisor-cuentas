package io.github.sebasgl1.divisorcuentas.ads

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import io.github.sebasgl1.divisorcuentas.core.AdPolicy
import io.github.sebasgl1.divisorcuentas.data.Store
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Anuncios de la app (AdMob):
 * - Banner pequeño abajo.
 * - Video con recompensa: escaneo extra o 24 horas sin anuncios.
 * - Anuncio grande solo al terminar (compartir o guardar), con los límites de [AdPolicy].
 * Nada de anuncios al abrir la app.
 */
object Ads {
    // IDs de PRUEBA de Google. Antes de producción se cambian por los de la cuenta de AdMob
    // (y el ID de la app en AndroidManifest.xml).
    const val BANNER_ID = "ca-app-pub-3940256099942544/9214589741"
    const val REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"
    const val INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"

    private val started = AtomicBoolean(false)
    var ready by mutableStateOf(false)          // ya se pueden pedir anuncios (consentimiento listo)
        private set
    var privacyOptionsRequired by mutableStateOf(false)
        private set

    private var consent: ConsentInformation? = null
    private var rewarded: RewardedAd? = null
    private var interstitial: InterstitialAd? = null
    private var sharedAt = 0L   // cuándo se salió a compartir (0 = no hay anuncio pendiente)

    /** Si vuelve antes de esto, lo más probable es que cancelara sin mandar nada: no se muestra el anuncio. */
    private const val MIN_AWAY_MS = 8_000L

    /** Pide el consentimiento si hace falta (Europa, etc.) y arranca los anuncios. */
    fun start(activity: Activity) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        consent = info
        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    privacyOptionsRequired =
                        info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                    if (info.canRequestAds()) init(activity)
                }
            },
            { if (info.canRequestAds()) init(activity) },
        )
        // Si ya había consentimiento de antes, no hay que esperar.
        if (info.canRequestAds()) init(activity)
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { }
    }

    private fun init(activity: Activity) {
        if (!started.compareAndSet(false, true)) return
        val app = activity.applicationContext
        MobileAds.initialize(app) {
            ready = true
            loadRewarded(app)
            loadInterstitial(app)
        }
    }

    fun adsPaused(): Boolean = AdPolicy.adsPaused(System.currentTimeMillis(), Store.data.value.settings.noAdsUntil)

    // ---------- Video con recompensa ----------

    private fun loadRewarded(context: Context) {
        if (rewarded != null) return
        RewardedAd.load(context, REWARDED_ID, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) { rewarded = ad }
            override fun onAdFailedToLoad(error: LoadAdError) { rewarded = null }
        })
    }

    /**
     * Muestra el video. `onReward` se llama solo si lo terminó.
     * Si no hay video disponible (sin internet, sin anuncios): con `onUnavailable` se avisa y no hay recompensa
     * (24 horas sin anuncios); sin él se da la recompensa igual (escanear: no castigamos al usuario).
     */
    fun showRewarded(activity: Activity, onUnavailable: (() -> Unit)? = null, onReward: () -> Unit) {
        val ad = rewarded
        if (ad == null) {
            if (onUnavailable != null) onUnavailable() else onReward()
            if (ready) loadRewarded(activity.applicationContext)
            return
        }
        rewarded = null
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                if (earned) onReward()
                loadRewarded(activity.applicationContext)
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                if (onUnavailable != null) onUnavailable() else onReward()
                loadRewarded(activity.applicationContext)
            }
        }
        ad.show(activity) { earned = true }
    }

    // ---------- Anuncio grande al terminar ----------

    private fun loadInterstitial(context: Context) {
        if (interstitial != null) return
        InterstitialAd.load(context, INTERSTITIAL_ID, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) { interstitial = ad }
            override fun onAdFailedToLoad(error: LoadAdError) { interstitial = null }
        })
    }

    /** Después de guardar: lo muestra ya, si toca. Devuelve si salió el anuncio. */
    fun afterFinish(activity: Activity): Boolean {
        val s = Store.data.value.settings
        if (!AdPolicy.canShowInterstitial(System.currentTimeMillis(), s.firstUse, s.lastInterstitial, s.noAdsUntil)) return false
        val ad = interstitial ?: run { if (ready) loadInterstitial(activity.applicationContext); return false }
        interstitial = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { loadInterstitial(activity.applicationContext) }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { loadInterstitial(activity.applicationContext) }
        }
        Store.markInterstitialShown()
        ad.show(activity)
        return true
    }

    /**
     * Después de compartir: se muestra cuando la persona vuelve de WhatsApp, no encima.
     * Android no avisa si el mensaje se mandó; si vuelve enseguida (canceló), no sale el anuncio.
     */
    fun queueAfterShare() { sharedAt = System.currentTimeMillis() }

    fun onResume(activity: Activity) {
        val at = sharedAt
        if (at == 0L) return
        sharedAt = 0L
        if (System.currentTimeMillis() - at >= MIN_AWAY_MS) afterFinish(activity)
    }
}
