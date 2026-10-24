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

    /**
     * Pagos mínimos para dejar a todos en cero: cada quien que debe le paga a quien le deben,
     * empezando por las deudas más grandes.
     */
    fun settleUp(balances: Map<String, Long>): List<LedgerPayment> {
        val debtors = balances.filter { it.value < 0 }.map { it.key to -it.value }.sortedByDescending { it.second }.toMutableList()
        val creditors = balances.filter { it.value > 0 }.map { it.key to it.value }.sortedByDescending { it.second }.toMutableList()
        val out = mutableListOf<LedgerPayment>()
        var i = 0; var j = 0
        while (i < debtors.size && j < creditors.size) {
            val (d, owe) = debtors[i]; val (c, due) = creditors[j]
            val x = minOf(owe, due)
            out += LedgerPayment(d, c, x)
            debtors[i] = d to owe - x; creditors[j] = c to due - x
            if (debtors[i].second == 0L) i++
            if (creditors[j].second == 0L) j++
        }
        return out
    }
}
