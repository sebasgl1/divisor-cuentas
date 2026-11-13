package io.github.sebasgl1.divisorcuentas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.ui.text.input.KeyboardType
import io.github.sebasgl1.divisorcuentas.ads.AdBanner
import io.github.sebasgl1.divisorcuentas.ads.Ads
import io.github.sebasgl1.divisorcuentas.core.AdPolicy
import io.github.sebasgl1.divisorcuentas.core.Ledger
import io.github.sebasgl1.divisorcuentas.core.LedgerEvent
import io.github.sebasgl1.divisorcuentas.core.Reminder
import androidx.compose.ui.platform.LocalContext
import io.github.sebasgl1.divisorcuentas.data.AppData
import io.github.sebasgl1.divisorcuentas.data.Payment
import io.github.sebasgl1.divisorcuentas.data.SavedBill
import io.github.sebasgl1.divisorcuentas.data.Group
import io.github.sebasgl1.divisorcuentas.data.Store
import io.github.sebasgl1.divisorcuentas.data.balances
import io.github.sebasgl1.divisorcuentas.data.payLines
import io.github.sebasgl1.divisorcuentas.data.sendQr
import io.github.sebasgl1.divisorcuentas.data.pesos

@Composable
fun HomeScreen(data: AppData, onNewBill: (Group?) -> Unit, onOpenGroup: (String) -> Unit) {
    var newGroup by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Divisor de Cuentas", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Toma una foto a la cuenta, marca qué pidió cada uno y listo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        val notice by Store.notice.collectAsState()
        notice?.let { n ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Text(n, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 14.sp)
                    TextButton(onClick = { Store.dismissNotice() }) { Text("Entendido") }
                }
            }
        }
        Button(onClick = { onNewBill(null) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text("Nueva cuenta", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        Label("Tus grupos")
        if (data.groups.isEmpty()) {
            Text(
                "Guarda a los amigos con los que sales seguido para dividir más rápido y llevar quién le debe a quién.",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        data.groups.forEach { g ->
            val pending = data.balances(g.id).values.filter { it > 0 }.sum()
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onOpenGroup(g.id) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(g.members.joinToString(", "), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        if (pending > 0) "Pendiente ${pesos(pending)}" else "Al día",
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = if (pending > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        OutlinedButton(onClick = { newGroup = true }, modifier = Modifier.fillMaxWidth()) { Text("Crear grupo") }

        PaySection(data)

        Label("Anuncios")
        val context = LocalContext.current
        val pausedUntil = data.settings.noAdsUntil
        if (AdPolicy.adsPaused(System.currentTimeMillis(), pausedUntil)) {
            val hour = java.time.Instant.ofEpochMilli(pausedUntil).atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("EEE h:mm a", java.util.Locale("es", "CO")))
            Text("Sin anuncios hasta el $hour", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
        } else {
            Row(
                Modifier.fillMaxWidth().clickable {
                    (context as? android.app.Activity)?.let { Ads.showRewarded(it) { Store.pauseAds(AdPolicy.NO_ADS_REWARD) } }
                }.padding(vertical = 4.dp),
            ) {
                Text("Mira un video y quita los anuncios por 24 horas", fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text("Ver", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
            }
        }
        if (Ads.privacyOptionsRequired) {
            TextButton(onClick = { (context as? android.app.Activity)?.let { Ads.showPrivacyOptions(it) } }) { Text("Privacidad de los anuncios") }
        }
        AdBanner()
    }

    if (newGroup) GroupDialog(null, onDismiss = { newGroup = false }) { name, members ->
        Store.saveGroup(null, name, members)
        newGroup = false
    }
}

@Composable
fun GroupScreen(data: AppData, groupId: String, onBack: () -> Unit, onNewBill: (Group) -> Unit, onEditBill: (SavedBill) -> Unit) {
    val group = data.groups.firstOrNull { it.id == groupId }
    var edit by remember { mutableStateOf(false) }
    var confirmSettle by remember { mutableStateOf(false) }
    var payFrom by remember { mutableStateOf<String?>(null) }
    var editMove by remember { mutableStateOf<Payment?>(null) }   // préstamo nuevo (id vacío) o movimiento a editar
    var removePayment by remember { mutableStateOf<Payment?>(null) }
    var deleteGroup by remember { mutableStateOf(false) }
    var pendingMembers by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var person by remember { mutableStateOf<String?>(null) }      // historial de una sola persona
    val context = LocalContext.current
    if (group == null) { onBackSafe(onBack); return }
    val balances = data.balances(groupId)
    val bills = data.bills.filter { it.groupId == groupId }
    val moves = data.payments.filter { it.groupId == groupId }
    // Historial: cuentas, pagos y préstamos juntos, lo más reciente arriba.
    val history: List<Any> = (bills + moves)
        .reversed()
        .sortedWith(
            compareByDescending<Any> { if (it is SavedBill) it.date else (it as Payment).date }
                .thenByDescending { if (it is SavedBill) it.created else (it as Payment).created },
        )
        .filter { h ->
            val p = person ?: return@filter true
            when (h) {
                is SavedBill -> h.payer == p || (h.shares[p] ?: 0L) > 0
                is Payment -> h.from == p || h.to == p
                else -> true
            }
        }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹  Grupos") }
            Text("", modifier = Modifier.weight(1f))
            TextButton(onClick = { edit = true }) { Text("Editar") }
        }
        Text(group.name, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Button(onClick = { onNewBill(group) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text("Nueva cuenta con este grupo", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            onClick = { editMove = Payment("", group.id, "", "", 0, "", kind = Payment.KIND_LOAN) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Anotar préstamo") }

        Label("Saldos pendientes")
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                balances.forEach { (p, v) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Tocar el nombre muestra solo los movimientos de esa persona.
                        Column(Modifier.weight(1f).clickable { person = if (person == p) null else p }) {
                            Text(p, fontWeight = FontWeight.SemiBold, color = if (person == p) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            Text(
                                when {
                                    v > 0 -> "Le deben ${pesos(v)}"
                                    v < 0 -> "Debe ${pesos(-v)}"
                                    else -> "Al día"
                                },
                                color = when {
                                    v > 0 -> MaterialTheme.colorScheme.primary
                                    v < 0 -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontSize = 14.sp,
                            )
                        }
                        if (v < 0 && balances.values.any { it > 0 }) {
                            TextButton(onClick = { payFrom = p }) { Text("Pagó") }
                            TextButton(onClick = { remind(context, data, group, p, -v, balances) }) { Text("Cobrar") }
                        }
                    }
                }
                if (balances.values.any { it != 0L }) {
                    TextButton(onClick = { confirmSettle = true }) { Text("Ya todos pagaron") }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Label(if (person != null) "Historial de $person" else "Historial") }
            if (person != null) TextButton(onClick = { person = null }) { Text("Ver todo") }
        }
        if (history.isEmpty()) Text("Aún no hay movimientos.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        history.forEach { h ->
            when (h) {
                is SavedBill -> Row(Modifier.fillMaxWidth().clickable { onEditBill(h) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(h.title, fontWeight = FontWeight.SemiBold)
                        val mine = person?.let { p -> h.shares[p]?.takeIf { it > 0 }?.let { " · parte de $p ${pesos(it)}" } } ?: ""
                        Text("${h.date} · pagó ${h.payer}$mine" + if (h.settled) " · saldada" else "", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (h.pending) Text("Sin terminar: aún no cuenta en los saldos. Toca para completarla.", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                    }
                    Text(pesos(h.total), fontWeight = FontWeight.SemiBold)
                    Text("  ›", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is Payment -> {
                    val loan = h.kind == Payment.KIND_LOAN
                    val color = if (loan) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    Row(Modifier.fillMaxWidth().clickable { editMove = h }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (loan) "${h.from} le prestó a ${h.to}" else "${h.from} le pagó a ${h.to}", fontWeight = FontWeight.SemiBold, color = color)
                            val tag = when (h.kind) {
                                Payment.KIND_LOAN -> "préstamo"
                                Payment.KIND_SETTLE -> "quedaron al día"
                                else -> "abono"
                            }
                            Text(
                                listOf(h.date, tag, h.note).filter { it.isNotBlank() }.joinToString(" · "),
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(pesos(h.amount), fontWeight = FontWeight.SemiBold, color = color)
                        Text("  ›", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        AdBanner()
    }

    if (edit) GroupDialog(group, onDismiss = { edit = false }, onDelete = { edit = false; deleteGroup = true }) { name, members ->
        // Si se quita a alguien con saldo o con movimientos, se pide confirmación.
        val removed = group.members.filter { it !in members }.filter { m ->
            (balances[m] ?: 0L) != 0L || bills.any { it.payer == m || m in it.shares } || moves.any { it.from == m || it.to == m }
        }
        if (removed.isEmpty()) Store.saveGroup(group.id, name, members) else pendingMembers = name to members
        edit = false
    }
    pendingMembers?.let { (name, members) ->
        val removed = group.members.filter { it !in members }.filter { m ->
            (balances[m] ?: 0L) != 0L || bills.any { it.payer == m || m in it.shares } || moves.any { it.from == m || it.to == m }
        }
        AlertDialog(
            onDismissRequest = { pendingMembers = null },
            title = { Text("¿Quitar a ${removed.joinToString(", ")}?") },
            text = {
                Text(
                    removed.joinToString("\n") { m ->
                        val v = balances[m] ?: 0L
                        when {
                            v > 0 -> "$m: le deben ${pesos(v)}"
                            v < 0 -> "$m: debe ${pesos(-v)}"
                            else -> "$m: al día, con movimientos en el historial"
                        }
                    } + "\n\nSus cuentas y pagos se conservan en el historial y su saldo sigue apareciendo hasta quedar al día.",
                )
            },
            confirmButton = { TextButton(onClick = { Store.saveGroup(group.id, name, members); pendingMembers = null }) { Text("Sí, quitar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { pendingMembers = null }) { Text("Cancelar") } },
        )
    }
    if (deleteGroup) DeleteGroupDialog(group, bills.size + moves.size, balances.values.filter { it > 0 }.sum(), onDismiss = { deleteGroup = false }) {
        Store.deleteGroup(group.id)
        deleteGroup = false
    }
    payFrom?.let { from ->
        PaymentDialog(from, balances, onDismiss = { payFrom = null }) { to, amount ->
            Store.addPayment(group.id, from, to, amount)
            payFrom = null
        }
    }
    editMove?.let { move ->
        MoveDialog(
            move, (group.members + balances.keys).distinct(),
            onDismiss = { editMove = null },
            onDelete = if (move.id.isNotEmpty()) ({ editMove = null; removePayment = move }) else null,
        ) { from, to, amount, note ->
            if (move.id.isEmpty()) Store.addPayment(group.id, from, to, amount, Payment.KIND_LOAN, note)
            else Store.updatePayment(move.copy(from = from, to = to, amount = amount, note = note.trim()))
            editMove = null
        }
    }
    removePayment?.let { pay ->
        val what = if (pay.kind == Payment.KIND_LOAN) "${pay.from} le prestó ${pesos(pay.amount)} a ${pay.to}." else "${pay.from} le pagó ${pesos(pay.amount)} a ${pay.to}."
        AlertDialog(
            onDismissRequest = { removePayment = null },
            title = { Text(if (pay.kind == Payment.KIND_LOAN) "¿Borrar este préstamo?" else "¿Borrar este pago?") },
            text = { Text("$what Los saldos se recalculan como si no hubiera pasado.") },
            confirmButton = { TextButton(onClick = { Store.deletePayment(pay.id); removePayment = null }) { Text("Borrar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { removePayment = null }) { Text("Cancelar") } },
        )
    }
    if (confirmSettle) AlertDialog(
        onDismissRequest = { confirmSettle = false },
        title = { Text("¿Ya todos pagaron?") },
        text = { Text("Se anotan los pagos que dejan a todos al día. Quedan en el historial: si fue un error, los puedes editar o borrar.") },
        confirmButton = { TextButton(onClick = { Store.settleGroup(group.id); confirmSettle = false }) { Text("Sí, todos al día") } },
        dismissButton = { TextButton(onClick = { confirmSettle = false }) { Text("Cancelar") } },
    )
}

/** Abre WhatsApp (o el menú de compartir) con el mensaje para cobrarle a `debtor`: solo lo que explica su deuda de hoy. */
private fun remind(context: android.content.Context, data: AppData, group: Group, debtor: String, owed: Long, balances: Map<String, Long>) {
    val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale("es", "CO"))
    fun day(iso: String) = runCatching { java.time.LocalDate.parse(iso).format(fmt) }.getOrDefault(iso)
    // (fecha, momento de guardado, evento)
    val events = ArrayList<Triple<String, Long, LedgerEvent>>()
    data.bills.filter { it.groupId == group.id && !it.settled && !it.pending }.forEach { b ->
        val delta = (if (b.payer == debtor) b.total else 0L) - (b.shares[debtor] ?: 0L)
        if (delta != 0L) events += Triple(b.date, b.created, LedgerEvent(if (delta < 0) b.title else "Pagaste ${b.title}", day(b.date), delta))
    }
    data.payments.filter { it.groupId == group.id && !it.settled && it.from != it.to }.forEach { m ->
        val loan = m.kind == Payment.KIND_LOAN
        val note = if (m.note.isNotBlank()) ": ${m.note}" else ""
        when (debtor) {
            m.from -> events += Triple(m.date, m.created, LedgerEvent(if (loan) "Le prestaste a ${m.to}$note" else "Abono$note", day(m.date), m.amount))
            m.to -> events += Triple(m.date, m.created, LedgerEvent(if (loan) "Préstamo de ${m.from}$note" else "Pago de ${m.from}$note", day(m.date), -m.amount))
        }
    }
    val lines = Reminder.pending(events.sortedWith(compareBy({ it.first }, { it.second })).map { it.third })
    val text = Reminder.text(debtor, owed, Ledger.suggestedPayee(balances, debtor), group.name, lines, data.payLines(), data.sendQr(), ::pesos)
    sendMessage(context, text, "Cobrar a $debtor", data.sendQr())
}

/** Préstamo nuevo, o editar un préstamo o pago ya anotado. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveDialog(move: Payment, members: List<String>, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (String, String, Long, String) -> Unit) {
    val loan = move.kind == Payment.KIND_LOAN
    var from by remember { mutableStateOf(move.from) }
    var to by remember { mutableStateOf(move.to) }
    var amount by remember { mutableStateOf(move.amount) }
    var note by remember { mutableStateOf(move.note) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    move.id.isEmpty() -> "Anotar préstamo"
                    loan -> "Editar préstamo"
                    else -> "Editar pago"
                },
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (loan) "¿Quién prestó?" else "¿Quién pagó?", fontSize = 14.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    members.forEach { m -> FilterChip(selected = from == m, onClick = { from = m; if (to == m) to = "" }, label = { Text(m) }) }
                }
                Text(if (loan) "¿A quién le prestó?" else "¿A quién le pagó?", fontSize = 14.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    members.filter { it != from }.forEach { m -> FilterChip(selected = to == m, onClick = { to = m }, label = { Text(m) }) }
                }
                OutlinedTextField(
                    value = if (amount == 0L) "" else amount.toString(),
                    onValueChange = { t -> amount = t.filter(Char::isDigit).take(10).toLongOrNull() ?: 0L },
                    label = { Text("Cuánto") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = { Text(pesos(amount)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note, onValueChange = { note = it.take(60) },
                    label = { Text("Nota (opcional): taxi, mercado…") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                onDelete?.let { TextButton(onClick = it) { Text(if (loan) "Borrar préstamo" else "Borrar pago", color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = {
            TextButton(enabled = from.isNotEmpty() && to.isNotEmpty() && from != to && amount > 0, onClick = { onSave(from, to, amount, note) }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Borrar un grupo con cuentas pide escribir su nombre: así no se pierde por un toque. */
@Composable
private fun DeleteGroupDialog(group: Group, entries: Int, pending: Long, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    val needsTyping = entries > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("¿Borrar ${group.name}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (needsTyping) "Se borran sus $entries movimientos (cuentas, pagos y préstamos)" +
                        (if (pending > 0) " y ${pesos(pending)} pendientes por cobrar" else "") + ". No se puede deshacer."
                    else "El grupo no tiene cuentas guardadas.",
                )
                if (needsTyping) OutlinedTextField(
                    value = typed, onValueChange = { typed = it },
                    label = { Text("Escribe \"${group.name}\" para confirmar") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !needsTyping || typed.trim().equals(group.name.trim(), ignoreCase = true), onClick = onConfirm) {
                Text("Borrar grupo", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Registrar que `from` pagó: a quién y cuánto (puede ser solo una parte). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentDialog(from: String, balances: Map<String, Long>, onDismiss: () -> Unit, onSave: (String, Long) -> Unit) {
    val creditors = balances.filter { it.key != from && it.value > 0 }.keys.toList()
    var to by remember { mutableStateOf(Ledger.suggestedPayee(balances, from) ?: creditors.firstOrNull() ?: "") }
    val debt = -(balances[from] ?: 0L)
    val suggested = minOf(debt, balances[to] ?: 0L).coerceAtLeast(0L)
    var amount by remember(to) { mutableStateOf(suggested) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pago de $from") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Debe ${pesos(debt)} en total.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (creditors.size > 1) {
                    Text("¿A quién le pagó?", fontSize = 14.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        creditors.forEach { c -> FilterChip(selected = to == c, onClick = { to = c }, label = { Text(c) }) }
                    }
                } else {
                    Text("Le pagó a $to", fontSize = 14.sp)
                }
                OutlinedTextField(
                    value = if (amount == 0L) "" else amount.toString(),
                    onValueChange = { t -> amount = t.filter(Char::isDigit).take(10).toLongOrNull() ?: 0L },
                    label = { Text("Cuánto pagó") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = { Text(if (amount in 1 until suggested) "Abono parcial: le quedan ${pesos(debt - amount)}" else pesos(amount)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(enabled = to.isNotEmpty() && amount > 0, onClick = { onSave(to, amount) }) { Text("Registrar pago") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun onBackSafe(onBack: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { onBack() }
}

@Composable
private fun GroupDialog(group: Group?, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (String, List<String>) -> Unit) {
    var name by remember { mutableStateOf(group?.name ?: "") }
    var members by remember { mutableStateOf(group?.members?.joinToString(", ") ?: "") }
    val list = members.split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (group == null) "Nuevo grupo" else "Editar grupo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre: Amigos del colegio, Oficina…") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = members, onValueChange = { members = it }, label = { Text("Personas, separadas por coma") }, modifier = Modifier.fillMaxWidth())
                Text("${list.size} personas", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                onDelete?.let { TextButton(onClick = it) { Text("Eliminar grupo", color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && list.size >= 2, onClick = { onSave(name.trim(), list) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
