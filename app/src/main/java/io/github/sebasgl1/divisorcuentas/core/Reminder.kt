package io.github.sebasgl1.divisorcuentas.core

/** Algo que movió el saldo de una persona en un grupo. `delta` negativo = quedó debiendo más. */
data class LedgerEvent(val label: String, val date: String, val delta: Long)

/** Mensaje para cobrarle por WhatsApp a una persona lo que debe en un grupo. */
object Reminder {

    /**
     * De toda la historia de una persona (en orden), deja solo lo que explica su deuda de hoy:
     * lo ocurrido desde la última vez que estuvo al día. Si en ese momento tenía saldo a favor, se incluye.
     */
    fun pending(events: List<LedgerEvent>, carryLabel: String = "Saldo a favor"): List<LedgerEvent> {
        var running = 0L
        var cut = 0
        var carry = 0L
        events.forEachIndexed { i, e ->
            running += e.delta
            if (running >= 0) { cut = i + 1; carry = running }
        }
        val rest = events.drop(cut)
        return if (carry > 0) listOf(LedgerEvent(carryLabel, "", carry)) + rest else rest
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
        en: Boolean = false,
        split: List<Pair<String, Long>> = emptyList(), // a quién le paga y cuánto, si le debe a varios
    ): String = buildString {
        // Si le debe a varias personas, no se nombra a una sola: abajo va cuánto a cada una.
        val one = if (split.size > 1) null else split.firstOrNull()?.first ?: payee
        if (en) {
            append("Hi $debtor 👋 ")
            append(if (one != null) "You still owe ${money(owed)} to $one" else "You still owe ${money(owed)}")
            appendLine(" from the $group bills:")
        } else {
            append("Hola $debtor 👋 ")
            append(if (one != null) "Te quedan pendientes ${money(owed)} para $one" else "Te quedan pendientes ${money(owed)}")
            appendLine(" de las cuentas de $group:")
        }
        lines.forEach { e ->
            val date = if (e.date.isNotBlank()) " (${e.date})" else ""
            appendLine(if (e.delta < 0) "• ${e.label}$date: ${money(-e.delta)}" else "• ${e.label}$date: −${money(e.delta)}")
        }
        if (split.size > 1) {
            appendLine()
            appendLine(if (en) "Who to pay:" else "A quién pagarle:")
            split.forEach { (to, amount) -> appendLine(if (en) "• ${money(amount)} to $to" else "• ${money(amount)} a $to") }
        }
        appendPayment(payLines, withQr, en)
        appendLine()
        append(if (en) "Made with Divisor de Cuentas" else "Hecho con Divisor de Cuentas")
    }

    /** Bloque "Para pagar" con los medios de pago elegidos. */
    fun StringBuilder.appendPayment(payLines: List<String>, withQr: Boolean, en: Boolean = false) {
        if (payLines.isEmpty() && !withQr) return
        appendLine()
        appendLine(if (en) "To pay:" else "Para pagar:")
        payLines.forEach { appendLine("• $it") }
        if (withQr) appendLine(if (en) "• QR code attached" else "• Código QR adjunto")
    }

    fun paymentBlock(payLines: List<String>, withQr: Boolean, en: Boolean = false): String = buildString { appendPayment(payLines, withQr, en) }
}
