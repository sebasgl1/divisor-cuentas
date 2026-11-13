package io.github.sebasgl1.divisorcuentas.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Idioma de la app: español o inglés. Sigue al teléfono hasta que la persona elige uno. */
object Lang {
    var en by mutableStateOf(false)
        private set

    /** `code`: "es", "en" o "" (el del teléfono). */
    fun use(code: String) {
        en = when (code) {
            "en" -> true
            "es" -> false
            else -> Locale.getDefault().language != "es"
        }
    }

    val locale: Locale get() = if (en) Locale.ENGLISH else Locale("es", "CO")
}

/** Texto en el idioma elegido. */
fun tr(es: String, en: String): String = if (Lang.en) en else es
