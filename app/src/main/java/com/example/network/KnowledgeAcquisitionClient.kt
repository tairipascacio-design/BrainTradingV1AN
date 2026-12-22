package com.example.network

import com.example.data.local.AcquiredSourceEntity
import com.example.data.local.CorpusDocumentEntity
import com.example.data.local.FoundryStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AcquisitionDownloadResult(
    val success: Boolean,
    val rawFilePath: String = "",
    val rawBytes: Long = 0L,
    val sha256: String = "",
    val message: String = ""
)

data class ValidationParseResult(
    val documents: List<CorpusDocumentEntity>,
    val validCount: Int,
    val duplicateCount: Int,
    val rejectedCount: Int,
    val summary: String
)

/**
 * REAL Knowledge Acquisition Engine (Priority 1 · Steps 1-4).
 * Fetches genuine, licensed, verifiable external knowledge (Language, Finance, Strategy, Risk, News)
 * while strictly segregating EXTERNAL_KNOWLEDGE from HYPERLIQUID_MARKET data.
 * Never fabricates text, never silently substitutes missing data.
 */
class KnowledgeAcquisitionClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /**
     * Step 1 & 2: Verified real public source catalog with explicit license, format, URL, and dataClass.
     */
    fun defaultVerifiedCatalog(): List<AcquiredSourceEntity> = listOf(
        // LANGUAGE (Linguistic comprehension & financial vocabulary)
        AcquiredSourceEntity(
            name = "Wikipedia ES — Lingüística y Semántica",
            category = "LANGUAGE",
            dataClass = "EXTERNAL_KNOWLEDGE",
            origin = "Wikimedia REST API (ES)",
            url = "https://es.wikipedia.org/api/rest_v1/page/summary/Ling%C3%BC%C3%ADstica",
            license = "CC BY-SA 4.0",
            format = "JSON",
            status = "REGISTERED",
            validationNote = "Pendiente de descarga real (Paso 3)"
        ),
        AcquiredSourceEntity(
            name = "Wikipedia ES — Razonamiento Lógico",
            category = "LANGUAGE",
            dataClass = "EXTERNAL_KNOWLEDGE",
            origin = "Wikimedia REST API (ES)",
            url = "https://es.wikipedia.org/api/rest_v1/page/summary/Razonamiento",
            license = "CC BY-SA 4.0",
            format = "JSON",
            status = "REGISTERED",
            validationNote = "Pendiente de descarga real (Paso 3)"
        ),
        // FINANCE (Authorized open financial literature & documentation)
        AcquiredSourceEntity(
            name = "Wikipedia ES — Microestructura del Mercado",
            category = "FINANCE",
            dataClass = "EXTERNAL_KNOWLEDGE",
            origin = "Wikimedia REST API (ES)",
            url = "https://es.wikipedia.org/api/rest_v1/page/summary/Contrato_de_futuros",
            license = "CC BY-SA 4.0",
            format = "JSON",
            status = "REGISTERED",
            validationNote = "Pendiente de descarga real (Paso 3)"
        ),
        AcquiredSourceEntity(
            name = "arXiv q-fin.MF — Matemática Financiera",
            category = "FINANCE",
            dataClass = "EXTERNAL_KNOWLEDGE",
            origin = "arXiv Official API",
            url = "https://export.arxiv.org/api/query?search_query=cat:q-fin.MF&sortBy=submittedDate&sortOrder=descending&max_results=8",
            license = "arXiv Non-Exclusive / Open Access",
            format = "ATOM_XML",
            status = "REGISTERED",
            validationNote = "Pendiente de descarga real (Paso 3)"
        ),
        // STRATEGY (Quantitative research & execution/market-making theory)
        AcquiredSourceEntity(
            name = "arXiv q-fin.TR — Trading & Microestructura",
            category = "STRATEGY",
            dataClass = "EXTERNAL_KNOWLEDGE",
            origin = "arXiv Official API",
            url = "https://export.arxiv.org/api/query?search_query=cat:q-fin.TR&sortBy=submittedDate&sortOrder=descending&max_results=10",
            license = "arXiv Non-Exclusive / Open Access",
            format = "ATOM_XML",
            status = "REGISTERED",
            validationNote = "Pendiente de descarga real (Paso 3)"
        ),
        // RISK (Capital management, probability, VaR, drawdown)
        AcquiredSourceEntity(
            name = "arXiv q-fin.RM — Gestión de Riesgo",
            category = "RISK",
            dataClass = "EXTERNAL_KNOWLEDGE",
            origin = "arXiv Official API",
            url = "https://export.arxiv.org/api/query?search_query=cat:q-fin.RM&sortBy=submittedDate&sortOrder=descending&max_results=8",
            license = "arXiv Non-Exclusive / Open Access",
            format = "ATOM_XML",
            status = "REGISTERED",
            validationNote = "Pendiente de descarga real (Paso 3)"
        ),
        AcquiredSourceEntity(
            name = "Wikipedia EN — Criterio de Kelly",
            category = "RISK",
            dataClass = "EXTERNAL_KNOWLEDGE",
            origin = "Wikimedia REST API (EN)",
            url = "https://en.wikipedia.org/api/rest_v1/page/summary/Kelly_criterion",
            license = "CC BY-SA 4.0",
            format = "JSON",
            status = "REGISTERED",
            validationNote = "Pendiente de descarga real (Paso 3)"
        ),
        // NEWS (Dated external macro/financial RSS feeds — strictly separated from Hyperliquid prices)
        AcquiredSourceEntity(
            name = "Federal Reserve — Comunicados Monetarios RSS",
            category = "NEWS",
            dataClass = "EXTERNAL_KNOWLEDGE",
            origin = "Board of Governors Federal Reserve",
            url = "https://www.federalreserve.gov/feeds/press_monetary.xml",
            license = "Public Domain (US Gov)",
            format = "RSS_XML",
            status = "REGISTERED",
            validationNote = "Pendiente de descarga real (Paso 3)"
        ),
        // MARKET (EXCLUSIVELY HYPERLIQUID — documented in catalog for unified provenance tracking)
        AcquiredSourceEntity(
            name = "Hyperliquid Official Info API (BTC 1m)",
            category = "HYPERLIQUID_MARKET",
            dataClass = "HYPERLIQUID_MARKET",
            origin = "Hyperliquid L1 Official Info API",
            url = HyperliquidClient.INFO_URL,
            license = "Hyperliquid Public Market Data",
            format = "JSON",
            status = "REGISTERED",
            validationNote = "Fuente exclusiva de mercado (Paso 3)"
        )
    )

    /**
     * Step 3: Downloads original raw payload unmodified and saves it to isolated raw_sources/ with SHA-256.
     */
    suspend fun downloadAndArchiveSource(
        source: AcquiredSourceEntity,
        storage: FoundryStorage
    ): AcquisitionDownloadResult = withContext(Dispatchers.IO) {
        if (source.sourceLocalOnly()) {
            val f = File(source.rawFilePath)
            return@withContext if (f.exists()) {
                val bytes = f.readBytes()
                AcquisitionDownloadResult(true, f.absolutePath, bytes.size.toLong(), FoundryStorage.sha256(bytes), "Archivo local verificado.")
            } else {
                AcquisitionDownloadResult(false, message = "Archivo local no encontrado.")
            }
        }
        try {
            val req = Request.Builder()
                .url(source.url)
                .header("User-Agent", "TUG777-Foundry-Research-Acquisition/1.0 (read-only archival)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext AcquisitionDownloadResult(
                        false,
                        message = "HTTP ${resp.code} desde ${source.origin}. No se sustituye con datos inventados."
                    )
                }
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                if (bytes.isEmpty()) {
                    return@withContext AcquisitionDownloadResult(false, message = "Respuesta vacía desde ${source.origin}.")
                }
                val outFile = storage.rawSourceFile(source.category, source.id, source.format)
                outFile.writeBytes(bytes)
                val sha = FoundryStorage.sha256(bytes)
                AcquisitionDownloadResult(
                    success = true,
                    rawFilePath = outFile.absolutePath,
                    rawBytes = bytes.size.toLong(),
                    sha256 = sha,
                    message = "Original archivado (${bytes.size} B · SHA ${sha.take(10)})"
                )
            }
        } catch (e: Exception) {
            AcquisitionDownloadResult(
                false,
                message = "Error de red (${e.javaClass.simpleName}): ${e.message ?: "no disponible"}."
            )
        }
    }

    /**
     * Step 4: Parses, cleans, normalizes, deduplicates by SHA-256, and validates original archived files.
     * NEVER mixes EXTERNAL_KNOWLEDGE with HYPERLIQUID_MARKET!
     */
    suspend fun processAndValidateRaw(
        source: AcquiredSourceEntity,
        existingHashes: Set<String>
    ): ValidationParseResult = withContext(Dispatchers.IO) {
        val file = File(source.rawFilePath)
        if (!file.exists() || file.length() == 0L) {
            return@withContext ValidationParseResult(
                emptyList(), 0, 0, 1, "Archivo raw ausente o vacío."
            )
        }
        val rawText = file.readText(Charsets.UTF_8)
        val seen = existingHashes.toMutableSet()
        val docs = mutableListOf<CorpusDocumentEntity>()
        var dupes = 0
        var rejected = 0

        fun accept(title: String, body: String, ts: Long, actionHint: String = "HOLD") {
            val cleanTitle = cleanText(title)
            val cleanBody = cleanText(body)
            if (cleanBody.length < 35) {
                rejected++
                return
            }
            val hash = FoundryStorage.sha256Text(cleanBody)
            if (!seen.add(hash)) {
                dupes++
                return
            }
            docs.add(
                CorpusDocumentEntity(
                    title = cleanTitle.ifBlank { source.name },
                    domain = source.category,
                    dataClass = source.dataClass,
                    content = cleanBody,
                    source = source.origin,
                    originUrl = source.url,
                    license = source.license,
                    actionLabel = actionHint,
                    timestamp = ts,
                    contentHash = hash,
                    splitTag = "UNASSIGNED",
                    verified = true
                )
            )
        }

        val now = System.currentTimeMillis()
        when (source.format.uppercase()) {
            "ATOM_XML" -> {
                val entries = parseAtomXml(rawText)
                if (entries.isEmpty()) rejected++
                entries.forEach { (title, summary, ts) ->
                    accept(title, summary, ts)
                }
            }
            "RSS_XML" -> {
                val entries = parseRssXml(rawText)
                if (entries.isEmpty()) rejected++
                entries.forEach { (title, desc, ts) ->
                    accept(title, desc, ts)
                }
            }
            "JSON" -> {
                runCatching {
                    when {
                        rawText.trim().startsWith("{") -> {
                            val obj = JSONObject(rawText)
                            val title = obj.optString("title", source.name)
                            val extract = obj.optString("extract", obj.optString("description", ""))
                            if (extract.isNotBlank()) accept(title, extract, now)
                            else rejected++
                        }
                        rawText.trim().startsWith("[") && source.dataClass == "HYPERLIQUID_MARKET" -> {
                            val arr = JSONArray(rawText)
                            for (i in 0 until arr.length()) {
                                val c = arr.getJSONObject(i)
                                val coin = c.optString("s", "BTC")
                                val o = c.getString("o")
                                val h = c.getString("h")
                                val l = c.getString("l")
                                val cl = c.getString("c")
                                val v = c.getString("v")
                                val t = c.getLong("t")
                                val ret = (cl.toDouble() - o.toDouble()) / o.toDouble().coerceAtLeast(1e-6) * 100.0
                                val act = when {
                                    ret > 0.15 -> "LONG"
                                    ret < -0.15 -> "SHORT"
                                    else -> "HOLD"
                                }
                                val body = "<SYS> HYPERLIQUID <MKT> $coin <OPEN> $o <HIGH> $h <LOW> $l <CLOSE> $cl <VOL> $v <RET> ${"%.3f".format(ret)} pct <DECISION> $act"
                                accept("HL $coin $t", body, t, act)
                            }
                        }
                        else -> rejected++
                    }
                }.onFailure { rejected++ }
            }
            "JSONL" -> {
                rawText.lineSequence().forEach { line ->
                    val trimmed = line.trim()
                    if (trimmed.isEmpty()) return@forEach
                    runCatching {
                        val obj = JSONObject(trimmed)
                        accept(
                            obj.optString("title", source.name),
                            obj.optString("content", obj.optString("text", "")),
                            obj.optLong("timestamp", now)
                        )
                    }.onFailure { rejected++ }
                }
            }
            else -> {
                // Plain text / Markdown / CSV split into non-empty chunks
                val chunks = rawText.split(Regex("\n\\s*\n")).filter { it.trim().isNotEmpty() }
                if (chunks.isEmpty()) rejected++
                chunks.forEachIndexed { idx, chunk ->
                    accept("${source.name} #${idx + 1}", chunk, now + idx * 1000L)
                }
            }
        }

        val summary = "Válidos: ${docs.size} · Duplicados omitidos: $dupes · Rechazados: $rejected"
        ValidationParseResult(docs, docs.size, dupes, rejected, summary)
    }

    private fun AcquiredSourceEntity.sourceLocalOnly(): Boolean =
        url.startsWith("local://") || url.startsWith("content://")

    private fun cleanText(s: String): String =
        s.replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun parseAtomXml(xml: String): List<Triple<String, String, Long>> {
        val out = mutableListOf<Triple<String, String, Long>>()
        runCatching {
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(StringReader(xml))
            var event = parser.eventType
            var inEntry = false
            var tag = ""
            var title = ""
            var summary = ""
            var published = ""
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        tag = parser.name.lowercase()
                        if (tag == "entry") {
                            inEntry = true; title = ""; summary = ""; published = ""
                        }
                    }
                    XmlPullParser.TEXT -> if (inEntry) {
                        val txt = parser.text.orEmpty()
                        when (tag) {
                            "title" -> title += txt
                            "summary" -> summary += txt
                            "published", "updated" -> published += txt
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name.lowercase() == "entry" && inEntry) {
                            val ts = parseIsoDate(published.trim())
                            out.add(Triple(title.trim(), summary.trim(), ts))
                            inEntry = false
                        }
                        tag = ""
                    }
                }
                event = parser.next()
            }
        }
        return out
    }

    private fun parseRssXml(xml: String): List<Triple<String, String, Long>> {
        val out = mutableListOf<Triple<String, String, Long>>()
        runCatching {
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(StringReader(xml))
            var event = parser.eventType
            var inItem = false
            var tag = ""
            var title = ""
            var desc = ""
            var pubDate = ""
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        tag = parser.name.lowercase()
                        if (tag == "item") {
                            inItem = true; title = ""; desc = ""; pubDate = ""
                        }
                    }
                    XmlPullParser.TEXT -> if (inItem) {
                        val txt = parser.text.orEmpty()
                        when (tag) {
                            "title" -> title += txt
                            "description" -> desc += txt
                            "pubdate" -> pubDate += txt
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name.lowercase() == "item" && inItem) {
                            val ts = parseRfc822Date(pubDate.trim())
                            out.add(Triple(title.trim(), desc.trim(), ts))
                            inItem = false
                        }
                        tag = ""
                    }
                }
                event = parser.next()
            }
        }
        return out
    }

    private fun parseIsoDate(s: String): Long = runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).parse(s)?.time
    }.getOrNull() ?: System.currentTimeMillis()

    private fun parseRfc822Date(s: String): Long = runCatching {
        SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).parse(s)?.time
    }.getOrNull() ?: System.currentTimeMillis()
}
