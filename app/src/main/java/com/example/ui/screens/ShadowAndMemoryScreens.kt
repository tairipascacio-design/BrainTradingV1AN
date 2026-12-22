package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ExperienceMemoryEntity
import com.example.data.local.ModelRegistryEntity
import com.example.data.local.ShadowDecisionEntity
import com.example.ui.FoundryTransientState
import com.example.ui.FoundryViewModel
import com.example.ui.components.ActionBadge
import com.example.ui.components.EmptyFoundryState
import com.example.ui.components.FoundryPanel
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.FoundryAmber
import com.example.ui.theme.MonoFont
import com.example.ui.theme.NeuralCyan
import com.example.ui.theme.SignalLong
import com.example.ui.theme.SignalShort
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VectorBlue
import com.example.ui.theme.VoidBlack
import kotlin.math.max

@Composable
fun LiveShadowScreen(
    ui: FoundryTransientState,
    models: List<ModelRegistryEntity>,
    shadows: List<ShadowDecisionEntity>,
    onRefreshMarket: () -> Unit,
    onExecuteShadow: (Long?) -> Unit,
    onPromoteToExperience: (ShadowDecisionEntity) -> Unit
) {
    var selectedModelId by remember { mutableStateOf<Long?>(null) }

    val evaluated = remember(shadows) { shadows.filter { it.status != "OPEN" } }
    val winRate = if (evaluated.isNotEmpty()) {
        evaluated.count { it.netReturnPct > 0 }.toDouble() / evaluated.size * 100.0
    } else 0.0
    val avgNet = if (evaluated.isNotEmpty()) evaluated.map { it.netReturnPct }.average() else 0.0
    val maxDd = remember(evaluated) {
        var peak = 0.0
        var eq = 0.0
        var dd = 0.0
        evaluated.reversed().forEach {
            eq += it.netReturnPct
            if (eq > peak) peak = eq
            dd = max(dd, peak - eq)
        }
        dd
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
                code = "05",
                title = "Live Shadow Lab",
                subtitle = "Experimentación real sin claves privadas ni ejecución de órdenes.",
                trailing = {
                    IconButton(onClick = onRefreshMarket, modifier = Modifier.testTag("btn_shadow_refresh")) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar precio", tint = NeuralCyan)
                    }
                }
            )
        }

        item {
            FoundryPanel(borderColor = FoundryAmber.copy(alpha = 0.45f)) {
                StatusPill(label = "READ-ONLY SHADOW MODE · NO EXECUTION", color = FoundryAmber)
                Spacer(modifier = Modifier.height(8.dp))
                val snap = ui.marketSnapshot
                Text(
                    text = if (snap != null) {
                        "${snap.symbol} ${FoundryViewModel.fmtPrice(snap.latestPrice)} · ${snap.regime} · RSI ${"%.1f".format(snap.rsi14)} (${snap.source})"
                    } else {
                        "Pulsa Ejecutar para obtener el snapshot en vivo de mercado."
                    },
                    fontFamily = MonoFont,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (models.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        models.forEach { m ->
                            val isSel = selectedModelId == m.id || (selectedModelId == null && m.stage == "APPROVED") ||
                                (selectedModelId == null && models.none { it.stage == "APPROVED" } && m == models.first())
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedModelId = m.id },
                                label = { Text("${m.versionTag} (${m.stage.take(4)})", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Button(
                    onClick = { onExecuteShadow(selectedModelId) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeuralCyan, contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_exec_shadow")
                ) {
                    Text("Ejecutar Decisión Shadow Real")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Win Rate", "%.1f%%".format(winRate), if (winRate >= 50) SignalLong else FoundryAmber, "${evaluated.size} eval", modifier = Modifier.weight(1f))
                MetricTile("Avg Net", "%.3f%%".format(avgNet), if (avgNet >= 0) SignalLong else SignalShort, "Fee 8 bps", modifier = Modifier.weight(1f))
                MetricTile("Max DD", "%.3f%%".format(maxDd), if (maxDd < 1.0) NeuralCyan else SignalShort, "Drawdown", modifier = Modifier.weight(1f))
            }
        }

        if (shadows.isEmpty()) {
            item {
                EmptyFoundryState(
                    icon = Icons.Default.ShowChart,
                    title = "Sin decisiones Shadow registradas",
                    description = "Ejecuta una inferencia contra el feed público de mercado para evaluar LONG, SHORT, HOLD, REDUCE o CLOSE."
                )
            }
        } else {
            items(shadows, key = { it.id }) { s ->
                FoundryPanel {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            ActionBadge(s.action)
                            Text(s.symbol, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            StatusPill(label = s.status, color = if (s.status == "PROMOTED_EXP") SignalLong else VectorBlue)
                        }
                        Text(
                            "${"%.1f".format(s.confidence * 100)}%",
                            fontFamily = MonoFont,
                            style = MaterialTheme.typography.labelMedium,
                            color = NeuralCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Ref ${FoundryViewModel.fmtPrice(s.referencePrice)} → Act ${FoundryViewModel.fmtPrice(s.latestPrice)} · ${s.modelVersion} · ${s.regime}",
                        fontFamily = MonoFont,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        "MFE ${"%.3f".format(s.mfePct)}% · MAE ${"%.3f".format(s.maePct)}% · Neto ${"%.3f".format(s.netReturnPct)}% (fee ${s.feeBps.toInt()} bps)",
                        fontFamily = MonoFont,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (s.netReturnPct >= 0) SignalLong else SignalShort
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(s.explanation, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    if (s.status != "PROMOTED_EXP") {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onPromoteToExperience(s) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Enviar a Experience Memory (PENDING)")
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
fun ExperienceMemoryScreen(
    experiences: List<ExperienceMemoryEntity>,
    onUpdateStatus: (ExperienceMemoryEntity, String) -> Unit,
    onPromoteVerifiedToCorpus: () -> Unit
) {
    var filter by remember { mutableStateOf("ALL") }
    val filtered = remember(experiences, filter) {
        if (filter == "ALL") experiences else experiences.filter { it.qualityStatus == filter }
    }
    val verifiedPendingPromote = experiences.count { it.qualityStatus == "VERIFIED" && it.usedInDatasetVersion == null }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeader(
                code = "06",
                title = "Experience Memory",
                subtitle = "Retroalimentación verificable aislada de los pesos aprobados."
            )
        }

        item {
            FoundryPanel {
                Text(
                    "Garantía de Integridad: Las experiencias verificadas se agregan exclusivamente a datasets candidatos para futuros reentrenamientos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onPromoteVerifiedToCorpus,
                    enabled = verifiedPendingPromote > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = NeuralCyan, contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_promote_exp_corpus")
                ) {
                    Text("Incorporar $verifiedPendingPromote Verificadas a Corpus Candidato")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL", "PENDING", "VERIFIED", "REJECTED").forEach { st ->
                    FilterChip(
                        selected = filter == st,
                        onClick = { filter = st },
                        label = { Text(st, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyFoundryState(
                    icon = Icons.Default.Memory,
                    title = "Memoria sin registros en este filtro",
                    description = "Las decisiones de Live Shadow y el feedback autenticado de /v1/feedback aparecerán aquí."
                )
            }
        } else {
            items(filtered, key = { it.id }) { exp ->
                FoundryPanel {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            ActionBadge(exp.decision)
                            StatusPill(label = exp.source, color = VectorBlue)
                            StatusPill(
                                label = exp.qualityStatus,
                                color = when (exp.qualityStatus) {
                                    "VERIFIED" -> SignalLong
                                    "REJECTED" -> SignalShort
                                    else -> FoundryAmber
                                }
                            )
                        }
                        Text(
                            "${"%.3f".format(exp.rewardScore)}%",
                            fontFamily = MonoFont,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (exp.rewardScore >= 0) SignalLong else SignalShort
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("${exp.symbol} · ${exp.outcome}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(exp.evaluationNote, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    if (exp.usedInDatasetVersion != null) {
                        Text("Incorporada en: ${exp.usedInDatasetVersion}", style = MaterialTheme.typography.labelSmall, color = NeuralCyan)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateStatus(exp, "VERIFIED") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = SignalLong)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Verificar", color = SignalLong)
                        }
                        OutlinedButton(
                            onClick = { onUpdateStatus(exp, "REJECTED") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = SignalShort)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Rechazar", color = SignalShort)
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
