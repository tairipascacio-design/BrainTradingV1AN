package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ModelRegistryEntity
import com.example.data.local.TokenizerArtifactEntity
import com.example.data.local.TrainingRunEntity
import com.example.ui.FoundryTransientState
import com.example.ui.TrainingLiveState
import com.example.ui.components.ActionBadge
import com.example.ui.components.AttentionHeatmap
import com.example.ui.components.EmptyFoundryState
import com.example.ui.components.FoundryPanel
import com.example.ui.components.LossCurveChart
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.actionColor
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TokenizerLabScreen(
    ui: FoundryTransientState,
    tokenizers: List<TokenizerArtifactEntity>,
    onTrainTokenizer: (Int) -> Unit,
    onActivateTokenizer: (Long) -> Unit,
    onInspect: (String) -> Unit
) {
    var targetVocab by remember { mutableFloatStateOf(160f) }
    var sampleText by remember {
        mutableStateOf("<SYS> HYPERLIQUID <REGIME> trending_up <MKT> btc-perp ema9 above ema21 rsi 61 <DECISION> LONG")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeader(
                code = "03",
                title = "Tokenizer Lab",
                subtitle = "BPE propio y versionado para lenguaje y tokens numéricos de mercado."
            )
        }

        item {
            FoundryPanel {
                Text(
                    text = "Vocabulario objetivo: ${targetVocab.toInt()} tokens (incluye 27 tokens especiales de trading)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
                Slider(
                    value = targetVocab,
                    onValueChange = { targetVocab = it },
                    valueRange = 80f..280f,
                    colors = SliderDefaults.colors(thumbColor = NeuralCyan, activeTrackColor = NeuralCyan)
                )
                Button(
                    onClick = { onTrainTokenizer(targetVocab.toInt()) },
                    enabled = !ui.isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = NeuralCyan, contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_train_bpe")
                ) {
                    Text(if (ui.isBusy) "Entrenando BPE..." else "Entrenar Tokenizador BPE Propio")
                }
            }
        }

        item {
            FoundryPanel {
                SectionHeader(code = "INSPECT", title = "Inspector Encode / Decode")
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = sampleText,
                    onValueChange = { sampleText = it },
                    label = { Text("Entrada de prueba") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onInspect(sampleText) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_inspect_tokens")
                ) {
                    Text("Tokenizar y Verificar Reconstrucción")
                }
                val prev = ui.tokenizePreview
                if (prev != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "${prev.tokenizerVersion} · ${prev.ids.size} tokens generados",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeuralCyan
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        prev.pieces.forEachIndexed { idx, piece ->
                            Surface(
                                color = if (piece.startsWith("<")) NeuralCyan.copy(alpha = 0.16f) else SurfaceElevated,
                                shape = RoundedCornerShape(5.dp),
                                border = BorderStroke(1.dp, if (piece.startsWith("<")) NeuralCyan.copy(0.45f) else BorderHairline)
                            ) {
                                Text(
                                    text = "$piece:${prev.ids.getOrNull(idx) ?: 0}",
                                    fontFamily = MonoFont,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (piece.startsWith("<")) NeuralCyan else TextPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Decode:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text(prev.decoded, fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        if (tokenizers.isEmpty()) {
            item {
                EmptyFoundryState(
                    icon = Icons.Default.AutoAwesome,
                    title = "Sin artefactos BPE aún",
                    description = "Entrena tu primera versión BPE usando el corpus del módulo 02."
                )
            }
        } else {
            items(tokenizers, key = { it.id }) { tok ->
                FoundryPanel(
                    borderColor = if (tok.isActive) NeuralCyan else BorderHairline
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(tok.versionTag, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                "Vocab ${tok.vocabSize} · ${tok.mergesCount} merges · ${tok.corpusDocCount} docs",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text("SHA: ${tok.sha256.take(16)}…", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        if (tok.isActive) {
                            StatusPill(label = "ACTIVE", color = SignalLong)
                        } else {
                            OutlinedButton(onClick = { onActivateTokenizer(tok.id) }) {
                                Text("Activar")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
fun NeuralTrainingScreen(
    ui: FoundryTransientState,
    training: TrainingLiveState,
    models: List<ModelRegistryEntity>,
    runs: List<TrainingRunEntity>,
    onStartTraining: (Int, Int, Int, Int, Int, Float, Float, Float) -> Unit,
    onStopTraining: () -> Unit,
    onRunInference: (Long?, String, Float) -> Unit
) {
    var dModel by remember { mutableIntStateOf(24) }
    var nLayers by remember { mutableIntStateOf(1) }
    var totalSteps by remember { mutableIntStateOf(60) }
    var lr by remember { mutableFloatStateOf(0.015f) }
    var lmWeight by remember { mutableFloatStateOf(0.65f) }

    var inferPrompt by remember {
        mutableStateOf("<SYS> HYPERLIQUID <REGIME> trending_up <MKT> btc-perp ema9 above ema21 rsi 60 <DECISION>")
    }
    var selectedModelId by remember { mutableStateOf<Long?>(null) }
    var temp by remember { mutableFloatStateOf(0.55f) }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeader(
                code = "04",
                title = "Neural Training",
                subtitle = "Transformer real con atención causal, backpropagation y AdamW."
            )
        }

        item {
            FoundryPanel {
                SectionHeader(code = "CFG", title = "Arquitectura & Hiperparámetros")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("dModel:", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.align(Alignment.CenterVertically))
                    listOf(16, 24, 32).forEach { d ->
                        FilterChip(selected = dModel == d, onClick = { dModel = d }, label = { Text("$d", style = MaterialTheme.typography.labelSmall) })
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Layers:", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.align(Alignment.CenterVertically))
                    listOf(1, 2).forEach { l ->
                        FilterChip(selected = nLayers == l, onClick = { nLayers = l }, label = { Text("$l", style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Pasos AdamW:", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.align(Alignment.CenterVertically))
                    listOf(30, 60, 120).forEach { s ->
                        FilterChip(selected = totalSteps == s, onClick = { totalSteps = s }, label = { Text("$s", style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Text(
                    "Peso multi-tarea: Lenguaje ${(lmWeight * 100).toInt()}% / Trading ${((1f - lmWeight) * 100).toInt()}% · LR ${"%.4f".format(lr)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Slider(
                    value = lmWeight,
                    onValueChange = { lmWeight = it },
                    valueRange = 0.25f..0.85f,
                    colors = SliderDefaults.colors(thumbColor = NeuralCyan, activeTrackColor = NeuralCyan)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onStartTraining(dModel, 2, nLayers, 16, totalSteps, lr, lmWeight, 1f - lmWeight)
                        },
                        enabled = !training.isTraining,
                        colors = ButtonDefaults.buttonColors(containerColor = SignalLong, contentColor = VoidBlack),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_start_training")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Entrenar")
                    }
                    OutlinedButton(
                        onClick = onStopTraining,
                        enabled = training.isTraining,
                        modifier = Modifier.testTag("btn_stop_training")
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, tint = SignalShort)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Detener", color = SignalShort)
                    }
                }
            }
        }

        item {
            FoundryPanel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = training.activeModelVersion.ifBlank { "Monitor de Entrenamiento" },
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    StatusPill(
                        label = if (training.isTraining) "TRAINING" else "IDLE",
                        color = if (training.isTraining) SignalLong else TextMuted
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (training.totalSteps > 0) {
                    LinearProgressIndicator(
                        progress = { (training.currentStep.toFloat() / training.totalSteps).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = NeuralCyan,
                        trackColor = SurfaceElevated
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(training.statusMessage, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Train Loss", "%.3f".format(training.trainLoss), NeuralCyan, modifier = Modifier.weight(1f))
                    MetricTile("Val Loss", "%.3f".format(training.valLoss), FoundryAmber, modifier = Modifier.weight(1f))
                    MetricTile("Grad Norm", "%.2f".format(training.gradNorm), VectorBlue, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(10.dp))
                LossCurveChart(points = training.lossCurve)
            }
        }

        item {
            FoundryPanel {
                SectionHeader(code = "INFER", title = "Playground & Mapa de Atención")
                Spacer(modifier = Modifier.height(6.dp))
                if (models.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        models.forEach { m ->
                            val selected = selectedModelId == m.id || (selectedModelId == null && m == models.first())
                            FilterChip(
                                selected = selected,
                                onClick = { selectedModelId = m.id },
                                label = { Text("${m.versionTag} (${m.stage.take(4)})", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = inferPrompt,
                    onValueChange = { inferPrompt = it },
                    label = { Text("Prompt de mercado / lenguaje") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = { onRunInference(selectedModelId, inferPrompt, temp) },
                    colors = ButtonDefaults.buttonColors(containerColor = VectorBlue, contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_run_inference")
                ) {
                    Text("Ejecutar Forward Pass Real")
                }

                val inf = ui.inferencePreview
                if (inf != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Salida (${inf.modelVersion})", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        ActionBadge(inf.action)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = inf.completion.ifBlank { "(sin continuación)" },
                        fontFamily = MonoFont,
                        style = MaterialTheme.typography.bodySmall,
                        color = NeuralCyan
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    inf.probs.forEach { (label, p) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = actionColor(label), modifier = Modifier.width(56.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(SurfaceElevated)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(p.coerceIn(0f, 1f))
                                        .height(8.dp)
                                        .background(actionColor(label))
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("${"%.1f".format(p * 100)}%", fontFamily = MonoFont, style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(44.dp))
                        }
                    }
                    if (inf.attentionMatrix.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("ATENCIÓN CAUSAL (Head 0)", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Spacer(modifier = Modifier.height(4.dp))
                        AttentionHeatmap(matrix = inf.attentionMatrix)
                    }
                }
            }
        }

        items(runs, key = { it.id }) { run ->
            FoundryPanel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(run.modelVersion, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    StatusPill(
                        label = run.status,
                        color = when (run.status) {
                            "COMPLETED" -> SignalLong
                            "RUNNING" -> NeuralCyan
                            else -> FoundryAmber
                        }
                    )
                }
                Text(
                    "${run.completedSteps}/${run.totalSteps} pasos · d=${run.dModel} L=${run.nLayers} · Tok=${run.tokenizerVersion}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    "Train=${"%.3f".format(run.lastTrainLoss)} Val=${"%.3f".format(run.lastValLoss)} LM=${"%.3f".format(run.lastLmLoss)} TRD=${"%.3f".format(run.lastTradeLoss)}",
                    fontFamily = MonoFont,
                    style = MaterialTheme.typography.labelSmall,
                    color = NeuralCyan
                )
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
