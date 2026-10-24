package io.github.sebasgl1.divisorcuentas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.sebasgl1.divisorcuentas.ads.Ads
import io.github.sebasgl1.divisorcuentas.data.Store
import io.github.sebasgl1.divisorcuentas.ui.BillScreen
import io.github.sebasgl1.divisorcuentas.ui.DivisorTheme
import io.github.sebasgl1.divisorcuentas.ui.Draft
import io.github.sebasgl1.divisorcuentas.ui.GroupScreen
import io.github.sebasgl1.divisorcuentas.ui.HomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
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
    var groupId by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf<Draft?>(null) }

    val d = draft
    val g = groupId
    when {
        d != null -> {
            BackHandler { draft = null }
            BillScreen(d, data, onBack = { draft = null }, onSaved = { id -> draft = null; groupId = id })
        }
        g != null -> {
            BackHandler { groupId = null }
            GroupScreen(
                data, g, onBack = { groupId = null },
                onNewBill = { grp -> draft = Draft(grp.id, "", grp.members) },
                onEditBill = { bill -> draft = Draft.fromSaved(bill) },
            )
        }
        else -> HomeScreen(
            data,
            onNewBill = { grp -> draft = Draft(grp?.id, "", grp?.members ?: listOf("Yo")) },
            onOpenGroup = { groupId = it },
        )
    }
}
