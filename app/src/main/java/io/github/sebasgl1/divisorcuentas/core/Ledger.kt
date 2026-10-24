package io.github.sebasgl1.divisorcuentas.core

/** Cuenta guardada, vista desde los saldos: quién pagó, cuánto y cuánto le tocaba a cada uno. */
data class LedgerBill(val payer: String, val total: Long, val shares: Map<String, Long>)

/** Abono: `from` le pagó `amount` a `to`. */
data class LedgerPayment(val from: String, val to: String, val amount: Long)

object Ledger {
    /** Saldo de cada persona: positivo = le deben, negativo = debe. */
    fun balances(members: List<String>, bills: List<LedgerBill>, payments: List<LedgerPayment>): Map<String, Long> {
        val net = linkedMapOf<String, Long>()
        members.forEach { net[it] = 0L }
        bills.forEach { b ->
            net[b.payer] = (net[b.payer] ?: 0L) + b.total
            b.shares.forEach { (p, v) -> net[p] = (net[p] ?: 0L) - v }
        }
        payments.forEach { p ->
            net[p.from] = (net[p.from] ?: 0L) + p.amount
            net[p.to] = (net[p.to] ?: 0L) - p.amount
        }
        return net
    }

    /** A quién le debería pagar `debtor`: a quien más le deben (sin contarse a sí mismo). */
    fun suggestedPayee(balances: Map<String, Long>, debtor: String): String? =
        balances.filter { it.key != debtor && it.value > 0 }.maxByOrNull { it.value }?.key
}
