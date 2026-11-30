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
    val discount: Long? = null, // descuento sobre toda la cuenta, si aparece
)

/**
 * Convierte el texto de una foto de cuenta en productos con precio.
 * Las cuentas suelen tener el nombre a la izquierda y el valor a la derecha; el lector de texto
 * a veces los entrega como líneas separadas, así que primero se juntan por fila.
 */
object ReceiptParser {

    private val priceAtEnd = Regex("""\$?\s*(?<![\d.,])(\d{1,3}(?:[.,]\d{3})+|\d{3,7})(?:[.,]\d{2})?\s*$""")
    private val qtyAtStart = Regex("""^(\d{1,2})\s*(?:[xX*]\s*)?(?=[A-Za-zÁÉÍÓÚÑáéíóúñ])""")
    // Algunas cuentas numeran las filas: "2  1 MANGO BICHE" = fila 2, cantidad 1.
    private val rowAndQty = Regex("""^(\d{1,3})\s+(\d{1,2})\s+(?=[A-Za-zÁÉÍÓÚÑáéíóúñ])""")
    // Cantidad y precio unitario en la línea de abajo del producto: "CERVEZA CLUB" y luego "2 x 5.000   10.000".
    private val qtyTimesUnit = Regex("""^(\d{1,3})\s*[xX*]\s*\$?\s*[\d.,]+$""")
    // Cantidad al final del nombre: "Cerveza x2", "Cerveza X 2".
    private val qtyAtEnd = Regex("""\s+[xX]\s?(\d{1,2})$""")

    // Todas las palabras clave se comparan como PALABRAS COMPLETAS: "tel" no debe coincidir con "Pastel"
    // ni "iva" con "Chivas".
    private val taxWords = setOf("impoconsumo", "iva", "impuesto", "impuestos", "inc", "ico", "ipoconsumo", "tax", "taxes", "vat")
    private val discountWords = setOf("descuento", "descuentos", "dcto", "dto", "dscto", "discount")
    // Palabras que pueden acompañar a "servicio" cuando es la propina ("Servicio voluntario 10%").
    private val tipCompanions = setOf("valor", "voluntario", "voluntaria", "sugerido", "sugerida", "incluido", "incluida", "de", "del", "opcional")
    // Palabras que pueden acompañar a "total" cuando es el total de la cuenta y no un producto ("Total Burger").
    private val totalCompanions = setOf(
        "a", "pagar", "con", "servicio", "propina", "items", "item", "general", "cuenta", "factura", "neto", "final",
        "impuesto", "impuestos", "iva", "inc", "incluido", "venta", "de", "la", "del", "cop", "pesos", "mas", "más", "y",
    )
    // Etiquetas de encabezado o de pago: solo cuentan si la fila EMPIEZA con ellas ("Fecha: …", "Pedido 4821"),
    // así "Picada mesa 4" sigue siendo un producto.
    private val labelWords = setOf(
        "nit", "factura", "fecha", "mesero", "mesera", "cajero", "cajera", "efectivo", "tarjeta", "datafono", "datáfono",
        "resolución", "resolucion", "cufe", "tel", "telefono", "teléfono", "dirección", "direccion", "calle", "carrera", "cra",
        "cll", "avenida", "gracias", "consecutivo", "vuelto", "redondeo", "nequi", "transferencia", "recibido", "vendedor",
    )
    // Estas también pueden ser parte de un producto ("Orden de papas", "Caja de donas"): solo son etiqueta
    // cuando van casi solas ("Orden 4821", "Mesa No 12").
    private val shortLabelWords = setOf("hora", "mesa", "caja", "cambio", "pedido", "orden", "turno", "cuenta", "base", "cliente", "numero", "número", "no", "pago", "saldo")

    private fun words(lower: String): List<String> =
        lower.split(Regex("[^a-záéíóúñü]+")).filter { it.isNotEmpty() }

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
        var subtotal: Long? = null
        var subtotalWithTax: Long? = null
        val taxValues = mutableListOf<Long>()
        var itemsDone = false // después del subtotal/total ya no hay productos (abajo vienen impuestos, pagos, etc.)

        var discount = 0L

        var nameAbove: String? = null // fila con nombre pero sin precio: puede que la cantidad y el precio vengan abajo

        for (raw in rows) {
            val row = raw.replace(Regex("\\s+"), " ").trim()
            val m = priceAtEnd.find(row)
            val price = m?.let { toPesos(it.groupValues[1]) }
            if (m == null || price == null) {
                nameAbove = row.takeIf { !itemsDone && it.count { c -> c.isLetter() } >= 2 && (words(it.lowercase()).firstOrNull() ?: "") !in labelWords }
                continue
            }
            var name = row.substring(0, m.range.first).trim().trimEnd('$', ':', '.', '-').trim()
            val above = nameAbove
            nameAbove = null
            // "2 x 5.000   10.000" debajo de "CERVEZA CLUB": es el mismo producto.
            if (above != null && !itemsDone && price >= 500) {
                val q = qtyTimesUnit.find(name)
                if (q != null) {
                    items += ParsedItem(cleanName(above), q.groupValues[1].toInt().coerceAtLeast(1), price)
                    continue
                }
            }
            val w = words(name.lowercase())
            val first = w.firstOrNull() ?: ""
            val isSubtotal = first == "subtotal" || (first == "sub" && w.getOrNull(1) == "total")
            val isTotal = first == "total" && w.drop(1).all { it in totalCompanions }
            val isTip = "propina" in w || ((first == "tip" || first == "gratuity") && w.drop(1).all { it == "included" || it == "suggested" || it == "amount" }) || ("servicio" in w && w.all { it == "servicio" || it in tipCompanions }) ||
                (first == "service" && w.drop(1).all { it == "charge" || it == "fee" || it == "included" })
            val isTax = w.any { it in taxWords } && w.size <= 4

            when {
                // "Subtotal con impuesto": sirve para saber cuánto fue el impuesto.
                isSubtotal && w.any { it in taxWords } -> { subtotalWithTax = price; itemsDone = true; continue }
                isSubtotal -> { subtotal = price; itemsDone = true; continue }
                // "Total items 18", "Total con servicio", "Total a pagar": el total es el último que aparezca con valor de plata.
                isTotal -> { if (price >= 500) total = price; itemsDone = true; continue }
                isTip -> { tip = price; continue }
                isTax -> { taxValues += price; continue }
                first in discountWords -> { discount += price; continue }
                first in labelWords -> continue
                first in shortLabelWords && w.size <= 2 -> continue
            }
            if (itemsDone) continue
            if (name.count { it.isLetter() } < 2) continue
            if (price < 500) continue // ruido: códigos o cantidades sueltas

            var qty = 1
            val numbered = rowAndQty.find(name)
            if (numbered != null) {
                qty = numbered.groupValues[2].toInt().coerceAtLeast(1)
                name = name.substring(numbered.range.last + 1).trim()
            } else qtyAtStart.find(name)?.let { q ->
                qty = q.groupValues[1].toInt().coerceAtLeast(1)
                name = name.substring(q.range.last + 1).trim()
            }
            if (qty == 1) qtyAtEnd.find(name)?.let { q ->
                qty = q.groupValues[1].toInt().coerceAtLeast(1)
                name = name.substring(0, q.range.first).trim()
            }
            items += ParsedItem(cleanName(name), qty, price)
        }

        // Los impuestos a veces vienen incluidos en el precio y otras se suman aparte.
        // Se decide con lo que imprime la cuenta: solo se cobran aparte si así cuadra con el total.
        val sum = items.sumOf { it.price }
        val t = tip ?: 0L
        val candidates = buildList {
            val st = subtotal ?: sum
            subtotalWithTax?.let { add(it - st) }
            addAll(taxValues)
            if (taxValues.size > 1) add(taxValues.sum())
        }.filter { it > 0 }.distinct()
        // El descuento solo se aplica si con él la cuenta cuadra mejor (a veces ya viene restado en cada precio).
        fun fit(disc: Long): Pair<Boolean, Long?> {
            val base = sum - disc + t
            val tot = total
            if (tot != null) {
                if (close(base, tot)) return true to null
                candidates.firstOrNull { close(base + it, tot) }?.let { return true to it }
                return false to null
            }
            val swt = subtotalWithTax ?: return false to null
            val tax = candidates.firstOrNull { close(sum - disc + it, swt) && !close(sum - disc, swt) }
            return (tax != null) to tax
        }
        val plain = fit(0)
        val withDisc = if (discount > 0) fit(discount) else (false to null)
        val useDiscount = discount > 0 && discount < sum && (withDisc.first || (!plain.first && total == null))
        val added = if (useDiscount) withDisc.second else plain.second
        return ParsedReceipt(items, tip, total, added, if (useDiscount) discount else null)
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
