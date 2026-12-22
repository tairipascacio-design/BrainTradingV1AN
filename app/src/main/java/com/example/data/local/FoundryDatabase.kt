package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AcquiredSourceEntity::class,
        HyperliquidCandleEntity::class,
        AccountFillEntity::class,
        CorpusDocumentEntity::class,
        TokenizerArtifactEntity::class,
        DatasetSnapshotEntity::class,
        TrainingRunEntity::class,
        ModelRegistryEntity::class,
        ShadowDecisionEntity::class,
        ExperienceMemoryEntity::class,
        EvalReportEntity::class,
        RedTeamFindingEntity::class,
        GatewayConsumerEntity::class,
        AuditEventEntity::class,
        ExternalSourceEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class FoundryDatabase : RoomDatabase() {
    abstract fun foundryDao(): FoundryDao

    companion object {
        const val DB_NAME = "tug777_foundry.db"

        @Volatile
        private var INSTANCE: FoundryDatabase? = null

        fun getInstance(context: Context): FoundryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FoundryDatabase::class.java,
                    DB_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
