package io.github.sebasgl1.divisorcuentas.core

/** Un producto de la cuenta. `price` es el valor total de la línea, en pesos. */
data class Item(
    val id: Long,
    val name: String,
    val price: Long,
    val people: Set<String> = emptySet(), // quiénes lo consumieron; si son varios, se divide entre ellos
    val weights: Map<String, Int> = emptyMap(), // partes de cada uno (si no aparece, 1 parte)
) {
    fun weightOf(person: String): Int = (weights[person] ?: 1).coerceAtLeast(1)
}

enum class TipMode { PERCENT, INCLUDED }

data class SplitInput(
    val people: List<String>,
    val items: List<Item>,
    val tipMode: TipMode = TipMode.PERCENT,
    val tipPercent: Int = 10,          // si la cuenta no trae propina
    val tipIncluded: Long = 0,         // si la cuenta ya la trae (valor en pesos)
    val roundTo: Long = 0,             // 0 = sin redondeo; 100 o 1000 = redondear hacia arriba
    val taxesAdded: Long = 0,          // impuestos cobrados aparte del precio de los productos
    val payer: String = "",            // quien pagó: absorbe los pesos sueltos para que los demás paguen parejo
    val discount: Long = 0,            // descuento sobre toda la cuenta: se reparte según lo que consumió cada uno
)

data class PersonShare(
    val name: String,
    val consumed: Long,   // lo que comió/tomó
    val tip: Long,        // su parte de la propina, proporcional a lo que consumió
    val taxes: Long,      // su parte de los impuestos cobrados aparte (si los hay)
    val total: Long,      // lo que debe pagar (con redondeo si aplica)
    val lines: List<Pair<String, Long>>, // detalle: producto -> su parte
    val discount: Long = 0, // su parte del descuento (se resta)
)

data class SplitResult(
    val shares: List<PersonShare>,
    val subtotal: Long,
    val tip: Long,
    val taxes: Long,
    val billTotal: Long,        // subtotal − descuento + impuestos aparte + propina
    val collected: Long,        // suma de lo que paga cada uno (puede ser mayor por el redondeo)
    val unassigned: List<Item>, // productos que nadie marcó
    val discount: Long = 0,
    val roundingExtra: Long = 0, // lo que pagan de más los que NO pagaron la cuenta, por el redondeo
)

object Splitter {

    fun split(input: SplitInput): SplitResult {
        val people = input.people
        val exactConsumed = linkedMapOf<String, Double>()
        val lines = linkedMapOf<String, MutableList<Pair<String, Long>>>()
        people.forEach { exactConsumed[it] = 0.0; lines[it] = mutableListOf() }

        val unassigned = mutableListOf<Item>()
        var assigned = 0L
        for (item in input.items) {
            val who = people.filter { it in item.people }
            if (who.isEmpty()) { unassigned += item; continue }
            assigned += item.price
            val w = who.map { item.weightOf(it) }
            val totalW = w.sum()
            val equal = w.all { it == 1 }
            val exact = w.map { item.price.toDouble() * it / totalW }
            apportion(item.price, exact, who, input.payer).forEachIndexed { i, part ->
                val p = who[i]
                exactConsumed[p] = exactConsumed.getValue(p) + exact[i]
                val label = when {
                    who.size == 1 -> item.name
                    equal -> "${item.name} (÷${who.size})"
                    else -> "${item.name} (${w[i]}/$totalW)"
                }
                lines.getValue(p) += label to part
            }
        }

        val subtotal = input.items.sumOf { it.price }
        val discount = input.discount.coerceIn(0, subtotal)
        val tip = when (input.tipMode) {
            TipMode.INCLUDED -> input.tipIncluded
            TipMode.PERCENT -> Math.round((subtotal - discount) * input.tipPercent / 100.0)
        }
        val taxes = input.taxesAdded
        // Propina, impuestos y descuento se reparten según lo que consumió cada uno, sobre el total de la cuenta:
        // si faltan productos por asignar, su parte de la propina también queda pendiente.
        fun shareOf(amount: Long, c: Double) = if (subtotal <= 0) 0.0 else amount * c / subtotal
        fun assignedPart(amount: Long) =
            if (assigned == subtotal) amount else if (subtotal <= 0) 0L else Math.round(amount.toDouble() * assigned / subtotal)
        val tipAssigned = assignedPart(tip)
        val taxAssigned = assignedPart(taxes)
        val discAssigned = assignedPart(discount)

        val exactC = people.map { exactConsumed.getValue(it) }
        val exactTax = exactC.map { shareOf(taxes, it) }
        val exactDisc = exactC.map { shareOf(discount, it) }
        val exactTotal = exactC.indices.map { exactC[it] + shareOf(tip, exactC[it]) + exactTax[it] - exactDisc[it] }

        val consumedParts = apportion(assigned, exactC, people, input.payer)
        val taxParts = apportion(taxAssigned, exactTax, people, input.payer)
        val discParts = apportion(discAssigned, exactDisc, people, input.payer)
        val totalParts =
            if (tip == 0L) consumedParts.indices.map { consumedParts[it] + taxParts[it] - discParts[it] }
            else apportion(assigned + tipAssigned + taxAssigned - discAssigned, exactTotal, people, input.payer)

        val shares = people.mapIndexed { i, p ->
            val raw = totalParts[i]
            PersonShare(p, consumedParts[i], raw - consumedParts[i] - taxParts[i] + discParts[i], taxParts[i], roundUp(raw, input.roundTo), lines.getValue(p), discParts[i])
        }
        val billTotal = subtotal - discount + taxes + tip
        // Quien pagó no "recoge" su propio redondeo: lo que sobra es solo lo que redondean los demás.
        val extra = shares.indices.filter { people[it] != input.payer }.sumOf { shares[it].total - totalParts[it] }
        return SplitResult(shares, subtotal, tip, taxes, billTotal, shares.sumOf { it.total }, unassigned, discount, extra)
    }

    /**
     * Convierte valores exactos (con decimales) en pesos enteros que suman exactamente `target`.
     * Si quien pagó tiene parte, los demás se redondean al peso más cercano y él absorbe la diferencia:
     * así quienes consumieron lo mismo pagan exactamente lo mismo.
     */
    fun apportion(target: Long, exact: List<Double>, people: List<String>, payer: String): List<Long> {
        val absorber = people.indexOf(payer)
        if (absorber >= 0 && exact[absorber] > 0.0) {
            val parts = exact.map { Math.round(it) }.toMutableList()
            parts[absorber] = 0
            parts[absorber] = target - parts.sum()
            return parts
        }
        val floors = exact.map { kotlin.math.floor(it).toLong() }.toMutableList()
        var left = target - floors.sum()
        exact.indices.sortedByDescending { exact[it] - floors[it] }.forEach { i ->
            if (left > 0) { floors[i] += 1; left-- }
        }
        return floors
    }

    /** Divide un valor en n partes enteras que suman exactamente el valor. */
    fun divide(amount: Long, n: Int): List<Long> {
        val base = amount / n
        val rest = (amount % n).toInt()
        return List(n) { i -> base + if (i < rest) 1 else 0 }
    }

    fun roundUp(value: Long, step: Long): Long =
        if (step <= 0 || value % step == 0L) value else (value / step + 1) * step
}
