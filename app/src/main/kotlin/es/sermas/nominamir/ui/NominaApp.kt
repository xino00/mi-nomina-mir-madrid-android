package es.sermas.nominamir.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.sermas.nominamir.R
import es.sermas.nominamir.core.AppTheme
import es.sermas.nominamir.ui.screens.MonthScreen
import es.sermas.nominamir.ui.screens.ProfileScreen
import es.sermas.nominamir.ui.screens.ReceiptScreen
import es.sermas.nominamir.ui.theme.MiNominaMirTheme
import es.sermas.nominamir.ui.theme.UiThemeMode
import kotlinx.coroutines.launch

private data class NavDestination(
    val tab: MainTab,
    val labelRes: Int,
    val icon: ImageVector
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(MainTab.RECEIPT, R.string.nav_receipt, Icons.AutoMirrored.Rounded.ReceiptLong),
    NavDestination(MainTab.MONTH, R.string.nav_month, Icons.Rounded.CalendarMonth),
    NavDestination(MainTab.PROFILE, R.string.nav_profile, Icons.Rounded.Person)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NominaApp(viewModel: NominaViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val themeMode = when (uiState.state.theme) {
        AppTheme.SYSTEM -> UiThemeMode.SYSTEM
        AppTheme.LIGHT -> UiThemeMode.LIGHT
        AppTheme.DARK -> UiThemeMode.DARK
    }

    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    val resetDoneText = stringResource(R.string.reset_done)

    MiNominaMirTheme(themeMode = themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 840.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        title = {
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = stringResource(R.string.app_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NAV_DESTINATIONS.forEach { dest ->
                                NavigationBarItem(
                                    selected = uiState.selectedTab == dest.tab,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                val contentModifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()

                if (isWideScreen) {
                    Row(modifier = contentModifier) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NAV_DESTINATIONS.forEach { dest ->
                                NavigationRailItem(
                                    selected = uiState.selectedTab == dest.tab,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) }
                                )
                            }
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // En pantalla ancha: controles a la izquierda, recibo vivo a la derecha.
                        val leftModifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight()
                        when (uiState.selectedTab) {
                            MainTab.PROFILE -> ProfileScreen(
                                uiState = uiState,
                                viewModel = viewModel,
                                onSaved = { ok ->
                                    showMessage(
                                        if (ok) "Configuración guardada." else "Revisa los errores del perfil."
                                    )
                                },
                                modifier = leftModifier,
                                contentPadding = PaddingValues(20.dp)
                            )
                            MainTab.RECEIPT, MainTab.MONTH -> MonthScreen(
                                uiState = uiState,
                                viewModel = viewModel,
                                modifier = leftModifier,
                                contentPadding = PaddingValues(20.dp)
                            )
                        }

                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        ReceiptScreen(
                            uiState = uiState,
                            onGoToProfile = { viewModel.selectTab(MainTab.PROFILE) },
                            onQuickConfigure = {
                                val ok = viewModel.saveProfileAndCalculate()
                                if (!ok) {
                                    viewModel.selectTab(MainTab.PROFILE)
                                    showMessage("Revisa los datos del perfil antes de calcular.")
                                }
                            },
                            onGoToMonth = { viewModel.selectTab(MainTab.MONTH) },
                            onMessage = showMessage,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 360.dp)
                                .fillMaxHeight(),
                            contentPadding = PaddingValues(20.dp)
                        )
                    }
                } else {
                    when (uiState.selectedTab) {
                        MainTab.RECEIPT -> ReceiptScreen(
                            uiState = uiState,
                            onGoToProfile = { viewModel.selectTab(MainTab.PROFILE) },
                            onQuickConfigure = {
                                val ok = viewModel.saveProfileAndCalculate()
                                if (!ok) {
                                    viewModel.selectTab(MainTab.PROFILE)
                                    showMessage("Revisa los datos del perfil antes de calcular.")
                                }
                            },
                            onGoToMonth = { viewModel.selectTab(MainTab.MONTH) },
                            onMessage = showMessage,
                            modifier = contentModifier
                        )
                        MainTab.MONTH -> MonthScreen(
                            uiState = uiState,
                            viewModel = viewModel,
                            modifier = contentModifier
                        )
                        MainTab.PROFILE -> ProfileScreen(
                            uiState = uiState,
                            viewModel = viewModel,
                            onSaved = { ok ->
                                showMessage(
                                    if (ok) "Configuración guardada." else "Revisa los errores del perfil."
                                )
                            },
                            modifier = contentModifier
                        )
                    }
                }
            }

            if (uiState.showResetDialog) {
                AlertDialog(
                    onDismissRequest = viewModel::dismissReset,
                    title = { Text(stringResource(R.string.reset_dialog_title)) },
                    text = { Text(stringResource(R.string.reset_dialog_body)) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                viewModel.confirmReset()
                                showMessage(resetDoneText)
                            },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text(stringResource(R.string.action_confirm_reset))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::dismissReset) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }
                )
            }
        }
    }
}
