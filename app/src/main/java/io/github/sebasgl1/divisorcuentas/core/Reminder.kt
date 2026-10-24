package io.github.sebasgl1.divisorcuentas.core

/** Mensaje para cobrarle por WhatsApp a una persona lo que debe en un grupo. */
object Reminder {
    /**
     * @param bills cuentas pendientes donde esa persona tuvo parte: nombre, fecha y su parte.
     * @param paid lo que ya abonó en esas cuentas.
     */
    fun text(
        debtor: String,
        owed: Long,
        payee: String?,
        group: String,
        bills: List<Triple<String, String, Long>>,
        paid: Long,
        payKey: String,
        money: (Long) -> String,
    ): String = buildString {
        append("Hola $debtor 👋 ")
        append(if (payee != null) "Te quedan pendientes ${money(owed)} para $payee" else "Te quedan pendientes ${money(owed)}")
        appendLine(" de las cuentas de $group:")
        bills.forEach { (title, date, share) -> appendLine("• $title ($date): ${money(share)}") }
        if (paid > 0) appendLine("• Ya abonaste: −${money(paid)}")
        if (payKey.isNotBlank()) {
            appendLine()
            appendLine("Llave para pagar: $payKey")
        }
        appendLine()
        append("Hecho con Divisor de Cuentas")
    }
}
