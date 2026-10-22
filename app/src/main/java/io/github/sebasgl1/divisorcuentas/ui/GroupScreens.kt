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
import io.github.sebasgl1.divisorcuentas.data.AppData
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
fun GroupScreen(data: AppData, groupId: String, onBack: () -> Unit, onNewBill: (Group) -> Unit) {
    val group = data.groups.firstOrNull { it.id == groupId }
    var edit by remember { mutableStateOf(false) }
    var confirmSettle by remember { mutableStateOf(false) }
    if (group == null) { onBackSafe(onBack); return }
    val balances = data.balances(groupId)
    val bills = data.bills.filter { it.groupId == groupId }.sortedByDescending { it.date }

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
                    Row {
                        Text(p, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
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
                        )
                    }
                }
                if (balances.values.any { it != 0L }) {
                    TextButton(onClick = { confirmSettle = true }) { Text("Ya todos pagaron") }
                }
            }
        }

        Label("Historial")
        if (bills.isEmpty()) Text("Aún no hay cuentas guardadas en este grupo.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        bills.forEach { b ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(b.title, fontWeight = FontWeight.SemiBold)
                    Text("${b.date} · pagó ${b.payer}" + if (b.settled) " · saldada" else "", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(pesos(b.total), fontWeight = FontWeight.SemiBold)
            }
        }
        AdBanner()
    }

    if (edit) GroupDialog(group, onDismiss = { edit = false }, onDelete = { Store.deleteGroup(group.id); edit = false }) { name, members ->
        Store.saveGroup(group.id, name, members)
        edit = false
    }
    if (confirmSettle) AlertDialog(
        onDismissRequest = { confirmSettle = false },
        title = { Text("¿Ya todos pagaron?") },
        text = { Text("Los saldos de ${group.name} vuelven a cero. El historial se conserva.") },
        confirmButton = { TextButton(onClick = { Store.settleGroup(group.id); confirmSettle = false }) { Text("Sí, saldar") } },
        dismissButton = { TextButton(onClick = { confirmSettle = false }) { Text("Cancelar") } },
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
