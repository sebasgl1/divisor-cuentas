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
import io.github.sebasgl1.divisorcuentas.ads.Ads
import io.github.sebasgl1.divisorcuentas.core.AdPolicy
import io.github.sebasgl1.divisorcuentas.core.Ledger
import io.github.sebasgl1.divisorcuentas.core.Names
import io.github.sebasgl1.divisorcuentas.core.LedgerEvent
import io.github.sebasgl1.divisorcuentas.core.Reminder
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.sebasgl1.divisorcuentas.data.AppData
import io.github.sebasgl1.divisorcuentas.data.Payment
import io.github.sebasgl1.divisorcuentas.data.SavedBill
import io.github.sebasgl1.divisorcuentas.data.Group
import io.github.sebasgl1.divisorcuentas.data.Store
import io.github.sebasgl1.divisorcuentas.data.balances
import io.github.sebasgl1.divisorcuentas.data.payLines
import io.github.sebasgl1.divisorcuentas.data.sendQr
import io.github.sebasgl1.divisorcuentas.data.pesos
import io.github.sebasgl1.divisorcuentas.data.Lang
import io.github.sebasgl1.divisorcuentas.data.tr
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

const val PRIVACY_URL = "https://sebasgl1.github.io/divisor-cuentas/privacidad.html"
const val CONTACT_EMAIL = "cuadra.apps@gmail.com"
private const val HISTORY_PAGE = 30

@Composable
fun HomeScreen(data: AppData, onNewBill: (Group?) -> Unit, onOpenGroup: (String) -> Unit) {
    var newGroup by remember { mutableStateOf(false) }
    var pickMe by remember { mutableStateOf(false) }
    var adMessage by remember { mutableStateOf<String?>(null) }
    var backupMessage by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf<AppData?>(null) }
    val me = data.settings.me
    val names = data.groups.flatMap { it.members }.distinct()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Divisor de Cuentas", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(tr("Toma una foto a la cuenta, marca qué pidió cada uno y listo.", "Take a photo of the bill, mark what each person ordered, done."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        val notice by Store.notice.collectAsState()
        notice?.let { n ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Text(n, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 14.sp)
                    TextButton(onClick = { Store.dismissNotice() }) { Text(tr("Entendido", "Got it")) }
                }
            }
        }
        Button(onClick = { onNewBill(null) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(tr("Nueva cuenta", "New bill"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        // "Yo soy X": lo que te deben y lo que debes sumando todos los grupos.
        if (names.isNotEmpty()) {
            if (me.isNotBlank() && me in names) {
                val mine = data.groups.mapNotNull { g -> data.balances(g.id)[me] }
                val owedToMe = mine.filter { it > 0 }.sum()
                val iOwe = -mine.filter { it < 0 }.sum()
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Yo soy $me", "I am $me"), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.weight(1f))
                            TextButton(onClick = { pickMe = true }) { Text(tr("Cambiar", "Change")) }
                        }
                        if (owedToMe == 0L && iOwe == 0L) {
                            Text(tr("Estás al día en todos tus grupos.", "You are settled up in all your groups."), color = MaterialTheme.colorScheme.onSecondaryContainer)
                        } else {
                            Row {
                                Text(tr("Te deben", "You are owed"), modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text(pesos(owedToMe), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                            Row {
                                Text(tr("Debes", "You owe"), modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text(pesos(iOwe), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                }
            } else {
                TextButton(onClick = { pickMe = true }) { Text(tr("¿Quién eres tú? Elige tu nombre para ver tus totales", "Who are you? Pick your name to see your totals")) }
            }
        }

        Label(tr("Tus grupos", "Your groups"))
        if (data.groups.isEmpty()) {
            Text(
                tr("Guarda a los amigos con los que sales seguido para dividir más rápido y llevar quién le debe a quién.", "Save the friends you go out with often to split faster and track who owes whom."),
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        data.groups.forEach { g ->
            val groupBalances = data.balances(g.id)
            val pending = groupBalances.values.filter { it > 0 }.sum()
            val myBalance = if (me.isNotBlank()) groupBalances[me] else null
            Card(
                modifier = Modifier.fillMaxWidth().clickable(onClickLabel = tr("Abrir el grupo", "Open the group")) { onOpenGroup(g.id) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(g.members.joinToString(", "), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        when {
                            myBalance != null && myBalance > 0 -> tr("Te deben ${pesos(myBalance)}", "You are owed ${pesos(myBalance)}")
                            myBalance != null && myBalance < 0 -> tr("Debes ${pesos(-myBalance)}", "You owe ${pesos(-myBalance)}")
                            pending > 0 -> tr("Pendiente ${pesos(pending)}", "Pending ${pesos(pending)}")
                            else -> tr("Al día", "Settled up")
                        },
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = when {
                            myBalance != null && myBalance > 0 -> MaterialTheme.colorScheme.primary
                            myBalance != null && myBalance < 0 -> MaterialTheme.colorScheme.error
                            pending > 0 -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.primary
                        },
                    )
                }
            }
        }
        OutlinedButton(onClick = { newGroup = true }, modifier = Modifier.fillMaxWidth()) { Text(tr("Crear grupo", "Create group")) }

        PaySection(data)

        Label(tr("Anuncios", "Ads"))
        val context = LocalContext.current
        val pausedUntil = data.settings.noAdsUntil
        if (AdPolicy.adsPaused(System.currentTimeMillis(), pausedUntil)) {
            val hour = java.time.Instant.ofEpochMilli(pausedUntil).atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("EEE h:mm a", Lang.locale))
            Text(tr("Sin anuncios hasta el $hour", "No ads until $hour"), fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
        } else {
            Row(
                Modifier.fillMaxWidth().clickable {
                    adMessage = null
                    (context as? android.app.Activity)?.let { act ->
                        // Las 24 horas sin anuncios solo se dan si de verdad se vio el video.
                        Ads.showRewarded(
                            act,
                            onUnavailable = { adMessage = tr("No hay video disponible en este momento. Intenta más tarde.", "No video is available right now. Try again later.") },
                        ) { Store.pauseAds(AdPolicy.NO_ADS_REWARD) }
                    }
                }.padding(vertical = 4.dp),
            ) {
                Text(tr("Mira un video y quita los anuncios por 24 horas", "Watch a video and remove ads for 24 hours"), fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(tr("Ver", "Watch"), color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
            }
        }
        adMessage?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (Ads.privacyOptionsRequired) {
            TextButton(onClick = { (context as? android.app.Activity)?.let { Ads.showPrivacyOptions(it) } }) { Text(tr("Privacidad de los anuncios", "Ad privacy")) }
        }

        // Copia de seguridad: un archivo con todo, para pasarlo a otro teléfono o guardarlo.
        Label(tr("Copia de seguridad", "Backup"))
        val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) {
                val ok = try {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(Store.exportJson().toByteArray()) } != null
                } catch (e: Exception) { false }
                backupMessage = if (ok) tr("Copia guardada. Guárdala en Drive o envíatela para no perderla.", "Backup saved. Keep it in Drive or send it to yourself so you do not lose it.")
                else tr("No pude guardar la copia.", "I could not save the backup.")
            }
        }
        val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val text = try {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                } catch (e: Exception) { null }
                val parsed = text?.let { Store.parseBackup(it) }
                if (parsed == null) backupMessage = tr("Ese archivo no es una copia de Divisor de Cuentas.", "That file is not a Divisor de Cuentas backup.")
                else importing = parsed
            }
        }
        Text(
            tr("Guarda todos tus grupos, cuentas y pagos en un archivo, o recupéralos en otro teléfono.", "Save all your groups, bills and payments to a file, or restore them on another phone."),
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { backupMessage = null; exporter.launch("divisor-cuentas-${java.time.LocalDate.now()}.json") }, modifier = Modifier.weight(1f)) {
                Text(tr("Guardar copia", "Save backup"))
            }
            OutlinedButton(onClick = { backupMessage = null; importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }, modifier = Modifier.weight(1f)) {
                Text(tr("Recuperar copia", "Restore backup"))
            }
        }
        backupMessage?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }

        Label("Idioma · Language")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !Lang.en, onClick = { Store.setLang("es") }, label = { Text("Español") })
            FilterChip(selected = Lang.en, onClick = { Store.setLang("en") }, label = { Text("English") })
        }
        TextButton(onClick = {
            try {
                context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(PRIVACY_URL)))
            } catch (e: Exception) { }
        }) { Text(tr("Política de privacidad", "Privacy policy")) }
        // Contacto: abre el correo con el asunto y la versión ya escritos (ayuda a responder).
        TextButton(onClick = {
            val version = try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" } catch (e: Exception) { "" }
            val mail = android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:$CONTACT_EMAIL"))
                .putExtra(android.content.Intent.EXTRA_SUBJECT, "Divisor de Cuentas $version")
                .putExtra(android.content.Intent.EXTRA_TEXT, "\n\n—\nDivisor de Cuentas $version · Android ${android.os.Build.VERSION.RELEASE}")
            try { context.startActivity(mail) } catch (e: Exception) { }
        }) { Text(tr("Escríbenos: $CONTACT_EMAIL", "Write to us: $CONTACT_EMAIL")) }
    }

    if (pickMe) AlertDialog(
        onDismissRequest = { pickMe = false },
        title = { Text(tr("¿Quién eres tú?", "Who are you?")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(tr("Con tu nombre, la app te muestra cuánto te deben y cuánto debes en total.", "With your name, the app shows how much you are owed and how much you owe in total."), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                names.forEach { n ->
                    TextButton(onClick = { Store.setMe(n); pickMe = false }) {
                        Text(n, fontWeight = if (n == me) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { pickMe = false }) { Text(tr("Cerrar", "Close")) } },
        dismissButton = { if (me.isNotBlank()) TextButton(onClick = { Store.setMe(""); pickMe = false }) { Text(tr("Ninguno", "None")) } },
    )
    importing?.let { backup ->
        AlertDialog(
            onDismissRequest = { importing = null },
            title = { Text(tr("¿Recuperar esta copia?", "Restore this backup?")) },
            text = {
                Text(
                    tr(
                        "La copia trae ${backup.groups.size} grupos, ${backup.bills.size} cuentas y ${backup.payments.size} pagos o préstamos.\n\n" +
                            "Reemplaza todo lo que hay ahora en este teléfono (${data.groups.size} grupos, ${data.bills.size} cuentas). El código QR no viene en la copia.",
                        "The backup has ${backup.groups.size} groups, ${backup.bills.size} bills and ${backup.payments.size} payments or loans.\n\n" +
                            "It replaces everything on this phone now (${data.groups.size} groups, ${data.bills.size} bills). The QR code is not part of the backup.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Store.importData(backup)
                    importing = null
                    backupMessage = tr("Copia recuperada.", "Backup restored.")
                }) { Text(tr("Sí, reemplazar", "Yes, replace"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { importing = null }) { Text(tr("Cancelar", "Cancel")) } },
        )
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
    var renaming by remember { mutableStateOf<String?>(null) }    // persona a la que se le cambia el nombre
    var shown by remember(groupId) { mutableStateOf(HISTORY_PAGE) }
    var askSame by remember { mutableStateOf<Triple<String, List<String>, Pair<String, String>>?>(null) } // ¿es la misma persona con otro nombre?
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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(tr("‹  Grupos", "‹  Groups")) }
            Text("", modifier = Modifier.weight(1f))
            TextButton(onClick = { edit = true }) { Text(tr("Editar", "Edit")) }
        }
        Text(group.name, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Button(onClick = { onNewBill(group) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(tr("Nueva cuenta con este grupo", "New bill with this group"), fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            onClick = { editMove = Payment("", group.id, "", "", 0, "", kind = Payment.KIND_LOAN) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(tr("Anotar préstamo", "Record a loan")) }

        Label(tr("Saldos pendientes", "Pending balances"))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                balances.forEach { (p, v) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Tocar el nombre muestra solo los movimientos de esa persona.
                        Column(Modifier.weight(1f).clickable(onClickLabel = if (person == p) tr("Ver todo el historial", "See all history") else tr("Ver solo su historial", "See only their history")) { person = if (person == p) null else p }) {
                            Text(p, fontWeight = FontWeight.SemiBold, color = if (person == p) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            Text(
                                when {
                                    v > 0 -> tr("Le deben ${pesos(v)}", "Is owed ${pesos(v)}")
                                    v < 0 -> tr("Debe ${pesos(-v)}", "Owes ${pesos(-v)}")
                                    else -> tr("Al día", "Settled up")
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
                            TextButton(onClick = { payFrom = p }) { Text(tr("Pagó", "Paid")) }
                            TextButton(onClick = { remind(context, data, group, p, -v, balances) }) { Text(tr("Cobrar", "Remind")) }
                        }
                    }
                }
                if (balances.values.any { it != 0L }) {
                    TextButton(onClick = { confirmSettle = true }) { Text(tr("Ya todos pagaron", "Everyone has paid")) }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Label(if (person != null) tr("Historial de $person", "History of $person") else tr("Historial", "History")) }
            if (person != null) {
                TextButton(onClick = { renaming = person }) { Text(tr("Cambiar nombre", "Rename")) }
                TextButton(onClick = { person = null }) { Text(tr("Ver todo", "See all")) }
            }
        }
        if (person == null && history.isNotEmpty()) {
            Text(tr("Toca un nombre en los saldos para ver solo su historial o cambiarle el nombre.", "Tap a name in the balances to see only their history or rename them."), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (history.isEmpty()) Text(tr("Aún no hay movimientos.", "No entries yet."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        // Historial largo: se muestran los 30 más recientes y el resto con "Ver más" (la pantalla no carga todo de una).
        history.take(shown).forEach { h ->
            when (h) {
                is SavedBill -> Row(Modifier.fillMaxWidth().clickable(onClickLabel = tr("Abrir la cuenta", "Open the bill")) { onEditBill(h) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(h.title, fontWeight = FontWeight.SemiBold)
                        val mine = person?.let { p -> h.shares[p]?.takeIf { it > 0 }?.let { tr(" · parte de $p ${pesos(it)}", " · share of $p ${pesos(it)}") } } ?: ""
                        Text("${showDate(h.date)} · " + tr("pagó", "paid by") + " ${h.payer}$mine", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (h.pending) Text(tr("Sin terminar: aún no cuenta en los saldos. Toca para completarla.", "Unfinished: not counted in the balances yet. Tap to complete it."), fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                    }
                    Text(pesos(h.total), fontWeight = FontWeight.SemiBold)
                    Text("  ›", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics { })
                }
                is Payment -> {
                    val loan = h.kind == Payment.KIND_LOAN
                    val color = if (loan) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    Row(Modifier.fillMaxWidth().clickable(onClickLabel = tr("Editar", "Edit")) { editMove = h }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (loan) tr("${h.from} le prestó a ${h.to}", "${h.from} lent to ${h.to}") else tr("${h.from} le pagó a ${h.to}", "${h.from} paid ${h.to}"), fontWeight = FontWeight.SemiBold, color = color)
                            val tag = when (h.kind) {
                                Payment.KIND_LOAN -> tr("préstamo", "loan")
                                Payment.KIND_SETTLE -> tr("quedaron al día", "settled up")
                                else -> tr("abono", "payment")
                            }
                            Text(
                                listOf(showDate(h.date), tag, h.note).filter { it.isNotBlank() }.joinToString(" · "),
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(pesos(h.amount), fontWeight = FontWeight.SemiBold, color = color)
                        Text("  ›", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics { })
                    }
                }
            }
        }
        if (history.size > shown) {
            OutlinedButton(onClick = { shown += HISTORY_PAGE }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Ver más (${history.size - shown})", "See more (${history.size - shown})"))
            }
        }
    }

    // Guarda los cambios del grupo; si se quita a alguien con saldo o con movimientos, se pide confirmación.
    fun applyMembers(name: String, members: List<String>) {
        val removed = group.members.filter { it !in members }.filter { m ->
            (balances[m] ?: 0L) != 0L || bills.any { it.payer == m || m in it.shares } || moves.any { it.from == m || it.to == m }
        }
        if (removed.isEmpty()) Store.saveGroup(group.id, name, members) else pendingMembers = name to members
    }
    if (edit) GroupDialog(group, onDismiss = { edit = false }, onDelete = { edit = false; deleteGroup = true }) { name, members ->
        // Un nombre que sale y otro que entra: puede ser la misma persona con el nombre corregido.
        val gone = group.members.filter { it !in members }
        val added = members.filter { it !in group.members }
        if (gone.size == 1 && added.size == 1 && added[0] !in balances.keys) askSame = Triple(name, members, gone[0] to added[0])
        else applyMembers(name, members)
        edit = false
    }
    askSame?.let { (name, members, change) ->
        AlertDialog(
            onDismissRequest = { askSame = null },
            title = { Text(tr("¿${change.second} es ${change.first}?", "Is ${change.second} the same as ${change.first}?")) },
            text = {
                Text(
                    tr(
                        "Si es la misma persona con el nombre corregido, conserva sus cuentas, pagos y saldo. Si es otra persona, ${change.first} sale del grupo y ${change.second} entra sin historial.",
                        "If it is the same person with the name fixed, they keep their bills, payments and balance. If it is someone else, ${change.first} leaves the group and ${change.second} joins with no history.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Store.renamePerson(group.id, change.first, change.second)
                    Store.saveGroup(group.id, name, members)
                    if (person == change.first) person = change.second
                    askSame = null
                }) { Text(tr("Es la misma persona", "Same person")) }
            },
            dismissButton = { TextButton(onClick = { applyMembers(name, members); askSame = null }) { Text(tr("Son distintas", "Different people")) } },
        )
    }
    renaming?.let { old ->
        val taken = (group.members + balances.keys).toSet()
        var typed by remember(old) { mutableStateOf(old) }
        val clean = typed.trim()
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(tr("Cambiar el nombre de $old", "Rename $old")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = typed, onValueChange = { typed = it.take(40) }, label = { Text(tr("Nombre nuevo", "New name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text(
                        if (clean != old && Names.taken(clean, taken - old)) tr("Ya hay alguien con ese nombre en el grupo.", "Someone in the group already has that name.")
                        else tr("Sus cuentas, pagos y saldo se conservan con el nombre nuevo.", "Their bills, payments and balance are kept under the new name."),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = clean.isNotEmpty() && clean != old && !Names.taken(clean, taken - old), onClick = {
                    Store.renamePerson(group.id, old, clean)
                    if (person == old) person = clean
                    renaming = null
                }) { Text(tr("Guardar", "Save")) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(tr("Cancelar", "Cancel")) } },
        )
    }
    pendingMembers?.let { (name, members) ->
        val removed = group.members.filter { it !in members }.filter { m ->
            (balances[m] ?: 0L) != 0L || bills.any { it.payer == m || m in it.shares } || moves.any { it.from == m || it.to == m }
        }
        AlertDialog(
            onDismissRequest = { pendingMembers = null },
            title = { Text(tr("¿Quitar a ${removed.joinToString(", ")}?", "Remove ${removed.joinToString(", ")}?")) },
            text = {
                Text(
                    removed.joinToString("\n") { m ->
                        val v = balances[m] ?: 0L
                        when {
                            v > 0 -> tr("$m: le deben ${pesos(v)}", "$m: is owed ${pesos(v)}")
                            v < 0 -> tr("$m: debe ${pesos(-v)}", "$m: owes ${pesos(-v)}")
                            else -> tr("$m: al día, con movimientos en el historial", "$m: settled up, with entries in the history")
                        }
                    } + tr("\n\nSus cuentas y pagos se conservan en el historial y su saldo sigue apareciendo hasta quedar al día.", "\n\nTheir bills and payments stay in the history and their balance keeps showing until settled."),
                )
            },
            confirmButton = { TextButton(onClick = { Store.saveGroup(group.id, name, members); pendingMembers = null }) { Text(tr("Sí, quitar", "Yes, remove"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { pendingMembers = null }) { Text(tr("Cancelar", "Cancel")) } },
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
        val what = if (pay.kind == Payment.KIND_LOAN) tr("${pay.from} le prestó ${pesos(pay.amount)} a ${pay.to}.", "${pay.from} lent ${pesos(pay.amount)} to ${pay.to}.") else tr("${pay.from} le pagó ${pesos(pay.amount)} a ${pay.to}.", "${pay.from} paid ${pesos(pay.amount)} to ${pay.to}.")
        AlertDialog(
            onDismissRequest = { removePayment = null },
            title = { Text(if (pay.kind == Payment.KIND_LOAN) tr("¿Borrar este préstamo?", "Delete this loan?") else tr("¿Borrar este pago?", "Delete this payment?")) },
            text = { Text(tr("$what Los saldos se recalculan como si no hubiera pasado.", "$what Balances are recalculated as if it never happened.")) },
            confirmButton = { TextButton(onClick = { Store.deletePayment(pay.id); removePayment = null }) { Text(tr("Borrar", "Delete"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { removePayment = null }) { Text(tr("Cancelar", "Cancel")) } },
        )
    }
    if (confirmSettle) AlertDialog(
        onDismissRequest = { confirmSettle = false },
        title = { Text(tr("¿Ya todos pagaron?", "Has everyone paid?")) },
        text = { Text(tr("Se anotan los pagos que dejan a todos al día. Quedan en el historial: si fue un error, los puedes editar o borrar.", "The payments that settle everyone are recorded. They stay in the history: if it was a mistake, you can edit or delete them.")) },
        confirmButton = { TextButton(onClick = { Store.settleGroup(group.id); confirmSettle = false }) { Text(tr("Sí, todos al día", "Yes, all settled")) } },
        dismissButton = { TextButton(onClick = { confirmSettle = false }) { Text(tr("Cancelar", "Cancel")) } },
    )
}

/** Abre WhatsApp (o el menú de compartir) con el mensaje para cobrarle a `debtor`: solo lo que explica su deuda de hoy. */
private fun remind(context: android.content.Context, data: AppData, group: Group, debtor: String, owed: Long, balances: Map<String, Long>) {
    fun day(iso: String) = showDate(iso)
    // (fecha, momento de guardado, evento)
    val events = ArrayList<Triple<String, Long, LedgerEvent>>()
    data.bills.filter { it.groupId == group.id && !it.settled && !it.pending }.forEach { b ->
        val delta = (if (b.payer == debtor) b.total else 0L) - (b.shares[debtor] ?: 0L)
        if (delta != 0L) events += Triple(b.date, b.created, LedgerEvent(if (delta < 0) b.title else tr("Pagaste ${b.title}", "You paid ${b.title}"), day(b.date), delta))
    }
    data.payments.filter { it.groupId == group.id && !it.settled && it.from != it.to }.forEach { m ->
        val loan = m.kind == Payment.KIND_LOAN
        val note = if (m.note.isNotBlank()) ": ${m.note}" else ""
        when (debtor) {
            m.from -> events += Triple(m.date, m.created, LedgerEvent(if (loan) tr("Le prestaste a ${m.to}$note", "You lent to ${m.to}$note") else tr("Abono$note", "Payment$note"), day(m.date), m.amount))
            m.to -> events += Triple(m.date, m.created, LedgerEvent(if (loan) tr("Préstamo de ${m.from}$note", "Loan from ${m.from}$note") else tr("Pago de ${m.from}$note", "Payment from ${m.from}$note"), day(m.date), -m.amount))
        }
    }
    val lines = Reminder.pending(events.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }, tr("Saldo a favor", "Credit"))
    // A quién le paga y cuánto: si le debe a varios, se reparte como en "Ya todos pagaron".
    val split = Ledger.settleUp(balances).filter { it.from == debtor }.map { it.to to it.amount }
    // Tus medios de pago solo van si la plata es para ti ("Yo soy X"); si no sabes quién eres, van como antes.
    val mine = sendsMyPayment(data, group, split.map { it.first }.ifEmpty { listOfNotNull(Ledger.suggestedPayee(balances, debtor)) })
    val payLines = if (mine) data.payLines() else emptyList()
    val qr = mine && data.sendQr()
    val text = Reminder.text(debtor, owed, Ledger.suggestedPayee(balances, debtor), group.name, lines, payLines, qr, ::pesos, Lang.en, split)
    sendMessage(context, text, tr("Cobrar a $debtor", "Remind $debtor"), qr)
}

/**
 * ¿Van tus medios de pago en el mensaje? Solo si quien recibe la plata eres tú. Si no elegiste "Yo soy X"
 * (o no estás en el grupo), la app no sabe quién eres y los manda como siempre.
 */
fun sendsMyPayment(data: AppData, group: Group?, receivers: List<String>): Boolean {
    val me = data.settings.me
    if (me.isBlank()) return true
    if (group != null && me !in group.members && receivers.none { it == me }) return true
    return me in receivers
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
                    move.id.isEmpty() -> tr("Anotar préstamo", "Record a loan")
                    loan -> tr("Editar préstamo", "Edit loan")
                    else -> tr("Editar pago", "Edit payment")
                },
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (loan) tr("¿Quién prestó?", "Who lent?") else tr("¿Quién pagó?", "Who paid?"), fontSize = 14.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    members.forEach { m -> FilterChip(selected = from == m, onClick = { from = m; if (to == m) to = "" }, label = { Text(m) }) }
                }
                Text(if (loan) tr("¿A quién le prestó?", "Lent to whom?") else tr("¿A quién le pagó?", "Paid to whom?"), fontSize = 14.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    members.filter { it != from }.forEach { m -> FilterChip(selected = to == m, onClick = { to = m }, label = { Text(m) }) }
                }
                MoneyField(tr("Cuánto", "How much"), amount) { amount = it }
                OutlinedTextField(
                    value = note, onValueChange = { note = it.take(60) },
                    label = { Text(tr("Nota (opcional): taxi, mercado…", "Note (optional): taxi, groceries…")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                onDelete?.let { TextButton(onClick = it) { Text(if (loan) tr("Borrar préstamo", "Delete loan") else tr("Borrar pago", "Delete payment"), color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = {
            TextButton(enabled = from.isNotEmpty() && to.isNotEmpty() && from != to && amount > 0, onClick = { onSave(from, to, amount, note) }) { Text(tr("Guardar", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel")) } },
    )
}

/** Borrar un grupo con cuentas pide escribir su nombre: así no se pierde por un toque. */
@Composable
private fun DeleteGroupDialog(group: Group, entries: Int, pending: Long, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    val needsTyping = entries > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("¿Borrar ${group.name}?", "Delete ${group.name}?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (needsTyping) tr(
                        "Se borran sus $entries movimientos (cuentas, pagos y préstamos)" + (if (pending > 0) " y ${pesos(pending)} pendientes por cobrar" else "") + ". No se puede deshacer.",
                        "Its $entries entries (bills, payments and loans)" + (if (pending > 0) " and ${pesos(pending)} still to collect" else "") + " will be deleted. This cannot be undone.",
                    )
                    else tr("El grupo no tiene cuentas guardadas.", "The group has no saved bills."),
                )
                if (needsTyping) OutlinedTextField(
                    value = typed, onValueChange = { typed = it },
                    label = { Text(tr("Escribe \"${group.name}\" para confirmar", "Type \"${group.name}\" to confirm")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !needsTyping || typed.trim().equals(group.name.trim(), ignoreCase = true), onClick = onConfirm) {
                Text(tr("Borrar grupo", "Delete group"), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel")) } },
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
        title = { Text(tr("Pago de $from", "Payment from $from")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("Debe ${pesos(debt)} en total.", "Owes ${pesos(debt)} in total."), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (creditors.size > 1) {
                    Text(tr("¿A quién le pagó?", "Paid to whom?"), fontSize = 14.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        creditors.forEach { c -> FilterChip(selected = to == c, onClick = { to = c }, label = { Text(c) }) }
                    }
                } else {
                    Text(tr("Le pagó a $to", "Paid to $to"), fontSize = 14.sp)
                }
                MoneyField(
                    tr("Cuánto pagó", "How much they paid"), amount,
                    supporting = when {
                        amount in 1 until suggested -> tr("Abono parcial: le quedan ${pesos(debt - amount)}", "Partial payment: ${pesos(debt - amount)} still owed")
                        // Pagar de más invierte la deuda: se avisa para que no pase por un error al escribir.
                        amount > debt && debt > 0 -> tr(
                            "Es ${pesos(amount - debt)} más de lo que debe: $from quedaría con ${pesos(amount - debt)} a favor. Revisa el valor.",
                            "That is ${pesos(amount - debt)} more than they owe: $from would end up ${pesos(amount - debt)} in credit. Check the amount.",
                        )
                        else -> null
                    },
                ) { amount = it }
            }
        },
        confirmButton = { TextButton(enabled = to.isNotEmpty() && amount > 0, onClick = { onSave(to, amount) }) { Text(tr("Registrar pago", "Record payment")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel")) } },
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
    // "Ana" y "ana" (o "Ána") son la misma persona: se deja una sola.
    val list = Names.distinct(members.split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() })
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (group == null) tr("Nuevo grupo", "New group") else tr("Editar grupo", "Edit group")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(tr("Nombre: Amigos del colegio, Oficina…", "Name: School friends, Office…")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = members, onValueChange = { members = it }, label = { Text(tr("Personas, separadas por coma", "People, separated by commas")) }, modifier = Modifier.fillMaxWidth())
                Text(tr("${list.size} personas", "${list.size} people"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                onDelete?.let { TextButton(onClick = it) { Text(tr("Eliminar grupo", "Delete group"), color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && list.size >= 2, onClick = { onSave(name.trim(), list) }) { Text(tr("Guardar", "Save")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel")) } },
    )
}
