package io.github.sebasgl1.divisorcuentas.ui

import io.github.sebasgl1.divisorcuentas.data.Lang
import io.github.sebasgl1.divisorcuentas.data.tr
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sebasgl1.divisorcuentas.core.PayFormat
import io.github.sebasgl1.divisorcuentas.data.AppData
import io.github.sebasgl1.divisorcuentas.data.PayMethod
import io.github.sebasgl1.divisorcuentas.data.QR_ID
import io.github.sebasgl1.divisorcuentas.data.SHARE_CHOOSE
import io.github.sebasgl1.divisorcuentas.data.SHARE_WHATSAPP
import io.github.sebasgl1.divisorcuentas.data.Store
import io.github.sebasgl1.divisorcuentas.data.selectedPay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Manda el texto por WhatsApp (o el menú de compartir si no está o si la persona prefiere elegir la app),
 * con el código QR si se pide.
 */
fun sendMessage(context: Context, text: String, title: String, withQr: Boolean) {
    val send = Intent(Intent.ACTION_SEND).apply {
        putExtra(Intent.EXTRA_TEXT, text)
        if (withQr && Store.qrPath(context).exists()) {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, Store.qrUri(context))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            type = "text/plain"
        }
    }
    val chooser = Intent.createChooser(send, title)
    if (Store.data.value.settings.shareVia != SHARE_WHATSAPP) { context.startActivity(chooser); return }
    try {
        context.startActivity(Intent(send).setPackage("com.whatsapp"))
    } catch (e: ActivityNotFoundException) {
        context.startActivity(chooser)
    }
}

/** Mandar los mensajes directo por WhatsApp o elegir la app cada vez (WhatsApp Business, Telegram, SMS…). Se recuerda. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareViaChips(data: AppData) {
    val via = data.settings.shareVia
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FilterChip(selected = via == SHARE_WHATSAPP, onClick = { Store.setShareVia(SHARE_WHATSAPP) }, label = { Text("WhatsApp") })
        FilterChip(selected = via != SHARE_WHATSAPP, onClick = { Store.setShareVia(SHARE_CHOOSE) }, label = { Text(tr("Elegir app cada vez", "Choose app each time")) })
    }
}

/** tr("Para cobrar", "To get paid") en la pantalla principal: medios de pago guardados y el código QR. */
@Composable
fun PaySection(data: AppData) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf<PayMethod?>(null) }
    var confirmQr by remember { mutableStateOf(false) }
    var qrError by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) qrError = !Store.setQr(context, uri)
    }

    Label(tr("Para cobrar", "To get paid"))
    if (data.settings.payMethods.isEmpty()) {
        Text(tr("Guarda tus cuentas, llave Bre-B o Nequi para mandarlas al compartir.", "Save your accounts, Bre-B key or Nequi to send them when sharing."), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    data.settings.payMethods.forEach { m ->
        Row(Modifier.fillMaxWidth().clickable { editing = m }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(m.line(), fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(tr("Editar", "Edit"), color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
        }
    }
    OutlinedButton(onClick = { editing = PayMethod("", PayFormat.ACCOUNT) }, modifier = Modifier.fillMaxWidth()) { Text(tr("+ Agregar medio de pago", "+ Add payment method")) }

    if (data.settings.hasQr) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QrThumb(data.settings.qrVersion, 96)
            Column {
                Text(tr("Código QR para cobrar", "QR code to get paid"), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                TextButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(tr("Cambiar", "Change")) }
                TextButton(onClick = { confirmQr = true }) { Text(tr("Quitar", "Remove"), color = MaterialTheme.colorScheme.error) }
            }
        }
    } else {
        OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
            Text(tr("+ Agregar código QR (imagen)", "+ Add QR code (image)"))
        }
    }
    if (qrError) Text(tr("No pude guardar esa imagen. Prueba con otra.", "I could not save that image. Try another one."), fontSize = 13.sp, color = MaterialTheme.colorScheme.error)

    Label(tr("Enviar mensajes por", "Send messages with"))
    ShareViaChips(data)

    editing?.let { m ->
        PayMethodDialog(m, onDismiss = { editing = null }, onDelete = if (m.id.isNotEmpty()) ({ Store.deletePayMethod(m.id); editing = null }) else null) {
            Store.savePayMethod(it.copy(id = m.id.ifEmpty { UUID.randomUUID().toString() }))
            editing = null
        }
    }
    if (confirmQr) AlertDialog(
        onDismissRequest = { confirmQr = false },
        title = { Text(tr("¿Quitar el código QR?", "Remove the QR code?")) },
        text = { Text(tr("Se borra de la app. Lo puedes volver a agregar cuando quieras.", "It is deleted from the app. You can add it again anytime.")) },
        confirmButton = { TextButton(onClick = { Store.removeQr(context); confirmQr = false }) { Text(tr("Quitar", "Remove"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmQr = false }) { Text(tr("Cancelar", "Cancel")) } },
    )
}

/** Elegir qué medios de pago se mandan (en la cuenta). La elección se recuerda para la próxima. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PayChips(data: AppData) {
    val methods = data.settings.payMethods
    if (methods.isEmpty() && !data.settings.hasQr) {
        Text(tr("Agrega tus medios de pago en la pantalla principal, en \"Para cobrar\".", "Add your payment methods on the main screen, under \"To get paid\"."), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val sel = data.selectedPay()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        methods.forEach { m ->
            FilterChip(selected = m.id in sel, onClick = { Store.togglePay(m.id) }, label = { Text(shortName(m)) })
        }
        if (data.settings.hasQr) FilterChip(selected = QR_ID in sel, onClick = { Store.togglePay(QR_ID) }, label = { Text(tr("Código QR", "QR code")) })
    }
}

private fun shortName(m: PayMethod): String = when (m.kind) {
    PayFormat.ACCOUNT -> listOf(m.bank, if (Lang.en && m.accountType.isNotBlank()) (if (m.accountType == "Corriente") "Checking" else "Savings") else m.accountType).filter { it.isNotBlank() }.joinToString(" ").ifBlank { tr("Cuenta", "Account") }
    PayFormat.KEY -> tr("Llave Bre-B", "Bre-B key")
    PayFormat.NEQUI -> "Nequi"
    PayFormat.DAVIPLATA -> "Daviplata"
    else -> m.bank.ifBlank { tr("Otro", "Other") }
}

@Composable
private fun QrThumb(version: Int, sizeDp: Int) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, version) {
        value = withContext(Dispatchers.IO) {
            val f = Store.qrPath(context)
            if (!f.exists()) null else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.path, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 600 || bounds.outHeight / sample > 600) sample *= 2
                BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }
    }
    bitmap?.let {
        Image(it.asImageBitmap(), contentDescription = tr("Código QR", "QR code"), contentScale = ContentScale.Crop,
            modifier = Modifier.size(sizeDp.dp).clip(RoundedCornerShape(8.dp)))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PayMethodDialog(initial: PayMethod, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (PayMethod) -> Unit) {
    var kind by remember { mutableStateOf(initial.kind) }
    var bank by remember { mutableStateOf(initial.bank) }
    var type by remember { mutableStateOf(initial.accountType.ifBlank { "Ahorros" }) }
    var number by remember { mutableStateOf(initial.number) }
    var holder by remember { mutableStateOf(initial.holder) }
    var askDelete by remember { mutableStateOf(false) }
    val isAccount = kind == PayFormat.ACCOUNT
    val valid = number.isNotBlank() && (!isAccount || bank.isNotBlank())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isEmpty()) tr("Nuevo medio de pago", "New payment method") else tr("Editar medio de pago", "Edit payment method")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PayFormat.kinds.forEach { (k, label) ->
                        val shown = when (k) {
                            PayFormat.ACCOUNT -> tr(label, "Bank account")
                            PayFormat.KEY -> tr(label, "Bre-B key")
                            PayFormat.OTHER -> tr(label, "Other")
                            else -> label
                        }
                        FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(shown) })
                    }
                }
                if (isAccount) {
                    OutlinedTextField(value = bank, onValueChange = { bank = it }, label = { Text(tr("Banco", "Bank")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        PayFormat.banks.forEach { b -> FilterChip(selected = bank == b, onClick = { bank = b }, label = { Text(b, fontSize = 12.sp) }) }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Ahorros", "Corriente").forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(if (t == "Ahorros") tr(t, "Savings") else tr(t, "Checking")) })
                        }
                    }
                } else if (kind == PayFormat.OTHER) {
                    OutlinedTextField(value = bank, onValueChange = { bank = it }, label = { Text(tr("Nombre: Movii, PayPal…", "Name: Movii, PayPal…")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(
                    value = number, onValueChange = { number = it.take(40) },
                    label = {
                        Text(
                            when (kind) {
                                PayFormat.ACCOUNT -> tr("Número de cuenta", "Account number")
                                PayFormat.KEY -> tr("Llave (celular, cédula, correo o @alias)", "Key (phone, ID, email or @alias)")
                                PayFormat.NEQUI, PayFormat.DAVIPLATA -> tr("Número de celular", "Phone number")
                                else -> tr("Número o usuario", "Number or username")
                            },
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = if (kind == PayFormat.KEY || kind == PayFormat.OTHER) KeyboardType.Text else KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(value = holder, onValueChange = { holder = it.take(40) }, label = { Text(tr("A nombre de (opcional)", "Account holder (optional)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(PayFormat.line(kind, bank, if (isAccount) type else "", number, holder, Lang.en).ifBlank { " " }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                onDelete?.let { del ->
                    TextButton(onClick = { if (askDelete) del() else askDelete = true }) {
                        Text(if (askDelete) tr("Toca otra vez para eliminar", "Tap again to delete") else tr("Eliminar", "Delete"), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onSave(PayMethod(initial.id, kind, if (isAccount || kind == PayFormat.OTHER) bank.trim() else "", if (isAccount) type else "", number.trim(), holder.trim()))
            }) { Text(tr("Guardar", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel")) } },
    )
}
