package io.github.sebasgl1.divisorcuentas.ui

import android.app.Activity
import com.google.android.play.core.review.ReviewManagerFactory
import io.github.sebasgl1.divisorcuentas.core.AdPolicy
import io.github.sebasgl1.divisorcuentas.data.Store

/**
 * Pide calificar la app en Google Play (la ventanita de Play, sin salir de la app).
 * Solo después de 3 cuentas guardadas y como mucho cada 60 días; Google además decide si la muestra.
 */
object Review {
    private const val MIN_BILLS = 3
    private const val GAP = 60 * AdPolicy.DAY

    fun maybeAsk(activity: Activity) {
        val d = Store.data.value
        if (d.bills.count { !it.pending } < MIN_BILLS) return
        if (System.currentTimeMillis() - d.settings.reviewAskedAt < GAP) return
        Store.markReviewAsked()
        try {
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnCompleteListener { task ->
                if (task.isSuccessful && !activity.isFinishing) manager.launchReviewFlow(activity, task.result)
            }
        } catch (e: Exception) { }
    }
}
