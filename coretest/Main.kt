import io.github.sebasgl1.divisorcuentas.core.*

fun check(cond: Boolean, msg: String) { if (!cond) error("FALLÓ: $msg") else println("ok  $msg") }

fun main() {
    // ---- División ----
    val people = listOf("Sebas", "Ana", "Juan")
    val items = listOf(
        Item(1, "Hamburguesa", 38000, setOf("Sebas")),
        Item(2, "Pizza", 52000, setOf("Ana", "Juan")),
        Item(3, "Nachos", 25000, setOf("Sebas", "Ana", "Juan")),
        Item(4, "Limonada", 9000, setOf("Juan")),
    )
    val r = Splitter.split(SplitInput(people, items, TipMode.PERCENT, 10))
    r.shares.forEach { println("   ${it.name}: consumo ${it.consumed} + propina ${it.tip} = ${it.total}") }
    check(r.subtotal == 124000L, "subtotal 124.000")
    check(r.tip == 12400L, "propina 10% = 12.400")
    check(r.shares.sumOf { it.total } == r.billTotal, "lo que pagan todos suma exactamente el total")
    check(r.shares.first { it.name == "Sebas" }.consumed == 38000L + 8334L, "Sebas: hamburguesa + 1/3 nachos (con el peso sobrante)")

    val r2 = Splitter.split(SplitInput(people, items, TipMode.PERCENT, 10, roundTo = 1000))
    check(r2.shares.all { it.total % 1000 == 0L }, "redondeo a miles")
    check(r2.collected >= r2.billTotal, "con redondeo se recoge al menos el total")

    val r3 = Splitter.split(SplitInput(people, items + Item(5, "Cerveza", 8000), TipMode.INCLUDED, tipIncluded = 13200))
    check(r3.unassigned.size == 1, "detecta productos sin asignar")
    check(r3.tip == 13200L, "propina incluida respetada")

    // ---- Lector de cuentas ----
    // Simula lo que entrega el reconocimiento de texto: nombre y precio a veces separados en la misma fila.
    val lines = listOf(
        TextLine("RESTAURANTE EL FOGÓN", 100, 10, 500, 40),
        TextLine("NIT 900.123.456-7", 100, 50, 400, 75),
        TextLine("Tel 3001234567", 100, 80, 400, 105),
        TextLine("Mesa 12", 100, 110, 200, 135),
        TextLine("2 HAMBURGUESA CLASICA", 40, 200, 380, 225),
        TextLine("76.000", 450, 202, 560, 226),
        TextLine("PIZZA MEDIANA", 40, 240, 300, 265),
        TextLine("$52.000", 440, 241, 560, 266),
        TextLine("1 LIMONADA DE COCO 9.000", 40, 280, 560, 305),
        TextLine("NACHOS", 40, 320, 200, 345),
        TextLine("25.000,00", 440, 321, 560, 346),
        TextLine("SUBTOTAL", 40, 400, 200, 425), TextLine("162.000", 440, 401, 560, 426),
        TextLine("IMPOCONSUMO 8%", 40, 440, 260, 465), TextLine("12.000", 440, 441, 560, 466),
        TextLine("PROPINA VOLUNTARIA 10%", 40, 480, 330, 505), TextLine("16.200", 440, 481, 560, 506),
        TextLine("TOTAL A PAGAR", 40, 520, 260, 545), TextLine("178.200", 440, 521, 560, 546),
        TextLine("Fecha: 22/10/2026", 40, 600, 300, 625),
    )
    val rows = ReceiptParser.groupRows(lines)
    rows.forEach { println("   fila: $it") }
    val p = ReceiptParser.parse(lines)
    p.items.forEach { println("   producto: ${it.quantity} × ${it.name} = ${it.price}") }
    check(p.items.map { it.name } == listOf("Hamburguesa Clasica", "Pizza Mediana", "Limonada De Coco", "Nachos"), "lee los 4 productos y nada más")
    check(p.items[0].quantity == 2 && p.items[0].price == 76000L, "cantidad 2 y precio 76.000")
    check(p.items[3].price == 25000L, "\"25.000,00\" se lee como 25.000")
    check(p.tip == 16200L, "detecta la propina incluida")
    check(p.total == 178200L, "detecta el total impreso")
    check(p.taxesAdded == null, "impoconsumo ya incluido en los precios: no se cobra dos veces")

    // Cuenta donde el impoconsumo se suma aparte: 100.000 + 8.000 + 10.000 = 118.000
    val p2 = ReceiptParser.parseRows(listOf("2 CERVEZA 20.000", "BANDEJA PAISA 80.000", "IMPOCONSUMO 8% 8.000", "PROPINA 10.000", "TOTAL 118.000"))
    check(p2.taxesAdded == 8000L, "impoconsumo aparte: se detecta para repartirlo")
    val r4 = Splitter.split(SplitInput(listOf("A", "B"), listOf(Item(1, "Cerveza", 20000, setOf("A")), Item(2, "Bandeja", 80000, setOf("B"))),
        TipMode.INCLUDED, tipIncluded = 10000, taxesAdded = 8000))
    check(r4.shares.sumOf { it.total } == 118000L, "con impuesto aparte, entre todos pagan exactamente 118.000")

    // ---- Parejo: lo mismo consumido, lo mismo pagado; quien pagó absorbe los pesos sueltos ----
    val siete = listOf("Sebas", "Adri", "Santi", "Angie", "Kathe", "Pipe", "Andres")
    val r5 = Splitter.split(SplitInput(siete, listOf(Item(1, "Picada", 15650, siete.toSet())), TipMode.PERCENT, 10, payer = "Sebas"))
    r5.shares.forEach { println("   ${it.name}: consumo ${it.consumed} + propina ${it.tip} = ${it.total}") }
    check(r5.shares.drop(1).map { it.total }.toSet().size == 1, "los 6 que no pagaron pagan exactamente lo mismo")
    check(r5.shares.drop(1).map { it.consumed }.toSet().size == 1 && r5.shares.drop(1).map { it.tip }.toSet().size == 1, "consumo y propina también iguales")
    check(r5.shares.sumOf { it.total } == r5.billTotal, "y entre todos suman exactamente el total")
    check(r5.shares.all { s -> s.lines.sumOf { it.second } == s.consumed }, "el detalle de cada uno cuadra con su consumo")

    // Con productos sin asignar, la propina de esos productos no se le carga a los demás
    val r6 = Splitter.split(SplitInput(siete, listOf(Item(1, "Picada", 15650, siete.toSet()), Item(2, "Resto", 380000)), TipMode.PERCENT, 10, payer = "Sebas"))
    r6.shares.forEach { println("   ${it.name}: ${it.consumed} + ${it.tip} = ${it.total}") }
    check(r6.shares.all { it.tip in 220L..230L }, "propina de cada uno = 10% de su consumo, no la de toda la cuenta")

    // Con impuesto aparte y quien pagó sin parte en un producto
    val r7 = Splitter.split(SplitInput(listOf("A", "B", "C"), listOf(Item(1, "X", 10000, setOf("B", "C")), Item(2, "Y", 10001, setOf("A", "B", "C"))),
        TipMode.INCLUDED, tipIncluded = 2001, taxesAdded = 1601, payer = "A"))
    check(r7.shares.sumOf { it.total } == r7.billTotal, "impuesto + propina + pesos sueltos: todo cuadra")
    check(r7.shares[1].total == r7.shares[2].total, "B y C consumieron lo mismo: pagan lo mismo")

    // ---- Saldos y abonos por persona ----
    val grupo = listOf("Sebas", "Adri", "Santi", "Angie")
    val salida = LedgerBill("Sebas", 100000, grupo.associateWith { 25000L })
    val b0 = Ledger.balances(grupo, listOf(salida), emptyList())
    check(b0 == mapOf("Sebas" to 75000L, "Adri" to -25000L, "Santi" to -25000L, "Angie" to -25000L), "Sebas paga 100.000 entre 4: le deben 75.000")
    val b1 = Ledger.balances(grupo, listOf(salida), listOf(LedgerPayment("Adri", "Sebas", 25000)))
    check(b1["Adri"] == 0L && b1["Sebas"] == 50000L && b1["Santi"] == -25000L, "Adri pagó: queda al día y los demás siguen debiendo")
    val b2 = Ledger.balances(grupo, listOf(salida), listOf(LedgerPayment("Santi", "Sebas", 10000)))
    check(b2["Santi"] == -15000L && b2["Sebas"] == 65000L, "abono parcial de Santi: le quedan 15.000")
    check(b2.values.sum() == 0L, "los saldos del grupo siempre suman cero")
    val b3 = Ledger.balances(grupo, listOf(salida, LedgerBill("Angie", 40000, grupo.associateWith { 10000L })), emptyList())
    check(Ledger.suggestedPayee(b3, "Adri") == "Sebas", "con dos que pagaron, se sugiere pagarle a quien más le deben")

    // ---- Reglas de anuncios ----
    val h = AdPolicy.HOUR; val dia = AdPolicy.DAY; val t0 = 1_000_000_000_000L
    check(!AdPolicy.canShowInterstitial(t0 + dia, t0, 0, 0), "los primeros 2 días no sale el anuncio grande")
    check(AdPolicy.canShowInterstitial(t0 + 2 * dia, t0, 0, 0), "desde el día 2 sí puede salir")
    check(!AdPolicy.canShowInterstitial(t0 + 3 * dia, t0, t0 + 3 * dia - 3 * h, 0), "si salió hace 3 horas, no vuelve a salir")
    check(AdPolicy.canShowInterstitial(t0 + 3 * dia, t0, t0 + 3 * dia - 4 * h, 0), "después de 4 horas sí")
    check(!AdPolicy.canShowInterstitial(t0 + 3 * dia, t0, 0, t0 + 3 * dia + h), "con 24 horas sin anuncios, no sale")

    // ---- Mensaje para cobrar ----
    val msg = Reminder.text("Adri", 15000, "Sebas", "Amigos", listOf(LedgerEvent("Asado", "20 oct", -25000), LedgerEvent("Abonaste", "22 oct", 10000)), listOf("Llave Bre-B: @sebas"), false, { "$" + it })
    println(msg.prependIndent("   "))
    check(msg.contains("Hola Adri") && msg.contains("\$15000 para Sebas") && msg.contains("Asado (20 oct): \$25000") && msg.contains("−\$10000") && msg.contains("@sebas"),
        "el mensaje dice cuánto debe, a quién, el detalle, lo abonado y la llave")
    check(!Reminder.text("Adri", 5, null, "G", emptyList(), emptyList(), false, { "$" + it }).contains("Para pagar"), "sin llave guardada no la menciona")

    // ---- Partes desiguales ----
    val botella = Item(1, "Botella", 90000, setOf("Sebas", "Adri"), mapOf("Sebas" to 2))
    val r8 = Splitter.split(SplitInput(listOf("Sebas", "Adri"), listOf(botella), TipMode.PERCENT, 0, payer = "Sebas"))
    check(r8.shares[0].consumed == 60000L && r8.shares[1].consumed == 30000L, "botella 90.000 con Sebas ×2 y Adri ×1: 60.000 y 30.000")
    check(r8.shares[0].lines[0].first == "Botella (2/3)", "el detalle muestra la parte (2/3)")
    val r9 = Splitter.split(SplitInput(listOf("A", "B", "C"), listOf(Item(1, "Pizza", 10000, setOf("A", "B", "C"), mapOf("A" to 3))), TipMode.PERCENT, 10, payer = "C"))
    check(r9.shares.sumOf { it.total } == r9.billTotal, "con partes desiguales y propina, todo cuadra")
    check(r9.shares[0].consumed == 6000L && r9.shares[1].consumed == 2000L, "A ×3 de 5 partes = 6.000; B = 2.000")

    // ---- Préstamos y "ya todos pagaron" ----
    val prestamo = LedgerPayment("Sebas", "Adri", 50000) // Sebas le prestó a Adri: misma cuenta que un pago
    val b4 = Ledger.balances(grupo, emptyList(), listOf(prestamo))
    check(b4["Adri"] == -50000L && b4["Sebas"] == 50000L, "préstamo: Adri le debe 50.000 a Sebas")
    val b5 = Ledger.balances(grupo, listOf(salida, LedgerBill("Angie", 40000, grupo.associateWith { 10000L })), listOf(prestamo))
    val pagos = Ledger.settleUp(b5)
    pagos.forEach { println("   ${it.from} -> ${it.to}: ${it.amount}") }
    val b6 = Ledger.balances(grupo, listOf(salida, LedgerBill("Angie", 40000, grupo.associateWith { 10000L })), listOf(prestamo) + pagos)
    check(b6.values.all { it == 0L }, "\"ya todos pagaron\" anota pagos que dejan a todos en cero")
    check(pagos.size <= grupo.size - 1, "con el mínimo de pagos")

    // ---- Medios de pago ----
    check(PayFormat.line(PayFormat.ACCOUNT, "Bancolombia", "Ahorros", "123-456789-00", "Sebastián") == "Bancolombia · Cuenta de ahorros · 123-456789-00 · a nombre de Sebastián", "cuenta bancaria completa")
    check(PayFormat.line(PayFormat.NEQUI, "", "", "3001234567", "") == "Nequi: 3001234567", "Nequi")
    val dos = Reminder.text("Adri", 5000, "Sebas", "G", emptyList(), listOf("Nequi: 300", "Llave Bre-B: @s"), true, { "$" + it })
    println(dos.prependIndent("   "))
    check(dos.contains("• Nequi: 300") && dos.contains("• Llave Bre-B: @s") && dos.contains("Código QR adjunto"), "varios medios de pago y el QR en el mensaje")

    // ---- Factura real de prueba (oct 2026): precios sin impuesto, impoconsumo aparte, propina sobre el subtotal ----
    val factura = listOf(
        "112F-156668", "Vendedor : HERNANDEZ LOPEZ CARLOS MARIO", "Cliente Pos:FINAL CONSUMIDOR", "CC o Nit:222222222222", "NUMERO MESA: M20",
        "CANT DESCRIPCION NETO",
        "1 2 CORTESIA PAN 0", "2 1 MANGO BICHE 15,648", "3 1 PEPSI CERO 8,241", "4 1 SODA MARACUYA 11,852", "5 1 SODA MICHELADA 10,092",
        "6 2 JUGO DE MANGO AGUA 18,334", "7 1 LASAGNA MIXTA 36,851", "8 1 CANNELONI TRUFADO 39,723", "9 1 SPAGUETTI GIARDINO 36,852",
        "10 1 SODA SANDIA 11,851", "11 1 PEPSI CERO 8,241", "12 1 SODA MICHELADA 10,093", "13 1 JUGO MANGO LECHE 9,722",
        "14 1 STROGANOFF CREMOSO 46,111", "15 1 SALMON PARMESSANO 46,204", "16 1 FETTUCCINE PESTO 31,296", "17 1 SPAGUETTI GIARDINO 36,852",
        "18 1 JUGO MANGO LECHE 9,722",
        "TOTAL ITEMS.......... 18", "SUBTOTAL $387,685", "DESCUENTO $0", "IMPUESTO $31,015", "SUBTOTAL CON IMPUESTO $418,700",
        "VALOR PROPINA $38,769", "TOTAL CON SERVICIO $457,469",
        "-------[ INFORMACION TRIBUTARIA ]-------", "Tarifa Vlr Base Vlr Impto", "INC 8% 387,685 31,015",
    )
    val pf = ReceiptParser.parseRows(factura)
    println("   productos ${pf.items.size}, suma ${pf.items.sumOf { it.price }}, propina ${pf.tip}, impuesto aparte ${pf.taxesAdded}, total ${pf.total}")
    check(pf.items.size == 17 && pf.items.sumOf { it.price } == 387685L, "lee los 17 productos: suma 387.685 (igual al subtotal)")
    check(pf.items[0].name == "Mango Biche" && pf.items[0].quantity == 1, "el número de fila no se confunde con la cantidad")
    check(pf.items[4].quantity == 2 && pf.items[4].name == "Jugo De Mango Agua", "cantidad 2 en jugo de mango")
    check(pf.tip == 38769L, "propina 38.769, no el total con servicio")
    check(pf.total == 457469L, "total 457.469")
    check(pf.taxesAdded == 31015L, "impuesto 31.015 cobrado aparte (una sola vez)")
    val pi = Splitter.split(SplitInput(listOf("A"), pf.items.mapIndexed { i, it -> Item(i.toLong(), it.name, it.price, setOf("A")) },
        TipMode.INCLUDED, tipIncluded = pf.tip!!, taxesAdded = pf.taxesAdded!!))
    check(pi.billTotal == 457469L, "la app llega exactamente al total de la factura: 457.469")

    // ---- Productos cuyo nombre contiene letras de palabras clave (antes se perdían) ----
    val nombres = listOf("PASTEL DE CHOCOLATE", "COCTEL DE CAMARON", "STELLA ARTOIS", "CHIVAS REGAL", "WAFFLE NUTELLA", "ATUN BONITO", "SERVICIO DE PAN",
        "AGUA MANANTIAL", "BOWL BASE QUINOA", "CERVEZA CLUB COLOMBIA", "TOTAL BURGER", "AREPA CAMBIOLA", "TE HATSU", "HORA LOCA SHOT", "SALCHIPAPA TOTAL",
        "PAPAS NATIVAS", "LIMONADA CEREZADA", "PICADA MESA 4", "COMBO CUENTA", "TACOS PASTOR", "MARTINI", "TARTA DE LIMON", "CAFE DOMICILIO", "INCA KOLA",
        "ZINC WATER", "HOTEL BURGER", "ACEITE OLIVA", "ORDEN DE PAPAS", "CAJA DE DONAS")
    val perdidos = nombres.filter { n -> ReceiptParser.parseRows(listOf("$n 12.000", "PIZZA 30.000", "TOTAL 42.000")).items.size != 2 }
    check(perdidos.isEmpty(), "ningún producto se pierde ni corta la lectura (${nombres.size} nombres); perdidos: $perdidos")
    val etiquetas = listOf("Fecha: 22/10/2026", "Factura No 12345", "Pedido 4821", "Orden 4821", "Calle 10 # 4321", "Mesa No 1200", "Tel 6044321", "IVA 19% 5.000", "EFECTIVO 100.000")
    val colados = etiquetas.filter { ReceiptParser.parseRows(listOf(it)).items.isNotEmpty() }
    check(colados.isEmpty(), "las etiquetas de la factura no se leen como productos; colados: $colados")

    // ---- Descuento ----
    val pd = ReceiptParser.parseRows(listOf("HAMBURGUESA 30.000", "PIZZA 40.000", "SUBTOTAL 70.000", "DESCUENTO 10% 7.000", "TOTAL 63.000"))
    check(pd.discount == 7000L && pd.items.size == 2, "lee el descuento de 7.000")
    val pd2 = ReceiptParser.parseRows(listOf("HAMBURGUESA 30.000", "PIZZA 40.000", "DESCUENTO 0", "TOTAL 70.000"))
    check(pd2.discount == null, "descuento en cero: no se aplica")
    check(pf.discount == null && pf.taxesAdded == 31015L && pf.tip == 38769L && pf.items.size == 17, "la factura real se sigue leyendo igual")

    // ---- Mensaje de cobro: solo lo pendiente desde la última vez que estuvo al día ----
    val historia = listOf(
        LedgerEvent("Asado", "1 oct", -25000), LedgerEvent("Pagaste", "3 oct", 25000),   // quedó al día
        LedgerEvent("Cumple de Santi", "20 oct", -40000), LedgerEvent("Abonaste", "22 oct", 15000), LedgerEvent("Préstamo de Sebas", "25 oct", -10000),
    )
    val pend = Reminder.pending(historia)
    check(pend.map { it.label } == listOf("Cumple de Santi", "Abonaste", "Préstamo de Sebas"), "el cobro no repite cuentas viejas ya pagadas")
    check(pend.sumOf { it.delta } == historia.sumOf { it.delta }, "y sus líneas suman exactamente lo que debe")
    val favor = Reminder.pending(listOf(LedgerEvent("Pagaste de más", "1 oct", 5000), LedgerEvent("Pizza", "2 oct", -20000)))
    check(favor.first().label == "Saldo a favor" && favor.sumOf { it.delta } == -15000L, "si tenía saldo a favor, se le descuenta")

    // ---- Descuento repartido ----
    val rd = Splitter.split(SplitInput(listOf("A", "B"), listOf(Item(1, "Hamburguesa", 30000, setOf("A")), Item(2, "Pizza", 40000, setOf("B"))),
        TipMode.PERCENT, 10, discount = 7000, payer = "A"))
    rd.shares.forEach { println("   ${it.name}: consumo ${it.consumed} − descuento ${it.discount} + propina ${it.tip} = ${it.total}") }
    check(rd.billTotal == 69300L && rd.shares.sumOf { it.total } == 69300L, "70.000 − 7.000 de descuento + 10% de propina = 69.300")
    check(rd.shares[0].discount == 3000L && rd.shares[1].discount == 4000L, "el descuento se reparte según el consumo: 3.000 y 4.000")

    // ---- Redondeo: lo que sobra es solo lo de quienes no pagaron ----
    val rr = Splitter.split(SplitInput(listOf("A", "B", "C"), listOf(Item(1, "X", 100000, setOf("A", "B", "C"))), TipMode.PERCENT, 10, roundTo = 1000, payer = "A"))
    check(rr.roundingExtra == 666L, "110.000 entre 3 redondeando a 1.000: sobran 666, no 1.000")

    // ---- Inglés ----
    val en = Reminder.text("Adri", 15000, "Sebas", "Friends", listOf(LedgerEvent("BBQ", "Oct 20", -25000)), listOf("Nequi: 300"), true, { "$" + it }, en = true)
    check(en.startsWith("Hi Adri") && en.contains("You still owe $15000 to Sebas") && en.contains("To pay:") && en.contains("QR code attached"), "mensaje de cobro en inglés")
    check(PayFormat.line(PayFormat.ACCOUNT, "Bancolombia", "Ahorros", "123", "Ana", en = true) == "Bancolombia · Savings account · 123 · account holder: Ana", "medio de pago en inglés")
    val pe = ReceiptParser.parseRows(listOf("BURGER 30.000", "PIZZA 40.000", "TIP TOP SANDWICH 20.000", "SUBTOTAL 90.000", "TIP 9.000", "TOTAL 99.000"))
    check(pe.items.size == 3 && pe.tip == 9000L && pe.total == 99000L, "cuenta con palabras en inglés (tip)")

    // ---- Cobro cuando le debe a varias personas ----
    val reparto = Ledger.settleUp(mapOf("Adri" to -30000L, "Sebas" to 20000L, "Juan" to 10000L)).filter { it.from == "Adri" }.map { it.to to it.amount }
    val varios = Reminder.text("Adri", 30000, "Sebas", "G", emptyList(), emptyList(), false, { "$" + it }, split = reparto)
    check(!varios.contains("para Sebas"), "si le debe a varios no dice que todo es para uno")
    check(varios.contains("• $20000 a Sebas") && varios.contains("• $10000 a Juan"), "dice cuánto le paga a cada uno")
    val uno = Reminder.text("Adri", 5000, null, "G", emptyList(), emptyList(), false, { "$" + it }, split = listOf("Juan" to 5000L))
    check(uno.contains("para Juan"), "si le debe a uno solo lo nombra")

    // ---- Cantidad en la línea de abajo y "x2" al final ----
    val abajo = ReceiptParser.parseRows(listOf("RESTAURANTE LA 70", "CERVEZA CLUB", "2 x 5.000 10.000", "PICADA MIXTA 45.000", "TOTAL 55.000"))
    check(abajo.items.size == 2 && abajo.items[0].name == "Cerveza Club" && abajo.items[0].quantity == 2 && abajo.items[0].price == 10000L, "producto con cantidad y precio en la línea de abajo")
    val alFinal = ReceiptParser.parseRows(listOf("Cerveza x2 10.000", "TOTAL 10.000"))
    check(alFinal.items.single().let { it.name == "Cerveza" && it.quantity == 2 }, "cantidad al final del nombre (x2)")

    // ---- Nombres repetidos ----
    check(Names.same("Ana", " ána "), "Ana y ána son la misma persona")
    check(Names.distinct(listOf("Ana", "Juan", "ana", "José", "Jose")) == listOf("Ana", "Juan", "José"), "quita nombres repetidos sin importar mayúsculas ni tildes")
}
