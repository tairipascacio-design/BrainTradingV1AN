package com.example.gateway

import com.example.data.local.AuditEventEntity
import com.example.data.local.ExperienceMemoryEntity
import com.example.data.local.FoundryDao
import com.example.data.local.FoundryStorage
import com.example.data.local.GatewayConsumerEntity
import com.example.engine.BpeTokenizerEngine
import com.example.engine.NanoTransformer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

data class GatewayHttpResponse(
    val statusCode: Int,
    val contentType: String = "application/json",
    val body: String,
    val extraHeaders: Map<String, String> = emptyMap()
)

/**
 * Real embedded HTTP/1.1 REST Universal Gateway bound strictly to loopback (127.0.0.1:8777).
 * Serves ONLY approved models (with strict consumer API-key SHA-256 authentication & scopes).
 * External bot feedback is quarantined into Experience Memory (PENDING) — never mutating weights.
 */
class UniversalGatewayServer(
    private val dao: FoundryDao,
    private val storage: FoundryStorage,
    private val scope: CoroutineScope,
    val port: Int = 8777
) {
    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null

    @Volatile
    var isRunning: Boolean = false
        private set

    fun start(onStateChanged: (Boolean, String) -> Unit) {
        if (isRunning) return
        serverJob = scope.launch(Dispatchers.IO) {
            try {
                val ss = ServerSocket(port, 16, InetAddress.getByName("127.0.0.1"))
                serverSocket = ss
                isRunning = true
                onStateChanged(true, "Escuchando en http://127.0.0.1:$port")
                dao.insertAuditEvent(
                    AuditEventEntity(
                        category = "GATEWAY",
                        action = "START_SERVER",
                        status = "OK",
                        actor = "SYSTEM",
                        detail = "Universal Gateway activo en loopback 127.0.0.1:$port"
                    )
                )
                while (isActive && !ss.isClosed) {
                    val client = try {
                        ss.accept()
                    } catch (_: Exception) {
                        break
                    }
                    launch(Dispatchers.IO) { handleSocket(client) }
                }
            } catch (e: Exception) {
                isRunning = false
                onStateChanged(false, "Error al iniciar Gateway: ${e.message}")
            } finally {
                isRunning = false
            }
        }
    }

    fun stop(onStateChanged: (Boolean, String) -> Unit) {
        runCatching { serverSocket?.close() }
        serverSocket = null
        serverJob?.cancel()
        serverJob = null
        isRunning = false
        onStateChanged(false, "Gateway detenido")
    }

    private suspend fun handleSocket(socket: Socket) {
        socket.use { s ->
            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val path = parts[1].substringBefore("?")

            val headers = mutableMapOf<String, String>()
            var contentLength = 0
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    val k = line.substring(0, colon).trim().lowercase()
                    val v = line.substring(colon + 1).trim()
                    headers[k] = v
                    if (k == "content-length") contentLength = v.toIntOrNull() ?: 0
                }
            }

            val body = if (contentLength > 0) {
                val buf = CharArray(contentLength.coerceAtMost(65536))
                val read = reader.read(buf, 0, buf.size)
                if (read > 0) String(buf, 0, read) else ""
            } else ""

            val authHeader = headers["authorization"]
            val resp = dispatchRequest(method, path, body, authHeader)

            val out = s.getOutputStream()
            val reason = when (resp.statusCode) {
                200 -> "OK"
                201 -> "Created"
                400 -> "Bad Request"
                401 -> "Unauthorized"
                403 -> "Forbidden"
                404 -> "Not Found"
                else -> "Internal Server Error"
            }
            val bytes = resp.body.toByteArray(Charsets.UTF_8)
            val sb = StringBuilder()
            sb.append("HTTP/1.1 ${resp.statusCode} $reason\r\n")
            sb.append("Content-Type: ${resp.contentType}; charset=utf-8\r\n")
            sb.append("Content-Length: ${bytes.size}\r\n")
            resp.extraHeaders.forEach { (k, v) -> sb.append("$k: $v\r\n") }
            sb.append("Connection: close\r\n\r\n")
            out.write(sb.toString().toByteArray(Charsets.UTF_8))
            out.write(bytes)
            out.flush()
        }
    }

    /**
     * Unified request router used by both TCP loopback HTTP server and in-app Gateway Console.
     */
    suspend fun dispatchRequest(
        method: String,
        path: String,
        body: String,
        authorizationHeader: String?,
        bypassAuthForInternalHealth: Boolean = false
    ): GatewayHttpResponse {
        // /v1/health is public read-only status
        if (method == "GET" && path == "/v1/health") {
            val approved = dao.getApprovedModel()
            val tok = dao.getActiveTokenizer()
            val json = JSONObject()
                .put("status", "ONLINE")
                .put("platform", "TUG777_TRADING_BRAIN_FOUNDRY")
                .put("gatewayVersion", "v1")
                .put("warcoreIsolated", storage.isIsolatedFromWarCore())
                .put("approvedModel", approved?.versionTag ?: JSONObject.NULL)
                .put("activeTokenizer", tok?.versionTag ?: JSONObject.NULL)
                .put("executionEnabled", false)
                .put("storageBytes", storage.totalStorageBytes())
            return GatewayHttpResponse(200, body = json.toString(2))
        }

        // Authenticate consumer API key for all protected endpoints
        val consumer: GatewayConsumerEntity? = if (bypassAuthForInternalHealth) {
            null
        } else {
            val token = authorizationHeader?.removePrefix("Bearer ")?.trim().orEmpty()
            if (token.isEmpty()) {
                return GatewayHttpResponse(
                    401,
                    body = JSONObject().put("error", "Missing Bearer API key").toString()
                )
            }
            val hash = FoundryStorage.sha256Text(token)
            val match = dao.getEnabledConsumers().firstOrNull { it.keyHashSha256 == hash }
            if (match == null) {
                dao.insertAuditEvent(
                    AuditEventEntity(
                        category = "GATEWAY",
                        action = "$method $path",
                        status = "ERROR",
                        actor = "UNAUTHORIZED",
                        detail = "Clave API inválida o revocada"
                    )
                )
                return GatewayHttpResponse(
                    401,
                    body = JSONObject().put("error", "Invalid or revoked API key").toString()
                )
            }
            match
        }

        if (consumer != null) {
            dao.updateConsumer(
                consumer.copy(
                    requestCount = consumer.requestCount + 1,
                    lastUsedAt = System.currentTimeMillis()
                )
            )
        }
        val actorName = consumer?.name ?: "OPERATOR_CONSOLE"
        val scopes = consumer?.scopesCsv?.split(",")?.map { it.trim() }?.toSet()
            ?: setOf("read:models", "infer:chat", "infer:trading", "write:feedback", "read:artifacts")

        return when {
            method == "GET" && path == "/v1/models" -> {
                if ("read:models" !in scopes) return forbidden("read:models")
                val arr = JSONArray()
                dao.getAllModels().forEach { m ->
                    arr.put(
                        JSONObject()
                            .put("id", m.id)
                            .put("versionTag", m.versionTag)
                            .put("stage", m.stage)
                            .put("parameterCount", m.parameterCount)
                            .put("tokenizerVersion", m.tokenizerVersion)
                            .put("datasetVersion", m.datasetVersion)
                            .put("testPerplexity", m.testPerplexity ?: JSONObject.NULL)
                            .put("tradingAccuracy", m.tradingAccuracy ?: JSONObject.NULL)
                            .put("sha256", m.sha256)
                    )
                }
                logOk("$method $path", actorName, "${arr.length()} modelos servidos")
                GatewayHttpResponse(200, body = JSONObject().put("models", arr).toString(2))
            }

            method == "GET" && path == "/v1/versions" -> {
                if ("read:models" !in scopes) return forbidden("read:models")
                val approved = dao.getApprovedModel()
                val tok = dao.getActiveTokenizer()
                val ds = dao.getLatestDataset()
                val json = JSONObject()
                    .put("approvedModel", approved?.versionTag ?: JSONObject.NULL)
                    .put("activeTokenizer", tok?.versionTag ?: JSONObject.NULL)
                    .put("tokenizerSha256", tok?.sha256 ?: JSONObject.NULL)
                    .put("latestDataset", ds?.versionTag ?: JSONObject.NULL)
                    .put("datasetLeakagePassed", ds?.leakagePassed ?: false)
                logOk("$method $path", actorName, "Linaje de versiones consultado")
                GatewayHttpResponse(200, body = json.toString(2))
            }

            method == "GET" && path == "/v1/strategies" -> {
                if ("read:models" !in scopes) return forbidden("read:models")
                val approved = dao.getApprovedModel()
                val shadows = approved?.let { dao.getShadowDecisionsForModel(it.id) } ?: emptyList()
                val json = JSONObject()
                    .put("activeStrategy", "SHADOW_READ_ONLY_V1")
                    .put("modelVersion", approved?.versionTag ?: "NONE")
                    .put("executionMode", "SHADOW_ONLY_NO_KEYS")
                    .put("totalDecisions", shadows.size)
                    .put("estimatedFeeBps", 8.0)
                logOk("$method $path", actorName, "Estrategias consultadas")
                GatewayHttpResponse(200, body = json.toString(2))
            }

            method == "POST" && (path == "/v1/chat/completions" || path == "/v1/inference") -> {
                if ("infer:chat" !in scopes) return forbidden("infer:chat")
                val loaded = loadApprovedEngine() ?: return GatewayHttpResponse(
                    404,
                    body = JSONObject().put("error", "No approved model available. Train, evaluate, and promote a model first.").toString()
                )
                val (modelMeta, model, tokenizer) = loaded
                val payload = runCatching { JSONObject(body) }.getOrDefault(JSONObject())
                val prompt = payload.optString("prompt", payload.optString("message", "<SYS> <REGIME> trending_up <MKT>"))
                val maxTokens = payload.optInt("max_tokens", 12).coerceIn(1, 32)
                val temp = payload.optDouble("temperature", 0.6).toFloat().coerceIn(0.05f, 1.5f)
                val ids = tokenizer.encode(prompt, addBos = true)
                val (genIds, actProbs) = model.generate(ids, maxTokens, temp, tokenizer.eosId)
                val text = tokenizer.decode(genIds)
                val bestAct = actProbs.indices.maxByOrNull { actProbs[it] } ?: 2
                val probsObj = JSONObject()
                BpeTokenizerEngine.ACTIONS.forEachIndexed { idx, label ->
                    probsObj.put(label, "%.4f".format(actProbs[idx]).toDouble())
                }
                val respJson = JSONObject()
                    .put("model", modelMeta.versionTag)
                    .put("stage", modelMeta.stage)
                    .put("promptTokens", ids.size)
                    .put("generatedTokens", genIds.size)
                    .put("completion", text)
                    .put("actionSignal", BpeTokenizerEngine.indexToAction(bestAct))
                    .put("actionProbabilities", probsObj)
                logOk("$method $path", actorName, "Inferencia real (${genIds.size} tok) -> ${modelMeta.versionTag}")
                GatewayHttpResponse(200, body = respJson.toString(2))
            }

            method == "POST" && path == "/v1/trading/analyze" -> {
                if ("infer:trading" !in scopes) return forbidden("infer:trading")
                val loaded = loadApprovedEngine() ?: return GatewayHttpResponse(
                    404,
                    body = JSONObject().put("error", "No approved model available").toString()
                )
                val (modelMeta, model, tokenizer) = loaded
                val p = runCatching { JSONObject(body) }.getOrDefault(JSONObject())
                val prompt = BpeTokenizerEngine.formatMarketPrompt(
                    symbol = p.optString("symbol", "BTC-PERP"),
                    regime = p.optString("regime", "RANGING"),
                    rsi = p.optDouble("rsi", 50.0),
                    ema9 = p.optDouble("ema9", 100.0),
                    ema21 = p.optDouble("ema21", 100.0),
                    volatilityPct = p.optDouble("volatilityPct", 0.35),
                    recentReturnPct = p.optDouble("recentReturnPct", 0.0)
                )
                val (probs, _) = model.predictAction(tokenizer.encode(prompt, addBos = true))
                val best = probs.indices.maxByOrNull { probs[it] } ?: 2
                val probsObj = JSONObject()
                BpeTokenizerEngine.ACTIONS.forEachIndexed { idx, label ->
                    probsObj.put(label, "%.4f".format(probs[idx]).toDouble())
                }
                val respJson = JSONObject()
                    .put("model", modelMeta.versionTag)
                    .put("exclusiveMarket", "HYPERLIQUID")
                    .put("symbol", p.optString("symbol", "BTC-PERP"))
                    .put("decision", BpeTokenizerEngine.indexToAction(best))
                    .put("confidence", "%.4f".format(probs[best]).toDouble())
                    .put("probabilities", probsObj)
                    .put("executionAllowed", false)
                    .put("encodedPrompt", prompt)
                logOk("$method $path", actorName, "Análisis Hyperliquid ${p.optString("symbol", "BTC-PERP")} -> ${BpeTokenizerEngine.indexToAction(best)}")
                GatewayHttpResponse(200, body = respJson.toString(2))
            }

            method == "POST" && path == "/v1/feedback" -> {
                if ("write:feedback" !in scopes) return forbidden("write:feedback")
                val p = runCatching { JSONObject(body) }.getOrNull()
                    ?: return GatewayHttpResponse(400, body = JSONObject().put("error", "Invalid JSON payload").toString())
                val exp = ExperienceMemoryEntity(
                    source = consumer?.role ?: "BOT",
                    symbol = p.optString("symbol", "BTC-PERP"),
                    contextJson = p.optString("context", "{}"),
                    decision = p.optString("decision", "HOLD").uppercase(),
                    outcome = p.optString("outcome", "UNSPECIFIED"),
                    rewardScore = p.optDouble("rewardScore", 0.0),
                    evaluationNote = "Recibido vía Gateway por $actorName (aislado de pesos aprobados)",
                    qualityStatus = "PENDING"
                )
                val expId = dao.insertExperience(exp)
                logOk("$method $path", actorName, "Feedback #$expId guardado como PENDING (sin tocar pesos)")
                GatewayHttpResponse(
                    201,
                    body = JSONObject()
                        .put("experienceId", expId)
                        .put("qualityStatus", "PENDING")
                        .put("approvedWeightsModified", false)
                        .toString(2)
                )
            }

            method == "GET" && path.startsWith("/v1/artifacts/") -> {
                if ("read:artifacts" !in scopes) return forbidden("read:artifacts")
                val idStr = path.removePrefix("/v1/artifacts/").trim()
                val model = idStr.toLongOrNull()?.let { dao.getModelById(it) } ?: dao.getApprovedModel()
                    ?: return GatewayHttpResponse(404, body = JSONObject().put("error", "Artifact not found").toString())
                val f = File(model.checkpointPath)
                val exists = f.exists()
                val json = JSONObject()
                    .put("modelId", model.id)
                    .put("versionTag", model.versionTag)
                    .put("stage", model.stage)
                    .put("format", "TUG7-BINARY-V1")
                    .put("existsOnDisk", exists)
                    .put("sizeBytes", if (exists) f.length() else 0L)
                    .put("sha256", model.sha256)
                    .put("tokenizerVersion", model.tokenizerVersion)
                    .put("warcoreIsolated", true)
                logOk("$method $path", actorName, "Manifiesto de artefacto ${model.versionTag}")
                GatewayHttpResponse(
                    200,
                    body = json.toString(2),
                    extraHeaders = mapOf("X-TUG777-SHA256" to model.sha256)
                )
            }

            else -> GatewayHttpResponse(
                404,
                body = JSONObject().put("error", "Unknown endpoint: $method $path").toString()
            )
        }
    }

    private suspend fun loadApprovedEngine(): Triple<com.example.data.local.ModelRegistryEntity, NanoTransformer, BpeTokenizerEngine>? {
        val modelMeta = dao.getApprovedModel() ?: return null
        val tokMeta = dao.getTokenizerByVersion(modelMeta.tokenizerVersion) ?: dao.getActiveTokenizer() ?: return null
        val ckptFile = File(modelMeta.checkpointPath)
        val tokFile = File(tokMeta.filePath)
        if (!ckptFile.exists() || !tokFile.exists()) return null
        return Triple(modelMeta, NanoTransformer.loadCheckpoint(ckptFile), BpeTokenizerEngine.loadFrom(tokFile))
    }

    private fun forbidden(requiredScope: String) = GatewayHttpResponse(
        403,
        body = JSONObject().put("error", "Missing required scope: $requiredScope").toString()
    )

    private suspend fun logOk(action: String, actor: String, detail: String) {
        dao.insertAuditEvent(
            AuditEventEntity(
                category = "GATEWAY",
                action = action,
                status = "OK",
                actor = actor,
                detail = detail
            )
        )
    }
}
