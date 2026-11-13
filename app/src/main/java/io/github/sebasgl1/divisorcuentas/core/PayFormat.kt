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

    fun line(kind: String, bank: String, accountType: String, number: String, holder: String, en: Boolean = false): String {
        val who = if (holder.isNotBlank()) (if (en) " · account holder: ${holder.trim()}" else " · a nombre de ${holder.trim()}") else ""
        val account = when {
            accountType.isBlank() -> ""
            !en -> "Cuenta de ${accountType.trim().lowercase()}"
            accountType.trim().lowercase() == "corriente" -> "Checking account"
            else -> "Savings account"
        }
        return when (kind) {
            ACCOUNT -> listOf(bank.trim(), account, number.trim())
                .filter { it.isNotBlank() }.joinToString(" · ") + who
            KEY -> (if (en) "Bre-B key: " else "Llave Bre-B: ") + number.trim() + who
            NEQUI -> "Nequi: ${number.trim()}$who"
            DAVIPLATA -> "Daviplata: ${number.trim()}$who"
            else -> (if (bank.isNotBlank()) "${bank.trim()}: " else "") + number.trim() + who
        }
    }
}
