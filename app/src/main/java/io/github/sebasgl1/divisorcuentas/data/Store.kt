package io.github.sebasgl1.divisorcuentas.data

import android.content.Context
import io.github.sebasgl1.divisorcuentas.core.Ledger
import io.github.sebasgl1.divisorcuentas.core.LedgerBill
import io.github.sebasgl1.divisorcuentas.core.LedgerPayment
import io.github.sebasgl1.divisorcuentas.core.PayFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

@Serializable
data class Group(val id: String, val name: String, val members: List<String>)

@Serializable
data class SavedBill(
    val id: String,
    val groupId: String,
    val title: String,
    val date: String,
    val payer: String,
    val total: Long,
    val shares: Map<String, Long>,
    val settled: Boolean = false,
    val detail: BillDetail? = null, // productos y ajustes, para poder abrirla y editarla
)

@Serializable
data class SavedItem(val name: String, val price: Long, val people: List<String>, val weights: Map<String, Int> = emptyMap())

@Serializable
data class BillDetail(
    val people: List<String>,
    val items: List<SavedItem>,
    val tipMode: String = "PERCENT",
    val tipPercent: Int = 10,
    val tipIncluded: Long = 0,
    val taxesAdded: Long = 0,
    val roundTo: Long = 0,
)

/**
 * Movimiento de plata entre dos personas de un grupo: `from` le da `amount` a `to`.
 * - "pago": abono a una deuda.
 * - "prestamo": `from` le prestó a `to` (la cuenta es la misma: `to` queda debiendo).
 * - "saldo": pago anotado con "Ya todos pagaron".
 */
@Serializable
data class Payment(
    val id: String,
    val groupId: String,
    val from: String,
    val to: String,
    val amount: Long,
    val date: String,
    val settled: Boolean = false,
    val kind: String = KIND_PAYMENT,
    val note: String = "",
) {
    companion object {
        const val KIND_PAYMENT = "pago"
        const val KIND_LOAN = "prestamo"
        const val KIND_SETTLE = "saldo"
    }
}

/** Un medio de pago para cobrar: cuenta bancaria, llave Bre-B, Nequi, Daviplata u otro. */
@Serializable
data class PayMethod(
    val id: String,
    val kind: String,
    val bank: String = "",          // banco (cuenta) o nombre (otro)
    val accountType: String = "",   // Ahorros / Corriente
    val number: String = "",        // número de cuenta, llave o celular
    val holder: String = "",        // a nombre de (opcional)
) {
    fun line() = PayFormat.line(kind, bank, accountType, number, holder)
}

const val QR_ID = "qr"

@Serializable
data class Settings(
    val payKey: String = "",        // versión anterior: una sola llave (se pasa a payMethods)
    val payMethods: List<PayMethod> = emptyList(),
    val selectedPay: List<String> = emptyList(), // medios que se mandan al cobrar (ids; "qr" = el código QR)
    val hasQr: Boolean = false,
    val qrVersion: Int = 0,
    val scanDay: String? = null,    // día del último escaneo
    val scansUsed: Int = 0,         // escaneos usados ese día
    val firstUse: Long = 0,         // cuándo se abrió la app por primera vez (ms)
    val lastInterstitial: Long = 0, // cuándo salió el último anuncio grande (ms)
    val noAdsUntil: Long = 0,       // "sin anuncios por 24 horas" hasta este momento (ms)
)

@Serializable
data class AppData(
    val groups: List<Group> = emptyList(),
    val bills: List<SavedBill> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val settings: Settings = Settings(),
)

/** Saldo de cada persona en un grupo: positivo = le deben, negativo = debe. */
fun AppData.balances(groupId: String): Map<String, Long> {
    val group = groups.firstOrNull { it.id == groupId } ?: return emptyMap()
    return Ledger.balances(
        group.members,
        bills.filter { it.groupId == groupId && !it.settled }.map { LedgerBill(it.payer, it.total, it.shares) },
        payments.filter { it.groupId == groupId && !it.settled }.map { LedgerPayment(it.from, it.to, it.amount) },
    )
}

/** Medios de pago elegidos para mandar (los que existen). */
fun AppData.selectedPay(): Set<String> {
    val valid = settings.payMethods.map { it.id }.toSet() + (if (settings.hasQr) setOf(QR_ID) else emptySet())
    return settings.selectedPay.filter { it in valid }.toSet()
}

fun AppData.payLines(): List<String> {
    val sel = selectedPay()
    return settings.payMethods.filter { it.id in sel }.map { it.line() }
}

fun AppData.sendQr(): Boolean = settings.hasQr && QR_ID in selectedPay()

private val colombia = Locale("es", "CO")
fun pesos(n: Long): String = "$" + NumberFormat.getIntegerInstance(colombia).format(n)

object Store {
    const val FREE_SCANS_PER_DAY = 1

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = _data
    private var file: File? = null

    @Synchronized
    fun init(context: Context) {
        if (file != null) return
        val f = File(context.filesDir, "divisor.json")
        file = f
        _data.value = try {
            if (f.exists()) json.decodeFromString(AppData.serializer(), f.readText()) else AppData()
        } catch (e: Exception) {
            AppData()
        }
        if (_data.value.let { d -> d.bills.any { it.settled } || d.payments.any { it.settled } }) update { migrateSettled(it) }
        // La llave única de antes pasa a ser el primer medio de pago.
        if (_data.value.settings.payKey.isNotBlank() && _data.value.settings.payMethods.isEmpty()) update { d ->
            val m = PayMethod(UUID.randomUUID().toString(), PayFormat.KEY, number = d.settings.payKey)
            d.copy(settings = d.settings.copy(payKey = "", payMethods = listOf(m), selectedPay = listOf(m.id)))
        }
        if (_data.value.settings.firstUse == 0L) update { d -> d.copy(settings = d.settings.copy(firstUse = System.currentTimeMillis())) }
    }

    @Synchronized
    private fun update(transform: (AppData) -> AppData) {
        val next = transform(_data.value)
        _data.value = next
        file?.writeText(json.encodeToString(AppData.serializer(), next))
    }

    /**
     * Antes, "Ya todos pagaron" congelaba las cuentas (settled) y ya no se podían corregir.
     * Ahora se descongelan y en su lugar se anotan los pagos que dejaron a todos al día: los saldos no cambian
     * y todo vuelve a ser editable.
     */
    private fun migrateSettled(d: AppData): AppData {
        val groupIds = (d.bills.filter { it.settled }.map { it.groupId } + d.payments.filter { it.settled }.map { it.groupId }).distinct()
        val extra = groupIds.flatMap { gid ->
            val members = d.groups.firstOrNull { it.id == gid }?.members ?: emptyList()
            val oldBills = d.bills.filter { it.groupId == gid && it.settled }
            val oldMoves = d.payments.filter { it.groupId == gid && it.settled }
            val net = Ledger.balances(
                members,
                oldBills.map { LedgerBill(it.payer, it.total, it.shares) },
                oldMoves.map { LedgerPayment(it.from, it.to, it.amount) },
            )
            val date = (oldBills.map { it.date } + oldMoves.map { it.date }).maxOrNull() ?: LocalDate.now().toString()
            Ledger.settleUp(net).map { Payment(UUID.randomUUID().toString(), gid, it.from, it.to, it.amount, date, kind = Payment.KIND_SETTLE) }
        }
        return d.copy(
            bills = d.bills.map { it.copy(settled = false) },
            payments = d.payments.map { it.copy(settled = false) } + extra,
        )
    }

    fun saveGroup(id: String?, name: String, members: List<String>): String {
        val gid = id ?: UUID.randomUUID().toString()
        update { d ->
            val g = Group(gid, name, members)
            d.copy(groups = if (d.groups.any { it.id == gid }) d.groups.map { if (it.id == gid) g else it } else d.groups + g)
        }
        return gid
    }

    fun deleteGroup(id: String) = update { d ->
        d.copy(
            groups = d.groups.filter { it.id != id },
            bills = d.bills.filter { it.groupId != id },
            payments = d.payments.filter { it.groupId != id },
        )
    }

    /** Guarda una cuenta nueva o, si `id` ya existe, la reemplaza (conserva la fecha). */
    fun saveBill(id: String?, groupId: String, title: String, payer: String, total: Long, shares: Map<String, Long>, detail: BillDetail?) = update { d ->
        val old = d.bills.firstOrNull { it.id == id }
        val bill = SavedBill(old?.id ?: UUID.randomUUID().toString(), groupId, title, old?.date ?: LocalDate.now().toString(), payer, total, shares, old?.settled ?: false, detail)
        d.copy(bills = if (old != null) d.bills.map { if (it.id == old.id) bill else it } else d.bills + bill)
    }

    fun deleteBill(id: String) = update { d -> d.copy(bills = d.bills.filter { it.id != id }) }

    fun addPayment(groupId: String, from: String, to: String, amount: Long, kind: String = Payment.KIND_PAYMENT, note: String = "") = update { d ->
        d.copy(payments = d.payments + Payment(UUID.randomUUID().toString(), groupId, from, to, amount, LocalDate.now().toString(), kind = kind, note = note.trim()))
    }

    fun updatePayment(p: Payment) = update { d -> d.copy(payments = d.payments.map { if (it.id == p.id) p else it }) }

    fun deletePayment(id: String) = update { d -> d.copy(payments = d.payments.filter { it.id != id }) }

    /**
     * "Ya todos pagaron": anota los pagos que dejan a todos en cero.
     * No borra ni congela nada: si fue un error, se borran esos pagos desde el historial.
     */
    fun settleGroup(groupId: String) = update { d ->
        val today = LocalDate.now().toString()
        val moves = Ledger.settleUp(d.balances(groupId)).map {
            Payment(UUID.randomUUID().toString(), groupId, it.from, it.to, it.amount, today, kind = Payment.KIND_SETTLE)
        }
        d.copy(payments = d.payments + moves)
    }

    fun markInterstitialShown() = update { d -> d.copy(settings = d.settings.copy(lastInterstitial = System.currentTimeMillis())) }

    fun pauseAds(millis: Long) = update { d -> d.copy(settings = d.settings.copy(noAdsUntil = System.currentTimeMillis() + millis)) }

    fun savePayMethod(m: PayMethod) = update { d ->
        val exists = d.settings.payMethods.any { it.id == m.id }
        d.copy(
            settings = d.settings.copy(
                payMethods = if (exists) d.settings.payMethods.map { if (it.id == m.id) m else it } else d.settings.payMethods + m,
                selectedPay = if (exists) d.settings.selectedPay else d.settings.selectedPay + m.id, // uno nuevo queda elegido
            ),
        )
    }

    fun deletePayMethod(id: String) = update { d ->
        d.copy(settings = d.settings.copy(payMethods = d.settings.payMethods.filter { it.id != id }, selectedPay = d.settings.selectedPay - id))
    }

    fun togglePay(id: String) = update { d ->
        val sel = d.settings.selectedPay
        d.copy(settings = d.settings.copy(selectedPay = if (id in sel) sel - id else sel + id))
    }

    // ---------- Código QR para cobrar ----------

    private fun qrFile(context: Context) = File(File(context.filesDir, "cobro").apply { mkdirs() }, "qr.jpg")

    /** Copia la imagen elegida dentro de la app (así no se pierde si la borran de la galería). */
    fun setQr(context: Context, uri: android.net.Uri): Boolean {
        val ok = try {
            context.contentResolver.openInputStream(uri)?.use { input -> qrFile(context).outputStream().use { input.copyTo(it) } } != null
        } catch (e: Exception) { false }
        if (ok) update { d ->
            d.copy(settings = d.settings.copy(hasQr = true, qrVersion = d.settings.qrVersion + 1,
                selectedPay = if (QR_ID in d.settings.selectedPay) d.settings.selectedPay else d.settings.selectedPay + QR_ID))
        }
        return ok
    }

    fun removeQr(context: Context) {
        qrFile(context).delete()
        update { d -> d.copy(settings = d.settings.copy(hasQr = false, selectedPay = d.settings.selectedPay - QR_ID)) }
    }

    fun qrPath(context: Context): File = qrFile(context)

    fun qrUri(context: Context): android.net.Uri =
        androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", qrFile(context))

    fun freeScanAvailable(): Boolean {
        val s = _data.value.settings
        return s.scanDay != LocalDate.now().toString() || s.scansUsed < FREE_SCANS_PER_DAY
    }

    /** Solo se cuenta cuando el escaneo funcionó (si falla, no gasta el escaneo del día). */
    fun countScan() = update { d ->
        val today = LocalDate.now().toString()
        val used = if (d.settings.scanDay == today) d.settings.scansUsed + 1 else 1
        d.copy(settings = d.settings.copy(scanDay = today, scansUsed = used))
    }
}
