package com.example.data.local

import android.content.Context
import java.io.File
import java.security.MessageDigest

/**
 * Isolated filesystem storage strictly namespaced under filesDir/tug777_foundry/.
 * Keeps original unmodified raw source files separated by category from processed corpora,
 * Hyperliquid market archives, and model checkpoints. Zero WarCore sharing.
 */
class FoundryStorage(context: Context) {

    val rootDir: File = File(context.applicationContext.filesDir, "tug777_foundry").apply { mkdirs() }
    val rawSourcesDir: File = File(rootDir, "raw_sources").apply { mkdirs() }
    val hyperliquidDir: File = File(rootDir, "hyperliquid_market").apply { mkdirs() }
    val accountFillsDir: File = File(rootDir, "account_fills_private").apply { mkdirs() }
    val corpusDir: File = File(rootDir, "corpus").apply { mkdirs() }
    val tokenizersDir: File = File(rootDir, "tokenizers").apply { mkdirs() }
    val datasetsDir: File = File(rootDir, "datasets").apply { mkdirs() }
    val checkpointsDir: File = File(rootDir, "checkpoints").apply { mkdirs() }
    val auditDir: File = File(rootDir, "audit").apply { mkdirs() }

    fun rawSourceFile(category: String, sourceId: Long, format: String): File {
        val catDir = File(rawSourcesDir, sanitize(category).lowercase()).apply { mkdirs() }
        val ext = when (format.uppercase()) {
            "ATOM_XML", "RSS_XML" -> "xml"
            "JSONL" -> "jsonl"
            "JSON" -> "json"
            "CSV" -> "csv"
            "MD" -> "md"
            else -> "txt"
        }
        return File(catDir, "src_${sourceId}_${System.currentTimeMillis()}.$ext")
    }

    fun hyperliquidArchiveFile(coin: String, interval: String): File {
        val ts = System.currentTimeMillis()
        return File(hyperliquidDir, "hl_${sanitize(coin)}_${sanitize(interval)}_$ts.json")
    }

    fun accountFillsArchiveFile(addressPrefix: String): File =
        File(accountFillsDir, "fills_${sanitize(addressPrefix)}_${System.currentTimeMillis()}.json")

    fun tokenizerFile(versionTag: String): File =
        File(tokenizersDir, "tok_${sanitize(versionTag)}.json")

    fun datasetFile(versionTag: String): File =
        File(datasetsDir, "ds_${sanitize(versionTag)}.json")

    fun checkpointFile(modelVersion: String, step: Int): File =
        File(checkpointsDir, "mdl_${sanitize(modelVersion)}_s$step.tug7")

    fun corpusExportFile(name: String): File =
        File(corpusDir, "corpus_${sanitize(name)}.jsonl")

    fun totalStorageBytes(): Long =
        rootDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun isIsolatedFromWarCore(): Boolean {
        val canonical = rootDir.canonicalPath.lowercase()
        return canonical.contains("tug777_foundry") && !canonical.contains("warcore")
    }

    private fun sanitize(input: String): String =
        input.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    companion object {
        fun sha256(bytes: ByteArray): String {
            val md = MessageDigest.getInstance("SHA-256")
            return md.digest(bytes).joinToString("") { "%02x".format(it) }
        }

        fun sha256Text(text: String): String = sha256(text.toByteArray(Charsets.UTF_8))
    }
}
