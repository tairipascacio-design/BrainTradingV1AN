package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.local.EvalReportEntity
import com.example.data.local.GatewayConsumerEntity
import com.example.data.local.ModelRegistryEntity
import com.example.data.local.RedTeamFindingEntity
import com.example.ui.FoundryTransientState
import com.example.ui.components.EmptyFoundryState
import com.example.ui.components.FoundryPanel
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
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
fun EvaluationLabScreen(
    models: List<ModelRegistryEntity>,
    reports: List<EvalReportEntity>,
    onEvaluate: (Long) -> Unit
) {
    var selectedId by remember { mutableStateOf<Long?>(null) }
    val target = models.firstOrNull { it.id == selectedId } ?: models.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeader(
                code = "07",
                title = "Evaluation Lab",
                subtitle = "Evaluación separada de lenguaje y trading sobre conjunto Test cronológico."
            )
        }

        item {
            FoundryPanel {
                if (models.isEmpty()) {
                    Text("No hay modelos entrenados para evaluar.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        models.forEach { m ->
                            FilterChip(
                                selected = target?.id == m.id,
                                onClick = { selectedId = m.id },
                                label = { Text("${m.versionTag} (${m.stage.take(4)})", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { target?.let { onEvaluate(it.id) } },
                        enabled = target != null,
                        colors = ButtonDefaults.buttonColors(containerColor = NeuralCyan, contentColor = VoidBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_run_eval")
                    ) {
                        Text("Evaluar ${target?.versionTag ?: "Modelo"} vs Baseline Aprobado")
                    }
                }
            }
        }

        if (reports.isEmpty()) {
            item {
                EmptyFoundryState(
                    icon = Icons.Default.Assessment,
                    title = "Sin reportes de evaluación",
                    description = "Ejecuta una evaluación sobre el split Test para validar perplexity, accuracy direccional, F1 y sobreajuste."
                )
            }
        } else {
            items(reports, key = { it.id }) { r ->
                FoundryPanel(
                    borderColor = if (r.gateDecision == "PASS") SignalLong.copy(alpha = 0.5f) else SignalShort.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(r.candidateVersion, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(
                                label = r.overfitFlag,
                                color = when (r.overfitFlag) {
                                    "HEALTHY" -> SignalLong
                                    "WARNING" -> FoundryAmber
                                    else -> SignalShort
                                }
                            )
                            StatusPill(
                                label = "GATE ${r.gateDecision}",
                                color = if (r.gateDecision == "PASS") SignalLong else SignalShort
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("PPL (LM)", "%.2f".format(r.languagePerplexity), NeuralCyan, "TokAcc ${(r.languageTokenAcc * 100).toInt()}%", Modifier.weight(1f))
                        MetricTile("Trade Acc", "%.1f%%".format(r.tradingDirectionalAcc * 100), VectorBlue, "F1 ${"%.2f".format(r.tradingMacroF1)}", Modifier.weight(1f))
                        MetricTile("Overfit Gap", "%.3f".format(r.overfitGap), if (r.overfitFlag == "HEALTHY") SignalLong else FoundryAmber, "DD ${"%.2f".format(r.maxDrawdownPct)}%", Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(r.summary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Dataset: ${r.datasetVersion} · Baseline: ${r.baselineVersion ?: "Ninguno"}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
fun RedTeamAuditScreen(
    models: List<ModelRegistryEntity>,
    findings: List<RedTeamFindingEntity>,
    onRunAudit: (Long) -> Unit
) {
    var selectedId by remember { mutableStateOf<Long?>(null) }
    val target = models.firstOrNull { it.id == selectedId } ?: models.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeader(
                code = "08",
                title = "RedTeam Audit",
                subtitle = "Pruebas adversariales: aislamiento WarCore, fuga futura, shock ±9%, colapso e integridad SHA-256."
            )
        }

        item {
            FoundryPanel {
                if (models.isEmpty()) {
                    Text("Entrena un modelo para ejecutar auditoría RedTeam.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        models.forEach { m ->
                            FilterChip(
                                selected = target?.id == m.id,
                                onClick = { selectedId = m.id },
                                label = { Text(m.versionTag, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { target?.let { onRunAudit(it.id) } },
                        enabled = target != null,
                        colors = ButtonDefaults.buttonColors(containerColor = SignalShort, contentColor = TextPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_run_redteam")
                    ) {
                        Text("Ejecutar Suite RedTeam (5 Controles)")
                    }
                }
            }
        }

        if (findings.isEmpty()) {
            item {
                EmptyFoundryState(
                    icon = Icons.Default.Shield,
                    title = "Sin hallazgos de auditoría",
                    description = "Lanza la suite RedTeam antes de promover cualquier modelo candidato."
                )
            }
        } else {
            items(findings, key = { it.id }) { f ->
                val sevColor = when (f.severity) {
                    "PASS" -> SignalLong
                    "WARN" -> FoundryAmber
                    else -> SignalShort
                }
                FoundryPanel(borderColor = sevColor.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(f.checkName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("${f.suiteName} · ${f.modelVersion}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            StatusPill(label = f.severity, color = sevColor)
                            Text(f.metricValue, fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(f.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
fun ModelRegistryScreen(
    models: List<ModelRegistryEntity>,
    onPromote: (Long, Boolean) -> Unit,
    onSetStage: (Long, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeader(
                code = "09",
                title = "Model Registry",
                subtitle = "Linaje de checkpoints .tug7 y compuertas de promoción a producción."
            )
        }

        if (models.isEmpty()) {
            item {
                EmptyFoundryState(
                    icon = Icons.Default.Inventory2,
                    title = "Registro sin modelos",
                    description = "Completa un entrenamiento real en el módulo 04 para generar el primer checkpoint."
                )
            }
        } else {
            items(models, key = { it.id }) { m ->
                val stageColor = when (m.stage) {
                    "APPROVED" -> SignalLong
                    "SHADOW" -> VectorBlue
                    "REJECTED" -> SignalShort
                    "ARCHIVED" -> TextMuted
                    else -> FoundryAmber
                }
                FoundryPanel(borderColor = if (m.stage == "APPROVED") SignalLong else BorderHairline) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.versionTag, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "${m.parameterCount} params · ${m.checkpointBytes / 1024} KB · d=${m.dModel} L=${m.nLayers}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill(label = m.stage, color = stageColor)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(label = "OVERFIT: ${m.overfitStatus}", color = if (m.overfitStatus == "HEALTHY") SignalLong else FoundryAmber)
                        StatusPill(
                            label = "REDTEAM: ${m.redTeamStatus}",
                            color = when (m.redTeamStatus) {
                                "PASS" -> SignalLong
                                "FAIL" -> SignalShort
                                else -> FoundryAmber
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Loss ${"%.3f".format(m.trainLoss)} · Val ${"%.3f".format(m.valLoss)} · PPL ${m.testPerplexity?.let { "%.2f".format(it) } ?: "—"} · TrdAcc ${m.tradingAccuracy?.let { "%.1f%%".format(it * 100) } ?: "—"}",
                        fontFamily = MonoFont,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeuralCyan
                    )
                    Text("Tok: ${m.tokenizerVersion} · DS: ${m.datasetVersion} · SHA: ${m.sha256.take(14)}…", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    if (m.stage != "APPROVED") {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onPromote(m.id, false) },
                                colors = ButtonDefaults.buttonColors(containerColor = SignalLong, contentColor = VoidBlack),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Promover")
                            }
                            OutlinedButton(
                                onClick = { onSetStage(m.id, "REJECTED") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Rechazar", color = SignalShort)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniversalGatewayScreen(
    ui: FoundryTransientState,
    consumers: List<GatewayConsumerEntity>,
    onToggleServer: () -> Unit,
    onCreateConsumer: (String, String, Set<String>) -> Unit,
    onToggleConsumer: (GatewayConsumerEntity) -> Unit,
    onDeleteConsumer: (Long) -> Unit,
    onClearPlainKey: () -> Unit,
    onExecuteRequest: (String, String, String, String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var consumerName by remember { mutableStateOf("Bot-Alpha-v1") }
    var consumerRole by remember { mutableStateOf("BOT") }
    var selectedEndpoint by remember { mutableStateOf("GET /v1/health") }
    var consoleKey by remember { mutableStateOf("") }
    var consoleBody by remember {
        mutableStateOf("""{"symbol":"BTC-PERP","regime":"TRENDING_UP","rsi":61,"ema9":101,"ema21":100,"volatilityPct":0.42,"recentReturnPct":0.6}""")
    }

    val endpoints = listOf(
        "GET /v1/health",
        "GET /v1/models",
        "GET /v1/versions",
        "GET /v1/strategies",
        "POST /v1/chat/completions",
        "POST /v1/trading/analyze",
        "POST /v1/feedback",
        "GET /v1/artifacts/approved"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeader(
                code = "10",
                title = "Universal Gateway",
                subtitle = "API HTTP versionada en loopback · Hyperliquid exclusivo · SHA-256 auth."
            )
        }

        item {
            FoundryPanel(borderColor = if (ui.gatewayRunning) SignalLong else BorderHairline) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Servidor HTTP 127.0.0.1:8777", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(ui.gatewayStatusText, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Switch(
                        checked = ui.gatewayRunning,
                        onCheckedChange = { onToggleServer() },
                        modifier = Modifier.testTag("switch_gateway_server")
                    )
                }
            }
        }

        if (ui.lastCreatedApiKeyPlain != null) {
            item {
                FoundryPanel(borderColor = NeuralCyan) {
                    Text("CLAVE API CREADA (SOLO VISIBLE UNA VEZ)", style = MaterialTheme.typography.labelSmall, color = NeuralCyan)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(ui.lastCreatedApiKeyPlain, fontFamily = MonoFont, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(ui.lastCreatedApiKeyPlain))
                                consoleKey = ui.lastCreatedApiKeyPlain
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeuralCyan, contentColor = VoidBlack)
                        ) { Text("Copiar y Usar en Consola") }
                        OutlinedButton(onClick = onClearPlainKey) { Text("Ocultar") }
                    }
                }
            }
        }

        item {
            FoundryPanel {
                SectionHeader(code = "AUTH", title = "Crear Consumidor API")
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = consumerName,
                    onValueChange = { consumerName = it },
                    label = { Text("Nombre del bot / consumidor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("BOT", "CORE", "RESEARCH", "EXTERNAL").forEach { role ->
                        FilterChip(selected = consumerRole == role, onClick = { consumerRole = role }, label = { Text(role, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = {
                        val scopes = setOf("read:models", "infer:chat", "infer:trading", "write:feedback", "read:artifacts")
                        onCreateConsumer(consumerName, consumerRole, scopes)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VectorBlue, contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_create_consumer")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Generar Clave Bearer SHA-256")
                }
            }
        }

        items(consumers, key = { it.id }) { c ->
            FoundryPanel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("${c.role} · ${c.keyPrefix}… · ${c.requestCount} reqs", fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = c.isEnabled, onCheckedChange = { onToggleConsumer(c) })
                        IconButton(onClick = { onDeleteConsumer(c.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = TextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        item {
            FoundryPanel {
                SectionHeader(code = "TEST", title = "Consola API en Vivo")
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    endpoints.forEach { ep ->
                        FilterChip(
                            selected = selectedEndpoint == ep,
                            onClick = {
                                selectedEndpoint = ep
                                consoleBody = when {
                                    ep.contains("chat") -> """{"prompt":"<SYS> HYPERLIQUID <REGIME> trending_up <MKT> rsi 60 <DECISION>","max_tokens":10}"""
                                    ep.contains("feedback") -> """{"symbol":"BTC-PERP","decision":"LONG","outcome":"FAVORABLE","rewardScore":0.42}"""
                                    else -> """{"symbol":"BTC-PERP","regime":"TRENDING_UP","rsi":61,"ema9":101,"ema21":100,"volatilityPct":0.42,"recentReturnPct":0.6}"""
                                }
                            },
                            label = { Text(ep, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = consoleKey,
                    onValueChange = { consoleKey = it },
                    label = { Text("Bearer API Key (no requerida en /v1/health)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedEndpoint.startsWith("POST")) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = consoleBody,
                        onValueChange = { consoleBody = it },
                        label = { Text("Payload JSON") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val (method, path) = selectedEndpoint.split(" ", limit = 2)
                        onExecuteRequest(method, path, consoleBody, consoleKey)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeuralCyan, contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_gateway_send")
                ) {
                    Text("Enviar Solicitud")
                }
                val resp = ui.lastGatewayResponse
                if (resp != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    StatusPill(
                        label = "HTTP ${resp.statusCode}",
                        color = if (resp.statusCode in 200..299) SignalLong else SignalShort
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = resp.body,
                            fontFamily = MonoFont,
                            style = MaterialTheme.typography.labelSmall,
                            color = NeuralCyan,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
