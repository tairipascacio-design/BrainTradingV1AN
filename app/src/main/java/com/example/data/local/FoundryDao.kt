package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FoundryDao {

    // Priority 1: Acquired Knowledge & Source Registry
    @Query("SELECT * FROM acquired_sources ORDER BY category ASC, id ASC")
    fun observeAcquiredSources(): Flow<List<AcquiredSourceEntity>>

    @Query("SELECT * FROM acquired_sources ORDER BY id ASC")
    suspend fun getAllAcquiredSources(): List<AcquiredSourceEntity>

    @Query("SELECT COUNT(*) FROM acquired_sources")
    suspend fun countAcquiredSources(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAcquiredSource(source: AcquiredSourceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAcquiredSourcesBatch(sources: List<AcquiredSourceEntity>)

    @Update
    suspend fun updateAcquiredSource(source: AcquiredSourceEntity)

    @Query("DELETE FROM acquired_sources WHERE id = :id")
    suspend fun deleteAcquiredSourceById(id: Long)

    // Exclusive Hyperliquid Market Candles
    @Query("SELECT * FROM hyperliquid_candles ORDER BY openTime DESC LIMIT 200")
    fun observeHyperliquidCandles(): Flow<List<HyperliquidCandleEntity>>

    @Query("SELECT COUNT(*) FROM hyperliquid_candles")
    suspend fun countHyperliquidCandles(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHyperliquidCandles(candles: List<HyperliquidCandleEntity>)

    // Segregated Read-Only Personal Account Fills (NEVER mixed with general market series)
    @Query("SELECT * FROM account_fills ORDER BY timestamp DESC LIMIT 200")
    fun observeAccountFills(): Flow<List<AccountFillEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccountFills(fills: List<AccountFillEntity>)

    @Query("DELETE FROM account_fills")
    suspend fun clearAccountFills()

    // Corpus (Step 5: populated ONLY from real validated material)
    @Query("SELECT * FROM corpus_documents ORDER BY timestamp ASC")
    fun observeCorpusAsc(): Flow<List<CorpusDocumentEntity>>

    @Query("SELECT * FROM corpus_documents ORDER BY timestamp ASC")
    suspend fun getAllCorpusAsc(): List<CorpusDocumentEntity>

    @Query("SELECT contentHash FROM corpus_documents")
    suspend fun getAllCorpusHashes(): List<String>

    @Query("SELECT COUNT(*) FROM corpus_documents")
    suspend fun countCorpus(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCorpus(doc: CorpusDocumentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCorpusBatch(docs: List<CorpusDocumentEntity>)

    @Update
    suspend fun updateCorpus(doc: CorpusDocumentEntity)

    @Query("DELETE FROM corpus_documents WHERE id = :id")
    suspend fun deleteCorpusById(id: Long)

    // Tokenizers
    @Query("SELECT * FROM tokenizer_artifacts ORDER BY createdAt DESC")
    fun observeTokenizers(): Flow<List<TokenizerArtifactEntity>>

    @Query("SELECT * FROM tokenizer_artifacts WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveTokenizer(): TokenizerArtifactEntity?

    @Query("SELECT * FROM tokenizer_artifacts WHERE versionTag = :versionTag LIMIT 1")
    suspend fun getTokenizerByVersion(versionTag: String): TokenizerArtifactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTokenizer(artifact: TokenizerArtifactEntity): Long

    @Query("UPDATE tokenizer_artifacts SET isActive = 0")
    suspend fun deactivateAllTokenizers()

    @Query("UPDATE tokenizer_artifacts SET isActive = 1 WHERE id = :id")
    suspend fun activateTokenizer(id: Long)

    // Datasets
    @Query("SELECT * FROM dataset_snapshots ORDER BY createdAt DESC")
    fun observeDatasets(): Flow<List<DatasetSnapshotEntity>>

    @Query("SELECT * FROM dataset_snapshots ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatestDataset(): DatasetSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDataset(snapshot: DatasetSnapshotEntity): Long

    // Training Runs
    @Query("SELECT * FROM training_runs ORDER BY startedAt DESC")
    fun observeTrainingRuns(): Flow<List<TrainingRunEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrainingRun(run: TrainingRunEntity): Long

    @Update
    suspend fun updateTrainingRun(run: TrainingRunEntity)

    // Model Registry
    @Query("SELECT * FROM model_registry ORDER BY createdAt DESC")
    fun observeModels(): Flow<List<ModelRegistryEntity>>

    @Query("SELECT * FROM model_registry ORDER BY createdAt DESC")
    suspend fun getAllModels(): List<ModelRegistryEntity>

    @Query("SELECT * FROM model_registry WHERE stage = 'APPROVED' LIMIT 1")
    suspend fun getApprovedModel(): ModelRegistryEntity?

    @Query("SELECT * FROM model_registry WHERE id = :id LIMIT 1")
    suspend fun getModelById(id: Long): ModelRegistryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModel(model: ModelRegistryEntity): Long

    @Update
    suspend fun updateModel(model: ModelRegistryEntity)

    @Query("UPDATE model_registry SET stage = 'ARCHIVED' WHERE stage = 'APPROVED'")
    suspend fun archiveCurrentApproved()

    // Shadow Decisions
    @Query("SELECT * FROM shadow_decisions ORDER BY createdAt DESC")
    fun observeShadowDecisions(): Flow<List<ShadowDecisionEntity>>

    @Query("SELECT * FROM shadow_decisions WHERE status = 'OPEN'")
    suspend fun getOpenShadowDecisions(): List<ShadowDecisionEntity>

    @Query("SELECT * FROM shadow_decisions WHERE modelId = :modelId")
    suspend fun getShadowDecisionsForModel(modelId: Long): List<ShadowDecisionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShadowDecision(decision: ShadowDecisionEntity): Long

    @Update
    suspend fun updateShadowDecision(decision: ShadowDecisionEntity)

    // Experience Memory
    @Query("SELECT * FROM experience_memory ORDER BY timestamp DESC")
    fun observeExperiences(): Flow<List<ExperienceMemoryEntity>>

    @Query("SELECT * FROM experience_memory WHERE qualityStatus = 'VERIFIED'")
    suspend fun getVerifiedExperiences(): List<ExperienceMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExperience(exp: ExperienceMemoryEntity): Long

    @Update
    suspend fun updateExperience(exp: ExperienceMemoryEntity)

    @Query("DELETE FROM experience_memory WHERE id = :id")
    suspend fun deleteExperienceById(id: Long)

    // Evaluation Reports
    @Query("SELECT * FROM eval_reports ORDER BY createdAt DESC")
    fun observeEvalReports(): Flow<List<EvalReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvalReport(report: EvalReportEntity): Long

    // RedTeam Findings
    @Query("SELECT * FROM redteam_findings ORDER BY createdAt DESC")
    fun observeRedTeamFindings(): Flow<List<RedTeamFindingEntity>>

    @Query("SELECT * FROM redteam_findings WHERE modelId = :modelId ORDER BY createdAt DESC")
    suspend fun getFindingsForModel(modelId: Long): List<RedTeamFindingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRedTeamFindings(findings: List<RedTeamFindingEntity>)

    // Gateway Consumers
    @Query("SELECT * FROM gateway_consumers ORDER BY createdAt DESC")
    fun observeConsumers(): Flow<List<GatewayConsumerEntity>>

    @Query("SELECT * FROM gateway_consumers WHERE isEnabled = 1")
    suspend fun getEnabledConsumers(): List<GatewayConsumerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConsumer(consumer: GatewayConsumerEntity): Long

    @Update
    suspend fun updateConsumer(consumer: GatewayConsumerEntity)

    @Query("DELETE FROM gateway_consumers WHERE id = :id")
    suspend fun deleteConsumerById(id: Long)

    // Audit Events
    @Query("SELECT * FROM audit_events ORDER BY timestamp DESC LIMIT 250")
    fun observeAuditEvents(): Flow<List<AuditEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditEvent(event: AuditEventEntity)

    // External Sources
    @Query("SELECT * FROM external_sources ORDER BY id ASC")
    fun observeExternalSources(): Flow<List<ExternalSourceEntity>>

    @Query("SELECT COUNT(*) FROM external_sources")
    suspend fun countExternalSources(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExternalSources(sources: List<ExternalSourceEntity>)

    @Update
    suspend fun updateExternalSource(source: ExternalSourceEntity)
}
