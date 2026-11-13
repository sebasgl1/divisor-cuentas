package io.github.sebasgl1.divisorcuentas.core

/** Algo que movió el saldo de una persona en un grupo. `delta` negativo = quedó debiendo más. */
data class LedgerEvent(val label: String, val date: String, val delta: Long)

/** Mensaje para cobrarle por WhatsApp a una persona lo que debe en un grupo. */
object Reminder {

    /**
     * De toda la historia de una persona (en orden), deja solo lo que explica su deuda de hoy:
     * lo ocurrido desde la última vez que estuvo al día. Si en ese momento tenía saldo a favor, se incluye.
     */
    fun pending(events: List<LedgerEvent>): List<LedgerEvent> {
        var running = 0L
        var cut = 0
        var carry = 0L
        events.forEachIndexed { i, e ->
            running += e.delta
            if (running >= 0) { cut = i + 1; carry = running }
        }
        val rest = events.drop(cut)
        return if (carry > 0) listOf(LedgerEvent("Saldo a favor", "", carry)) + rest else rest
    }

    /** @param lines lo pendiente (ver [pending]); cada fecha ya viene escrita como se va a mostrar. */
    fun text(
        debtor: String,
        owed: Long,
        payee: String?,
        group: String,
        lines: List<LedgerEvent>,
        payLines: List<String>,
        withQr: Boolean,
        money: (Long) -> String,
    ): String = buildString {
        append("Hola $debtor 👋 ")
        append(if (payee != null) "Te quedan pendientes ${money(owed)} para $payee" else "Te quedan pendientes ${money(owed)}")
        appendLine(" de las cuentas de $group:")
        lines.forEach { e ->
            val date = if (e.date.isNotBlank()) " (${e.date})" else ""
            appendLine(if (e.delta < 0) "• ${e.label}$date: ${money(-e.delta)}" else "• ${e.label}$date: −${money(e.delta)}")
        }
        appendPayment(payLines, withQr)
        appendLine()
        append("Hecho con Divisor de Cuentas")
    }

    /** Bloque "Para pagar" con los medios de pago elegidos. */
    fun StringBuilder.appendPayment(payLines: List<String>, withQr: Boolean) {
        if (payLines.isEmpty() && !withQr) return
        appendLine()
        appendLine("Para pagar:")
        payLines.forEach { appendLine("• $it") }
        if (withQr) appendLine("• Código QR adjunto")
    }

    fun paymentBlock(payLines: List<String>, withQr: Boolean): String = buildString { appendPayment(payLines, withQr) }
}
