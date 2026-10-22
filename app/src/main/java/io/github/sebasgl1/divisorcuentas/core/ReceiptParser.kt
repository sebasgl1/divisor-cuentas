package io.github.sebasgl1.divisorcuentas.core

/** Una línea de texto leída de la foto, con su posición (en píxeles de la imagen). */
data class TextLine(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerY get() = (top + bottom) / 2.0
    val height get() = (bottom - top).coerceAtLeast(1)
}

data class ParsedItem(val name: String, val quantity: Int, val price: Long)

data class ParsedReceipt(
    val items: List<ParsedItem>,
    val tip: Long?,         // propina que ya trae la cuenta, si aparece
    val total: Long?,       // total impreso, para comparar con la suma de productos
    val taxesAdded: Long?,  // impuestos cobrados APARTE del precio de los productos (si no, null)
)

/**
 * Convierte el texto de una foto de cuenta en productos con precio.
 * Las cuentas suelen tener el nombre a la izquierda y el valor a la derecha; el lector de texto
 * a veces los entrega como líneas separadas, así que primero se juntan por fila.
 */
object ReceiptParser {

    private val priceAtEnd = Regex("""\$?\s*(?<![\d.,])(\d{1,3}(?:[.,]\d{3})+|\d{3,7})(?:[.,]\d{2})?\s*$""")
    private val qtyAtStart = Regex("""^(\d{1,2})\s*(?:[xX*]\s*)?(?=[A-Za-zÁÉÍÓÚÑáéíóúñ])""")

    private val tipWords = listOf("propina", "servicio voluntario", "servicio")
    private val totalWords = listOf("total a pagar", "total")
    private val taxWords = listOf("impoconsumo", "iva", "impuesto", "inc ")
    private val skipWords = listOf(
        "subtotal", "sub total", "base", "nit", "factura",
        "fecha", "hora", "mesa", "mesero", "cajero", "efectivo", "cambio", "tarjeta", "datafono",
        "descuento", "resolución", "resolucion", "cufe", "tel", "dirección", "direccion", "gracias",
        "consecutivo", "pedido", "cuenta", "vuelto", "redondeo", "nequi", "transferencia",
    )

    fun parse(lines: List<TextLine>): ParsedReceipt = parseRows(groupRows(lines))

    /** Junta los fragmentos que están a la misma altura en una sola fila de texto. */
    fun groupRows(lines: List<TextLine>): List<String> {
        val rows = mutableListOf<MutableList<TextLine>>()
        for (line in lines.sortedBy { it.centerY }) {
            val row = rows.lastOrNull()
            val ref = row?.let { r -> r.sumOf { it.centerY } / r.size }
            val tol = 0.6 * line.height
            if (row != null && ref != null && kotlin.math.abs(line.centerY - ref) <= tol) row += line
            else rows += mutableListOf(line)
        }
        return rows.map { r -> r.sortedBy { it.left }.joinToString(" ") { it.text.trim() } }
    }

    fun parseRows(rows: List<String>): ParsedReceipt {
        val items = mutableListOf<ParsedItem>()
        var tip: Long? = null
        var total: Long? = null
        var taxes = 0L

        for (raw in rows) {
            val row = raw.replace(Regex("\\s+"), " ").trim()
            val m = priceAtEnd.find(row) ?: continue
            val price = toPesos(m.groupValues[1]) ?: continue
            var name = row.substring(0, m.range.first).trim().trimEnd('$', ':', '.', '-').trim()
            val lower = name.lowercase()

            when {
                tipWords.any { lower.contains(it) } -> { tip = price; continue }
                totalWords.any { lower.startsWith(it) } && !lower.startsWith("subtotal") -> { total = price; continue }
                taxWords.any { "$lower ".contains(it) } -> { taxes += price; continue }
                skipWords.any { lower.contains(it) } -> continue
            }
            if (name.count { it.isLetter() } < 2) continue
            if (price < 500) continue // ruido: códigos o cantidades sueltas

            var qty = 1
            qtyAtStart.find(name)?.let { q ->
                qty = q.groupValues[1].toInt().coerceAtLeast(1)
                name = name.substring(q.range.last + 1).trim()
            }
            items += ParsedItem(cleanName(name), qty, price)
        }
        // Los impuestos a veces vienen incluidos en el precio y otras se suman aparte.
        // Se decide comparando con el total impreso: solo se cobran aparte si así cuadra.
        val sum = items.sumOf { it.price } + (tip ?: 0)
        val added = total?.let { t -> taxes > 0 && close(sum + taxes, t) && !close(sum, t) } == true
        return ParsedReceipt(items, tip, total, if (added) taxes else null)
    }

    private fun close(a: Long, b: Long) = kotlin.math.abs(a - b) <= maxOf(100L, b / 100)

    /** "38.000", "38,000", "38000" y "38.000,00" → 38000. */
    fun toPesos(text: String): Long? {
        val digits = text.filter { it.isDigit() }
        return digits.toLongOrNull()
    }

    private fun cleanName(name: String): String =
        name.lowercase().split(' ').filter { it.isNotBlank() }
            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
}
