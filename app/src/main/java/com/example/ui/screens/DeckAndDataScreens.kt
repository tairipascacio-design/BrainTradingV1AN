package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountFillEntity
import com.example.data.local.AcquiredSourceEntity
import com.example.data.local.AuditEventEntity
import com.example.data.local.CorpusDocumentEntity
import com.example.data.local.DatasetSnapshotEntity
import com.example.data.local.ExperienceMemoryEntity
import com.example.data.local.ExternalSourceEntity
import com.example.data.local.HyperliquidCandleEntity
import com.example.data.local.ModelRegistryEntity
import com.example.data.local.ShadowDecisionEntity
import com.example.data.local.TokenizerArtifactEntity
import com.example.network.HyperliquidClient
import com.example.ui.FoundryModule
import com.example.ui.FoundryTransientState
import com.example.ui.FoundryViewModel
import com.example.ui.components.ActionBadge
import com.example.ui.components.CircularLoopDiagram
import com.example.ui.components.EmptyFoundryState
import com.example.ui.components.FoundryPanel
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.SparklineCandlesChart
import com.example.ui.components.StatusPill
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.FoundryAmber
import com.example.ui.theme.MonoFont
import com.example.ui.theme.NeuralCyan
import com.example.ui.theme.SignalLong
import com.example.ui.theme.SignalShort
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VectorBlue
import com.example.ui.theme.VoidBlack

@Composable
fun CommandDeckScreen(
    ui: FoundryTransientState,
    acquiredSources: List<AcquiredSourceEntity>,
    hlCandles: List<HyperliquidCandleEntity>,
    corpus: List<CorpusDocumentEntity>,
    tokenizers: List<TokenizerArtifactEntity>,
    datasets: List<DatasetSnapshotEntity>,
    models: List<ModelRegistryEntity>,
    shadows: List<ShadowDecisionEntity>,
    experiences: List<ExperienceMemoryEntity>,
    audits: List<AuditEventEntity>,
    onNavigate: (FoundryModule) -> Unit
) {
    val activeTok = tokenizers.firstOrNull { it.isActive }
    val approvedModel = models.firstOrNull { it.stage == "APPROVED" }
    val downloadedCount = acquiredSources.count { it.rawBytes > 0L }
    val validatedCount = acquiredSources.count { it.status == "VALIDATED" || it.status == "PROMOTED" }
    val extDocsCount = corpus.count { it.dataClass == "EXTERNAL_KNOWLEDGE" }
    val hlDocsCount = corpus.count { it.dataClass == "HYPERLIQUID_MARKET" }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.foundry_hero_banner_1797881757899),
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(VoidBlack.copy(alpha = 0.2f), VoidBlack.copy(alpha = 0.92f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(label = "HYPERLIQUID ONLY", color = NeuralCyan)
                        StatusPill(
                            label = if (ui.warCoreIsolated) "WARCORE ISOLATED" else "CHECK",
                            color = if (ui.warCoreIsolated) SignalLong else SignalShort
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "TUG777 BRAIN FOUNDRY",
                        style = MaterialTheme.typography.displaySmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Prioridad 1: Adquisición real → Prioridad 2: Construcción del cerebro",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // PRIORITY 1 REAL EVIDENCE CHECKLIST
        item {
            FoundryPanel(borderColor = NeuralCyan.copy(alpha = 0.45f)) {
                SectionHeader(
                    code = "P1",
                    title = "Orden de Trabajo · Pasos 1–4",
                    subtitle = "Sin corpus vacíos ni datos inventados. Evidencia real verificable:"
                )
                Spacer(modifier = Modifier.height(8.dp))
                PhaseCheckRow("1. Fuentes reales registradas (Leng, Fin, Est, Rie, Not, HL)", acquiredSources.isNotEmpty(), "${acquiredSources.size} fuentes")
                PhaseCheckRow("2. Origen, URL, licencia y formato documentados", acquiredSources.any { it.license.isNotBlank() }, "${acquiredSources.count { it.license.isNotBlank() }} reg.")
                PhaseCheckRow("3. Originales descargados y archivados con SHA-256", downloadedCount > 0, "$downloadedCount/${acquiredSources.size}")
                PhaseCheckRow("4. Procesado, limpieza, deduplicación y validación", validatedCount > 0, "$validatedCount validadas")
                PhaseCheckRow("5. Corpus propios reales (My Corpus Studio)", corpus.isNotEmpty(), "$extDocsCount ext · $hlDocsCount HL")
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onNavigate(FoundryModule.DATA_FOUNDRY) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeuralCyan, contentColor = VoidBlack),
                    modifier = Modifier.fillMaxWidth().testTag("btn_go_acquire")
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Abrir Data Foundry (Adquisición & Hyperliquid)")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile("HL Velas", hlCandles.size.toString(), NeuralCyan, "Exclusivo HL", Modifier.weight(1f))
                MetricTile("Corpus Real", corpus.size.toString(), if (corpus.isNotEmpty()) SignalLong else FoundryAmber, "$extDocsCount ext/$hlDocsCount HL", Modifier.weight(1f))
                MetricTile("Modelo", approvedModel?.versionTag?.take(9) ?: "LOCKED", if (approvedModel != null) SignalLong else TextMuted, activeTok?.versionTag ?: "Sin BPE", Modifier.weight(1f))
            }
        }

        item {
            FoundryPanel {
                SectionHeader(
                    code = "LOOP",
                    title = "Retroalimentación Circular",
                    subtitle = "Mercado exclusivo Hyperliquid · cero ejecución · cero claves privadas."
                )
                Spacer(modifier = Modifier.height(6.dp))
                CircularLoopDiagram(
                    coreOnline = ui.coreOnline,
                    hasApprovedModel = approvedModel != null,
                    gatewayRunning = ui.gatewayRunning,
                    shadowCount = shadows.size
                )
            }
        }

        item {
            FoundryPanel {
                SectionHeader(code = "OPS", title = "Acceso a Módulos")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile("01 Acquire", Icons.Default.CloudDownload, NeuralCyan) { onNavigate(FoundryModule.DATA_FOUNDRY) }
                    QuickActionTile("02 Corpus", Icons.Default.Storage, VectorBlue) { onNavigate(FoundryModule.CORPUS_STUDIO) }
                    QuickActionTile("03 BPE", Icons.Default.AutoAwesome, if (corpus.isNotEmpty()) SignalLong else TextMuted) { onNavigate(FoundryModule.TOKENIZER_LAB) }
                    QuickActionTile("04 Train", Icons.Default.Hub, if (activeTok != null) SignalLong else TextMuted) { onNavigate(FoundryModule.NEURAL_TRAINING) }
                    QuickActionTile("05 Shadow", Icons.Default.ShowChart, FoundryAmber) { onNavigate(FoundryModule.LIVE_SHADOW) }
                    QuickActionTile("08 RedTeam", Icons.Default.Shield, SignalShort) { onNavigate(FoundryModule.REDTEAM_AUDIT) }
                    QuickActionTile("10 API", Icons.Default.Lan, NeuralCyan) { onNavigate(FoundryModule.UNIVERSAL_GATEWAY) }
                }
            }
        }

        item {
            FoundryPanel {
                SectionHeader(code = "STATUS", title = "Estado Verificado")
                Spacer(modifier = Modifier.height(8.dp))
                ReadinessRow("Referencia exclusiva de mercado: Hyperliquid", if (hlCandles.isNotEmpty()) "CONNECTED" else "READY", if (hlCandles.isNotEmpty()) SignalLong else VectorBlue)
                ReadinessRow("WebSocket Hyperliquid (wss://api.hyperliquid.xyz/ws)", if (ui.wsConnected) "LIVE" else "OFFLINE", if (ui.wsConnected) SignalLong else FoundryAmber)
                ReadinessRow("Liquidaciones históricas (API Info pública)", "NO DISPONIBLE", FoundryAmber)
                ReadinessRow("Prioridad 2 · Tokenizador / Transformer", if (corpus.isNotEmpty()) "UNLOCKED" else "PENDING P1", if (corpus.isNotEmpty()) SignalLong else FoundryAmber)
                ReadinessRow("CORE complementario (opcional)", if (ui.coreOnline) "CONNECTED" else "INDEPENDENT", if (ui.coreOnline) SignalLong else TextMuted)
            }
        }

        item {
            FoundryPanel {
                SectionHeader(code = "AUDIT", title = "Trazabilidad Reciente")
                Spacer(modifier = Modifier.height(6.dp))
                if (audits.isEmpty()) {
                    Text("Sin eventos aún.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                } else {
                    audits.take(6).forEach { ev ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = ev.category,
                                color = when (ev.status) {
                                    "ERROR" -> SignalShort
                                    "WARN" -> FoundryAmber
                                    else -> NeuralCyan
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.action, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                Text(ev.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PhaseCheckRow(label: String, done: Boolean, evidence: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (done) SignalLong else TextMuted,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = if (done) TextPrimary else TextSecondary, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(6.dp))
        Text(evidence, fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = if (done) SignalLong else FoundryAmber)
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.testTag("quick_$label").clickable(onClick = onClick),
        color = SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
        }
    }
}

@Composable
private fun ReadinessRow(label: String, status: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(8.dp))
        StatusPill(label = status, color = color)
    }
}

@Composable
fun DataFoundryScreen(
    ui: FoundryTransientState,
    acquiredSources: List<AcquiredSourceEntity>,
    accountFills: List<AccountFillEntity>,
    datasets: List<DatasetSnapshotEntity>,
    externalSources: List<ExternalSourceEntity>,
    onSelectPair: (String, String) -> Unit,
    onRefreshMarket: () -> Unit,
    onToggleWs: () -> Unit,
    onFetchAccountFills: (String) -> Unit,
    onDownloadSource: (AcquiredSourceEntity) -> Unit,
    onDownloadAll: () -> Unit,
    onValidateSource: (AcquiredSourceEntity) -> Unit,
    onDeleteSource: (Long) -> Unit,
    onRegisterSource: (String, String, String, String, String) -> Unit,
    onImportLocalFile: (Uri, String, String, String) -> Unit,
    onBuildDataset: (Int) -> Unit,
    onProbeCore: (String) -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf("ADQUISICIÓN") } // ADQUISICIÓN, HYPERLIQUID, CUENTA
    var showRegisterDialog by remember { mutableStateOf(false) }
    var embargoCount by remember { mutableIntStateOf(1) }
    var walletInput by remember { mutableStateOf("") }
    var coreUrl by remember { mutableStateOf("http://127.0.0.1:9000") }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            var name = "documento_local.txt"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) name = c.getString(idx) ?: name
            }
            onImportLocalFile(uri, name, "FINANCE", "Propia / Autorizada")
        }
    }

    if (showRegisterDialog) {
        RegisterSourceDialog(
            onDismiss = { showRegisterDialog = false },
            onSave = { name, cat, url, lic, fmt ->
                onRegisterSource(name, cat, url, lic, fmt)
                showRegisterDialog = false
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeader(
                code = "01",
                title = "Data Foundry",
                subtitle = "Prioridad 1 · Fuentes reales verificadas & Hyperliquid exclusivo."
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ADQUISICIÓN", "HYPERLIQUID", "CUENTA").forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        when (activeTab) {
            "ADQUISICIÓN" -> {
                item {
                    FoundryPanel(borderColor = NeuralCyan.copy(alpha = 0.4f)) {
                        Text(
                            "Separación estricta: el conocimiento externo (arXiv, Wikipedia, Fed RSS, libros) nunca se mezcla con series de mercado de Hyperliquid.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onDownloadAll,
                                enabled = !ui.isAcquiring,
                                colors = ButtonDefaults.buttonColors(containerColor = NeuralCyan, contentColor = VoidBlack),
                                modifier = Modifier.weight(1f).testTag("btn_download_all")
                            ) {
                                Text(if (ui.isAcquiring) "Descargando..." else "Descargar Todas")
                            }
                            OutlinedButton(
                                onClick = { filePicker.launch(arrayOf("text/*", "application/json", "*/*")) },
                                modifier = Modifier.testTag("btn_import_local")
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Local")
                            }
                            IconButton(onClick = { showRegisterDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = "Registrar fuente", tint = NeuralCyan)
                            }
                        }
                    }
                }

                items(acquiredSources, key = { it.id }) { src ->
                    val statusColor = when (src.status) {
                        "PROMOTED" -> SignalLong
                        "VALIDATED" -> NeuralCyan
                        "DOWNLOADED" -> VectorBlue
                        "ERROR", "UNAVAILABLE" -> SignalShort
                        else -> FoundryAmber
                    }
                    FoundryPanel(borderColor = if (src.dataClass == "HYPERLIQUID_MARKET") NeuralCyan.copy(alpha = 0.5f) else BorderHairline) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(src.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    StatusPill(label = src.category, color = if (src.dataClass == "HYPERLIQUID_MARKET") NeuralCyan else VectorBlue)
                                    StatusPill(label = src.status, color = statusColor)
                                }
                            }
                            IconButton(onClick = { onDeleteSource(src.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Origen: ${src.origin} · Formato: ${src.format} · Licencia: ${src.license}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(src.url, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (src.rawBytes > 0) {
                            Text("Archivo raw: ${src.rawBytes} B · SHA: ${src.sha256.take(16)}…", fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = NeuralCyan)
                        }
                        if (src.validationNote.isNotBlank()) {
                            Text(src.validationNote, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onDownloadSource(src) },
                                enabled = !ui.isAcquiring,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (ui.activeDownloadId == src.id) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = NeuralCyan)
                                } else {
                                    Text(if (src.dataClass == "HYPERLIQUID_MARKET") "Capturar HL" else "3. Descargar")
                                }
                            }
                            Button(
                                onClick = { onValidateSource(src) },
                                enabled = src.rawBytes > 0L,
                                colors = ButtonDefaults.buttonColors(containerColor = SignalLong, contentColor = VoidBlack),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("4. Validar→Corpus")
                            }
                        }
                    }
                }

                item {
                    FoundryPanel {
                        SectionHeader(
                            code = "SPLIT",
                            title = "Snapshot Cronológico (Train/Val/Test)",
                            subtitle = "Sin fuga futura. Requiere mínimo 8 docs reales en corpus."
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Embargo gap:", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0, 1, 2).forEach { g ->
                                    FilterChip(selected = embargoCount == g, onClick = { embargoCount = g }, label = { Text("$g", style = MaterialTheme.typography.labelSmall) })
                                }
                            }
                        }
                        Button(
                            onClick = { onBuildDataset(embargoCount) },
                            colors = ButtonDefaults.buttonColors(containerColor = VectorBlue, contentColor = VoidBlack),
                            modifier = Modifier.fillMaxWidth().testTag("btn_build_dataset")
                        ) {
                            Text("Construir Snapshot Cronológico Verificado")
                        }
                    }
                }

                items(datasets) { ds ->
                    FoundryPanel {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ds.versionTag, style = MaterialTheme.typography.labelMedium, color = NeuralCyan)
                            StatusPill(label = if (ds.leakagePassed) "0 LEAKS" else "LEAK RISK", color = if (ds.leakagePassed) SignalLong else SignalShort)
                        }
                        Text("Train ${ds.trainCount} / Val ${ds.valCount} / Test ${ds.testCount} · SHA ${ds.sha256.take(14)}…", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }

            "HYPERLIQUID" -> {
                item {
                    FoundryPanel(borderColor = NeuralCyan.copy(alpha = 0.5f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(label = "FUENTE EXCLUSIVA: HYPERLIQUID L1", color = NeuralCyan)
                            IconButton(onClick = onRefreshMarket, modifier = Modifier.testTag("btn_refresh_hl")) {
                                if (ui.isFetchingMarket) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NeuralCyan)
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = "Actualizar Hyperliquid", tint = NeuralCyan)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HyperliquidClient.DEFAULT_COINS.forEach { coin ->
                                FilterChip(
                                    selected = ui.selectedCoin == coin,
                                    onClick = { onSelectPair(coin, ui.selectedInterval) },
                                    label = { Text(coin, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            HyperliquidClient.DEFAULT_INTERVALS.forEach { iv ->
                                FilterChip(
                                    selected = ui.selectedInterval == iv,
                                    onClick = { onSelectPair(ui.selectedCoin, iv) },
                                    label = { Text(iv, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ui.wsStatusText, style = MaterialTheme.typography.labelSmall, color = if (ui.wsConnected) SignalLong else TextMuted, modifier = Modifier.weight(1f))
                            Switch(checked = ui.wsConnected, onCheckedChange = { onToggleWs() })
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val snap = ui.marketSnapshot
                        if (snap != null) {
                            val displayPrice = ui.liveWsPrice ?: snap.latestPrice
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(FoundryViewModel.fmtPrice(displayPrice), fontFamily = MonoFont, style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                                    Text("${snap.symbol} · ${snap.source} · ${snap.candles.size} velas", style = MaterialTheme.typography.labelSmall, color = NeuralCyan)
                                }
                                StatusPill(label = snap.regime, color = if (snap.regime == "TRENDING_UP") SignalLong else if (snap.regime == "TRENDING_DOWN") SignalShort else FoundryAmber)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            SparklineCandlesChart(candles = snap.candles)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricTile("Mark", snap.markPrice?.let { FoundryViewModel.fmtPrice(it) } ?: "N/D", TextPrimary, "Oracle ${snap.oraclePrice?.let { FoundryViewModel.fmtPrice(it) } ?: "N/D"}", Modifier.weight(1f))
                                MetricTile("Funding 1h", snap.fundingRate?.let { "%.5f%%".format(it * 100) } ?: "N/D", FoundryAmber, "Hyperliquid", Modifier.weight(1f))
                                MetricTile("Open Int", snap.openInterest?.let { "%.1f".format(it) } ?: "N/D", VectorBlue, "RSI ${"%.1f".format(snap.rsi14)}", Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Liquidaciones: ${snap.liquidationsStatus}", style = MaterialTheme.typography.labelSmall, color = FoundryAmber)
                        } else {
                            Text(
                                ui.marketError ?: "Pulsa refrescar para consultar api.hyperliquid.xyz/info. Si falla, se marca NO DISPONIBLE (nunca se sustituye).",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ui.marketError != null) SignalShort else TextSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onRefreshMarket,
                                colors = ButtonDefaults.buttonColors(containerColor = NeuralCyan, contentColor = VoidBlack),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Consultar Hyperliquid Info API") }
                        }
                    }
                }

                // L2 Order Book
                val bids = ui.liveWsBids.ifEmpty { ui.marketSnapshot?.bids.orEmpty() }
                val asks = ui.liveWsAsks.ifEmpty { ui.marketSnapshot?.asks.orEmpty() }
                if (bids.isNotEmpty() || asks.isNotEmpty()) {
                    item {
                        FoundryPanel {
                            SectionHeader(code = "L2", title = "Order Book Hyperliquid (${ui.selectedCoin})")
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("BIDS", style = MaterialTheme.typography.labelSmall, color = SignalLong)
                                    bids.take(5).forEach { lv ->
                                        Text("${FoundryViewModel.fmtPrice(lv.price)}  ${"%.3f".format(lv.size)}", fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = SignalLong)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("ASKS", style = MaterialTheme.typography.labelSmall, color = SignalShort)
                                    asks.take(5).forEach { lv ->
                                        Text("${FoundryViewModel.fmtPrice(lv.price)}  ${"%.3f".format(lv.size)}", fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = SignalShort)
                                    }
                                }
                            }
                        }
                    }
                }

                // Recent Trades
                val trades = ui.marketSnapshot?.recentTrades.orEmpty()
                if (trades.isNotEmpty()) {
                    item {
                        FoundryPanel {
                            SectionHeader(code = "TAPE", title = "Trades Recientes (${ui.selectedCoin})")
                            Spacer(modifier = Modifier.height(6.dp))
                            trades.take(8).forEach { tr ->
                                val isBuy = tr.side.equals("B", ignoreCase = true)
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(if (isBuy) "BUY" else "SELL", fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = if (isBuy) SignalLong else SignalShort)
                                    Text(FoundryViewModel.fmtPrice(tr.price), fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                    Text("%.4f".format(tr.size), fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }

                item {
                    FoundryPanel {
                        SectionHeader(code = "CORE", title = "TUG777-CORE (Opcional)", subtitle = "Complementario; no requerido para operar.")
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(value = coreUrl, onValueChange = { coreUrl = it }, label = { Text("URL CORE") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(onClick = { onProbeCore(coreUrl) }, modifier = Modifier.fillMaxWidth()) { Text("Verificar Contrato CORE") }
                        Text(ui.coreStatusText, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }

                items(externalSources) { src ->
                    FoundryPanel {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(src.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            StatusPill(label = src.status, color = if (src.status == "ONLINE") SignalLong else FoundryAmber)
                        }
                        Text("${src.contractVersion} · ${src.baseUrl}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }

            "CUENTA" -> {
                item {
                    FoundryPanel(borderColor = FoundryAmber.copy(alpha = 0.5f)) {
                        StatusPill(label = "AISLADO DE DATOS GENERALES · SIN CLAVES PRIVADAS", color = FoundryAmber)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Consulta opcional de historial personal (userFills) usando únicamente dirección pública 0x... de solo lectura en Hyperliquid.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = walletInput,
                            onValueChange = { walletInput = it },
                            label = { Text("Dirección pública Hyperliquid (0x...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onFetchAccountFills(walletInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = VectorBlue, contentColor = VoidBlack),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Consultar userFills (Solo Lectura)")
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(ui.accountFillsStatus, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
                if (accountFills.isEmpty()) {
                    item {
                        EmptyFoundryState(
                            icon = Icons.Default.Verified,
                            title = "Sin historial personal importado",
                            description = "Las operaciones personales jamás se mezclan automáticamente con los datos generales de Hyperliquid."
                        )
                    }
                } else {
                    items(accountFills, key = { it.id }) { f ->
                        FoundryPanel {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${f.coin} · ${f.direction.ifBlank { f.side }}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text("PnL ${"%.3f".format(f.closedPnl)}", fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = if (f.closedPnl >= 0) SignalLong else SignalShort)
                            }
                            Text("Px ${FoundryViewModel.fmtPrice(f.price)} · Sz ${f.size} · Fee ${"%.4f".format(f.fee)}", fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
fun CorpusStudioScreen(
    corpus: List<CorpusDocumentEntity>,
    onAddDoc: (String, String, String, String) -> Unit,
    onDeleteDoc: (Long) -> Unit,
    onExportJsonl: () -> Unit
) {
    var classFilter by remember { mutableStateOf("ALL") } // ALL, EXTERNAL_KNOWLEDGE, HYPERLIQUID_MARKET
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(corpus, classFilter) {
        if (classFilter == "ALL") corpus.reversed()
        else corpus.filter { it.dataClass == classFilter }.reversed()
    }

    if (showAddDialog) {
        AddCorpusDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, domain, content, action ->
                onAddDoc(title, domain, content, action)
                showAddDialog = false
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeader(
                code = "02",
                title = "My Corpus Studio",
                subtitle = "Paso 5 · Solo material real validado (conocimiento externo separado de Hyperliquid).",
                trailing = {
                    Row {
                        IconButton(onClick = onExportJsonl) { Icon(Icons.Default.Download, contentDescription = "Exportar JSONL", tint = VectorBlue) }
                        IconButton(onClick = { showAddDialog = true }) { Icon(Icons.Default.Add, contentDescription = "Agregar documento", tint = NeuralCyan) }
                    }
                }
            )
        }
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL", "EXTERNAL_KNOWLEDGE", "HYPERLIQUID_MARKET").forEach { cls ->
                    FilterChip(selected = classFilter == cls, onClick = { classFilter = cls }, label = { Text(cls, style = MaterialTheme.typography.labelSmall) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyFoundryState(
                    icon = Icons.Default.Storage,
                    title = "Corpus real aún vacío (Prioridad 1)",
                    description = "Descarga, archiva y valida fuentes reales en el módulo 01 (Data Foundry) antes de construir el corpus y entrenar."
                )
            }
        } else {
            items(filtered, key = { it.id }) { doc ->
                FoundryPanel {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(doc.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                StatusPill(label = doc.domain, color = if (doc.dataClass == "HYPERLIQUID_MARKET") NeuralCyan else VectorBlue)
                                ActionBadge(doc.actionLabel)
                                StatusPill(label = doc.splitTag, color = if (doc.splitTag == "TRAIN") NeuralCyan else TextMuted)
                            }
                        }
                        IconButton(onClick = { onDeleteDoc(doc.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = TextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(doc.content, fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text("${doc.source} · ${doc.license} · sha:${doc.contentHash.take(10)}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun RegisterSourceDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("FINANCE") }
    var url by remember { mutableStateOf("https://") }
    var license by remember { mutableStateOf("Open Access") }
    var format by remember { mutableStateOf("JSON") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar Fuente Real (Paso 2)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL oficial") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = license, onValueChange = { license = it }, label = { Text("Licencia / condiciones") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LANGUAGE", "FINANCE", "STRATEGY", "RISK", "NEWS").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("JSON", "JSONL", "ATOM_XML", "RSS_XML", "TXT").forEach { f ->
                        FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f, style = MaterialTheme.typography.labelSmall) })
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(name, category, url, license, format) }) { Text("Registrar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun AddCorpusDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf("STRATEGY") }
    var action by remember { mutableStateOf("HOLD") }
    var content by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agregar Material Real al Corpus") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LANGUAGE", "FINANCE", "STRATEGY", "RISK", "NEWS").forEach { d ->
                        FilterChip(selected = domain == d, onClick = { domain = d }, label = { Text(d, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LONG", "SHORT", "HOLD", "REDUCE", "CLOSE").forEach { a ->
                        FilterChip(selected = action == a, onClick = { action = a }, label = { Text(a, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Contenido real verificado") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { Button(onClick = { onSave(title, domain, content, action) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
