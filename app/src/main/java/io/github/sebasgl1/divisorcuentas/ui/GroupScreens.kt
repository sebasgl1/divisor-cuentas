package io.github.sebasgl1.divisorcuentas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import io.github.sebasgl1.divisorcuentas.core.Reminder
import androidx.compose.ui.platform.LocalContext
import io.github.sebasgl1.divisorcuentas.data.AppData
import io.github.sebasgl1.divisorcuentas.data.Payment
import io.github.sebasgl1.divisorcuentas.data.SavedBill
import io.github.sebasgl1.divisorcuentas.data.Group
import io.github.sebasgl1.divisorcuentas.data.Store
import io.github.sebasgl1.divisorcuentas.data.balances
import io.github.sebasgl1.divisorcuentas.data.pesos

@Composable
fun HomeScreen(data: AppData, onNewBill: (Group?) -> Unit, onOpenGroup: (String) -> Unit) {
    var newGroup by remember { mutableStateOf(false) }
    var editKey by remember { mutableStateOf(false) }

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

        Label("Para cobrar")
        Row(Modifier.fillMaxWidth().clickable { editKey = true }.padding(vertical = 4.dp)) {
            Text(
                data.settings.payKey.ifBlank { "Agrega tu llave Bre-B o Nequi para incluirla al compartir" },
                fontSize = 14.sp, modifier = Modifier.weight(1f),
                color = if (data.settings.payKey.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
            )
            Text("Editar", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
        }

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
    if (editKey) TextDialog("Tu llave para cobrar", "Llave Bre-B, Nequi o cuenta", data.settings.payKey, onDismiss = { editKey = false }) {
        Store.setPayKey(it)
        editKey = false
    }
}

@Composable
fun GroupScreen(data: AppData, groupId: String, onBack: () -> Unit, onNewBill: (Group) -> Unit, onEditBill: (SavedBill) -> Unit) {
    val group = data.groups.firstOrNull { it.id == groupId }
    var edit by remember { mutableStateOf(false) }
    var confirmSettle by remember { mutableStateOf(false) }
    var payFrom by remember { mutableStateOf<String?>(null) }
    var removePayment by remember { mutableStateOf<Payment?>(null) }
    val context = LocalContext.current
    if (group == null) { onBackSafe(onBack); return }
    val balances = data.balances(groupId)
    // Historial: cuentas y abonos juntos, lo más reciente arriba.
    val history: List<Any> = (data.bills.filter { it.groupId == groupId } + data.payments.filter { it.groupId == groupId })
        .reversed()
        .sortedByDescending { if (it is SavedBill) it.date else (it as Payment).date }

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

        Label("Saldos pendientes")
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                balances.forEach { (p, v) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p, fontWeight = FontWeight.SemiBold)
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

        Label("Historial")
        if (history.isEmpty()) Text("Aún no hay cuentas guardadas en este grupo.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        history.forEach { h ->
            when (h) {
                is SavedBill -> Row(Modifier.fillMaxWidth().clickable { onEditBill(h) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(h.title, fontWeight = FontWeight.SemiBold)
                        Text("${h.date} · pagó ${h.payer}" + if (h.settled) " · saldada" else "", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(pesos(h.total), fontWeight = FontWeight.SemiBold)
                    Text("  ›", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is Payment -> Row(Modifier.fillMaxWidth().clickable { removePayment = h }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${h.from} le pagó a ${h.to}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Text("${h.date} · abono" + if (h.settled) " · saldado" else "", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(pesos(h.amount), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        AdBanner()
    }

    if (edit) GroupDialog(group, onDismiss = { edit = false }, onDelete = { Store.deleteGroup(group.id); edit = false }) { name, members ->
        Store.saveGroup(group.id, name, members)
        edit = false
    }
    payFrom?.let { from ->
        PaymentDialog(from, balances, onDismiss = { payFrom = null }) { to, amount ->
            Store.addPayment(group.id, from, to, amount)
            payFrom = null
        }
    }
    removePayment?.let { pay ->
        AlertDialog(
            onDismissRequest = { removePayment = null },
            title = { Text("¿Borrar este pago?") },
            text = { Text("${pay.from} le pagó ${pesos(pay.amount)} a ${pay.to}. Si lo borras, vuelve a quedar como deuda.") },
            confirmButton = { TextButton(onClick = { Store.deletePayment(pay.id); removePayment = null }) { Text("Borrar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { removePayment = null }) { Text("Cancelar") } },
        )
    }
    if (confirmSettle) AlertDialog(
        onDismissRequest = { confirmSettle = false },
        title = { Text("¿Ya todos pagaron?") },
        text = { Text("Los saldos de ${group.name} vuelven a cero. El historial se conserva.") },
        confirmButton = { TextButton(onClick = { Store.settleGroup(group.id); confirmSettle = false }) { Text("Sí, saldar") } },
        dismissButton = { TextButton(onClick = { confirmSettle = false }) { Text("Cancelar") } },
    )
}

/** Abre WhatsApp (o el menú de compartir) con el mensaje para cobrarle a `debtor`. */
private fun remind(context: android.content.Context, data: AppData, group: Group, debtor: String, owed: Long, balances: Map<String, Long>) {
    val bills = data.bills
        .filter { it.groupId == group.id && !it.settled && it.payer != debtor && (it.shares[debtor] ?: 0L) > 0 }
        .sortedBy { it.date }
        .map { Triple(it.title, it.date, it.shares.getValue(debtor)) }
    val paid = data.payments.filter { it.groupId == group.id && !it.settled && it.from == debtor }.sumOf { it.amount }
    val text = Reminder.text(debtor, owed, Ledger.suggestedPayee(balances, debtor), group.name, bills, paid, data.settings.payKey, ::pesos)
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(android.content.Intent.EXTRA_TEXT, text)
    }
    val whatsapp = android.content.Intent(send).setPackage("com.whatsapp")
    try {
        context.startActivity(whatsapp)
    } catch (e: android.content.ActivityNotFoundException) {
        context.startActivity(android.content.Intent.createChooser(send, "Cobrar a $debtor"))
    }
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
