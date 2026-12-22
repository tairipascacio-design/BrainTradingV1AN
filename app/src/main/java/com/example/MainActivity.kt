package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.FoundryModule
import com.example.ui.FoundryViewModel
import com.example.ui.components.StatusPill
import com.example.ui.screens.CommandDeckScreen
import com.example.ui.screens.CorpusStudioScreen
import com.example.ui.screens.DataFoundryScreen
import com.example.ui.screens.EvaluationLabScreen
import com.example.ui.screens.ExperienceMemoryScreen
import com.example.ui.screens.LiveShadowScreen
import com.example.ui.screens.ModelRegistryScreen
import com.example.ui.screens.NeuralTrainingScreen
import com.example.ui.screens.RedTeamAuditScreen
import com.example.ui.screens.TokenizerLabScreen
import com.example.ui.screens.UniversalGatewayScreen
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.FoundryAmber
import com.example.ui.theme.FoundryTheme
import com.example.ui.theme.NeuralCyan
import com.example.ui.theme.SignalLong
import com.example.ui.theme.SurfaceDeck
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FoundryTheme {
                FoundryApp()
            }
        }
    }
}

private fun iconFor(module: FoundryModule): ImageVector = when (module) {
    FoundryModule.COMMAND_DECK -> Icons.Default.Dashboard
    FoundryModule.DATA_FOUNDRY -> Icons.Default.Storage
    FoundryModule.CORPUS_STUDIO -> Icons.Default.Description
    FoundryModule.TOKENIZER_LAB -> Icons.Default.AutoAwesome
    FoundryModule.NEURAL_TRAINING -> Icons.Default.Hub
    FoundryModule.LIVE_SHADOW -> Icons.Default.ShowChart
    FoundryModule.EXPERIENCE_MEMORY -> Icons.Default.Memory
    FoundryModule.EVALUATION_LAB -> Icons.Default.Assessment
    FoundryModule.REDTEAM_AUDIT -> Icons.Default.Shield
    FoundryModule.MODEL_REGISTRY -> Icons.Default.Inventory2
    FoundryModule.UNIVERSAL_GATEWAY -> Icons.Default.Lan
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoundryApp(vm: FoundryViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val training by vm.training.collectAsStateWithLifecycle()
    val acquiredSources by vm.acquiredSources.collectAsStateWithLifecycle()
    val hlCandles by vm.hyperliquidCandles.collectAsStateWithLifecycle()
    val accountFills by vm.accountFills.collectAsStateWithLifecycle()
    val corpus by vm.corpus.collectAsStateWithLifecycle()
    val tokenizers by vm.tokenizers.collectAsStateWithLifecycle()
    val datasets by vm.datasets.collectAsStateWithLifecycle()
    val trainingRuns by vm.trainingRuns.collectAsStateWithLifecycle()
    val models by vm.models.collectAsStateWithLifecycle()
    val shadows by vm.shadowDecisions.collectAsStateWithLifecycle()
    val experiences by vm.experiences.collectAsStateWithLifecycle()
    val evalReports by vm.evalReports.collectAsStateWithLifecycle()
    val redTeamFindings by vm.redTeamFindings.collectAsStateWithLifecycle()
    val consumers by vm.consumers.collectAsStateWithLifecycle()
    val audits by vm.auditEvents.collectAsStateWithLifecycle()
    val externalSources by vm.externalSources.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(ui.bannerMessage) {
        ui.bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearBanner()
        }
    }

    BackHandler(enabled = drawerState.isOpen || ui.selectedModule != FoundryModule.COMMAND_DECK) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else {
            vm.navigateBack()
        }
    }

    val primaryTabs = remember {
        listOf(
            FoundryModule.COMMAND_DECK,
            FoundryModule.DATA_FOUNDRY,
            FoundryModule.NEURAL_TRAINING,
            FoundryModule.LIVE_SHADOW,
            FoundryModule.UNIVERSAL_GATEWAY
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = SurfaceDeck,
                modifier = Modifier.width(290.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 18.dp)
                ) {
                    Text("TUG777", style = MaterialTheme.typography.labelSmall, color = NeuralCyan)
                    Text("Trading Brain Foundry", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text("11 módulos independientes", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = BorderHairline)
                    Spacer(modifier = Modifier.height(8.dp))

                    val grouped = FoundryModule.entries.groupBy { it.group }
                    grouped.forEach { (groupName, modules) ->
                        Text(
                            text = groupName,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 4.dp)
                        )
                        modules.forEach { mod ->
                            NavigationDrawerItem(
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            mod.code,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (ui.selectedModule == mod) NeuralCyan else TextMuted,
                                            modifier = Modifier.width(24.dp)
                                        )
                                        Text(mod.label, style = MaterialTheme.typography.bodyMedium)
                                    }
                                },
                                selected = ui.selectedModule == mod,
                                onClick = {
                                    vm.navigateTo(mod)
                                    scope.launch { drawerState.close() }
                                },
                                icon = {
                                    Icon(iconFor(mod), contentDescription = mod.label, modifier = Modifier.size(20.dp))
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = NeuralCyan.copy(alpha = 0.14f),
                                    selectedIconColor = NeuralCyan,
                                    selectedTextColor = TextPrimary,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("drawer_${mod.code}")
                            )
                        }
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
            val isWide = maxWidth >= 700.dp

            Scaffold(
                containerColor = VoidBlack,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = VoidBlack),
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("btn_open_drawer")
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = "Abrir menú de módulos", tint = TextPrimary)
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = ui.selectedModule.code,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeuralCyan
                                )
                                Text(
                                    text = ui.selectedModule.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            StatusPill(
                                label = when {
                                    training.isTraining -> "TRAIN ${training.currentStep}/${training.totalSteps}"
                                    ui.gatewayRunning -> "API :8777"
                                    else -> "ISOLATED"
                                },
                                color = when {
                                    training.isTraining -> SignalLong
                                    ui.gatewayRunning -> SignalLong
                                    else -> FoundryAmber
                                },
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        }
                    )
                },
                bottomBar = {
                    if (!isWide) {
                        NavigationBar(
                            containerColor = SurfaceDeck,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            primaryTabs.forEach { mod ->
                                val selected = ui.selectedModule == mod
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { vm.navigateTo(mod) },
                                    icon = { Icon(iconFor(mod), contentDescription = mod.label) },
                                    label = { Text(mod.shortLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = NeuralCyan,
                                        selectedTextColor = NeuralCyan,
                                        indicatorColor = NeuralCyan.copy(alpha = 0.14f),
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted
                                    ),
                                    modifier = Modifier.testTag("nav_${mod.code}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWide) {
                        NavigationRail(containerColor = SurfaceDeck) {
                            Spacer(modifier = Modifier.height(8.dp))
                            primaryTabs.forEach { mod ->
                                NavigationRailItem(
                                    selected = ui.selectedModule == mod,
                                    onClick = { vm.navigateTo(mod) },
                                    icon = { Icon(iconFor(mod), contentDescription = mod.label) },
                                    label = { Text(mod.shortLabel, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Crossfade(
                            targetState = ui.selectedModule,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 840.dp),
                            label = "module_transition"
                        ) { module ->
                            when (module) {
                                FoundryModule.COMMAND_DECK -> CommandDeckScreen(
                                    ui = ui,
                                    acquiredSources = acquiredSources,
                                    hlCandles = hlCandles,
                                    corpus = corpus,
                                    tokenizers = tokenizers,
                                    datasets = datasets,
                                    models = models,
                                    shadows = shadows,
                                    experiences = experiences,
                                    audits = audits,
                                    onNavigate = vm::navigateTo
                                )
                                FoundryModule.DATA_FOUNDRY -> DataFoundryScreen(
                                    ui = ui,
                                    acquiredSources = acquiredSources,
                                    accountFills = accountFills,
                                    datasets = datasets,
                                    externalSources = externalSources,
                                    onSelectPair = vm::selectHyperliquidPair,
                                    onRefreshMarket = vm::fetchHyperliquidMarket,
                                    onToggleWs = vm::toggleHyperliquidWebSocket,
                                    onFetchAccountFills = vm::fetchReadOnlyAccountFills,
                                    onDownloadSource = vm::downloadSource,
                                    onDownloadAll = vm::downloadAllRegisteredSources,
                                    onValidateSource = vm::validateAndPromoteSource,
                                    onDeleteSource = vm::deleteAcquiredSource,
                                    onRegisterSource = vm::registerCustomSource,
                                    onImportLocalFile = vm::importLocalDocument,
                                    onBuildDataset = vm::buildChronologicalDataset,
                                    onProbeCore = vm::probeCoreBridge
                                )
                                FoundryModule.CORPUS_STUDIO -> CorpusStudioScreen(
                                    corpus = corpus,
                                    onAddDoc = vm::addCorpusDocument,
                                    onDeleteDoc = vm::deleteCorpusDocument,
                                    onExportJsonl = vm::exportCorpusJsonl
                                )
                                FoundryModule.TOKENIZER_LAB -> TokenizerLabScreen(
                                    ui = ui,
                                    tokenizers = tokenizers,
                                    onTrainTokenizer = vm::trainBpeTokenizer,
                                    onActivateTokenizer = vm::activateTokenizer,
                                    onInspect = vm::inspectTokenization
                                )
                                FoundryModule.NEURAL_TRAINING -> NeuralTrainingScreen(
                                    ui = ui,
                                    training = training,
                                    models = models,
                                    runs = trainingRuns,
                                    onStartTraining = vm::startTraining,
                                    onStopTraining = vm::stopTraining,
                                    onRunInference = vm::runInferencePlayground
                                )
                                FoundryModule.LIVE_SHADOW -> LiveShadowScreen(
                                    ui = ui,
                                    models = models,
                                    shadows = shadows,
                                    onRefreshMarket = vm::fetchHyperliquidMarket,
                                    onExecuteShadow = vm::executeShadowDecision,
                                    onPromoteToExperience = vm::promoteShadowToExperience
                                )
                                FoundryModule.EXPERIENCE_MEMORY -> ExperienceMemoryScreen(
                                    experiences = experiences,
                                    onUpdateStatus = vm::updateExperienceStatus,
                                    onPromoteVerifiedToCorpus = vm::promoteVerifiedExperiencesToCorpus
                                )
                                FoundryModule.EVALUATION_LAB -> EvaluationLabScreen(
                                    models = models,
                                    reports = evalReports,
                                    onEvaluate = vm::runEvaluation
                                )
                                FoundryModule.REDTEAM_AUDIT -> RedTeamAuditScreen(
                                    models = models,
                                    findings = redTeamFindings,
                                    onRunAudit = vm::runRedTeamAudit
                                )
                                FoundryModule.MODEL_REGISTRY -> ModelRegistryScreen(
                                    models = models,
                                    onPromote = vm::promoteModel,
                                    onSetStage = vm::setModelStage
                                )
                                FoundryModule.UNIVERSAL_GATEWAY -> UniversalGatewayScreen(
                                    ui = ui,
                                    consumers = consumers,
                                    onToggleServer = vm::toggleGatewayServer,
                                    onCreateConsumer = vm::createConsumer,
                                    onToggleConsumer = vm::toggleConsumerEnabled,
                                    onDeleteConsumer = vm::deleteConsumer,
                                    onClearPlainKey = vm::clearPlainApiKey,
                                    onExecuteRequest = vm::executeGatewayConsoleRequest
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
