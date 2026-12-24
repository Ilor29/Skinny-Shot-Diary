package app.pendia.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pendia.R
import app.pendia.data.LoadIssue
import app.pendia.data.Repository
import app.pendia.ui.screens.ChangeMedicationScreen
import app.pendia.ui.screens.DiaryScreen
import app.pendia.ui.screens.FaqDetailScreen
import app.pendia.ui.screens.GlucoseEntryScreen
import app.pendia.ui.screens.HomeScreen
import app.pendia.ui.screens.InjectionEntryScreen
import app.pendia.ui.screens.KnowledgeScreen
import app.pendia.ui.screens.ProgressScreen
import app.pendia.ui.screens.SettingsScreen
import app.pendia.ui.screens.SetupScreen
import app.pendia.ui.screens.SideEffectEntryScreen
import app.pendia.ui.screens.WeightEntryScreen
import app.pendia.ui.screens.findFaq

private data class Tab(val label: Int, val icon: ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendiaRoot(repo: Repository, requested: String? = null, onRequestDone: () -> Unit = {}) {
    val data by repo.data.collectAsStateWithLifecycle()
    val issue by repo.loadIssue.collectAsStateWithLifecycle()
    issue?.let { LoadIssueDialog(it, repo::issueSeen) }
    if (!data.setupDone) {
        SetupScreen()
        return
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    // Ein Stapel aus Bildschirm-Schlüsseln über den Tabs, z. B. "settings" → "faq:about"
    var stack by rememberSaveable { mutableStateOf(listOf<String>()) }
    val open: (String) -> Unit = { stack = stack + it }
    LaunchedEffect(requested) {
        if (requested != null) {
            if (stack.lastOrNull() != requested) stack = stack + requested
            onRequestDone()
        }
    }
    // Merkt sich je Bildschirm, wie weit gescrollt war. Beim Schließen wird vergessen, damit Formulare leer starten.
    val states = rememberSaveableStateHolder()
    val stackKey = "${stack.size}:${stack.lastOrNull()}"
    val close: () -> Unit = {
        states.removeState(stackKey)
        stack = stack.dropLast(1)
    }
    BackHandler(enabled = stack.isNotEmpty()) { close() }

    val top = stack.lastOrNull()
    // Formulare: "weight" legt an, "weight:<Kennung>" bearbeitet
    val name = top?.substringBefore(':')
    val arg = top?.substringAfter(':', "")?.ifEmpty { null }
    CompositionLocalProvider(LocalToday provides rememberToday()) {
        if (top != null) states.SaveableStateProvider(stackKey) {
            when (name) {
                "injection" -> InjectionEntryScreen(data, arg, close)
                "weight" -> WeightEntryScreen(data, arg, close)
                "side" -> SideEffectEntryScreen(data, arg, close)
                "glucose" -> GlucoseEntryScreen(data, arg, close)
                "settings" -> SettingsScreen(data, close, open)
                "changeMed" -> ChangeMedicationScreen(data, close)
                else -> {
                    val item = arg?.let(::findFaq)
                    if (item != null) FaqDetailScreen(item, close) else LaunchedEffect(top) { close() }
                }
            }
        } else {
            val tabs = listOf(
                Tab(R.string.nav_home, Icons.Filled.Home),
                Tab(R.string.nav_diary, Icons.AutoMirrored.Filled.List),
                Tab(R.string.nav_progress, ChartIcon),
                Tab(R.string.nav_knowledge, Icons.Filled.Info),
            )
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(if (tab == 0) stringResource(R.string.app_name) else stringResource(tabs[tab].label)) },
                        actions = {
                            IconButton(onClick = { open("settings") }) {
                                Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings))
                            }
                        },
                    )
                },
                bottomBar = {
                    NavigationBar {
                        tabs.forEachIndexed { i, t ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = { Icon(t.icon, contentDescription = null) },
                                label = { Text(stringResource(t.label)) },
                            )
                        }
                    }
                },
            ) { pad ->
                states.SaveableStateProvider("tab$tab") {
                    when (tab) {
                        0 -> HomeScreen(data, pad, open)
                        1 -> DiaryScreen(data, pad, open)
                        2 -> ProgressScreen(data, pad)
                        else -> KnowledgeScreen(pad, open)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadIssueDialog(issue: LoadIssue, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.issue_title)) },
        text = {
            Text(
                stringResource(
                    when (issue) {
                        LoadIssue.RESTORED -> R.string.issue_restored
                        LoadIssue.REPAIRED -> R.string.issue_repaired
                        LoadIssue.LOST -> R.string.issue_lost
                    }
                )
            )
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.understood)) } },
    )
}
