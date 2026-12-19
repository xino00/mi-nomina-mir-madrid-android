package es.sermas.nominamir.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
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

private val COMPACT_DESTINATIONS = listOf(
    NavDestination(MainTab.RECEIPT, R.string.nav_receipt, Icons.AutoMirrored.Rounded.ReceiptLong),
    NavDestination(MainTab.MONTH, R.string.nav_month, Icons.Rounded.CalendarMonth),
    NavDestination(MainTab.PROFILE, R.string.nav_profile, Icons.Rounded.Person)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NominaApp(
    viewModel: NominaViewModel,
    onDarkThemeResolved: ((Boolean) -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Estados de desplazamiento elevados para conservar posición al rotar cruzando 840 dp.
    val receiptScrollState = rememberScrollState()
    val monthScrollState = rememberScrollState()
    val profileScrollState = rememberScrollState()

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
    val resetErrorText = stringResource(R.string.reset_error)

    MiNominaMirTheme(
        themeMode = themeMode,
        onDarkThemeResolved = onDarkThemeResolved
    ) {
        if (!uiState.isLoaded) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Cargando configuración…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            return@MiNominaMirTheme
        }

        val imeVisible = WindowInsets.isImeVisible

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 840.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.imePadding()
                    )
                },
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
                    if (!isWideScreen && !imeVisible) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            COMPACT_DESTINATIONS.forEach { dest ->
                                NavigationBarItem(
                                    selected = uiState.selectedTab == dest.tab,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = null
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
                    .consumeWindowInsets(innerPadding)
                    .imePadding()

                val handleProfileSaved: (Boolean) -> Unit = { ok ->
                    if (ok) {
                        if (uiState.hasEstimateInputErrors) {
                            showMessage("Perfil guardado. Revisa los avisos pendientes en Mes.")
                        } else {
                            showMessage("Configuración guardada.")
                        }
                    } else {
                        showMessage("Revisa los errores indicados en Perfil.")
                    }
                }

                val handleQuickConfigure: () -> Unit = {
                    val ok = viewModel.saveProfileAndCalculate()
                    if (!ok) {
                        viewModel.selectTab(MainTab.PROFILE)
                        showMessage("Revisa los datos del perfil antes de calcular.")
                    }
                }

                if (isWideScreen) {
                    Row(modifier = contentModifier) {
                        // Dos destinos distintos en pantalla ancha: el recibo siempre es visible a la derecha.
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NavigationRailItem(
                                selected = uiState.selectedTab != MainTab.PROFILE,
                                onClick = { viewModel.selectTab(MainTab.MONTH) },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null
                                    )
                                },
                                label = { Text("Nómina y mes") }
                            )
                            NavigationRailItem(
                                selected = uiState.selectedTab == MainTab.PROFILE,
                                onClick = { viewModel.selectTab(MainTab.PROFILE) },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_profile)) }
                            )
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        val leftModifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight()
                        if (uiState.selectedTab == MainTab.PROFILE) {
                            ProfileScreen(
                                uiState = uiState,
                                viewModel = viewModel,
                                scrollState = profileScrollState,
                                onSaved = handleProfileSaved,
                                modifier = leftModifier,
                                contentPadding = PaddingValues(20.dp)
                            )
                        } else {
                            MonthScreen(
                                uiState = uiState,
                                viewModel = viewModel,
                                scrollState = monthScrollState,
                                modifier = leftModifier,
                                contentPadding = PaddingValues(20.dp)
                            )
                        }

                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        ReceiptScreen(
                            uiState = uiState,
                            scrollState = receiptScrollState,
                            onGoToProfile = { viewModel.selectTab(MainTab.PROFILE) },
                            onQuickConfigure = handleQuickConfigure,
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
                            scrollState = receiptScrollState,
                            onGoToProfile = { viewModel.selectTab(MainTab.PROFILE) },
                            onQuickConfigure = handleQuickConfigure,
                            onGoToMonth = { viewModel.selectTab(MainTab.MONTH) },
                            onMessage = showMessage,
                            modifier = contentModifier
                        )
                        MainTab.MONTH -> MonthScreen(
                            uiState = uiState,
                            viewModel = viewModel,
                            scrollState = monthScrollState,
                            modifier = contentModifier
                        )
                        MainTab.PROFILE -> ProfileScreen(
                            uiState = uiState,
                            viewModel = viewModel,
                            scrollState = profileScrollState,
                            onSaved = handleProfileSaved,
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
                                viewModel.confirmReset { ok ->
                                    showMessage(if (ok) resetDoneText else resetErrorText)
                                }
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
