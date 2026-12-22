package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccountFillEntity
import com.example.data.local.AcquiredSourceEntity
import com.example.data.local.AuditEventEntity
import com.example.data.local.CorpusDocumentEntity
import com.example.data.local.DatasetSnapshotEntity
import com.example.data.local.EvalReportEntity
import com.example.data.local.ExperienceMemoryEntity
import com.example.data.local.ExternalSourceEntity
import com.example.data.local.FoundryDatabase
import com.example.data.local.FoundryStorage
import com.example.data.local.GatewayConsumerEntity
import com.example.data.local.HyperliquidCandleEntity
import com.example.data.local.ModelRegistryEntity
import com.example.data.local.RedTeamFindingEntity
import com.example.data.local.SeedCorpusProvider
import com.example.data.local.ShadowDecisionEntity
import com.example.data.local.TokenizerArtifactEntity
import com.example.data.local.TrainingRunEntity
import com.example.engine.BpeTokenizerEngine
import com.example.engine.ChronologicalDatasetBuilder
import com.example.engine.EvaluationAndRedTeamEngine
import com.example.engine.NanoTransformer
import com.example.engine.TransformerConfig
import com.example.gateway.GatewayHttpResponse
import com.example.gateway.UniversalGatewayServer
import com.example.network.HyperliquidClient
import com.example.network.HyperliquidTrade
import com.example.network.KnowledgeAcquisitionClient
import com.example.network.MarketFetchResult
import com.example.network.MarketSnapshot
import com.example.network.OrderBookLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import kotlin.math.max
import kotlin.math.min

enum class FoundryModule(val code: String, val label: String, val shortLabel: String, val group: String) {
    COMMAND_DECK("00", "Command Deck", "Deck", "CORE"),
    DATA_FOUNDRY("01", "Data Foundry", "Acquire", "PRIORITY 1"),
    CORPUS_STUDIO("02", "My Corpus Studio", "Corpus", "PRIORITY 1"),
    TOKENIZER_LAB("03", "Tokenizer Lab", "Tokens", "PRIORITY 2"),
    NEURAL_TRAINING("04", "Neural Training", "Train", "PRIORITY 2"),
    LIVE_SHADOW("05", "Live Shadow Lab", "Shadow", "LIVE LOOP"),
    EXPERIENCE_MEMORY("06", "Experience Memory", "Memory", "LIVE LOOP"),
    EVALUATION_LAB("07", "Evaluation Lab", "Eval", "GOVERNANCE"),
    REDTEAM_AUDIT("08", "RedTeam Audit", "Audit", "GOVERNANCE"),
    MODEL_REGISTRY("09", "Model Registry", "Models", "GOVERNANCE"),
    UNIVERSAL_GATEWAY("10", "Universal Gateway", "API", "DISTRIBUTION")
}

data class LossPoint(
    val step: Int,
    val trainLoss: Float,
    val valLoss: Float,
    val lmLoss: Float,
    val tradeLoss: Float
)

data class TrainingLiveState(
    val isTraining: Boolean = false,
    val currentStep: Int = 0,
    val totalSteps: Int = 0,
    val trainLoss: Float = 0f,
    val valLoss: Float = 0f,
    val lmLoss: Float = 0f,
    val tradeLoss: Float = 0f,
    val gradNorm: Float = 0f,
    val statusMessage: String = "Bloqueado hasta completar corpus real validado (Paso 5)",
    val lossCurve: List<LossPoint> = emptyList(),
    val activeModelVersion: String = ""
)

data class InferencePreview(
    val prompt: String = "",
    val completion: String = "",
    val action: String = "HOLD",
    val probs: List<Pair<String, Float>> = emptyList(),
    val attentionMatrix: List<List<Float>> = emptyList(),
    val modelVersion: String = ""
)

data class TokenizePreview(
    val input: String = "",
    val pieces: List<String> = emptyList(),
    val ids: List<Int> = emptyList(),
    val decoded: String = "",
    val tokenizerVersion: String = ""
)

data class FoundryTransientState(
    val selectedModule: FoundryModule = FoundryModule.COMMAND_DECK,
    val backStack: List<FoundryModule> = emptyList(),
    val bannerMessage: String? = null,
    val isFetchingMarket: Boolean = false,
    val isAcquiring: Boolean = false,
    val activeDownloadId: Long? = null,
    val marketSnapshot: MarketSnapshot? = null,
    val marketError: String? = null,
    val selectedCoin: String = "BTC",
    val selectedInterval: String = "1m",
    val wsConnected: Boolean = false,
    val wsStatusText: String = "WebSocket Hyperliquid desconectado",
    val liveWsPrice: Double? = null,
    val liveWsBids: List<OrderBookLevel> = emptyList(),
    val liveWsAsks: List<OrderBookLevel> = emptyList(),
    val liveWsLastTrade: HyperliquidTrade? = null,
    val accountFillsStatus: String = "Sin historial personal consultado (solo dirección pública 0x...)",
    val coreOnline: Boolean = false,
    val coreStatusText: String = "CORE complementario no conectado · No requerido",
    val gatewayRunning: Boolean = false,
    val gatewayStatusText: String = "Gateway detenido (127.0.0.1:8777)",
    val lastCreatedApiKeyPlain: String? = null,
    val lastGatewayResponse: GatewayHttpResponse? = null,
    val tokenizePreview: TokenizePreview? = null,
    val inferencePreview: InferencePreview? = null,
    val isBusy: Boolean = false,
    val storageBytes: Long = 0L,
    val warCoreIsolated: Boolean = true
)

class FoundryViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val db = FoundryDatabase.getInstance(application)
    private val dao = db.foundryDao()
    val storage = FoundryStorage(application)
    private val hyperliquidClient = HyperliquidClient()
    private val acquisitionClient = KnowledgeAcquisitionClient()
    private val gatewayServer = UniversalGatewayServer(dao, storage, viewModelScope, 8777)

    private var trainingJob: Job? = null

    val acquiredSources: StateFlow<List<AcquiredSourceEntity>> = dao.observeAcquiredSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val hyperliquidCandles: StateFlow<List<HyperliquidCandleEntity>> = dao.observeHyperliquidCandles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val accountFills: StateFlow<List<AccountFillEntity>> = dao.observeAccountFills()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val corpus: StateFlow<List<CorpusDocumentEntity>> = dao.observeCorpusAsc()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tokenizers: StateFlow<List<TokenizerArtifactEntity>> = dao.observeTokenizers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val datasets: StateFlow<List<DatasetSnapshotEntity>> = dao.observeDatasets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val trainingRuns: StateFlow<List<TrainingRunEntity>> = dao.observeTrainingRuns()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val models: StateFlow<List<ModelRegistryEntity>> = dao.observeModels()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val shadowDecisions: StateFlow<List<ShadowDecisionEntity>> = dao.observeShadowDecisions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val experiences: StateFlow<List<ExperienceMemoryEntity>> = dao.observeExperiences()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val evalReports: StateFlow<List<EvalReportEntity>> = dao.observeEvalReports()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val redTeamFindings: StateFlow<List<RedTeamFindingEntity>> = dao.observeRedTeamFindings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val consumers: StateFlow<List<GatewayConsumerEntity>> = dao.observeConsumers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val auditEvents: StateFlow<List<AuditEventEntity>> = dao.observeAuditEvents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val externalSources: StateFlow<List<ExternalSourceEntity>> = dao.observeExternalSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _ui = MutableStateFlow(
        FoundryTransientState(
            storageBytes = storage.totalStorageBytes(),
            warCoreIsolated = storage.isIsolatedFromWarCore()
        )
    )
    val ui: StateFlow<FoundryTransientState> = _ui.asStateFlow()

    private val _training = MutableStateFlow(TrainingLiveState())
    val training: StateFlow<TrainingLiveState> = _training.asStateFlow()

    init {
        bootstrapSourceRegistryOnly()
    }

    /**
     * Registers ONLY official endpoint definitions and the verified Priority-1 catalog.
     * NEVER seeds synthetic corpus docs or fake market candles!
     */
    private fun bootstrapSourceRegistryOnly() {
        viewModelScope.launch(Dispatchers.IO) {
            if (dao.countExternalSources() == 0) {
                dao.insertExternalSources(SeedCorpusProvider.initialSources())
            }
            if (dao.countAcquiredSources() == 0) {
                dao.insertAcquiredSourcesBatch(acquisitionClient.defaultVerifiedCatalog())
                dao.insertAuditEvent(
                    AuditEventEntity(
                        category = "DATA",
                        action = "REGISTER_VERIFIED_SOURCES",
                        status = "OK",
                        actor = "FOUNDRY_INIT",
                        detail = "Catálogo verificado registrado (Prioridad 1 · Pasos 1-2). Corpus vacío hasta adquirir material real."
                    )
                )
            }
            refreshStorageStats()
        }
    }

    private fun refreshStorageStats() {
        _ui.update {
            it.copy(
                storageBytes = storage.totalStorageBytes(),
                warCoreIsolated = storage.isIsolatedFromWarCore()
            )
        }
    }

    private fun notify(msg: String) = _ui.update { it.copy(bannerMessage = msg) }
    fun clearBanner() = _ui.update { it.copy(bannerMessage = null) }
    fun clearPlainApiKey() = _ui.update { it.copy(lastCreatedApiKeyPlain = null) }

    fun navigateTo(module: FoundryModule) {
        _ui.update { state ->
            if (state.selectedModule == module) state
            else state.copy(
                backStack = (state.backStack + state.selectedModule).takeLast(12),
                selectedModule = module
            )
        }
    }

    fun navigateBack(): Boolean {
        val current = _ui.value
        if (current.selectedModule == FoundryModule.COMMAND_DECK && current.backStack.isEmpty()) return false
        val previous = current.backStack.lastOrNull() ?: FoundryModule.COMMAND_DECK
        _ui.update {
            it.copy(
                selectedModule = previous,
                backStack = if (it.backStack.isNotEmpty()) it.backStack.dropLast(1) else emptyList()
            )
        }
        return true
    }

    // ---- PRIORITY 1 · EXCLUSIVE HYPERLIQUID MARKET ACQUISITION ----
    fun selectHyperliquidPair(coin: String, interval: String) {
        _ui.update { it.copy(selectedCoin = coin, selectedInterval = interval) }
        fetchHyperliquidMarket()
    }

    fun fetchHyperliquidMarket() {
        val coin = _ui.value.selectedCoin
        val interval = _ui.value.selectedInterval
        viewModelScope.launch {
            _ui.update { it.copy(isFetchingMarket = true, marketError = null) }
            when (val res = hyperliquidClient.fetchHyperliquidSnapshot(coin, interval, 80)) {
                is MarketFetchResult.Success -> {
                    val snap = res.snapshot
                    _ui.update {
                        it.copy(
                            isFetchingMarket = false,
                            marketSnapshot = snap,
                            marketError = null,
                            liveWsBids = snap.bids,
                            liveWsAsks = snap.asks
                        )
                    }
                    withContext(Dispatchers.IO) {
                        // Archive raw unmodified JSON strictly under hyperliquid_market/
                        val rawFile = storage.hyperliquidArchiveFile(snap.coin, snap.interval)
                        rawFile.writeText(snap.rawCandlesJson, Charsets.UTF_8)
                        val sha = FoundryStorage.sha256Text(snap.rawCandlesJson)

                        // Persist dedicated Hyperliquid candles table (segregated from external knowledge)
                        val entities = snap.candles.map { c ->
                            HyperliquidCandleEntity(
                                coin = snap.coin,
                                intervalTag = snap.interval,
                                openTime = c.openTime,
                                closeTime = c.closeTime,
                                open = c.open,
                                high = c.high,
                                low = c.low,
                                close = c.close,
                                volume = c.volume,
                                tradeCount = c.tradeCount,
                                markPrice = snap.markPrice,
                                fundingRate = snap.fundingRate,
                                openInterest = snap.openInterest,
                                provenance = snap.source
                            )
                        }
                        dao.insertHyperliquidCandles(entities)

                        // Update Hyperliquid catalog entry with real raw file evidence
                        val hlSource = dao.getAllAcquiredSources().firstOrNull { it.dataClass == "HYPERLIQUID_MARKET" }
                        if (hlSource != null) {
                            dao.updateAcquiredSource(
                                hlSource.copy(
                                    rawFilePath = rawFile.absolutePath,
                                    rawBytes = rawFile.length(),
                                    sha256 = sha,
                                    fetchedAt = System.currentTimeMillis(),
                                    status = "DOWNLOADED",
                                    validationNote = "${snap.coin} (${snap.interval}) ${snap.candles.size} velas + L2 book (${snap.bids.size}x${snap.asks.size}) + funding archivados."
                                )
                            )
                        }

                        markOpenShadowPositions(snap)
                        updateSourceStatus(
                            "HYPERLIQUID_INFO",
                            "ONLINE",
                            "${snap.coin}-PERP ${fmtPrice(snap.latestPrice)} · ${snap.candles.size} velas · Funding ${snap.fundingRate?.let { "%.5f%%".format(it * 100) } ?: "N/D"} · OI ${snap.openInterest?.let { "%.1f".format(it) } ?: "N/D"}"
                        )
                        dao.insertAuditEvent(
                            AuditEventEntity(
                                category = "DATA",
                                action = "FETCH_HYPERLIQUID_INFO",
                                status = "OK",
                                actor = "HYPERLIQUID_INFO_API",
                                detail = "${snap.coin}-PERP (${snap.interval}) ${snap.candles.size} velas · sha:${sha.take(10)}"
                            )
                        )
                        refreshStorageStats()
                    }
                }
                is MarketFetchResult.Error -> {
                    _ui.update { it.copy(isFetchingMarket = false, marketError = res.message) }
                    withContext(Dispatchers.IO) {
                        updateSourceStatus("HYPERLIQUID_INFO", "OFFLINE", res.message)
                        dao.insertAuditEvent(
                            AuditEventEntity(
                                category = "DATA",
                                action = "FETCH_HYPERLIQUID_INFO",
                                status = "ERROR",
                                actor = "HYPERLIQUID_INFO_API",
                                detail = res.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun toggleHyperliquidWebSocket() {
        if (_ui.value.wsConnected) {
            hyperliquidClient.disconnectWebSocket()
            _ui.update { it.copy(wsConnected = false, wsStatusText = "WebSocket Hyperliquid desconectado") }
            viewModelScope.launch(Dispatchers.IO) {
                updateSourceStatus("HYPERLIQUID_WS", "OFFLINE", "Desconectado por operador")
            }
        } else {
            val coin = _ui.value.selectedCoin
            hyperliquidClient.connectWebSocket(
                coin = coin,
                onStatus = { connected, msg ->
                    _ui.update { it.copy(wsConnected = connected, wsStatusText = msg) }
                    viewModelScope.launch(Dispatchers.IO) {
                        updateSourceStatus("HYPERLIQUID_WS", if (connected) "ONLINE" else "OFFLINE", msg)
                    }
                },
                onLiveMid = { mid -> _ui.update { it.copy(liveWsPrice = mid) } },
                onLiveTrade = { tr -> _ui.update { it.copy(liveWsLastTrade = tr) } },
                onLiveBook = { bids, asks -> _ui.update { it.copy(liveWsBids = bids, liveWsAsks = asks) } }
            )
        }
    }

    fun fetchReadOnlyAccountFills(publicAddress: String) {
        viewModelScope.launch {
            _ui.update { it.copy(accountFillsStatus = "Consultando userFills de solo lectura en Hyperliquid...") }
            val res = hyperliquidClient.fetchReadOnlyUserFills(publicAddress)
            if (res.success) {
                withContext(Dispatchers.IO) {
                    val file = storage.accountFillsArchiveFile(publicAddress.take(10))
                    file.writeText(res.rawJson, Charsets.UTF_8)
                    val entities = res.fills.map { f ->
                        AccountFillEntity(
                            walletAddress = publicAddress.trim(),
                            coin = f.coin,
                            side = f.side,
                            price = f.price,
                            size = f.size,
                            closedPnl = f.closedPnl,
                            fee = f.fee,
                            direction = f.direction,
                            oid = f.oid,
                            timestamp = f.timestamp
                        )
                    }
                    dao.clearAccountFills()
                    dao.insertAccountFills(entities)
                    dao.insertAuditEvent(
                        AuditEventEntity(
                            category = "DATA",
                            action = "FETCH_USER_FILLS_ISOLATED",
                            status = "OK",
                            actor = "HYPERLIQUID_READONLY",
                            detail = "${entities.size} fills personales guardados en tabla aislada account_fills."
                        )
                    )
                    refreshStorageStats()
                }
            }
            _ui.update { it.copy(accountFillsStatus = res.message) }
            notify(res.message)
        }
    }

    // ---- PRIORITY 1 · STEPS 1-4: REAL KNOWLEDGE ACQUISITION, ARCHIVAL & VALIDATION ----
    fun registerCustomSource(name: String, category: String, url: String, license: String, format: String) {
        if (name.isBlank() || url.isBlank()) {
            notify("Nombre y URL son obligatorios para registrar la fuente.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertAcquiredSource(
                AcquiredSourceEntity(
                    name = name.trim(),
                    category = category,
                    dataClass = if (category == "HYPERLIQUID_MARKET") "HYPERLIQUID_MARKET" else "EXTERNAL_KNOWLEDGE",
                    origin = "Operator Registered",
                    url = url.trim(),
                    license = license.ifBlank { "Por verificar" },
                    format = format,
                    status = "REGISTERED",
                    validationNote = "Registrada por operador (Paso 2)"
                )
            )
            dao.insertAuditEvent(
                AuditEventEntity(
                    category = "DATA",
                    action = "REGISTER_SOURCE",
                    status = "OK",
                    actor = "OPERATOR",
                    detail = "${name.trim()} ($category / $format)"
                )
            )
            notify("Fuente registrada con procedencia y licencia.")
        }
    }

    fun importLocalDocument(uri: Uri, displayName: String, category: String, license: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: run {
                        notify("No se pudo leer el archivo seleccionado.")
                        return@launch
                    }
                if (bytes.isEmpty()) {
                    notify("El archivo seleccionado está vacío.")
                    return@launch
                }
                val ext = displayName.substringAfterLast('.', "txt").uppercase()
                val fmt = if (ext in listOf("JSON", "JSONL", "CSV", "MD", "TXT")) ext else "TXT"
                val sha = FoundryStorage.sha256(bytes)
                val tempId = System.currentTimeMillis()
                val rawFile = storage.rawSourceFile(category, tempId, fmt)
                rawFile.writeBytes(bytes)
                dao.insertAcquiredSource(
                    AcquiredSourceEntity(
                        name = displayName,
                        category = category,
                        dataClass = "EXTERNAL_KNOWLEDGE",
                        origin = "Archivo Local Importado",
                        url = "local://$displayName",
                        license = license.ifBlank { "Propia / Autorizada por operador" },
                        format = fmt,
                        rawFilePath = rawFile.absolutePath,
                        rawBytes = bytes.size.toLong(),
                        sha256 = sha,
                        fetchedAt = System.currentTimeMillis(),
                        status = "DOWNLOADED",
                        validationNote = "Original local archivado (${bytes.size} B · SHA ${sha.take(10)})"
                    )
                )
                refreshStorageStats()
                notify("Archivo real importado y archivado: $displayName.")
            } catch (e: Exception) {
                notify("Error al importar archivo: ${e.message}")
            }
        }
    }

    fun downloadSource(source: AcquiredSourceEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(isAcquiring = true, activeDownloadId = source.id) }
            if (source.dataClass == "HYPERLIQUID_MARKET") {
                _ui.update { it.copy(isAcquiring = false, activeDownloadId = null) }
                fetchHyperliquidMarket()
                return@launch
            }
            val res = acquisitionClient.downloadAndArchiveSource(source, storage)
            dao.updateAcquiredSource(
                source.copy(
                    rawFilePath = if (res.success) res.rawFilePath else source.rawFilePath,
                    rawBytes = if (res.success) res.rawBytes else source.rawBytes,
                    sha256 = if (res.success) res.sha256 else source.sha256,
                    fetchedAt = if (res.success) System.currentTimeMillis() else source.fetchedAt,
                    status = if (res.success) "DOWNLOADED" else "ERROR",
                    validationNote = res.message
                )
            )
            dao.insertAuditEvent(
                AuditEventEntity(
                    category = "DATA",
                    action = if (res.success) "DOWNLOAD_RAW_OK" else "DOWNLOAD_RAW_ERR",
                    status = if (res.success) "OK" else "ERROR",
                    actor = source.origin,
                    detail = "${source.name}: ${res.message}"
                )
            )
            _ui.update { it.copy(isAcquiring = false, activeDownloadId = null) }
            refreshStorageStats()
            notify(res.message)
        }
    }

    fun downloadAllRegisteredSources() {
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(isAcquiring = true) }
            val all = dao.getAllAcquiredSources()
            var okCount = 0
            for (src in all) {
                if (src.dataClass == "HYPERLIQUID_MARKET") continue
                _ui.update { it.copy(activeDownloadId = src.id) }
                val res = acquisitionClient.downloadAndArchiveSource(src, storage)
                if (res.success) okCount++
                dao.updateAcquiredSource(
                    src.copy(
                        rawFilePath = if (res.success) res.rawFilePath else src.rawFilePath,
                        rawBytes = if (res.success) res.rawBytes else src.rawBytes,
                        sha256 = if (res.success) res.sha256 else src.sha256,
                        fetchedAt = if (res.success) System.currentTimeMillis() else src.fetchedAt,
                        status = if (res.success) "DOWNLOADED" else "ERROR",
                        validationNote = res.message
                    )
                )
            }
            _ui.update { it.copy(isAcquiring = false, activeDownloadId = null) }
            refreshStorageStats()
            notify("Adquisición finalizada: $okCount fuentes externas descargadas y archivadas con SHA-256.")
        }
    }

    fun validateAndPromoteSource(source: AcquiredSourceEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            if (source.rawFilePath.isBlank() || !File(source.rawFilePath).exists()) {
                notify("Primero descarga el archivo original (Paso 3) antes de validar.")
                return@launch
            }
            val existingHashes = dao.getAllCorpusHashes().toSet()
            val res = acquisitionClient.processAndValidateRaw(source, existingHashes)
            if (res.documents.isNotEmpty()) {
                dao.insertCorpusBatch(res.documents)
            }
            val newStatus = if (res.validCount > 0) "PROMOTED" else "VALIDATED"
            dao.updateAcquiredSource(
                source.copy(
                    status = newStatus,
                    validCount = res.validCount,
                    duplicateCount = res.duplicateCount,
                    rejectedCount = res.rejectedCount,
                    validationNote = res.summary
                )
            )
            dao.insertAuditEvent(
                AuditEventEntity(
                    category = "DATA",
                    action = "VALIDATE_AND_PROMOTE",
                    status = if (res.validCount > 0) "OK" else "WARN",
                    actor = "ACQUISITION_PIPELINE",
                    detail = "${source.name} (${source.dataClass}) · ${res.summary}"
                )
            )
            refreshStorageStats()
            notify("${source.name}: ${res.summary}")
        }
    }

    fun deleteAcquiredSource(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteAcquiredSourceById(id)
            notify("Fuente eliminada del registro.")
        }
    }

    fun probeCoreBridge(url: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = hyperliquidClient.probeCoreContract(url)
            _ui.update { it.copy(coreOnline = result.online, coreStatusText = result.message, bannerMessage = result.message) }
            val src = externalSources.value.firstOrNull { it.sourceType == "CORE_API" }
            if (src != null) {
                dao.updateExternalSource(
                    src.copy(
                        baseUrl = url.trim(),
                        status = if (result.online) "ONLINE" else "OFFLINE",
                        lastSyncAt = System.currentTimeMillis(),
                        lastMessage = result.message
                    )
                )
            }
        }
    }

    fun buildChronologicalDataset(embargoCount: Int = 1) {
        viewModelScope.launch(Dispatchers.IO) {
            val docs = dao.getAllCorpusAsc().filter { it.verified }
            if (docs.size < 8) {
                notify("Material insuficiente (${docs.size} docs). Completa los Pasos 1-5 (mínimo 8 documentos reales validados).")
                return@launch
            }
            try {
                val versionTag = "ds-v${datasets.value.size + 1}-${System.currentTimeMillis() % 10000}"
                val (ds, splitMap) = ChronologicalDatasetBuilder.build(
                    versionTag = versionTag,
                    docs = docs,
                    storage = storage,
                    embargoCount = embargoCount
                )
                val file = storage.datasetFile(versionTag)
                dao.insertDataset(ds.toEntity(file.absolutePath))
                docs.forEach { d -> dao.updateCorpus(d.copy(splitTag = splitMap[d.id] ?: "EMBARGO")) }
                dao.insertAuditEvent(
                    AuditEventEntity(
                        category = "DATA",
                        action = "BUILD_DATASET_SPLIT",
                        status = if (ds.leakagePassed) "OK" else "ERROR",
                        actor = "OPERATOR",
                        detail = "$versionTag · train=${ds.train.size} val=${ds.validation.size} test=${ds.test.size}"
                    )
                )
                refreshStorageStats()
                notify("Dataset $versionTag generado (train ${ds.train.size} / val ${ds.validation.size} / test ${ds.test.size}).")
            } catch (e: Exception) {
                notify("Error al crear dataset: ${e.message}")
            }
        }
    }

    // ---- MODULE 02: CORPUS STUDIO ----
    fun addCorpusDocument(title: String, domain: String, content: String, actionLabel: String) {
        if (title.isBlank() || content.isBlank()) {
            notify("Título y contenido son obligatorios.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val clean = content.trim()
            dao.insertCorpus(
                CorpusDocumentEntity(
                    title = title.trim(),
                    domain = domain,
                    dataClass = if (domain == "HYPERLIQUID_MARKET") "HYPERLIQUID_MARKET" else "EXTERNAL_KNOWLEDGE",
                    content = clean,
                    source = "OPERATOR",
                    license = "Verificada por operador",
                    actionLabel = actionLabel,
                    timestamp = System.currentTimeMillis(),
                    contentHash = FoundryStorage.sha256Text(clean),
                    splitTag = "UNASSIGNED",
                    verified = true
                )
            )
            notify("Documento real agregado a My Corpus Studio.")
        }
    }

    fun deleteCorpusDocument(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteCorpusById(id) }
    }

    fun exportCorpusJsonl() {
        viewModelScope.launch(Dispatchers.IO) {
            val docs = dao.getAllCorpusAsc()
            if (docs.isEmpty()) {
                notify("No hay documentos validados para exportar.")
                return@launch
            }
            val outFile = storage.corpusExportFile("export_${System.currentTimeMillis() % 100000}")
            val sb = StringBuilder()
            docs.forEach { d ->
                sb.append(
                    JSONObject()
                        .put("title", d.title)
                        .put("domain", d.domain)
                        .put("dataClass", d.dataClass)
                        .put("source", d.source)
                        .put("originUrl", d.originUrl)
                        .put("license", d.license)
                        .put("action", d.actionLabel)
                        .put("timestamp", d.timestamp)
                        .put("sha256", d.contentHash)
                        .put("content", d.content)
                        .toString()
                ).append('\n')
            }
            outFile.writeText(sb.toString(), Charsets.UTF_8)
            refreshStorageStats()
            notify("Exportado ${outFile.name} (${outFile.length()} bytes).")
        }
    }

    // ---- PRIORITY 2 · MODULE 03: TOKENIZER LAB (STRICTLY GATED) ----
    fun trainBpeTokenizer(targetVocabSize: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val docs = dao.getAllCorpusAsc().map { it.content }
            if (docs.isEmpty()) {
                notify("Bloqueado (Prioridad 1): no se entrena con corpus vacío. Completa adquisición y validación primero.")
                return@launch
            }
            _ui.update { it.copy(isBusy = true) }
            try {
                val versionTag = "bpe-v${tokenizers.value.size + 1}"
                val engine = BpeTokenizerEngine.train(versionTag, docs, targetVocabSize.coerceIn(64, 512))
                val file = storage.tokenizerFile(versionTag)
                val sha = engine.saveTo(file)
                dao.deactivateAllTokenizers()
                dao.insertTokenizer(
                    TokenizerArtifactEntity(
                        versionTag = versionTag,
                        vocabSize = engine.vocabSize,
                        mergesCount = engine.merges.size,
                        specialTokensCount = engine.specialTokens.size,
                        corpusDocCount = docs.size,
                        filePath = file.absolutePath,
                        sha256 = sha,
                        isActive = true
                    )
                )
                refreshStorageStats()
                notify("Tokenizador $versionTag entrenado (${engine.vocabSize} tokens, ${engine.merges.size} merges).")
            } catch (e: Exception) {
                notify("Error al entrenar tokenizador: ${e.message}")
            } finally {
                _ui.update { it.copy(isBusy = false) }
            }
        }
    }

    fun activateTokenizer(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deactivateAllTokenizers()
            dao.activateTokenizer(id)
        }
    }

    fun inspectTokenization(text: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val active = dao.getActiveTokenizer() ?: run {
                notify("Entrena o activa un tokenizador BPE primero.")
                return@launch
            }
            val file = File(active.filePath)
            if (!file.exists()) return@launch
            val tok = BpeTokenizerEngine.loadFrom(file)
            val pieces = tok.encodeToPieces(text, addBos = true, addEos = false)
            val ids = tok.encode(text, addBos = true, addEos = false)
            _ui.update {
                it.copy(tokenizePreview = TokenizePreview(text, pieces, ids.toList(), tok.decode(ids), active.versionTag))
            }
        }
    }

    // ---- PRIORITY 2 · MODULE 04: NEURAL TRAINING (STRICTLY GATED) ----
    fun startTraining(
        dModel: Int,
        nHeads: Int,
        nLayers: Int,
        seqLen: Int,
        totalSteps: Int,
        learningRate: Float,
        lmWeight: Float,
        tradeWeight: Float
    ) {
        if (_training.value.isTraining) return
        trainingJob = viewModelScope.launch(Dispatchers.IO) {
            val corpusCount = dao.countCorpus()
            if (corpusCount == 0) {
                notify("Bloqueado: prohibido entrenar con corpus vacío. Completa Prioridad 1 (Pasos 1-5).")
                return@launch
            }
            val tokMeta = dao.getActiveTokenizer() ?: run {
                notify("Bloqueado: entrena el tokenizador BPE (Paso 6) antes del Transformer.")
                return@launch
            }
            val dsMeta = dao.getLatestDataset() ?: run {
                notify("Bloqueado: genera el snapshot cronológico verificado antes de entrenar.")
                return@launch
            }

            try {
                val tokenizer = BpeTokenizerEngine.loadFrom(File(tokMeta.filePath))
                val dataset = ChronologicalDatasetBuilder.loadFrom(File(dsMeta.filePath))
                val cleanDModel = dModel.coerceIn(16, 48)
                val cleanHeads = if (cleanDModel % nHeads == 0) nHeads else 2
                val cfg = TransformerConfig(
                    vocabSize = tokenizer.vocabSize,
                    dModel = cleanDModel,
                    nHeads = cleanHeads,
                    nLayers = nLayers.coerceIn(1, 2),
                    seqLen = seqLen.coerceIn(12, 24),
                    dFf = cleanDModel * 2
                )
                val model = NanoTransformer(cfg, seed = System.currentTimeMillis())
                val versionTag = "tug7-hl-v${models.value.size + 1}-${cleanDModel}d${cfg.nLayers}l"

                val trainEncoded = dataset.train.mapNotNull { s ->
                    val ids = tokenizer.encode(s.text, addBos = true, addEos = true)
                    if (ids.size < 2) null else Triple(ids.dropLast(1).take(cfg.seqLen).toIntArray(), ids.drop(1).take(cfg.seqLen).toIntArray(), s.actionIndex)
                }
                val valEncoded = dataset.validation.mapNotNull { s ->
                    val ids = tokenizer.encode(s.text, addBos = true, addEos = true)
                    if (ids.size < 2) null else Triple(ids.dropLast(1).take(cfg.seqLen).toIntArray(), ids.drop(1).take(cfg.seqLen).toIntArray(), s.actionIndex)
                }
                if (trainEncoded.isEmpty()) {
                    notify("El split de entrenamiento está vacío.")
                    return@launch
                }

                val ckptFile = storage.checkpointFile(versionTag, totalSteps)
                val startedAt = System.currentTimeMillis()
                val runId = dao.insertTrainingRun(
                    TrainingRunEntity(
                        modelVersion = versionTag,
                        tokenizerVersion = tokMeta.versionTag,
                        datasetVersion = dsMeta.versionTag,
                        status = "RUNNING",
                        dModel = cfg.dModel,
                        nHeads = cfg.nHeads,
                        nLayers = cfg.nLayers,
                        seqLen = cfg.seqLen,
                        learningRate = learningRate,
                        weightDecay = 0.01f,
                        lmLossWeight = lmWeight,
                        tradeLossWeight = tradeWeight,
                        totalSteps = totalSteps,
                        completedSteps = 0,
                        lastTrainLoss = 0f,
                        lastValLoss = 0f,
                        lastLmLoss = 0f,
                        lastTradeLoss = 0f,
                        checkpointPath = ckptFile.absolutePath,
                        lossHistoryJson = "[]",
                        startedAt = startedAt
                    )
                )

                val curve = mutableListOf<LossPoint>()
                _training.value = TrainingLiveState(
                    isTraining = true,
                    totalSteps = totalSteps,
                    activeModelVersion = versionTag,
                    statusMessage = "Entrenando ${model.parameterCount} parámetros..."
                )

                var lastTrain = 0f; var lastVal = 0f; var lastLm = 0f; var lastTrade = 0f; var lastGrad = 0f
                val rng = java.util.Random(42)
                val evalInterval = max(1, totalSteps / 20)
                val batchSize = min(4, trainEncoded.size)

                for (step in 1..totalSteps) {
                    if (trainingJob?.isCancelled == true) break
                    val batch = List(batchSize) { trainEncoded[rng.nextInt(trainEncoded.size)] }
                    val lr = NanoTransformer.cosineLr(step, totalSteps, learningRate)
                    val res = model.trainBatch(batch, lr, 0.01f, lmWeight, tradeWeight)
                    lastTrain = res.totalLoss; lastLm = res.lmLoss; lastTrade = res.tradeLoss; lastGrad = res.gradNorm

                    if (step == 1 || step % evalInterval == 0 || step == totalSteps) {
                        var vSum = 0f
                        valEncoded.forEach { (inp, tgt, act) ->
                            val (vl, vt) = model.evaluateSample(inp, tgt, act, lmWeight, tradeWeight)
                            vSum += lmWeight * vl + tradeWeight * vt
                        }
                        lastVal = if (valEncoded.isNotEmpty()) vSum / valEncoded.size else lastTrain
                        curve.add(LossPoint(step, lastTrain, lastVal, lastLm, lastTrade))
                    }
                    _training.update {
                        it.copy(
                            currentStep = step,
                            trainLoss = lastTrain,
                            valLoss = lastVal,
                            lmLoss = lastLm,
                            tradeLoss = lastTrade,
                            gradNorm = lastGrad,
                            lossCurve = curve.toList(),
                            statusMessage = "Paso $step/$totalSteps · lr=${"%.4f".format(lr)} · ∇=${"%.2f".format(lastGrad)}"
                        )
                    }
                }

                val (bytes, sha) = model.saveCheckpoint(ckptFile)
                val historyArr = JSONArray()
                curve.forEach { historyArr.put(JSONObject().put("s", it.step).put("tr", it.trainLoss).put("va", it.valLoss)) }
                val finalStatus = if (trainingJob?.isCancelled == true) "STOPPED" else "COMPLETED"
                dao.updateTrainingRun(
                    TrainingRunEntity(
                        id = runId, modelVersion = versionTag, tokenizerVersion = tokMeta.versionTag,
                        datasetVersion = dsMeta.versionTag, status = finalStatus, dModel = cfg.dModel,
                        nHeads = cfg.nHeads, nLayers = cfg.nLayers, seqLen = cfg.seqLen, learningRate = learningRate,
                        weightDecay = 0.01f, lmLossWeight = lmWeight, tradeLossWeight = tradeWeight,
                        totalSteps = totalSteps, completedSteps = _training.value.currentStep,
                        lastTrainLoss = lastTrain, lastValLoss = lastVal, lastLmLoss = lastLm,
                        lastTradeLoss = lastTrade, checkpointPath = ckptFile.absolutePath,
                        lossHistoryJson = historyArr.toString(), startedAt = startedAt, finishedAt = System.currentTimeMillis()
                    )
                )
                dao.insertModel(
                    ModelRegistryEntity(
                        versionTag = versionTag, stage = "CANDIDATE", tokenizerVersion = tokMeta.versionTag,
                        datasetVersion = dsMeta.versionTag, dModel = cfg.dModel, nHeads = cfg.nHeads,
                        nLayers = cfg.nLayers, seqLen = cfg.seqLen, parameterCount = model.parameterCount,
                        checkpointPath = ckptFile.absolutePath, checkpointBytes = bytes, sha256 = sha,
                        trainLoss = lastTrain, valLoss = lastVal, notes = "Checkpoint $finalStatus ($bytes B)"
                    )
                )
                _training.update { it.copy(isTraining = false, statusMessage = "Finalizado: $versionTag guardado (${bytes / 1024} KB)") }
                refreshStorageStats()
                notify("Entrenamiento completado: $versionTag (CANDIDATE).")
            } catch (e: Exception) {
                _training.update { it.copy(isTraining = false, statusMessage = "Error: ${e.message}") }
            }
        }
    }

    fun stopTraining() {
        trainingJob?.cancel()
        _training.update { it.copy(isTraining = false, statusMessage = "Detenido por operador.") }
    }

    fun runInferencePlayground(modelId: Long?, prompt: String, temperature: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            val modelMeta = (modelId?.let { dao.getModelById(it) }) ?: dao.getApprovedModel() ?: dao.getAllModels().firstOrNull()
                ?: run { notify("No hay modelo entrenado."); return@launch }
            val tokMeta = dao.getTokenizerByVersion(modelMeta.tokenizerVersion) ?: dao.getActiveTokenizer() ?: return@launch
            val model = NanoTransformer.loadCheckpoint(File(modelMeta.checkpointPath))
            val tok = BpeTokenizerEngine.loadFrom(File(tokMeta.filePath))
            val ids = tok.encode(prompt, addBos = true)
            val (genIds, probs) = model.generate(ids, 12, temperature, tok.eosId)
            val (_, attn) = model.predictAction(ids)
            val best = probs.indices.maxByOrNull { probs[it] } ?: 2
            _ui.update {
                it.copy(
                    inferencePreview = InferencePreview(
                        prompt, tok.decode(genIds), BpeTokenizerEngine.indexToAction(best),
                        BpeTokenizerEngine.ACTIONS.mapIndexed { i, label -> label to probs[i] },
                        attn.map { it.toList() }, modelMeta.versionTag
                    )
                )
            }
        }
    }

    // ---- MODULE 05: LIVE SHADOW (STRICTLY HYPERLIQUID ONLY) ----
    fun executeShadowDecision(modelId: Long?) {
        viewModelScope.launch(Dispatchers.IO) {
            var snap = _ui.value.marketSnapshot
            if (snap == null || snap.exchange != "HYPERLIQUID") {
                when (val fetched = hyperliquidClient.fetchHyperliquidSnapshot(_ui.value.selectedCoin, _ui.value.selectedInterval, 80)) {
                    is MarketFetchResult.Success -> {
                        snap = fetched.snapshot
                        _ui.update { it.copy(marketSnapshot = snap) }
                    }
                    is MarketFetchResult.Error -> {
                        notify("Shadow bloqueado: Hyperliquid no disponible (${fetched.message}). No se usan otros exchanges.")
                        return@launch
                    }
                }
            }
            val modelMeta = (modelId?.let { dao.getModelById(it) }) ?: dao.getApprovedModel() ?: dao.getAllModels().firstOrNull()
                ?: run { notify("Entrena primero un modelo (Prioridad 2)."); return@launch }
            val tokMeta = dao.getTokenizerByVersion(modelMeta.tokenizerVersion) ?: dao.getActiveTokenizer() ?: return@launch
            val model = NanoTransformer.loadCheckpoint(File(modelMeta.checkpointPath))
            val tok = BpeTokenizerEngine.loadFrom(File(tokMeta.filePath))

            val prompt = BpeTokenizerEngine.formatMarketPrompt(
                symbol = snap.symbol, regime = snap.regime, rsi = snap.rsi14,
                ema9 = snap.ema9, ema21 = snap.ema21, volatilityPct = snap.volatilityPct, recentReturnPct = snap.recentReturnPct
            )
            val ids = tok.encode(prompt, addBos = true)
            val (genIds, probs) = model.generate(ids, 10, 0.55f, tok.eosId)
            val bestIdx = probs.indices.maxByOrNull { probs[it] } ?: 2
            val action = BpeTokenizerEngine.indexToAction(bestIdx)
            val probsObj = JSONObject()
            BpeTokenizerEngine.ACTIONS.forEachIndexed { idx, label -> probsObj.put(label, probs[idx].toDouble()) }

            dao.insertShadowDecision(
                ShadowDecisionEntity(
                    modelId = modelMeta.id, modelVersion = modelMeta.versionTag,
                    symbol = snap.symbol, intervalTag = snap.interval, candleTs = snap.fetchedAt,
                    referencePrice = snap.latestPrice, latestPrice = snap.latestPrice, action = action,
                    confidence = probs[bestIdx], probsJson = probsObj.toString(),
                    explanation = tok.decode(genIds).ifBlank { "Inferencia Hyperliquid ${snap.symbol} (${snap.regime})" },
                    rsi = snap.rsi14, ema9 = snap.ema9, ema21 = snap.ema21,
                    volatilityPct = snap.volatilityPct, regime = snap.regime, source = snap.source
                )
            )
            notify("Decisión Shadow Hyperliquid registrada: $action en ${snap.symbol} @ ${fmtPrice(snap.latestPrice)}.")
        }
    }

    private suspend fun markOpenShadowPositions(snap: MarketSnapshot) {
        val open = dao.getOpenShadowDecisions().filter { it.symbol == snap.symbol }
        val now = System.currentTimeMillis()
        for (d in open) {
            if (d.referencePrice <= 0.0) continue
            val priceMovePct = (snap.latestPrice - d.referencePrice) / d.referencePrice * 100.0
            val signedMove = when (d.action) {
                "LONG" -> priceMovePct
                "SHORT" -> -priceMovePct
                "REDUCE" -> priceMovePct * 0.5
                else -> 0.0
            }
            val feePct = if (d.action == "HOLD") 0.0 else d.feeBps / 100.0
            val netPct = signedMove - feePct
            val shouldEval = (now - d.createdAt) >= 60_000L || kotlin.math.abs(priceMovePct) >= 0.02
            dao.updateShadowDecision(
                d.copy(
                    latestPrice = snap.latestPrice,
                    mfePct = max(d.mfePct, signedMove),
                    maePct = min(d.maePct, signedMove),
                    grossReturnPct = signedMove,
                    netReturnPct = netPct,
                    status = if (shouldEval) "EVALUATED" else "OPEN",
                    evaluatedAt = if (shouldEval) now else d.evaluatedAt
                )
            )
        }
    }

    fun promoteShadowToExperience(decision: ShadowDecisionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = JSONObject()
                .put("exchange", "HYPERLIQUID").put("symbol", decision.symbol).put("regime", decision.regime)
                .put("rsi", decision.rsi).put("refPrice", decision.referencePrice).put("latestPrice", decision.latestPrice)
                .toString()
            val outcome = when {
                decision.action == "HOLD" -> "NEUTRAL_HOLD"
                decision.netReturnPct > 0 -> "FAVORABLE"
                decision.netReturnPct < 0 -> "ADVERSE"
                else -> "FLAT"
            }
            dao.insertExperience(
                ExperienceMemoryEntity(
                    source = "HYPERLIQUID_SHADOW", symbol = decision.symbol, contextJson = ctx,
                    decision = decision.action, outcome = outcome, rewardScore = decision.netReturnPct,
                    evaluationNote = "MFE ${"%.3f".format(decision.mfePct)}% · MAE ${"%.3f".format(decision.maePct)}% · neto ${"%.3f".format(decision.netReturnPct)}%",
                    qualityStatus = "PENDING"
                )
            )
            dao.updateShadowDecision(decision.copy(status = "PROMOTED_EXP"))
            notify("Experiencia Hyperliquid enviada a Memoria (PENDING).")
        }
    }

    // ---- MODULE 06-10 ----
    fun updateExperienceStatus(exp: ExperienceMemoryEntity, status: String) {
        viewModelScope.launch(Dispatchers.IO) { dao.updateExperience(exp.copy(qualityStatus = status)) }
    }

    fun promoteVerifiedExperiencesToCorpus() {
        viewModelScope.launch(Dispatchers.IO) {
            val verified = dao.getVerifiedExperiences().filter { it.usedInDatasetVersion == null }
            if (verified.isEmpty()) { notify("No hay experiencias VERIFIED pendientes."); return@launch }
            val batchTag = "exp-hl-${System.currentTimeMillis() % 10000}"
            verified.forEach { e ->
                val text = "<SYS> HYPERLIQUID_EXPERIENCE <MKT> ${e.symbol} source ${e.source} <DECISION> ${e.decision} <REASON> ${e.outcome} <SCORE> ${e.rewardScore}"
                dao.insertCorpus(
                    CorpusDocumentEntity(
                        title = "Exp HL ${e.symbol} ${e.decision}", domain = "HYPERLIQUID_MARKET",
                        dataClass = "HYPERLIQUID_MARKET", content = text, source = "HYPERLIQUID_SHADOW",
                        license = "Interna verificada", actionLabel = e.decision, timestamp = e.timestamp,
                        contentHash = FoundryStorage.sha256Text(text), splitTag = "UNASSIGNED", verified = true
                    )
                )
                dao.updateExperience(e.copy(usedInDatasetVersion = batchTag))
            }
            notify("${verified.size} experiencias Hyperliquid incorporadas al corpus candidato.")
        }
    }

    fun runEvaluation(modelId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val candidateMeta = dao.getModelById(modelId) ?: return@launch
                val baselineMeta = dao.getApprovedModel()?.takeIf { it.id != candidateMeta.id }
                val tokMeta = dao.getTokenizerByVersion(candidateMeta.tokenizerVersion) ?: dao.getActiveTokenizer() ?: return@launch
                val dsMeta = dao.getLatestDataset() ?: run { notify("No hay dataset cronológico."); return@launch }
                val report = EvaluationAndRedTeamEngine.evaluateModel(
                    candidateMeta, NanoTransformer.loadCheckpoint(File(candidateMeta.checkpointPath)),
                    baselineMeta, baselineMeta?.let { runCatching { NanoTransformer.loadCheckpoint(File(it.checkpointPath)) }.getOrNull() },
                    BpeTokenizerEngine.loadFrom(File(tokMeta.filePath)),
                    ChronologicalDatasetBuilder.loadFrom(File(dsMeta.filePath)),
                    dao.getShadowDecisionsForModel(candidateMeta.id)
                )
                dao.insertEvalReport(report)
                dao.updateModel(
                    candidateMeta.copy(
                        testPerplexity = report.languagePerplexity,
                        tradingAccuracy = report.tradingDirectionalAcc,
                        maxDrawdownPct = report.maxDrawdownPct,
                        overfitStatus = report.overfitFlag
                    )
                )
                notify("Evaluación (${report.gateDecision}): ${report.summary}")
            } catch (e: Exception) { notify("Error al evaluar: ${e.message}") }
        }
    }

    fun runRedTeamAudit(modelId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val modelMeta = dao.getModelById(modelId) ?: return@launch
                val tokMeta = dao.getTokenizerByVersion(modelMeta.tokenizerVersion) ?: dao.getActiveTokenizer() ?: return@launch
                val findings = EvaluationAndRedTeamEngine.runRedTeamSuite(
                    modelMeta, NanoTransformer.loadCheckpoint(File(modelMeta.checkpointPath)),
                    BpeTokenizerEngine.loadFrom(File(tokMeta.filePath)), dao.getLatestDataset(), storage
                )
                dao.insertRedTeamFindings(findings)
                val worst = when {
                    findings.any { it.severity == "FAIL" } -> "FAIL"
                    findings.any { it.severity == "WARN" } -> "WARN"
                    else -> "PASS"
                }
                dao.updateModel(modelMeta.copy(redTeamStatus = worst))
                notify("RedTeam finalizado: $worst.")
            } catch (e: Exception) { notify("Error en RedTeam: ${e.message}") }
        }
    }

    fun promoteModel(modelId: Long, forceOverride: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val model = dao.getModelById(modelId) ?: return@launch
            val evalPassed = evalReports.value.any { it.candidateModelId == model.id && it.gateDecision == "PASS" }
            if (!evalPassed && !forceOverride) {
                notify("Bloqueado: ejecuta Evaluation Lab con PASS antes de promover.")
                return@launch
            }
            if (model.redTeamStatus == "FAIL" && !forceOverride) {
                notify("Bloqueado: RedTeam en FAIL.")
                return@launch
            }
            dao.archiveCurrentApproved()
            dao.updateModel(model.copy(stage = "APPROVED", promotedAt = System.currentTimeMillis()))
            notify("${model.versionTag} promovido a APPROVED.")
        }
    }

    fun setModelStage(modelId: Long, stage: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val model = dao.getModelById(modelId) ?: return@launch
            if (model.stage == "APPROVED" && stage == "REJECTED") return@launch
            dao.updateModel(model.copy(stage = stage))
        }
    }

    fun toggleGatewayServer() {
        if (gatewayServer.isRunning) {
            gatewayServer.stop { running, msg -> _ui.update { it.copy(gatewayRunning = running, gatewayStatusText = msg) } }
        } else {
            gatewayServer.start { running, msg -> _ui.update { it.copy(gatewayRunning = running, gatewayStatusText = msg) } }
        }
    }

    fun createConsumer(name: String, role: String, scopes: Set<String>) {
        if (name.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = ByteArray(18).also { SecureRandom().nextBytes(it) }
            val secret = "tug7_" + bytes.joinToString("") { "%02x".format(it) }
            dao.insertConsumer(
                GatewayConsumerEntity(
                    name = name.trim(), role = role, keyPrefix = secret.take(12),
                    keyHashSha256 = FoundryStorage.sha256Text(secret),
                    scopesCsv = scopes.joinToString(","), isEnabled = true
                )
            )
            _ui.update { it.copy(lastCreatedApiKeyPlain = secret) }
        }
    }

    fun toggleConsumerEnabled(consumer: GatewayConsumerEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.updateConsumer(consumer.copy(isEnabled = !consumer.isEnabled)) }
    }

    fun deleteConsumer(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteConsumerById(id) }
    }

    fun executeGatewayConsoleRequest(method: String, path: String, body: String, bearerKey: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val auth = if (bearerKey.isNotBlank()) "Bearer ${bearerKey.trim()}" else null
            val resp = gatewayServer.dispatchRequest(method, path, body, auth, path == "/v1/health")
            _ui.update { it.copy(lastGatewayResponse = resp) }
        }
    }

    private suspend fun updateSourceStatus(sourceType: String, status: String, message: String) {
        val src = externalSources.value.firstOrNull { it.sourceType == sourceType } ?: return
        dao.updateExternalSource(src.copy(status = status, lastSyncAt = System.currentTimeMillis(), lastMessage = message))
    }

    override fun onCleared() {
        trainingJob?.cancel()
        hyperliquidClient.disconnectWebSocket()
        gatewayServer.stop { _, _ -> }
        super.onCleared()
    }

    companion object {
        fun fmtPrice(price: Double): String =
            if (price >= 1000) "$%,.2f".format(price) else "$%.4f".format(price)
    }
}
