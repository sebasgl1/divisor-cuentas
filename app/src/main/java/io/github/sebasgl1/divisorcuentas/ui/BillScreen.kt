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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sebasgl1.divisorcuentas.ads.AdBanner
import io.github.sebasgl1.divisorcuentas.ads.Ads
import io.github.sebasgl1.divisorcuentas.core.Item
import io.github.sebasgl1.divisorcuentas.core.ParsedReceipt
import io.github.sebasgl1.divisorcuentas.core.SplitInput
import io.github.sebasgl1.divisorcuentas.core.SplitResult
import io.github.sebasgl1.divisorcuentas.core.Splitter
import io.github.sebasgl1.divisorcuentas.core.TipMode
import io.github.sebasgl1.divisorcuentas.data.AppData
import io.github.sebasgl1.divisorcuentas.data.BillDetail
import io.github.sebasgl1.divisorcuentas.data.SavedBill
import io.github.sebasgl1.divisorcuentas.data.SavedItem
import io.github.sebasgl1.divisorcuentas.data.Group
import io.github.sebasgl1.divisorcuentas.data.Store
import io.github.sebasgl1.divisorcuentas.data.pesos
import io.github.sebasgl1.divisorcuentas.data.payLines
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
    var payer by mutableStateOf(people.firstOrNull() ?: "")
    private var nextId = 1L

    fun newId() = nextId++

    fun toDetail() = BillDetail(
        people.toList(),
        items.map { SavedItem(it.name, it.price, people.filter { p -> p in it.people }, it.weights) },
        tipMode.name, tipPercent, tipIncluded, taxesAdded, roundTo,
    )

    companion object {
        /** Abre una cuenta guardada para editarla. Las cuentas viejas (sin productos guardados) se abren con la parte de cada uno. */
        fun fromSaved(bill: SavedBill): Draft {
            val d = bill.detail
            val draft = Draft(bill.groupId, bill.title, d?.people ?: bill.shares.keys.toList(), editingId = bill.id)
            if (d != null) {
                d.items.forEach { draft.items += Item(draft.newId(), it.name, it.price, it.people.toSet(), it.weights) }
                draft.tipMode = runCatching { TipMode.valueOf(d.tipMode) }.getOrDefault(TipMode.PERCENT)
                draft.tipPercent = d.tipPercent
                draft.tipIncluded = d.tipIncluded
                draft.taxesAdded = d.taxesAdded
                draft.roundTo = d.roundTo
            } else {
                bill.shares.forEach { (p, v) -> if (v > 0) draft.items += Item(draft.newId(), "Parte de $p", v, setOf(p)) }
                draft.tipPercent = 0
            }
            draft.payer = bill.payer.takeIf { it in draft.people } ?: draft.people.firstOrNull() ?: ""
            return draft
        }
    }

    fun input() = SplitInput(people.toList(), items.toList(), tipMode, tipPercent, tipIncluded, roundTo, taxesAdded, payer)

    fun applyScan(r: ParsedReceipt) {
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
        val guests = people.filter { it != "Yo" && it !in group.members }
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
    var saveAsGroup by remember { mutableStateOf(false) }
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
                message = "No encontré productos en la foto. Prueba con más luz y la cuenta derecha, o agrégalos a mano."
            } else {
                Store.countScan()
                draft.applyScan(r)
                message = "Leí ${r.items.size} productos. Revisa que estén bien antes de asignarlos."
            }
        }, onError = { busy = false; message = it })
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) handle(photoUri) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { handle(it) } }

    fun gated(action: () -> Unit) {
        if (Store.freeScanAvailable()) action() else pendingScan = action
    }

    val result = Splitter.split(draft.input())

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹  Volver") }
        OutlinedTextField(
            value = draft.title, onValueChange = { draft.title = it },
            label = { Text("Nombre de la cuenta") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )

        if (data.groups.isNotEmpty()) {
            Label("Cargar un grupo")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                data.groups.forEach { g ->
                    FilterChip(selected = draft.groupId == g.id, onClick = { draft.loadGroup(g) }, label = { Text(g.name) })
                }
            }
        }

        Label("Quiénes están")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            draft.people.forEach { p ->
                FilterChip(
                    selected = true,
                    onClick = { if (draft.people.size > 1) removeName = p },
                    label = { Text(if (draft.people.size > 1) "$p  ×" else p) },
                )
            }
            OutlinedButton(onClick = { addPerson = true }) { Text("+ Persona") }
        }

        Label("Productos")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { gated { camera.launch(photoUri) } }) { Text("Foto a la cuenta") }
            OutlinedButton(onClick = { gated { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }) { Text("Desde galería") }
            OutlinedButton(onClick = { editItem = Item(0, "", 0) }) { Text("A mano") }
        }
        if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(Modifier.height(20.dp)); Text("Leyendo la cuenta…")
        }
        message?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (draft.photo != null && !busy) {
            OutlinedButton(onClick = { showPhoto = true }, modifier = Modifier.fillMaxWidth()) { Text("Ver la foto de la cuenta") }
        }

        draft.items.forEach { item ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth().clickable { editItem = item }, verticalAlignment = Alignment.CenterVertically) {
                        Text(item.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(pesos(item.price), fontWeight = FontWeight.SemiBold)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FilterChip(
                            selected = item.people.isNotEmpty() && item.people.containsAll(draft.people),
                            onClick = { draft.toggleAll(item.id) }, label = { Text("Todos") },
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
                "Falta asignar: ${result.unassigned.joinToString { it.name }}",
                color = MaterialTheme.colorScheme.error, fontSize = 13.sp,
            )
        }

        Label("Propina")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = draft.tipMode == TipMode.PERCENT, onClick = { draft.tipMode = TipMode.PERCENT }, label = { Text("Agregar %") })
            FilterChip(selected = draft.tipMode == TipMode.INCLUDED, onClick = { draft.tipMode = TipMode.INCLUDED }, label = { Text("Ya viene en la cuenta") })
        }
        if (draft.tipMode == TipMode.PERCENT) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${draft.tipPercent}%", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("  = ${pesos(result.tip)} de propina", fontSize = 15.sp, modifier = Modifier.padding(bottom = 6.dp))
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
            MoneyField("Valor de la propina", draft.tipIncluded) { draft.tipIncluded = it }
        }
        if (draft.taxesAdded > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Impuestos cobrados aparte: ${pesos(draft.taxesAdded)}", fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { draft.taxesAdded = 0 }) { Text("Quitar") }
            }
        }

        Label("Redondear lo que paga cada uno")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0L to "Exacto", 100L to "A $100", 1000L to "A $1.000").forEach { (v, l) ->
                FilterChip(selected = draft.roundTo == v, onClick = { draft.roundTo = v }, label = { Text(l) })
            }
        }

        Label("Quién pagó")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            draft.people.forEach { p -> FilterChip(selected = draft.payer == p, onClick = { draft.payer = p }, label = { Text(p) }) }
        }

        ResultCard(result)

        Label("Cobrar con")
        PayChips(data)

        Button(
            onClick = { share(context, draft, result, data); Ads.queueAfterShare() },
            enabled = draft.items.isNotEmpty() && result.unassigned.isEmpty(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Compartir por WhatsApp", fontWeight = FontWeight.Bold) }
        OutlinedButton(
            onClick = {
                val gid = draft.groupId
                if (gid != null) {
                    save(draft, gid, result); onSaved(gid)
                    (context as? android.app.Activity)?.let { Ads.afterFinish(it) }
                } else saveAsGroup = true
            },
            enabled = draft.items.isNotEmpty() && result.unassigned.isEmpty(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(
                when {
                    draft.editingId != null -> "Guardar cambios"
                    draft.groupId != null -> "Guardar en el grupo"
                    else -> "Guardar como grupo"
                },
            )
        }
        if (draft.editingId != null) {
            TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Borrar esta cuenta", color = MaterialTheme.colorScheme.error)
            }
        }

        AdBanner()
        Spacer(Modifier.height(8.dp))
    }

    if (showPhoto) draft.photo?.let { PhotoViewer(it, draft.photoVersion, onClose = { showPhoto = false }) }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("¿Borrar esta cuenta?") },
        text = { Text("Se quita del historial y de los saldos del grupo.") },
        confirmButton = {
            TextButton(onClick = {
                draft.editingId?.let { Store.deleteBill(it) }
                confirmDelete = false
                draft.groupId?.let(onSaved) ?: onBack()
            }) { Text("Borrar", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
    )
    removeName?.let { name ->
        AlertDialog(
            onDismissRequest = { removeName = null },
            title = { Text("¿Quitar a $name de esta cuenta?") },
            text = { Text("Se le desmarcan los productos que tenía.") },
            confirmButton = { TextButton(onClick = { draft.removePerson(name); removeName = null }) { Text("Quitar") } },
            dismissButton = { TextButton(onClick = { removeName = null }) { Text("Cancelar") } },
        )
    }
    pendingScan?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingScan = null },
            title = { Text("Ya usaste el escaneo gratis de hoy") },
            text = { Text("Mira un video corto para escanear otra cuenta, o agrega los productos a mano sin costo.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingScan = null
                    (context as? android.app.Activity)?.let { Ads.showRewarded(it) { action() } } ?: action()
                }) { Text("Ver video") }
            },
            dismissButton = { TextButton(onClick = { pendingScan = null; editItem = Item(0, "", 0) }) { Text("Agregar a mano") } },
        )
    }
    editItem?.let { item ->
        ItemDialog(
            item = item,
            people = draft.people.toList(),
            onDismiss = { editItem = null },
            onDelete = if (item.id != 0L) ({ draft.items.removeAll { it.id == item.id }; editItem = null }) else null,
        ) { name, price, weights ->
            if (item.id == 0L) draft.items += Item(draft.newId(), name, price)
            else {
                val i = draft.items.indexOfFirst { it.id == item.id }
                if (i >= 0) draft.items[i] = draft.items[i].copy(name = name, price = price, weights = weights)
            }
            editItem = null
        }
    }
    if (addPerson) TextDialog("Nueva persona", "Nombre", onDismiss = { addPerson = false }) { name ->
        if (name !in draft.people) draft.people += name
        if (draft.payer.isEmpty()) draft.payer = name
        addPerson = false
    }
    if (saveAsGroup) TextDialog("Guardar como grupo", "Nombre del grupo", onDismiss = { saveAsGroup = false }) { name ->
        val gid = Store.saveGroup(null, name, draft.people.toList())
        save(draft, gid, result)
        saveAsGroup = false
        onSaved(gid)
        (context as? android.app.Activity)?.let { Ads.afterFinish(it) }
    }
}

private fun save(draft: Draft, groupId: String, result: SplitResult) {
    Store.saveBill(
        id = draft.editingId,
        groupId = groupId,
        title = draft.title.ifBlank { "Cuenta" },
        payer = draft.payer,
        total = result.collected,
        shares = result.shares.associate { it.name to it.total },
        detail = draft.toDetail(),
    )
}

private fun share(context: android.content.Context, draft: Draft, r: SplitResult, data: AppData) {
    val day = LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM", Locale("es", "CO")))
    val text = buildString {
        appendLine("🧾 ${draft.title.ifBlank { "Cuenta" }} ($day)")
        append("Total: ${pesos(r.billTotal)}")
        if (r.tip > 0) append(" (incluye propina ${pesos(r.tip)})")
        appendLine()
        appendLine()
        r.shares.forEach { s -> appendLine("${s.name}: ${pesos(s.total)}") }
        appendLine()
        append("Pagó ${draft.payer}.")
        appendLine()
        append(io.github.sebasgl1.divisorcuentas.core.Reminder.paymentBlock(data.payLines(), data.sendQr()))
        appendLine()
        append("Hecho con Divisor de Cuentas")
    }
    sendMessage(context, text, "Compartir cuenta", data.sendQr())
}

@Composable
private fun ResultCard(r: SplitResult) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Cada uno paga", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
            r.shares.forEach { s ->
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        val extra = listOfNotNull(
                            "consumo ${pesos(s.consumed)}",
                            if (s.tip > 0) "propina ${pesos(s.tip)}" else null,
                            if (s.taxes > 0) "impuestos ${pesos(s.taxes)}" else null,
                        ).joinToString(" · ")
                        Text(extra, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f))
                    }
                    Text(pesos(s.total), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.2f))
            Row {
                Text("Total de la cuenta", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(pesos(r.billTotal), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            if (r.collected > r.billTotal) {
                Text(
                    "Con el redondeo se recogen ${pesos(r.collected - r.billTotal)} de más.",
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

@Composable
private fun MoneyField(label: String, value: Long, onChange: (Long) -> Unit) {
    OutlinedTextField(
        value = if (value == 0L) "" else value.toString(),
        onValueChange = { t -> onChange(t.filter(Char::isDigit).take(10).toLongOrNull() ?: 0L) },
        label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ItemDialog(item: Item, people: List<String>, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (String, Long, Map<String, Int>) -> Unit) {
    var name by remember { mutableStateOf(item.name) }
    var price by remember { mutableStateOf(item.price) }
    val sharedBy = people.filter { it in item.people }
    val weights = remember { androidx.compose.runtime.mutableStateMapOf<String, Int>().apply { sharedBy.forEach { put(it, item.weightOf(it)) } } }
    var showParts by remember { mutableStateOf(weights.values.any { it > 1 }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item.id == 0L) "Agregar producto" else "Editar producto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Producto") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                MoneyField("Precio", price) { price = it }
                // Partes desiguales: solo aparece si el producto ya está repartido entre 2 o más.
                if (sharedBy.size >= 2) {
                    if (!showParts) {
                        TextButton(onClick = { showParts = true }) { Text("¿Partes desiguales?") }
                    } else {
                        val total = weights.values.sum().coerceAtLeast(1)
                        Text("Partes de cada uno", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                onDelete?.let { del -> TextButton(onClick = del) { Text("Eliminar producto", color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && price > 0, onClick = {
                onSave(name.trim(), price, weights.filterValues { it > 1 }.toMap())
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun TextDialog(title: String, label: String, initial: String = "", onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(enabled = value.isNotBlank(), onClick = { onSave(value.trim()) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
