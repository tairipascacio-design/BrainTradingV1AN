package com.example.engine

import com.example.data.local.CorpusDocumentEntity
import com.example.data.local.DatasetSnapshotEntity
import com.example.data.local.FoundryStorage
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class DatasetSample(
    val title: String,
    val text: String,
    val actionLabel: String,
    val actionIndex: Int,
    val timestamp: Long,
    val source: String
)

data class SplitDataset(
    val versionTag: String,
    val train: List<DatasetSample>,
    val validation: List<DatasetSample>,
    val test: List<DatasetSample>,
    val embargoGapMs: Long,
    val leakagePassed: Boolean,
    val maxTrainTs: Long,
    val minValTs: Long,
    val minTestTs: Long,
    val sha256: String
) {
    fun toEntity(filePath: String): DatasetSnapshotEntity = DatasetSnapshotEntity(
        versionTag = versionTag,
        totalSamples = train.size + validation.size + test.size,
        trainCount = train.size,
        valCount = validation.size,
        testCount = test.size,
        embargoGapMs = embargoGapMs,
        leakagePassed = leakagePassed,
        maxTrainTs = maxTrainTs,
        minValTs = minValTs,
        minTestTs = minTestTs,
        filePath = filePath,
        sha256 = sha256
    )
}

/**
 * Builds strict chronological Train / Validation / Test datasets with an explicit
 * temporal embargo check to prevent look-ahead leakage.
 */
object ChronologicalDatasetBuilder {

    fun build(
        versionTag: String,
        docs: List<CorpusDocumentEntity>,
        storage: FoundryStorage,
        trainRatio: Double = 0.68,
        valRatio: Double = 0.16,
        embargoCount: Int = 1
    ): Pair<SplitDataset, Map<Long, String>> {
        val sorted = docs.sortedBy { it.timestamp }
        val total = sorted.size
        require(total >= 8) { "Se necesitan al menos 8 documentos verificados para un split cronológico válido." }

        val trainEnd = (total * trainRatio).toInt().coerceIn(4, total - 4)
        val valStart = (trainEnd + embargoCount).coerceAtMost(total - 2)
        val valEnd = (valStart + (total * valRatio).toInt().coerceAtLeast(1)).coerceAtMost(total - 2)
        val testStart = (valEnd + embargoCount).coerceAtMost(total - 1)

        val splitTags = mutableMapOf<Long, String>()
        val trainDocs = sorted.subList(0, trainEnd)
        val valDocs = sorted.subList(valStart, valEnd)
        val testDocs = sorted.subList(testStart, total)

        sorted.forEach { splitTags[it.id] = "EMBARGO" }
        trainDocs.forEach { splitTags[it.id] = "TRAIN" }
        valDocs.forEach { splitTags[it.id] = "VAL" }
        testDocs.forEach { splitTags[it.id] = "TEST" }

        val toSample: (CorpusDocumentEntity) -> DatasetSample = {
            DatasetSample(
                title = it.title,
                text = it.content,
                actionLabel = it.actionLabel,
                actionIndex = BpeTokenizerEngine.actionToIndex(it.actionLabel),
                timestamp = it.timestamp,
                source = it.source
            )
        }

        val train = trainDocs.map(toSample)
        val validation = valDocs.map(toSample)
        val test = testDocs.map(toSample)

        val maxTrainTs = train.maxOfOrNull { it.timestamp } ?: 0L
        val minValTs = validation.minOfOrNull { it.timestamp } ?: 0L
        val maxValTs = validation.maxOfOrNull { it.timestamp } ?: 0L
        val minTestTs = test.minOfOrNull { it.timestamp } ?: 0L

        val embargoGapMs = minOf(
            (minValTs - maxTrainTs).coerceAtLeast(0L),
            (minTestTs - maxValTs).coerceAtLeast(0L)
        )
        val leakagePassed = maxTrainTs < minValTs && maxValTs < minTestTs

        val root = JSONObject().apply {
            put("versionTag", versionTag)
            put("embargoGapMs", embargoGapMs)
            put("leakagePassed", leakagePassed)
            put("train", samplesToJson(train))
            put("validation", samplesToJson(validation))
            put("test", samplesToJson(test))
        }
        val json = root.toString()
        val file = storage.datasetFile(versionTag)
        file.writeText(json, Charsets.UTF_8)
        val sha = FoundryStorage.sha256Text(json)

        val ds = SplitDataset(
            versionTag = versionTag,
            train = train,
            validation = validation,
            test = test,
            embargoGapMs = embargoGapMs,
            leakagePassed = leakagePassed,
            maxTrainTs = maxTrainTs,
            minValTs = minValTs,
            minTestTs = minTestTs,
            sha256 = sha
        )
        return ds to splitTags
    }

    fun loadFrom(file: File): SplitDataset {
        val root = JSONObject(file.readText(Charsets.UTF_8))
        val train = jsonToSamples(root.getJSONArray("train"))
        val validation = jsonToSamples(root.getJSONArray("validation"))
        val test = jsonToSamples(root.getJSONArray("test"))
        val maxTrainTs = train.maxOfOrNull { it.timestamp } ?: 0L
        val minValTs = validation.minOfOrNull { it.timestamp } ?: 0L
        val minTestTs = test.minOfOrNull { it.timestamp } ?: 0L
        val sha = FoundryStorage.sha256Text(file.readText(Charsets.UTF_8))
        return SplitDataset(
            versionTag = root.getString("versionTag"),
            train = train,
            validation = validation,
            test = test,
            embargoGapMs = root.optLong("embargoGapMs", 0L),
            leakagePassed = root.optBoolean("leakagePassed", false),
            maxTrainTs = maxTrainTs,
            minValTs = minValTs,
            minTestTs = minTestTs,
            sha256 = sha
        )
    }

    private fun samplesToJson(list: List<DatasetSample>): JSONArray {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("title", it.title)
                    .put("text", it.text)
                    .put("actionLabel", it.actionLabel)
                    .put("actionIndex", it.actionIndex)
                    .put("timestamp", it.timestamp)
                    .put("source", it.source)
            )
        }
        return arr
    }

    private fun jsonToSamples(arr: JSONArray): List<DatasetSample> =
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            DatasetSample(
                title = o.getString("title"),
                text = o.getString("text"),
                actionLabel = o.getString("actionLabel"),
                actionIndex = o.getInt("actionIndex"),
                timestamp = o.getLong("timestamp"),
                source = o.getString("source")
            )
        }
}
