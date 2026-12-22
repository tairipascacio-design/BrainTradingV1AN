package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Step 1-4: Registered real external knowledge & Hyperliquid acquisition sources
 * with full provenance, license, original archived file path, SHA-256 hash, and validation report.
 */
@Entity(tableName = "acquired_sources")
data class AcquiredSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String, // LANGUAGE, FINANCE, STRATEGY, RISK, NEWS, HYPERLIQUID_MARKET
    val dataClass: String, // EXTERNAL_KNOWLEDGE or HYPERLIQUID_MARKET
    val origin: String,
    val url: String,
    val license: String,
    val format: String, // JSON, ATOM_XML, RSS_XML, JSONL, TXT, MD, CSV
    val rawFilePath: String = "",
    val rawBytes: Long = 0L,
    val sha256: String = "",
    val fetchedAt: Long? = null,
    val status: String = "REGISTERED", // REGISTERED, DOWNLOADED, VALIDATED, PROMOTED, ERROR, UNAVAILABLE
    val validCount: Int = 0,
    val duplicateCount: Int = 0,
    val rejectedCount: Int = 0,
    val validationNote: String = ""
)

/**
 * Dedicated Hyperliquid market candle storage (strictly separated from external knowledge and personal fills).
 */
@Entity(tableName = "hyperliquid_candles")
data class HyperliquidCandleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val coin: String, // BTC, ETH, SOL, HYPE...
    val intervalTag: String,
    val openTime: Long,
    val closeTime: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val tradeCount: Int,
    val markPrice: Double? = null,
    val fundingRate: Double? = null,
    val openInterest: Double? = null,
    val provenance: String = "HYPERLIQUID_INFO_API",
    val fetchedAt: Long = System.currentTimeMillis()
)

/**
 * Strictly segregated personal account trade fills (read-only public 0x address via Hyperliquid userFills).
 * ZERO private keys. NEVER automatically mixed into general market series.
 */
@Entity(tableName = "account_fills")
data class AccountFillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val walletAddress: String,
    val coin: String,
    val side: String,
    val price: Double,
    val size: Double,
    val closedPnl: Double,
    val fee: Double,
    val direction: String,
    val oid: Long,
    val timestamp: Long,
    val provenance: String = "HYPERLIQUID_USER_FILLS_READONLY"
)

@Entity(tableName = "corpus_documents")
data class CorpusDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val domain: String, // LANGUAGE, FINANCE, STRATEGY, RISK, NEWS, HYPERLIQUID_MARKET
    val dataClass: String = "EXTERNAL_KNOWLEDGE", // EXTERNAL_KNOWLEDGE or HYPERLIQUID_MARKET
    val content: String,
    val source: String, // Origin name (e.g., arXiv q-fin.TR, Hyperliquid L1 Info API, Operator File)
    val originUrl: String = "",
    val license: String = "",
    val actionLabel: String = "HOLD", // LONG, SHORT, HOLD, REDUCE, CLOSE
    val timestamp: Long,
    val contentHash: String,
    val splitTag: String = "UNASSIGNED", // UNASSIGNED, TRAIN, VAL, TEST, EMBARGO
    val verified: Boolean = true
)

@Entity(tableName = "tokenizer_artifacts")
data class TokenizerArtifactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val versionTag: String,
    val vocabSize: Int,
    val mergesCount: Int,
    val specialTokensCount: Int,
    val corpusDocCount: Int,
    val filePath: String,
    val sha256: String,
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "dataset_snapshots")
data class DatasetSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val versionTag: String,
    val totalSamples: Int,
    val trainCount: Int,
    val valCount: Int,
    val testCount: Int,
    val embargoGapMs: Long,
    val leakagePassed: Boolean,
    val maxTrainTs: Long,
    val minValTs: Long,
    val minTestTs: Long,
    val filePath: String,
    val sha256: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "training_runs")
data class TrainingRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modelVersion: String,
    val parentModelId: Long? = null,
    val tokenizerVersion: String,
    val datasetVersion: String,
    val status: String, // RUNNING, COMPLETED, STOPPED, FAILED
    val dModel: Int,
    val nHeads: Int,
    val nLayers: Int,
    val seqLen: Int,
    val learningRate: Float,
    val weightDecay: Float,
    val lmLossWeight: Float,
    val tradeLossWeight: Float,
    val totalSteps: Int,
    val completedSteps: Int,
    val lastTrainLoss: Float,
    val lastValLoss: Float,
    val lastLmLoss: Float,
    val lastTradeLoss: Float,
    val checkpointPath: String,
    val lossHistoryJson: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val errorMessage: String? = null
)

@Entity(tableName = "model_registry")
data class ModelRegistryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val versionTag: String,
    val stage: String, // CANDIDATE, SHADOW, APPROVED, REJECTED, ARCHIVED
    val parentModelId: Long? = null,
    val tokenizerVersion: String,
    val datasetVersion: String,
    val dModel: Int,
    val nHeads: Int,
    val nLayers: Int,
    val seqLen: Int,
    val parameterCount: Int,
    val checkpointPath: String,
    val checkpointBytes: Long,
    val sha256: String,
    val trainLoss: Float,
    val valLoss: Float,
    val testPerplexity: Float? = null,
    val tradingAccuracy: Float? = null,
    val shadowWinRate: Float? = null,
    val maxDrawdownPct: Float? = null,
    val overfitStatus: String = "UNCHECKED",
    val redTeamStatus: String = "PENDING",
    val promotedAt: Long? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "shadow_decisions")
data class ShadowDecisionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modelId: Long,
    val modelVersion: String,
    val symbol: String, // e.g., BTC-PERP
    val intervalTag: String,
    val candleTs: Long,
    val referencePrice: Double,
    val latestPrice: Double,
    val action: String, // LONG, SHORT, HOLD, REDUCE, CLOSE
    val confidence: Float,
    val probsJson: String,
    val explanation: String,
    val rsi: Double,
    val ema9: Double,
    val ema21: Double,
    val volatilityPct: Double,
    val regime: String,
    val mfePct: Double = 0.0,
    val maePct: Double = 0.0,
    val grossReturnPct: Double = 0.0,
    val feeBps: Double = 7.0, // Hyperliquid typical taker round-trip estimate
    val netReturnPct: Double = 0.0,
    val status: String = "OPEN", // OPEN, EVALUATED, PROMOTED_EXP
    val source: String = "HYPERLIQUID_INFO_API",
    val createdAt: Long = System.currentTimeMillis(),
    val evaluatedAt: Long? = null
)

@Entity(tableName = "experience_memory")
data class ExperienceMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: String, // CORE, SHADOW, BOT, OPERATOR
    val symbol: String,
    val contextJson: String,
    val decision: String,
    val outcome: String,
    val rewardScore: Double,
    val evaluationNote: String,
    val qualityStatus: String = "PENDING",
    val usedInDatasetVersion: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "eval_reports")
data class EvalReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val candidateModelId: Long,
    val candidateVersion: String,
    val baselineModelId: Long? = null,
    val baselineVersion: String? = null,
    val datasetVersion: String,
    val languagePerplexity: Float,
    val languageTokenAcc: Float,
    val baselinePerplexity: Float? = null,
    val tradingDirectionalAcc: Float,
    val tradingMacroF1: Float,
    val baselineTradingAcc: Float? = null,
    val shadowSharpeProxy: Float,
    val maxDrawdownPct: Float,
    val overfitGap: Float,
    val overfitFlag: String,
    val gateDecision: String,
    val summary: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "redteam_findings")
data class RedTeamFindingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modelId: Long,
    val modelVersion: String,
    val suiteName: String,
    val checkName: String,
    val severity: String, // PASS, WARN, FAIL
    val metricValue: String,
    val detail: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "gateway_consumers")
data class GatewayConsumerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val role: String, // CORE, BOT, RESEARCH, EXTERNAL
    val keyPrefix: String,
    val keyHashSha256: String,
    val scopesCsv: String,
    val isEnabled: Boolean = true,
    val requestCount: Long = 0,
    val lastUsedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_events")
data class AuditEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val action: String,
    val status: String,
    val actor: String,
    val detail: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "external_sources")
data class ExternalSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sourceType: String, // HYPERLIQUID_INFO, HYPERLIQUID_WS, CORE_API
    val baseUrl: String,
    val contractVersion: String,
    val status: String, // ONLINE, OFFLINE, UNCONFIGURED
    val lastSyncAt: Long? = null,
    val lastMessage: String = "",
    val isEnabled: Boolean = true
)
