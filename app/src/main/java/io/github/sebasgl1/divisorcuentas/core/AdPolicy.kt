package io.github.sebasgl1.divisorcuentas.core

/** Reglas de cuándo se puede mostrar un anuncio. Todos los tiempos en milisegundos. */
object AdPolicy {
    const val HOUR = 60L * 60 * 1000
    const val DAY = 24 * HOUR
    const val INTERSTITIAL_GAP = 4 * HOUR     // máximo un anuncio grande cada 4 horas
    const val GRACE_PERIOD = 2 * DAY          // nada de anuncios grandes los primeros 2 días
    const val NO_ADS_REWARD = DAY             // "sin anuncios por 24 horas"

    fun adsPaused(now: Long, noAdsUntil: Long) = now < noAdsUntil

    /** El anuncio grande solo sale al terminar (compartir o guardar) y respetando los límites. */
    fun canShowInterstitial(now: Long, firstUse: Long, lastShown: Long, noAdsUntil: Long): Boolean =
        !adsPaused(now, noAdsUntil) &&
            firstUse > 0 && now - firstUse >= GRACE_PERIOD &&
            now - lastShown >= INTERSTITIAL_GAP
}
