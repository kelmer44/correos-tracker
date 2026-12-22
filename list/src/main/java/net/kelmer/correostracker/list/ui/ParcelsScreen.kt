package net.kelmer.correostracker.list.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rxjava2.subscribeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import net.kelmer.correostracker.dataApi.model.local.LocalParcelReference
import net.kelmer.correostracker.list.ParcelListViewModel
import net.kelmer.correostracker.list.R
import net.kelmer.correostracker.list.ui.sort.SortBar
import net.kelmer.correostracker.list.ui.battery.BatteryOptimizationHint
import net.kelmer.correostracker.list.ui.battery.isSubjectToBatteryOptimization
import net.kelmer.correostracker.list.ui.battery.openBatteryOptimizationSettings
import net.kelmer.correostracker.list.ui.emptystate.EmptyState
import net.kelmer.correostracker.list.ui.feature.FeatureDialog
import net.kelmer.correostracker.list.ui.parcelitem.ParcelListItem
import net.kelmer.correostracker.list.ui.preview.PreviewData
import net.kelmer.correostracker.ui.compose.pullrefresh.PullRefreshIndicator
import net.kelmer.correostracker.ui.compose.pullrefresh.pullRefresh
import net.kelmer.correostracker.ui.compose.pullrefresh.rememberPullRefreshState
import net.kelmer.correostracker.list.ui.theme.ThemeDialog
import net.kelmer.correostracker.ads.BannerView
import net.kelmer.correostracker.ads.BuildConfig
import net.kelmer.correostracker.list.ui.appbar.ParcelsAppBar
import net.kelmer.correostracker.list.ui.fab.AddParcelFAB
import net.kelmer.correostracker.list.ui.premium.PremiumDialog
import net.kelmer.correostracker.ui.compose.CircledIcon
import net.kelmer.correostracker.ui.compose.ErrorView
import net.kelmer.correostracker.ui.compose.FaseIcon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParcelsScreen(
    isPremium: Boolean,
    isBillingAvailable: Boolean,
    useDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ParcelListViewModel = viewModel(),
    onAddParcel: () -> Unit = {},
    onParcelClicked: (String) -> Unit = {},
    onBuyClicked: () -> Unit
) {
    val viewState by viewModel.stateOnceAndStream.subscribeAsState(ParcelListViewModel.State())

    var showAbout by remember { mutableStateOf(!viewModel.showFeature()) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showPremiumDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    var batteryRestricted by remember { mutableStateOf(context.isSubjectToBatteryOptimization()) }
    var batteryHintDismissed by remember { mutableStateOf(viewModel.isBatteryHintDismissed()) }
    // Re-check on resume so the card disappears right after the user changes the setting.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryRestricted = context.isSubjectToBatteryOptimization()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(viewModel::exportBackup) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::importBackup) }

    val backupResult by viewModel.backupResults.subscribeAsState(ParcelListViewModel.BackupResult.None)
    LaunchedEffect(backupResult) {
        val message = when (val result = backupResult) {
            is ParcelListViewModel.BackupResult.Exported -> context.getString(R.string.backup_exported, result.count)
            is ParcelListViewModel.BackupResult.Imported -> context.getString(R.string.backup_imported, result.count)
            ParcelListViewModel.BackupResult.ExportFailed -> context.getString(R.string.backup_export_failed)
            ParcelListViewModel.BackupResult.ImportFailed -> context.getString(R.string.backup_import_failed)
            ParcelListViewModel.BackupResult.None -> null
        }
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            viewModel.backupResultShown()
        }
    }

    Column() {
        Scaffold(
            modifier = modifier.weight(1f),
            topBar = {
                ParcelsAppBar(
                    isPremium,
                    isBillingAvailable,
                    useDarkTheme,
                    viewModel::filter,
                    viewModel::refresh,
                    onThemeClicked = { showThemeDialog = true },
                    onAboutClicked = { showAbout = true },
                    onPremiumClicked = { showPremiumDialog = true },
                    onCompactModeClicked = viewModel::setCompactMode,
                    compactMode = viewState.compact,
                    onExportClicked = {
                        context.launchPicker { exportLauncher.launch("seguimiento-correos.json") }
                    },
                    onImportClicked = {
                        // Some file providers don't report .json files as JSON, so allow any type
                        context.launchPicker { importLauncher.launch(arrayOf("*/*")) }
                    }
                )
            },
            floatingActionButton = {
                AddParcelFAB(onAddParcel)
            },
            contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
            content = { contentPadding ->
                Column(
                    modifier = modifier
                        .padding(contentPadding)
                ) {
                    val state = viewState

                    if (!state.list.isNullOrEmpty()) {
                        SortBar(
                            order = state.sortOrder,
                            onSortSelected = viewModel::setSort,
                            onToggleDirection = viewModel::toggleSortDirection
                        )
                    }

                    // Only worth showing when there is something that would notify the user.
                    if (batteryRestricted && !batteryHintDismissed && state.list?.any { it.notify } == true) {
                        BatteryOptimizationHint(
                            onOpenSettings = { context.openBatteryOptimizationSettings() },
                            onDismiss = {
                                viewModel.dismissBatteryHint()
                                batteryHintDismissed = true
                            }
                        )
                    }

                    val refreshing by remember { mutableStateOf(state.loading) }
                    if (state.list != null) {
                        if (state.list.isNotEmpty()) {
                            ParcelList(
                                state.list,
                                modifier = Modifier.weight(1f),
                                onParcelClicked,
                                viewModel::deleteParcel,
                                viewModel::toggleNotifications,
                                viewModel::refresh,
                                refreshing,
                                compactMode = viewState.compact
                            )
                        } else {
                            EmptyState(state.filter, onAddParcel)
                        }
                    }
                    if (state.error != null) {
                        val unrecognized = stringResource(id = net.kelmer.correostracker.core.R.string.error_unrecognized)
                        ErrorView(message = state.error.message ?: unrecognized)
                    }
                }
                if (showAbout) {
                    FeatureDialog(
                        featureList = viewModel.getFeatureList(),
                        onDismiss = {
                            showAbout = false
                            viewModel.setShownFeature()
                        },
                    )
                }
                if (showThemeDialog) {
                    ThemeDialog(
                        preSelectedTheme = viewState.theme,
                        onDismiss = { showThemeDialog = false },
                        onSelect = viewModel::setTheme
                    )
                }
                if (showPremiumDialog) {
                    val price = viewState.price
                    if (price != null) {
                        PremiumDialog(
                            price = price,
                            onBuyClick = onBuyClicked,
                            onDismiss = { showPremiumDialog = false }
                        )
                    }
                }
            }
        )
        if (!isPremium) {
            BannerView(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                isTest = BuildConfig.DEBUG
            )
        }
    }
}

/** Some devices ship without a file picker. */
private fun Context.launchPicker(launch: () -> Unit) {
    try {
        launch()
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, R.string.backup_no_file_picker, Toast.LENGTH_LONG).show()
    }
}

@Composable
fun ParcelList(
    list: List<LocalParcelReference>,
    modifier: Modifier = Modifier,
    onParcelClicked: (String) -> Unit = {},
    onRemoveParcel: (LocalParcelReference) -> Unit = {},
    onToggleNotifications: (String, Boolean) -> Unit = { _, _ -> },
    refresh: () -> Unit = {},
    refreshing: Boolean = false,
    compactMode: Boolean = false
) {
    val listState = rememberLazyListState()

    val state = rememberPullRefreshState(refreshing, refresh)

    Box(
        modifier
            .pullRefresh(state)
    ) {

        LazyColumn(state = listState, modifier = Modifier.fillMaxHeight()) {
            items(items = list, key = { it.code }) { parcel ->
                ParcelListItem(
                    parcel = parcel,
                    onParcelClicked = onParcelClicked,
                    onRemoveParcel = onRemoveParcel,
                    onToggleNotifications = onToggleNotifications,
                    compactMode = compactMode
                )
            }
        }
        PullRefreshIndicator(refreshing, state, Modifier.align(Alignment.TopCenter))
    }
}


@Composable
fun ListStateIcon(parcel: LocalParcelReference) {
    when (parcel.updateStatus) {
        LocalParcelReference.UpdateStatus.OK -> {
            FaseIcon(faseString = parcel.ultimoEstado?.fase)
        }

        LocalParcelReference.UpdateStatus.ERROR -> {
            CircledIcon(
                bgColor = colorResource(id = net.kelmer.correostracker.theme.R.color.stage_error),
                icon = net.kelmer.correostracker.theme.R.drawable.ic_error,
                contentDescription = ""
            )
        }

        LocalParcelReference.UpdateStatus.UNKNOWN -> {
            CircledIcon(
                bgColor = colorResource(id = net.kelmer.correostracker.theme.R.color.stage_unknown),
                icon = net.kelmer.correostracker.theme.R.drawable.ic_questionmark,
                contentDescription = ""
            )
        }

        else -> {
            CircularProgressIndicator()
        }
    }
}

@Composable
@Preview
fun previewIcon() {
    ListStateIcon(
        PreviewData.parcelList[0]
    )
}

@Composable
@Preview
fun previewList() {
    ParcelList(
        PreviewData.parcelList,
        refresh = { },
        refreshing = false
    )
}
