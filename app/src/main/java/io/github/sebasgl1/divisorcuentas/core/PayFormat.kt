package io.github.sebasgl1.divisorcuentas.core

/** Cómo se escribe cada medio de pago en el mensaje de WhatsApp. */
object PayFormat {
    const val ACCOUNT = "cuenta"
    const val KEY = "llave"
    const val NEQUI = "nequi"
    const val DAVIPLATA = "daviplata"
    const val OTHER = "otro"

    val kinds = listOf(ACCOUNT to "Cuenta bancaria", KEY to "Llave Bre-B", NEQUI to "Nequi", DAVIPLATA to "Daviplata", OTHER to "Otro")

    val banks = listOf(
        "Bancolombia", "Davivienda", "Banco de Bogotá", "BBVA", "Nu", "Banco de Occidente", "Banco Popular",
        "Scotiabank Colpatria", "Banco Caja Social", "AV Villas", "Itaú", "Lulo Bank", "Banco Falabella",
    )

    fun line(kind: String, bank: String, accountType: String, number: String, holder: String): String {
        val who = if (holder.isNotBlank()) " · a nombre de ${holder.trim()}" else ""
        return when (kind) {
            ACCOUNT -> listOf(bank.trim(), if (accountType.isNotBlank()) "Cuenta de ${accountType.trim().lowercase()}" else "", number.trim())
                .filter { it.isNotBlank() }.joinToString(" · ") + who
            KEY -> "Llave Bre-B: ${number.trim()}$who"
            NEQUI -> "Nequi: ${number.trim()}$who"
            DAVIPLATA -> "Daviplata: ${number.trim()}$who"
            else -> (if (bank.isNotBlank()) "${bank.trim()}: " else "") + number.trim() + who
        }
    }
}
