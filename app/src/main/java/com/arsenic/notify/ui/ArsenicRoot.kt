package com.arsenic.notify.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arsenic.notify.ui.components.DotMatrixText
import com.arsenic.notify.ui.screens.AppDetailScreen
import com.arsenic.notify.ui.screens.AppsScreen
import com.arsenic.notify.ui.screens.DashboardScreen
import com.arsenic.notify.ui.screens.DiagnosticsScreen
import com.arsenic.notify.ui.screens.LabScreen
import com.arsenic.notify.ui.theme.ArsenicColors

enum class Tab(val label: String) { DASHBOARD("ETAT"), APPS("APPS"), LAB("LABO"), DIAG("DIAG") }

/** Demande d'ouverture venant d'un Intent (notification de test, raccourci). */
data class LaunchRequest(val tab: Tab? = null, val packageName: String? = null, val stamp: Long = System.nanoTime())

@Composable
fun ArsenicRoot(launch: MutableState<LaunchRequest?>, vm: MainViewModel = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(Tab.DASHBOARD) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshPermissions() }

    LaunchedEffect(launch.value) {
        launch.value?.let { req ->
            req.tab?.let { tab = it; detail = null }
            req.packageName?.let { detail = it }
            launch.value = null
        }
    }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }
    BackHandler(enabled = detail != null) { detail = null }
    BackHandler(enabled = detail == null && tab != Tab.DASHBOARD) { tab = Tab.DASHBOARD }

    Box(Modifier.fillMaxSize().background(ArsenicColors.Black)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).statusBarsPadding()) {
                AnimatedContent(
                    targetState = detail to tab,
                    transitionSpec = {
                        val forward = targetState.first != null && initialState.first == null
                        val back = targetState.first == null && initialState.first != null
                        when {
                            forward -> (slideInHorizontally { it / 4 } + fadeIn(tween(220))) togetherWith fadeOut(tween(150))
                            back -> fadeIn(tween(220)) togetherWith (slideOutHorizontally { it / 4 } + fadeOut(tween(150)))
                            else -> fadeIn(tween(220)) togetherWith fadeOut(tween(120))
                        }
                    },
                    label = "navigation",
                ) { (pkg, t) ->
                    if (pkg != null) {
                        AppDetailScreen(vm, pkg, onBack = { detail = null })
                    } else {
                        when (t) {
                            Tab.DASHBOARD -> DashboardScreen(vm, onOpenLab = { tab = Tab.LAB }, onOpenApps = { tab = Tab.APPS })
                            Tab.APPS -> AppsScreen(vm, onOpenApp = { detail = it })
                            Tab.LAB -> LabScreen(vm)
                            Tab.DIAG -> DiagnosticsScreen(vm)
                        }
                    }
                }
            }
            if (detail == null) BottomBar(tab) { tab = it }
        }
        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 76.dp, start = 12.dp, end = 12.dp),
        ) { data ->
            Snackbar(containerColor = ArsenicColors.CardHigh, contentColor = ArsenicColors.White) { Text(data.visuals.message) }
        }
    }
}

@Composable
private fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(ArsenicColors.Black).navigationBarsPadding()) {
        HorizontalDivider(color = ArsenicColors.Outline)
        Row(
            Modifier.fillMaxWidth().height(64.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { t ->
                val isSel = t == selected
                val indicator by animateDpAsState(if (isSel) 6.dp else 0.dp, spring(), label = "indicateur")
                Column(
                    Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                        ) { onSelect(t) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    DotMatrixText(t.label, dot = 2.2.dp, color = if (isSel) ArsenicColors.White else ArsenicColors.DimGrey, animate = false)
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.size(indicator).clip(CircleShape).background(ArsenicColors.Red))
                }
            }
        }
    }
}
