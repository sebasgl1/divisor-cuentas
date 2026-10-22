package io.github.sebasgl1.divisorcuentas.core

/** Un producto de la cuenta. `price` es el valor total de la línea, en pesos. */
data class Item(
    val id: Long,
    val name: String,
    val price: Long,
    val people: Set<String> = emptySet(), // quiénes lo consumieron; si son varios, se divide entre ellos
)

enum class TipMode { PERCENT, INCLUDED }

data class SplitInput(
    val people: List<String>,
    val items: List<Item>,
    val tipMode: TipMode = TipMode.PERCENT,
    val tipPercent: Int = 10,          // si la cuenta no trae propina
    val tipIncluded: Long = 0,         // si la cuenta ya la trae (valor en pesos)
    val roundTo: Long = 0,             // 0 = sin redondeo; 100 o 1000 = redondear hacia arriba
    val taxesAdded: Long = 0,          // impuestos cobrados aparte del precio de los productos
)

data class PersonShare(
    val name: String,
    val consumed: Long,   // lo que comió/tomó
    val tip: Long,        // su parte de la propina, proporcional a lo que consumió
    val taxes: Long,      // su parte de los impuestos cobrados aparte (si los hay)
    val total: Long,      // lo que debe pagar (con redondeo si aplica)
    val lines: List<Pair<String, Long>>, // detalle: producto -> su parte
)

data class SplitResult(
    val shares: List<PersonShare>,
    val subtotal: Long,
    val tip: Long,
    val taxes: Long,
    val billTotal: Long,        // subtotal + impuestos aparte + propina
    val collected: Long,        // suma de lo que paga cada uno (puede ser mayor por el redondeo)
    val unassigned: List<Item>, // productos que nadie marcó
)

object Splitter {

    fun split(input: SplitInput): SplitResult {
        val consumed = linkedMapOf<String, Long>()
        val lines = linkedMapOf<String, MutableList<Pair<String, Long>>>()
        input.people.forEach { consumed[it] = 0L; lines[it] = mutableListOf() }

        val unassigned = mutableListOf<Item>()
        for (item in input.items) {
            val who = input.people.filter { it in item.people }
            if (who.isEmpty()) { unassigned += item; continue }
            divide(item.price, who.size).forEachIndexed { i, part ->
                val p = who[i]
                consumed[p] = consumed.getValue(p) + part
                val label = if (who.size > 1) "${item.name} (÷${who.size})" else item.name
                lines.getValue(p) += label to part
            }
        }

        val subtotal = input.items.sumOf { it.price }
        val assigned = consumed.values.sum()
        val tip = when (input.tipMode) {
            TipMode.INCLUDED -> input.tipIncluded
            TipMode.PERCENT -> Math.round(subtotal * input.tipPercent / 100.0)
        }
        // La propina se reparte en proporción a lo que consumió cada uno.
        val weights = input.people.map { consumed.getValue(it) }
        val tipParts = proportional(tip, weights, assigned)
        val taxParts = proportional(input.taxesAdded, weights, assigned)

        val shares = input.people.mapIndexed { i, p ->
            val raw = consumed.getValue(p) + tipParts[i] + taxParts[i]
            PersonShare(p, consumed.getValue(p), tipParts[i], taxParts[i], roundUp(raw, input.roundTo), lines.getValue(p))
        }
        val billTotal = subtotal + input.taxesAdded + tip
        return SplitResult(shares, subtotal, tip, input.taxesAdded, billTotal, shares.sumOf { it.total }, unassigned)
    }

    /** Divide un valor en n partes enteras que suman exactamente el valor. */
    fun divide(amount: Long, n: Int): List<Long> {
        val base = amount / n
        val rest = (amount % n).toInt()
        return List(n) { i -> base + if (i < rest) 1 else 0 }
    }

    /** Reparte `amount` según pesos, sin perder ni sobrar pesos. */
    fun proportional(amount: Long, weights: List<Long>, totalWeight: Long): List<Long> {
        if (totalWeight <= 0 || amount == 0L) return weights.map { 0L }
        val exact = weights.map { amount.toDouble() * it / totalWeight }
        val floors = exact.map { kotlin.math.floor(it).toLong() }.toMutableList()
        var left = amount - floors.sum()
        exact.indices.sortedByDescending { exact[it] - floors[it] }.forEach { i ->
            if (left > 0) { floors[i] += 1; left-- }
        }
        return floors
    }

    fun roundUp(value: Long, step: Long): Long =
        if (step <= 0 || value % step == 0L) value else (value / step + 1) * step
}
