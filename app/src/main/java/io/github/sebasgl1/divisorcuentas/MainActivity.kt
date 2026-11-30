package io.github.sebasgl1.divisorcuentas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import io.github.sebasgl1.divisorcuentas.ads.AdBanner
import io.github.sebasgl1.divisorcuentas.ads.Ads
import io.github.sebasgl1.divisorcuentas.data.tr
import io.github.sebasgl1.divisorcuentas.data.Store
import io.github.sebasgl1.divisorcuentas.ui.BillScreen
import io.github.sebasgl1.divisorcuentas.ui.DivisorTheme
import io.github.sebasgl1.divisorcuentas.ui.Draft
import io.github.sebasgl1.divisorcuentas.ui.GroupScreen
import io.github.sebasgl1.divisorcuentas.ui.HomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Android 15+ dibuja la app de borde a borde: así los íconos de las barras del sistema
        // (hora, batería, botones de navegación) toman el color correcto en modo claro y oscuro.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Store.init(applicationContext)
        setContent { DivisorTheme { App() } }
        Ads.start(this)
    }

    override fun onResume() {
        super.onResume()
        Ads.onResume(this)
    }
}

@Composable
private fun App() {
    val data by Store.data.collectAsState()
    var groupId by rememberSaveable { mutableStateOf<String?>(null) }
    // Si la app se cerró o giró la pantalla con una cuenta abierta, se recupera tal como iba.
    var draft by remember { mutableStateOf(Store.data.value.draft?.let { Draft.restore(it) }) }

    fun open(d: Draft) { d.markClean(); draft = d }
    fun close() {
        draft?.closed = true
        Store.clearDraft()
        draft = null
    }

    val d = draft
    val g = groupId
    // El banner queda fijo en el borde de abajo; el contenido se desplaza encima.
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding().imePadding()) {
    Box(Modifier.weight(1f).fillMaxWidth()) {
    when {
        d != null -> BillScreen(d, data, onBack = { close() }, onSaved = { id -> close(); groupId = id })
        g != null -> {
            BackHandler { groupId = null }
            GroupScreen(
                data, g, onBack = { groupId = null },
                onNewBill = { grp -> open(Draft(grp.id, "", grp.members)) },
                onEditBill = { bill -> draft = Draft.fromSaved(bill) },
            )
        }
        else -> HomeScreen(
            data,
            onNewBill = { grp -> open(Draft(grp?.id, "", grp?.members ?: listOf(data.settings.me.ifBlank { tr("Yo", "Me") }))) },
            onOpenGroup = { groupId = it },
        )
    }
    }
    AdBanner()
    }
}
