package io.github.sebasgl1.divisorcuentas.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sebasgl1.divisorcuentas.ads.Ads
import io.github.sebasgl1.divisorcuentas.core.Item
import io.github.sebasgl1.divisorcuentas.core.Names
import io.github.sebasgl1.divisorcuentas.core.ParsedReceipt
import io.github.sebasgl1.divisorcuentas.core.SplitInput
import io.github.sebasgl1.divisorcuentas.core.SplitResult
import io.github.sebasgl1.divisorcuentas.core.Splitter
import io.github.sebasgl1.divisorcuentas.core.TipMode
import io.github.sebasgl1.divisorcuentas.data.AppData
import io.github.sebasgl1.divisorcuentas.data.BillDetail
import io.github.sebasgl1.divisorcuentas.data.SavedBill
import io.github.sebasgl1.divisorcuentas.data.SavedDraft
import io.github.sebasgl1.divisorcuentas.data.SavedItem
import io.github.sebasgl1.divisorcuentas.data.Group
import io.github.sebasgl1.divisorcuentas.data.Store
import io.github.sebasgl1.divisorcuentas.data.pesos
import io.github.sebasgl1.divisorcuentas.data.Lang
import io.github.sebasgl1.divisorcuentas.data.tr
import androidx.compose.runtime.key
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import io.github.sebasgl1.divisorcuentas.data.payLines
import io.github.sebasgl1.divisorcuentas.data.SHARE_WHATSAPP
import io.github.sebasgl1.divisorcuentas.data.sendQr
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Cuenta en edición. Vive en memoria hasta que se guarda en un grupo. */
class Draft(groupId: String?, title: String, people: List<String>, val editingId: String? = null) {
    var groupId by mutableStateOf(groupId)
    var title by mutableStateOf(title)
    var photo by mutableStateOf<Uri?>(null)   // última foto escaneada, para revisarla
    var photoVersion by mutableStateOf(0)     // cambia con cada foto nueva (la cámara reusa el archivo)
    val people = mutableStateListOf<String>().apply { addAll(people) }
    val items = mutableStateListOf<Item>()
    var tipMode by mutableStateOf(TipMode.PERCENT)
    var tipPercent by mutableStateOf(10)
    var tipIncluded by mutableStateOf(0L)
    var taxesAdded by mutableStateOf(0L)
    var roundTo by mutableStateOf(0L)
    var discount by mutableStateOf(0L)
    var printedTotal by mutableStateOf<Long?>(null) // total impreso en la cuenta escaneada
    var payer by mutableStateOf(people.firstOrNull() ?: "")
    var date by mutableStateOf(LocalDate.now().toString())  // fecha de la cuenta (año-mes-día)
    var closed = false                              // ya se guardó o se descartó: no volver a guardarla como borrador
    private var nextId = 1L
    private var baseline: String? = null

    fun newId() = nextId++

    fun toDetail() = BillDetail(
        people.toList(),
        items.map { SavedItem(it.name, it.price, people.filter { p -> p in it.people }, it.weights) },
        tipMode.name, tipPercent, tipIncluded, taxesAdded, roundTo, discount, printedTotal,
    )

    /** Todo lo necesario para recuperar esta cuenta si la app se cierra o gira la pantalla. */
    fun toSaved() = SavedDraft(groupId, title, editingId, payer, toDetail(), photo?.toString(), date)

    private fun signature() = toSaved().copy(photo = null).toString()

    /** Marca el estado actual como "sin cambios" (recién abierta). */
    fun markClean() { baseline = signature() }

    /** ¿Hay algo que se perdería al salir sin guardar? */
    fun dirty(): Boolean = baseline?.let { it != signature() } ?: (editingId != null || items.isNotEmpty() || title.isNotBlank())

    private fun load(d: BillDetail) {
        d.items.forEach { items += Item(newId(), it.name, it.price, it.people.toSet(), it.weights) }
        tipMode = runCatching { TipMode.valueOf(d.tipMode) }.getOrDefault(TipMode.PERCENT)
        tipPercent = d.tipPercent
        tipIncluded = d.tipIncluded
        taxesAdded = d.taxesAdded
        roundTo = d.roundTo
        discount = d.discount
        printedTotal = d.printedTotal
    }

    companion object {
        /** Abre una cuenta guardada para editarla. Las cuentas viejas (sin productos guardados) se abren con la parte de cada uno. */
        fun fromSaved(bill: SavedBill): Draft {
            val d = bill.detail
            val draft = Draft(bill.groupId, bill.title, d?.people ?: bill.shares.keys.toList(), editingId = bill.id)
            if (d != null) draft.load(d)
            else {
                bill.shares.forEach { (p, v) -> if (v > 0) draft.items += Item(draft.newId(), tr("Parte de $p", "Share of $p"), v, setOf(p)) }
                draft.tipPercent = 0
            }
            draft.payer = bill.payer.takeIf { it in draft.people } ?: draft.people.firstOrNull() ?: ""
            if (bill.date.isNotBlank()) draft.date = bill.date
            draft.markClean()
            return draft
        }

        /** Recupera la cuenta que se estaba armando cuando la app se cerró. */
        fun restore(saved: SavedDraft): Draft {
            val draft = Draft(saved.groupId, saved.title, saved.detail.people.ifEmpty { listOf(tr("Yo", "Me")) }, editingId = saved.editingId)
            draft.load(saved.detail)
            if (saved.date.isNotBlank()) draft.date = saved.date
            draft.payer = saved.payer.takeIf { it in draft.people } ?: draft.people.firstOrNull() ?: ""
            // Solo la foto tomada con la cámara sigue disponible después de cerrar la app.
            saved.photo?.takeIf { it.startsWith("content://io.github.sebasgl1.divisorcuentas") }?.let { draft.photo = Uri.parse(it) }
            return draft
        }
    }

    fun input() = SplitInput(people.toList(), items.toList(), tipMode, tipPercent, tipIncluded, roundTo, taxesAdded, payer, discount)

    fun applyScan(r: ParsedReceipt) {
        // Con un solo escaneo se compara contra el total impreso; si se escanean varias hojas, se suman.
        val had = items.isNotEmpty()
        val printed = r.total
        printedTotal = when {
            printed == null -> null
            !had -> printed
            else -> printedTotal?.let { it + printed }
        }
        r.discount?.let { discount += it }
        r.items.forEach { p ->
            val name = if (p.quantity > 1) "${p.quantity} × ${p.name}" else p.name
            items += Item(newId(), name, p.price)
        }
        r.tip?.let { tipMode = TipMode.INCLUDED; tipIncluded = it }
        r.taxesAdded?.let { taxesAdded = it }
    }

    fun toggle(itemId: Long, person: String) {
        val i = items.indexOfFirst { it.id == itemId }
        if (i < 0) return
        val it = items[i]
        items[i] = if (person in it.people) it.copy(people = it.people - person, weights = it.weights - person)
        else it.copy(people = it.people + person)
    }

    fun toggleAll(itemId: Long) {
        val i = items.indexOfFirst { it.id == itemId }
        if (i < 0) return
        val it = items[i]
        items[i] = if (it.people.containsAll(people)) it.copy(people = emptySet(), weights = emptyMap()) else it.copy(people = people.toSet())
    }

    /** Carga las personas de un grupo; conserva a los invitados que ya se habían agregado (menos "Yo"). */
    fun loadGroup(group: Group) {
        groupId = group.id
        val guests = people.filter { it != "Yo" && it != "Me" && it !in group.members }
        people.clear()
        people.addAll(group.members + guests)
        cleanUp()
        if (title.isBlank()) title = group.name
    }

    fun removePerson(name: String) {
        if (people.size <= 1) return
        people.remove(name)
        cleanUp()
    }

    private fun cleanUp() {
        for (i in items.indices) items[i] = items[i].copy(
            people = items[i].people.filter { it in people }.toSet(),
            weights = items[i].weights.filterKeys { it in people },
        )
        if (payer !in people) payer = people.firstOrNull() ?: ""
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BillScreen(draft: Draft, data: AppData, onBack: () -> Unit, onSaved: (String) -> Unit) {
    val context = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingScan by remember { mutableStateOf<(() -> Unit)?>(null) }
    var editItem by remember { mutableStateOf<Item?>(null) }
    var addPerson by remember { mutableStateOf(false) }
    var saveDialog by remember { mutableStateOf(false) }
    var askLeave by remember { mutableStateOf(false) }
    var editDiscount by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var itemKey by remember { mutableStateOf(0) }   // cambia para abrir un diálogo de producto limpio ("agregar otro")

    // La cuenta en curso se guarda sola: así no se pierde al girar el teléfono, al ir a la cámara o si la app se cierra.
    LaunchedEffect(draft) {
        snapshotFlow { draft.toSaved() }.collectLatest { delay(300); if (!draft.closed) Store.saveDraft(it) }
    }
    DisposableEffect(draft) {
        onDispose { if (!draft.closed) Store.saveDraft(draft.toSaved()) }
    }
    fun leave() { if (draft.dirty()) askLeave = true else onBack() }
    BackHandler { leave() }
    val photoUri = remember { Scanner.photoUri(context) }

    var showPhoto by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var removeName by remember { mutableStateOf<String?>(null) }

    fun handle(uri: Uri) {
        busy = true
        message = null
        draft.photo = uri
        draft.photoVersion++
        Scanner.read(context, uri, onResult = { r ->
            busy = false
            if (r.items.isEmpty()) {
                message = tr("No encontré productos en la foto. Prueba con más luz y la cuenta derecha, o agrégalos a mano.", "I found no products in the photo. Try more light and a straight receipt, or add them by hand.")
            } else {
                Store.countScan()
                draft.applyScan(r)
                message = tr("Leí ${r.items.size} productos. Revisa que estén bien antes de asignarlos.", "I read ${r.items.size} products. Check them before assigning.")
            }
        }, onError = { busy = false; message = it })
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) handle(photoUri) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { handle(it) } }

    fun gated(action: () -> Unit) {
        if (Store.freeScanAvailable()) action() else pendingScan = action
    }

    val result = Splitter.split(draft.input())

    fun doSave(groupId: String) {
        save(draft, groupId, result)
        onSaved(groupId)
        // Anuncio grande si toca; si no salió, puede que sea buen momento para pedir la calificación.
        (context as? android.app.Activity)?.let { if (!Ads.afterFinish(it)) Review.maybeAsk(it) }
    }
    // Si falta el nombre o el grupo, se preguntan antes de guardar.
    fun startSave() {
        val gid = draft.groupId
        if (gid == null || draft.title.isBlank()) saveDialog = true else doSave(gid)
    }

    // Arriba se desplaza la cuenta; abajo queda fija una barra con el total y los botones Compartir y Guardar.
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Column(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = { leave() }) { Text(tr("‹  Volver", "‹  Back")) }
        OutlinedTextField(
            value = draft.title, onValueChange = { draft.title = it },
            label = { Text(tr("Nombre de la cuenta: Cumple de Santi…", "Bill name: Santi birthday…")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth().clickable(onClickLabel = tr("Cambiar la fecha", "Change the date")) { pickDate = true }, verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Fecha: ", "Date: ") + showDate(draft.date, withYear = true), fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(tr("Cambiar", "Change"), color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
        }

        if (data.groups.isNotEmpty()) {
            Label(tr("Cargar un grupo", "Load a group"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                data.groups.forEach { g ->
                    FilterChip(selected = draft.groupId == g.id, onClick = { draft.loadGroup(g) }, label = { Text(g.name) })
                }
            }
        }

        Label(tr("Quiénes están", "Who is here"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            draft.people.forEach { p ->
                val removable = draft.people.size > 1
                FilterChip(
                    selected = true,
                    onClick = { if (removable) removeName = p },
                    label = { Text(if (removable) "$p  ×" else p) },
                    // TalkBack: "Quitar a Ana" en vez de leer la ×.
                    modifier = Modifier.semantics { contentDescription = if (removable) tr("Quitar a $p", "Remove $p") else p },
                )
            }
            OutlinedButton(onClick = { addPerson = true }) { Text(tr("+ Persona", "+ Person")) }
        }

        Label(tr("Productos", "Products"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { gated { camera.launch(photoUri) } }) { Text(tr("Foto a la cuenta", "Photo of the bill")) }
            OutlinedButton(onClick = { gated { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }) { Text(tr("Desde galería", "From gallery")) }
            OutlinedButton(onClick = { editItem = Item(0, "", 0) }) { Text(tr("A mano", "By hand")) }
        }
        if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(Modifier.height(20.dp)); Text(tr("Leyendo la cuenta…", "Reading the bill…"))
        }
        message?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (draft.photo != null && !busy) {
            OutlinedButton(onClick = { showPhoto = true }, modifier = Modifier.fillMaxWidth()) { Text(tr("Ver la foto de la cuenta", "See the photo of the bill")) }
        }

        draft.items.forEach { item ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth().clickable(onClickLabel = tr("Editar producto", "Edit product")) { editItem = item }, verticalAlignment = Alignment.CenterVertically) {
                        Text(item.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(pesos(item.price), fontWeight = FontWeight.SemiBold)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FilterChip(
                            selected = item.people.isNotEmpty() && item.people.containsAll(draft.people),
                            onClick = { draft.toggleAll(item.id) }, label = { Text(tr("Todos", "Everyone")) },
                        )
                        draft.people.forEach { p ->
                            val w = item.weightOf(p)
                            FilterChip(
                                selected = p in item.people, onClick = { draft.toggle(item.id, p) },
                                label = { Text(if (p in item.people && w > 1) "$p ×$w" else p) },
                            )
                        }
                    }
                }
            }
        }
        if (result.unassigned.isNotEmpty()) {
            Text(
                tr("Falta asignar: ${result.unassigned.joinToString { it.name }}", "Not assigned yet: ${result.unassigned.joinToString { it.name }}"),
                color = MaterialTheme.colorScheme.error, fontSize = 13.sp,
            )
        }

        Label(tr("Propina", "Tip"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = draft.tipMode == TipMode.PERCENT, onClick = { draft.tipMode = TipMode.PERCENT }, label = { Text(tr("Agregar %", "Add %")) })
            FilterChip(selected = draft.tipMode == TipMode.INCLUDED, onClick = { draft.tipMode = TipMode.INCLUDED }, label = { Text(tr("Ya viene en la cuenta", "Already on the bill")) })
        }
        if (draft.tipMode == TipMode.PERCENT) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${draft.tipPercent}%", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(tr("  = ${pesos(result.tip)} de propina", "  = ${pesos(result.tip)} tip"), fontSize = 15.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
            Slider(
                value = draft.tipPercent.toFloat(),
                onValueChange = { draft.tipPercent = Math.round(it) },
                valueRange = 0f..20f,
                steps = 19,
                thumb = {
                    Box(
                        Modifier
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text("${draft.tipPercent}%", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 5, 10, 15, 20).forEach { v ->
                    FilterChip(selected = draft.tipPercent == v, onClick = { draft.tipPercent = v }, label = { Text("$v%") })
                }
            }
        } else {
            MoneyField(tr("Valor de la propina", "Tip amount"), draft.tipIncluded) { draft.tipIncluded = it }
        }
        if (draft.taxesAdded > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Impuestos cobrados aparte: ${pesos(draft.taxesAdded)}", "Taxes charged separately: ${pesos(draft.taxesAdded)}"), fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { draft.taxesAdded = 0 }) { Text(tr("Quitar", "Remove")) }
            }
        }
        if (draft.discount > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Descuento: −${pesos(draft.discount)}", "Discount: −${pesos(draft.discount)}"), fontSize = 14.sp, modifier = Modifier.weight(1f).clickable { editDiscount = true })
                TextButton(onClick = { draft.discount = 0 }) { Text(tr("Quitar", "Remove")) }
            }
        } else if (draft.items.isNotEmpty()) {
            TextButton(onClick = { editDiscount = true }) { Text(tr("Agregar descuento", "Add discount")) }
        }

        Label(tr("Redondear lo que paga cada uno", "Round what each person pays"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0L to tr("Exacto", "Exact"), 100L to tr("A $100", "To $100"), 1000L to tr("A $1.000", "To $1,000")).forEach { (v, l) ->
                FilterChip(selected = draft.roundTo == v, onClick = { draft.roundTo = v }, label = { Text(l) })
            }
        }

        Label(tr("Quién pagó", "Who paid"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            draft.people.forEach { p -> FilterChip(selected = draft.payer == p, onClick = { draft.payer = p }, label = { Text(p) }) }
        }

        ResultCard(result)

        // Aviso si lo que suma la app no coincide con el total impreso en la cuenta escaneada.
        draft.printedTotal?.let { printed ->
            fun near(a: Long) = kotlin.math.abs(a - printed) <= maxOf(100L, printed / 200)
            val matches = near(result.billTotal) || (draft.tipMode == TipMode.PERCENT && near(result.billTotal - result.tip))
            if (!matches) {
                val mine = if (draft.tipMode == TipMode.PERCENT && result.billTotal - result.tip <= printed) result.billTotal - result.tip else result.billTotal
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(tr("La suma no cuadra con la cuenta", "The sum does not match the bill"), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                        Text(
                            tr(
                                "La cuenta impresa dice ${pesos(printed)} y aquí suma ${pesos(mine)} " +
                                    "(${if (mine < printed) "faltan" else "sobran"} ${pesos(kotlin.math.abs(printed - mine))}). " +
                                    "Revisa si falta un producto o si un precio se leyó mal.",
                                "The printed bill says ${pesos(printed)} and here it adds up to ${pesos(mine)} " +
                                    "(${pesos(kotlin.math.abs(printed - mine))} ${if (mine < printed) "missing" else "extra"}). " +
                                    "Check if a product is missing or a price was read wrong.",
                            ),
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        TextButton(onClick = { draft.printedTotal = null }) { Text(tr("Ya revisé, ocultar aviso", "I checked, hide this")) }
                    }
                }
            }
        }

        Label(tr("Cobrar con", "Collect with"))
        if (sendsMyPayment(data, null, listOf(draft.payer))) PayChips(data)
        else Text(
            tr("Pagó ${draft.payer}: tus medios de pago no van en el mensaje.", "${draft.payer} paid: your payment methods are not included in the message."),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Label(tr("Mensaje", "Message"))
        FilterChip(
            selected = data.settings.shareDetail, onClick = { Store.setShareDetail(!data.settings.shareDetail) },
            label = { Text(tr("Incluir lo que pidió cada uno", "Include what each person ordered")) },
        )
        ShareViaChips(data)

        if (draft.items.isNotEmpty() && result.unassigned.isNotEmpty()) {
            Text(
                tr("Puedes guardarla así y terminarla después: queda como \"sin terminar\" en el grupo y no suma a los saldos hasta completarla.", "You can save it like this and finish later: it stays as \"unfinished\" in the group and does not count in the balances until completed."),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (draft.editingId != null) {
            TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Borrar esta cuenta", "Delete this bill"), color = MaterialTheme.colorScheme.error)
            }
        }

        Spacer(Modifier.height(8.dp))
    }

    // Barra fija: total de la cuenta y los dos botones principales, siempre a mano.
    if (draft.items.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        Column(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Total de la cuenta", "Bill total"), fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(pesos(result.billTotal), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            if (result.unassigned.isNotEmpty()) {
                Text(
                    tr("Falta asignar ${result.unassigned.size} producto(s) para compartir.", "${result.unassigned.size} product(s) still to assign before sharing."),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.error,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { startSave() },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text(if (draft.editingId != null) tr("Guardar cambios", "Save changes") else tr("Guardar", "Save")) }
                Button(
                    onClick = { share(context, draft, result, data); Ads.queueAfterShare() },
                    enabled = result.unassigned.isEmpty(),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(
                        if (data.settings.shareVia == SHARE_WHATSAPP) tr("WhatsApp", "WhatsApp") else tr("Compartir", "Share"),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
    }

    if (showPhoto) draft.photo?.let { PhotoViewer(it, draft.photoVersion, onClose = { showPhoto = false }) }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(tr("¿Borrar esta cuenta?", "Delete this bill?")) },
        text = { Text(tr("Se quita del historial y de los saldos del grupo.", "It is removed from the history and the balances of the group.")) },
        confirmButton = {
            TextButton(onClick = {
                draft.editingId?.let { Store.deleteBill(it) }
                confirmDelete = false
                draft.groupId?.let(onSaved) ?: onBack()
            }) { Text(tr("Borrar", "Delete"), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancelar", "Cancel")) } },
    )
    removeName?.let { name ->
        AlertDialog(
            onDismissRequest = { removeName = null },
            title = { Text(tr("¿Quitar a $name de esta cuenta?", "Remove $name from this bill?")) },
            text = { Text(tr("Se le desmarcan los productos que tenía.", "Their products get unassigned.")) },
            confirmButton = { TextButton(onClick = { draft.removePerson(name); removeName = null }) { Text(tr("Quitar", "Remove")) } },
            dismissButton = { TextButton(onClick = { removeName = null }) { Text(tr("Cancelar", "Cancel")) } },
        )
    }
    pendingScan?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingScan = null },
            title = { Text(tr("Ya usaste el escaneo gratis de hoy", "You already used the free scan for today")) },
            text = { Text(tr("Mira un video corto para escanear otra cuenta, o agrega los productos a mano sin costo.", "Watch a short video to scan another bill, or add the products by hand for free.")) },
            confirmButton = {
                TextButton(onClick = {
                    pendingScan = null
                    (context as? android.app.Activity)?.let { Ads.showRewarded(it) { action() } } ?: action()
                }) { Text(tr("Ver video", "Watch video")) }
            },
            dismissButton = { TextButton(onClick = { pendingScan = null; editItem = Item(0, "", 0) }) { Text(tr("Agregar a mano", "Add by hand")) } },
        )
    }
    if (pickDate) {
        // Solo hasta hoy: una cuenta no puede ser del futuro.
        val today = LocalDate.now().atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = runCatching { LocalDate.parse(draft.date).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull(),
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today
                override fun isSelectableYear(year: Int) = year <= LocalDate.now().year
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { draft.date = java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString() }
                    pickDate = false
                }) { Text(tr("Aceptar", "OK")) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(tr("Cancelar", "Cancel")) } },
        ) { DatePicker(state = state) }
    }
    editItem?.let { item -> key(itemKey) {
        ItemDialog(
            item = item,
            people = draft.people.toList(),
            onDismiss = { editItem = null },
            onDelete = if (item.id != 0L) ({ draft.items.removeAll { it.id == item.id }; editItem = null }) else null,
            // "2 × Cerveza" se separa en 2 productos para poder asignar cada unidad a alguien distinto.
            onSplit = if (item.id != 0L) ({ units, unitName ->
                val i = draft.items.indexOfFirst { it.id == item.id }
                if (i >= 0) {
                    val original = draft.items[i]
                    val each = original.price / units
                    draft.items.removeAt(i)
                    draft.items.addAll(i, List(units) { k ->
                        original.copy(id = draft.newId(), name = unitName, price = if (k == 0) original.price - each * (units - 1) else each)
                    })
                }
                editItem = null
            }) else null,
            onSaveAndNew = if (item.id == 0L) ({ name, price ->
                draft.items += Item(draft.newId(), name, price)
                itemKey++
            }) else null,
        ) { name, price, weights ->
            if (item.id == 0L) draft.items += Item(draft.newId(), name, price)
            else {
                val i = draft.items.indexOfFirst { it.id == item.id }
                if (i >= 0) draft.items[i] = draft.items[i].copy(name = name, price = price, weights = weights)
            }
            editItem = null
        }
    } }
    if (addPerson) TextDialog(tr("Nueva persona", "New person"), tr("Nombre", "Name"), onDismiss = { addPerson = false }) { name ->
        if (!Names.taken(name, draft.people)) draft.people += name
        if (draft.payer.isEmpty()) draft.payer = name
        addPerson = false
    }
    if (saveDialog) SaveDialog(
        title = draft.title,
        needsGroup = draft.groupId == null,
        unfinished = result.unassigned.isNotEmpty(),
        onDismiss = { saveDialog = false },
    ) { title, groupName ->
        draft.title = title
        val gid = draft.groupId ?: Store.saveGroup(null, groupName, draft.people.toList())
        draft.groupId = gid
        saveDialog = false
        doSave(gid)
    }
    if (askLeave) AlertDialog(
        onDismissRequest = { askLeave = false },
        title = { Text(tr("¿Salir de esta cuenta?", "Leave this bill?")) },
        text = {
            Column {
                Text(tr("Tiene cambios sin guardar.", "It has unsaved changes."))
                TextButton(enabled = draft.items.isNotEmpty(), onClick = { askLeave = false; startSave() }) { Text(tr("Guardar y salir", "Save and leave")) }
                TextButton(onClick = { askLeave = false; onBack() }) { Text(tr("Salir sin guardar", "Leave without saving"), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = { askLeave = false }) { Text(tr("Seguir editando", "Keep editing")) }
            }
        },
        confirmButton = {},
    )
    if (editDiscount) MoneyDialog(tr("Descuento", "Discount"), tr("Valor del descuento", "Discount amount"), draft.discount, onDismiss = { editDiscount = false }) {
        draft.discount = it
        editDiscount = false
    }
}

private fun save(draft: Draft, groupId: String, result: SplitResult) {
    Store.saveBill(
        id = draft.editingId,
        groupId = groupId,
        title = draft.title.ifBlank { tr("Cuenta", "Bill") },
        payer = draft.payer,
        total = result.collected,
        shares = result.shares.associate { it.name to it.total },
        detail = draft.toDetail(),
        pending = result.unassigned.isNotEmpty(),
        date = draft.date,
    )
}

private fun share(context: android.content.Context, draft: Draft, r: SplitResult, data: AppData) {
    val day = showDate(draft.date)
    // Tus medios de pago solo van si pagaste tú (o si no elegiste "Yo soy X").
    val mine = sendsMyPayment(data, null, listOf(draft.payer))
    val text = buildString {
        appendLine("🧾 ${draft.title.ifBlank { tr("Cuenta", "Bill") }} ($day)")
        append("Total: ${pesos(r.billTotal)}")
        if (r.tip > 0) append(tr(" (incluye propina ${pesos(r.tip)})", " (includes tip ${pesos(r.tip)})"))
        appendLine()
        appendLine()
        r.shares.forEach { s ->
            appendLine("${s.name}: ${pesos(s.total)}")
            // Opcional: lo que pidió cada uno, para que cada quien pueda revisar su parte.
            if (data.settings.shareDetail) {
                s.lines.forEach { (name, part) -> appendLine("   · $name ${pesos(part)}") }
                if (s.tip > 0) appendLine(tr("   · propina ${pesos(s.tip)}", "   · tip ${pesos(s.tip)}"))
                if (s.taxes > 0) appendLine(tr("   · impuestos ${pesos(s.taxes)}", "   · taxes ${pesos(s.taxes)}"))
                if (s.discount > 0) appendLine(tr("   · descuento −${pesos(s.discount)}", "   · discount −${pesos(s.discount)}"))
            }
        }
        appendLine()
        append(tr("Pagó ${draft.payer}.", "Paid by ${draft.payer}."))
        appendLine()
        if (mine) append(io.github.sebasgl1.divisorcuentas.core.Reminder.paymentBlock(data.payLines(), data.sendQr(), Lang.en))
        appendLine()
        append(tr("Hecho con Divisor de Cuentas", "Made with Divisor de Cuentas"))
    }
    sendMessage(context, text, tr("Compartir cuenta", "Share bill"), mine && data.sendQr())
}

@Composable
private fun ResultCard(r: SplitResult) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Cada uno paga", "Each one pays"), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
            r.shares.forEach { s ->
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        val extra = listOfNotNull(
                            tr("consumo ${pesos(s.consumed)}", "items ${pesos(s.consumed)}"),
                            if (s.tip > 0) tr("propina ${pesos(s.tip)}", "tip ${pesos(s.tip)}") else null,
                            if (s.taxes > 0) tr("impuestos ${pesos(s.taxes)}", "taxes ${pesos(s.taxes)}") else null,
                            if (s.discount > 0) tr("descuento −${pesos(s.discount)}", "discount −${pesos(s.discount)}") else null,
                        ).joinToString(" · ")
                        Text(extra, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f))
                    }
                    Text(pesos(s.total), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.2f))
            Row {
                Text(tr("Total de la cuenta", "Bill total"), modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(pesos(r.billTotal), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            if (r.roundingExtra > 0) {
                Text(
                    tr("Con el redondeo, quien pagó recibe ${pesos(r.roundingExtra)} de más.", "With rounding, the payer gets ${pesos(r.roundingExtra)} extra."),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f),
                )
            }
        }
    }
}

// ---------------- Piezas compartidas ----------------

@Composable
fun Label(text: String) {
    Text(text.uppercase(), fontSize = 12.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Fecha guardada (año-mes-día) como se le muestra a la persona: "12 nov" o "12 nov 2026". */
fun showDate(iso: String, withYear: Boolean = false): String =
    runCatching { LocalDate.parse(iso).format(DateTimeFormatter.ofPattern(if (withYear) "d MMM yyyy" else "d MMM", Lang.locale)) }.getOrDefault(iso)

/** Muestra los miles mientras se escribe: 125000 se ve como 125.000 (125,000 en inglés). */
private object Thousands : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val n = raw.length
        // Hay un punto antes del dígito i cuando lo que queda a la derecha es múltiplo de 3.
        fun dotsUpTo(offset: Int): Int = (1..minOf(offset, n - 1)).count { (n - it) % 3 == 0 }
        val sep = if (Lang.en) ',' else '.'
        val shown = buildString {
            raw.forEachIndexed { i, c ->
                if (i > 0 && (n - i) % 3 == 0) append(sep)
                append(c)
            }
        }
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = (offset + dotsUpTo(offset)).coerceIn(0, shown.length)
            override fun transformedToOriginal(offset: Int): Int {
                var o = 0
                while (o < n && o + 1 + dotsUpTo(o + 1) <= offset) o++
                return o
            }
        }
        return TransformedText(AnnotatedString(shown), mapping)
    }
}

/** Campo para escribir plata, con puntos de miles. */
@Composable
fun MoneyField(label: String, value: Long, supporting: String? = null, onChange: (Long) -> Unit) {
    val support: (@Composable () -> Unit)? = if (supporting != null) ({ Text(supporting) }) else null
    OutlinedTextField(
        value = if (value == 0L) "" else value.toString(),
        onValueChange = { t -> onChange(t.filter(Char::isDigit).take(10).toLongOrNull() ?: 0L) },
        label = { Text(label) }, singleLine = true,
        prefix = { Text("$") },
        visualTransformation = Thousands,
        supportingText = support,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ItemDialog(
    item: Item, people: List<String>, onDismiss: () -> Unit, onDelete: (() -> Unit)?,
    onSplit: ((Int, String) -> Unit)?, onSaveAndNew: ((String, Long) -> Unit)?,
    onSave: (String, Long, Map<String, Int>) -> Unit,
) {
    // "3 × Cerveza": se puede separar en 3 productos de una unidad.
    val units = Regex("""^(\d{1,2}) × (.+)$""").find(item.name)?.let { m -> (m.groupValues[1].toInt() to m.groupValues[2]).takeIf { it.first in 2..20 } }
    var name by remember { mutableStateOf(item.name) }
    var price by remember { mutableStateOf(item.price) }
    val sharedBy = people.filter { it in item.people }
    val weights = remember { androidx.compose.runtime.mutableStateMapOf<String, Int>().apply { sharedBy.forEach { put(it, item.weightOf(it)) } } }
    var showParts by remember { mutableStateOf(weights.values.any { it > 1 }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item.id == 0L) tr("Agregar producto", "Add product") else tr("Editar producto", "Edit product")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(tr("Producto", "Product")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                MoneyField(tr("Precio", "Price"), price) { price = it }
                // Partes desiguales: solo aparece si el producto ya está repartido entre 2 o más.
                if (sharedBy.size >= 2) {
                    if (!showParts) {
                        TextButton(onClick = { showParts = true }) { Text(tr("¿Partes desiguales?", "Unequal parts?")) }
                    } else {
                        val total = weights.values.sum().coerceAtLeast(1)
                        Text(tr("Partes de cada uno", "Parts for each person"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        sharedBy.forEach { p ->
                            val w = weights[p] ?: 1
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(p, fontWeight = FontWeight.SemiBold)
                                    Text(pesos(price * w / total), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(enabled = w > 1, onClick = { weights[p] = w - 1 }) { Text("−", fontSize = 20.sp) }
                                Text("$w", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                TextButton(enabled = w < 20, onClick = { weights[p] = w + 1 }) { Text("+", fontSize = 20.sp) }
                            }
                        }
                    }
                }
                if (onSplit != null && units != null) {
                    TextButton(onClick = { onSplit(units.first, units.second) }) {
                        Text(tr("Separar en ${units.first} unidades de ${pesos(item.price / units.first)}", "Split into ${units.first} units of ${pesos(item.price / units.first)}"))
                    }
                }
                if (onSaveAndNew != null) {
                    TextButton(enabled = name.isNotBlank() && price > 0, onClick = { onSaveAndNew(name.trim(), price) }) {
                        Text(tr("Guardar y agregar otro", "Save and add another"))
                    }
                }
                onDelete?.let { del -> TextButton(onClick = del) { Text(tr("Eliminar producto", "Delete product"), color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && price > 0, onClick = {
                onSave(name.trim(), price, weights.filterValues { it > 1 }.toMap())
            }) { Text(tr("Guardar", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel")) } },
    )
}

@Composable
private fun MoneyDialog(title: String, label: String, initial: Long, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { MoneyField(label, value) { value = it } },
        confirmButton = { TextButton(onClick = { onSave(value) }) { Text(tr("Guardar", "Save")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel")) } },
    )
}

/** Antes de guardar: nombre de la cuenta y, si todavía no hay grupo, el nombre del grupo. */
@Composable
private fun SaveDialog(title: String, needsGroup: Boolean, unfinished: Boolean, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf(title) }
    var group by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Guardar cuenta", "Save bill")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text(tr("Nombre: Cumple de Santi…", "Name: Santi birthday…")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (needsGroup) {
                    OutlinedTextField(value = group, onValueChange = { group = it.take(60) }, label = { Text(tr("Grupo donde se guarda: Amigos…", "Group to save it in: Friends…")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text(tr("Se crea un grupo con las personas de esta cuenta. Ahí quedan la cuenta y los saldos.", "A group is created with the people on this bill. The bill and the balances live there."), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (unfinished) Text(tr("Faltan productos por asignar: se guarda como \"sin terminar\" y la puedes abrir después desde el grupo.", "Some products are not assigned: it is saved as \"unfinished\" and you can open it later from the group."), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && (!needsGroup || group.isNotBlank()), onClick = { onSave(name.trim(), group.trim()) }) { Text(tr("Guardar", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel")) } },
    )
}

@Composable
fun TextDialog(title: String, label: String, initial: String = "", onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(enabled = value.isNotBlank(), onClick = { onSave(value.trim()) }) { Text(tr("Guardar", "Save")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel")) } },
    )
}
