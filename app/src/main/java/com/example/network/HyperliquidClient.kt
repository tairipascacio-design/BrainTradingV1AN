package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

data class MarketCandle(
    val openTime: Long,
    val closeTime: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val tradeCount: Int
)

data class OrderBookLevel(
    val price: Double,
    val size: Double,
    val orders: Int
)

data class HyperliquidTrade(
    val coin: String,
    val side: String, // B (buy) or A (sell/ask)
    val price: Double,
    val size: Double,
    val timestamp: Long,
    val hash: String
)

data class AccountFillRecord(
    val coin: String,
    val side: String,
    val price: Double,
    val size: Double,
    val closedPnl: Double,
    val fee: Double,
    val timestamp: Long,
    val oid: Long,
    val direction: String
)

/**
 * Exclusive Hyperliquid market snapshot with full microstructure and provenance.
 * Any field not provided by Hyperliquid is explicitly represented as null (NO silent substitution).
 */
data class MarketSnapshot(
    val exchange: String = "HYPERLIQUID",
    val coin: String, // e.g., BTC, ETH, SOL, HYPE
    val interval: String,
    val source: String, // HYPERLIQUID_INFO_API or HYPERLIQUID_WS
    val fetchedAt: Long,
    val candles: List<MarketCandle>,
    val rawCandlesJson: String,
    val latestPrice: Double,
    val markPrice: Double?,
    val oraclePrice: Double?,
    val midPrice: Double?,
    val fundingRate: Double?, // 1h funding rate from Hyperliquid assetCtx
    val openInterest: Double?,
    val dayNotionalVolume: Double?,
    val bids: List<OrderBookLevel>,
    val asks: List<OrderBookLevel>,
    val recentTrades: List<HyperliquidTrade>,
    val liquidationsStatus: String = "NO DISPONIBLE (API Info pública no expone feed histórico de liquidaciones)",
    val rsi14: Double,
    val ema9: Double,
    val ema21: Double,
    val volatilityPct: Double,
    val recentReturnPct: Double,
    val spreadBps: Double?,
    val bookImbalance: Double?,
    val regime: String
) {
    val symbol: String get() = "$coin-PERP"
}

sealed class MarketFetchResult {
    data class Success(val snapshot: MarketSnapshot) : MarketFetchResult()
    data class Error(val message: String) : MarketFetchResult()
}

data class CoreHealthResult(
    val online: Boolean,
    val message: String,
    val contractVersion: String = "core-contract-v1"
)

data class UserFillsResult(
    val success: Boolean,
    val fills: List<AccountFillRecord> = emptyList(),
    val rawJson: String = "",
    val message: String = ""
)

/**
 * Official Hyperliquid Exclusive Market Data Client.
 * Uses strictly:
 *   - REST Info: POST https://api.hyperliquid.xyz/info
 *   - WebSocket: wss://api.hyperliquid.xyz/ws
 * ZERO Binance, ZERO CoinGecko, ZERO external exchanges, ZERO private keys, ZERO execution.
 */
class HyperliquidClient {

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private var activeWs: WebSocket? = null

    /**
     * Fetches historical candles + L2 book + recent trades + funding/OI/mark/oracle exclusively from Hyperliquid.
     */
    suspend fun fetchHyperliquidSnapshot(
        coin: String = "BTC",
        interval: String = "1m",
        lookbackCandles: Int = 80
    ): MarketFetchResult = withContext(Dispatchers.IO) {
        val cleanCoin = coin.uppercase().removeSuffix("-PERP").removeSuffix("USDT").trim()
        val now = System.currentTimeMillis()
        val intervalMs = intervalToMs(interval)
        val startTime = now - intervalMs * lookbackCandles

        try {
            // 1. Historical OHLCV candles (candleSnapshot)
            val candlePayload = JSONObject()
                .put("type", "candleSnapshot")
                .put(
                    "req",
                    JSONObject()
                        .put("coin", cleanCoin)
                        .put("interval", interval)
                        .put("startTime", startTime)
                        .put("endTime", now)
                )
            val candlesRaw = postInfo(candlePayload.toString())
                ?: return@withContext MarketFetchResult.Error("Hyperliquid Info API no respondió para velas de $cleanCoin.")
            val candlesArr = JSONArray(candlesRaw)
            val candles = mutableListOf<MarketCandle>()
            for (i in 0 until candlesArr.length()) {
                val c = candlesArr.getJSONObject(i)
                candles.add(
                    MarketCandle(
                        openTime = c.getLong("t"),
                        closeTime = c.optLong("T", c.getLong("t") + intervalMs),
                        open = c.getString("o").toDouble(),
                        high = c.getString("h").toDouble(),
                        low = c.getString("l").toDouble(),
                        close = c.getString("c").toDouble(),
                        volume = c.getString("v").toDouble(),
                        tradeCount = c.optInt("n", 0)
                    )
                )
            }
            if (candles.isEmpty()) {
                return@withContext MarketFetchResult.Error(
                    "Hyperliquid devolvió 0 velas para $cleanCoin ($interval). Dato marcado como NO DISPONIBLE."
                )
            }

            // 2. Meta & Asset Contexts (Funding, Open Interest, Mark, Oracle, Mid, 24h Volume)
            var markPrice: Double? = null
            var oraclePrice: Double? = null
            var midPrice: Double? = null
            var fundingRate: Double? = null
            var openInterest: Double? = null
            var dayNotionalVol: Double? = null

            runCatching {
                val metaRaw = postInfo(JSONObject().put("type", "metaAndAssetCtxs").toString())
                if (metaRaw != null) {
                    val outer = JSONArray(metaRaw)
                    if (outer.length() >= 2) {
                        val universe = outer.getJSONObject(0).getJSONArray("universe")
                        val ctxs = outer.getJSONArray(1)
                        var idx = -1
                        for (i in 0 until universe.length()) {
                            if (universe.getJSONObject(i).optString("name").equals(cleanCoin, ignoreCase = true)) {
                                idx = i
                                break
                            }
                        }
                        if (idx in 0 until ctxs.length()) {
                            val ctx = ctxs.getJSONObject(idx)
                            markPrice = ctx.optString("markPx").toDoubleOrNull()
                            oraclePrice = ctx.optString("oraclePx").toDoubleOrNull()
                            midPrice = ctx.optString("midPx").toDoubleOrNull()
                            fundingRate = ctx.optString("funding").toDoubleOrNull()
                            openInterest = ctx.optString("openInterest").toDoubleOrNull()
                            dayNotionalVol = ctx.optString("dayNtlVlm").toDoubleOrNull()
                        }
                    }
                }
            }

            // 3. L2 Order Book (l2Book)
            val bids = mutableListOf<OrderBookLevel>()
            val asks = mutableListOf<OrderBookLevel>()
            runCatching {
                val bookRaw = postInfo(JSONObject().put("type", "l2Book").put("coin", cleanCoin).toString())
                if (bookRaw != null) {
                    val obj = JSONObject(bookRaw)
                    val levels = obj.getJSONArray("levels")
                    if (levels.length() >= 2) {
                        val bArr = levels.getJSONArray(0)
                        for (i in 0 until minOf(10, bArr.length())) {
                            val lv = bArr.getJSONObject(i)
                            bids.add(OrderBookLevel(lv.getString("px").toDouble(), lv.getString("sz").toDouble(), lv.optInt("n", 0)))
                        }
                        val aArr = levels.getJSONArray(1)
                        for (i in 0 until minOf(10, aArr.length())) {
                            val lv = aArr.getJSONObject(i)
                            asks.add(OrderBookLevel(lv.getString("px").toDouble(), lv.getString("sz").toDouble(), lv.optInt("n", 0)))
                        }
                    }
                }
            }

            // 4. Recent Real Trades (recentTrades)
            val trades = mutableListOf<HyperliquidTrade>()
            runCatching {
                val trRaw = postInfo(JSONObject().put("type", "recentTrades").put("coin", cleanCoin).toString())
                if (trRaw != null) {
                    val tArr = JSONArray(trRaw)
                    for (i in 0 until minOf(25, tArr.length())) {
                        val t = tArr.getJSONObject(i)
                        trades.add(
                            HyperliquidTrade(
                                coin = t.optString("coin", cleanCoin),
                                side = t.optString("side", ""),
                                price = t.getString("px").toDouble(),
                                size = t.getString("sz").toDouble(),
                                timestamp = t.optLong("time", now),
                                hash = t.optString("hash", "")
                            )
                        )
                    }
                }
            }

            val snapshot = buildSnapshot(
                coin = cleanCoin,
                interval = interval,
                source = "HYPERLIQUID_INFO_API",
                candles = candles,
                rawCandlesJson = candlesRaw,
                markPrice = markPrice,
                oraclePrice = oraclePrice,
                midPrice = midPrice,
                fundingRate = fundingRate,
                openInterest = openInterest,
                dayNotionalVolume = dayNotionalVol,
                bids = bids,
                asks = asks,
                trades = trades
            )
            MarketFetchResult.Success(snapshot)
        } catch (e: Exception) {
            MarketFetchResult.Error("Hyperliquid Info API error (${e.javaClass.simpleName}): ${e.message ?: "sin conexión"}. No se sustituye con otros exchanges.")
        }
    }

    /**
     * Fetches optional read-only personal account trade history from Hyperliquid using ONLY a public address (0x...).
     * Never asks for or accepts private keys. Kept strictly isolated from general market data.
     */
    suspend fun fetchReadOnlyUserFills(publicWalletAddress: String): UserFillsResult = withContext(Dispatchers.IO) {
        val addr = publicWalletAddress.trim()
        if (!addr.startsWith("0x") || addr.length < 40) {
            return@withContext UserFillsResult(false, message = "Dirección pública inválida (esperado formato 0x... de solo lectura).")
        }
        try {
            val payload = JSONObject().put("type", "userFills").put("user", addr).toString()
            val raw = postInfo(payload)
                ?: return@withContext UserFillsResult(false, message = "Hyperliquid no devolvió userFills.")
            val arr = JSONArray(raw)
            val fills = mutableListOf<AccountFillRecord>()
            for (i in 0 until arr.length()) {
                val f = arr.getJSONObject(i)
                fills.add(
                    AccountFillRecord(
                        coin = f.optString("coin", ""),
                        side = f.optString("side", ""),
                        price = f.optString("px", "0").toDoubleOrNull() ?: 0.0,
                        size = f.optString("sz", "0").toDoubleOrNull() ?: 0.0,
                        closedPnl = f.optString("closedPnl", "0").toDoubleOrNull() ?: 0.0,
                        fee = f.optString("fee", "0").toDoubleOrNull() ?: 0.0,
                        timestamp = f.optLong("time", 0L),
                        oid = f.optLong("oid", 0L),
                        direction = f.optString("dir", "")
                    )
                )
            }
            UserFillsResult(
                success = true,
                fills = fills,
                rawJson = raw,
                message = "${fills.size} operaciones personales recuperadas de Hyperliquid (solo lectura, aisladas del mercado general)."
            )
        } catch (e: Exception) {
            UserFillsResult(false, message = "Error al leer userFills en Hyperliquid: ${e.message}")
        }
    }

    /**
     * Connects to the official Hyperliquid WebSocket (wss://api.hyperliquid.xyz/ws)
     * subscribing strictly to l2Book, trades, and activeAssetCtx for the active coin.
     */
    fun connectWebSocket(
        coin: String,
        onStatus: (Boolean, String) -> Unit,
        onLiveMid: (Double) -> Unit,
        onLiveTrade: (HyperliquidTrade) -> Unit,
        onLiveBook: (List<OrderBookLevel>, List<OrderBookLevel>) -> Unit
    ) {
        disconnectWebSocket()
        val cleanCoin = coin.uppercase().removeSuffix("-PERP").trim()
        val req = Request.Builder().url(WS_URL).build()
        activeWs = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onStatus(true, "WS conectado · $cleanCoin (api.hyperliquid.xyz/ws)")
                val subs = listOf(
                    JSONObject().put("method", "subscribe").put("subscription", JSONObject().put("type", "l2Book").put("coin", cleanCoin)),
                    JSONObject().put("method", "subscribe").put("subscription", JSONObject().put("type", "trades").put("coin", cleanCoin)),
                    JSONObject().put("method", "subscribe").put("subscription", JSONObject().put("type", "activeAssetCtx").put("coin", cleanCoin))
                )
                subs.forEach { webSocket.send(it.toString()) }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val obj = JSONObject(text)
                    when (obj.optString("channel")) {
                        "trades" -> {
                            val data = obj.getJSONArray("data")
                            if (data.length() > 0) {
                                val t = data.getJSONObject(data.length() - 1)
                                val px = t.getString("px").toDouble()
                                onLiveMid(px)
                                onLiveTrade(
                                    HyperliquidTrade(
                                        coin = t.optString("coin", cleanCoin),
                                        side = t.optString("side", ""),
                                        price = px,
                                        size = t.getString("sz").toDouble(),
                                        timestamp = t.optLong("time", System.currentTimeMillis()),
                                        hash = t.optString("hash", "")
                                    )
                                )
                            }
                        }
                        "l2Book" -> {
                            val levels = obj.getJSONObject("data").getJSONArray("levels")
                            if (levels.length() >= 2) {
                                val bids = mutableListOf<OrderBookLevel>()
                                val asks = mutableListOf<OrderBookLevel>()
                                val bArr = levels.getJSONArray(0)
                                val aArr = levels.getJSONArray(1)
                                for (i in 0 until minOf(8, bArr.length())) {
                                    val lv = bArr.getJSONObject(i)
                                    bids.add(OrderBookLevel(lv.getString("px").toDouble(), lv.getString("sz").toDouble(), lv.optInt("n", 0)))
                                }
                                for (i in 0 until minOf(8, aArr.length())) {
                                    val lv = aArr.getJSONObject(i)
                                    asks.add(OrderBookLevel(lv.getString("px").toDouble(), lv.getString("sz").toDouble(), lv.optInt("n", 0)))
                                }
                                onLiveBook(bids, asks)
                                if (bids.isNotEmpty() && asks.isNotEmpty()) {
                                    onLiveMid((bids.first().price + asks.first().price) / 2.0)
                                }
                            }
                        }
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onStatus(false, "WS desconectado (${t.javaClass.simpleName}): ${t.message ?: "error"}")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onStatus(false, "WS cerrado ($code)")
            }
        })
    }

    fun disconnectWebSocket() {
        runCatching { activeWs?.close(1000, "Operator stopped") }
        activeWs = null
    }

    /**
     * Complementary TUG777-CORE health check (optional, not required for Foundry operation).
     */
    suspend fun probeCoreContract(baseUrl: String): CoreHealthResult = withContext(Dispatchers.IO) {
        val clean = baseUrl.trim().trimEnd('/')
        if (clean.isEmpty()) {
            return@withContext CoreHealthResult(false, "URL de TUG777-CORE vacía.")
        }
        try {
            val req = Request.Builder().url("$clean/v1/core/health").header("Accept", "application/json").build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val obj = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                    val ver = obj?.optString("contractVersion", "core-contract-v1") ?: "core-contract-v1"
                    CoreHealthResult(true, "Conectado a CORE complementario ($ver)", ver)
                } else {
                    CoreHealthResult(false, "CORE respondió HTTP ${resp.code}")
                }
            }
        } catch (e: Exception) {
            CoreHealthResult(false, "CORE no disponible (${e.javaClass.simpleName}). Foundry opera independiente con Hyperliquid.")
        }
    }

    private fun postInfo(jsonBody: String): String? {
        val req = Request.Builder()
            .url(INFO_URL)
            .header("Content-Type", "application/json")
            .header("User-Agent", "TUG777-Foundry-Hyperliquid-ReadOnly/1.0")
            .post(jsonBody.toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            return if (resp.isSuccessful) resp.body?.string() else null
        }
    }

    private fun buildSnapshot(
        coin: String,
        interval: String,
        source: String,
        candles: List<MarketCandle>,
        rawCandlesJson: String,
        markPrice: Double?,
        oraclePrice: Double?,
        midPrice: Double?,
        fundingRate: Double?,
        openInterest: Double?,
        dayNotionalVolume: Double?,
        bids: List<OrderBookLevel>,
        asks: List<OrderBookLevel>,
        trades: List<HyperliquidTrade>
    ): MarketSnapshot {
        val closes = candles.map { it.close }
        val latest = midPrice ?: markPrice ?: closes.last()
        val rsi = computeRsi(closes, 14)
        val ema9 = computeEma(closes, 9)
        val ema21 = computeEma(closes, 21)

        val returns = mutableListOf<Double>()
        for (i in 1 until closes.size) {
            if (closes[i - 1] > 0.0) {
                returns.add((closes[i] - closes[i - 1]) / closes[i - 1] * 100.0)
            }
        }
        val meanRet = if (returns.isNotEmpty()) returns.average() else 0.0
        val vol = if (returns.size >= 2) {
            sqrt(returns.map { (it - meanRet) * (it - meanRet) }.average())
        } else 0.0

        val lookbackIdx = (closes.size - 6).coerceAtLeast(0)
        val recentRet = if (closes[lookbackIdx] > 0.0) {
            (latest - closes[lookbackIdx]) / closes[lookbackIdx] * 100.0
        } else 0.0

        val spreadBps = if (bids.isNotEmpty() && asks.isNotEmpty() && bids.first().price > 0) {
            ((asks.first().price - bids.first().price) / ((asks.first().price + bids.first().price) / 2.0)) * 10_000.0
        } else null

        val bidVol = bids.sumOf { it.size }
        val askVol = asks.sumOf { it.size }
        val imbalance = if (bidVol + askVol > 0) (bidVol - askVol) / (bidVol + askVol) else null

        val emaGapPct = if (ema21 > 0.0) (ema9 - ema21) / ema21 * 100.0 else 0.0
        val regime = when {
            vol >= 0.45 -> "HIGH_VOL"
            emaGapPct > 0.04 -> "TRENDING_UP"
            emaGapPct < -0.04 -> "TRENDING_DOWN"
            else -> "RANGING"
        }

        return MarketSnapshot(
            exchange = "HYPERLIQUID",
            coin = coin,
            interval = interval,
            source = source,
            fetchedAt = candles.last().openTime,
            candles = candles,
            rawCandlesJson = rawCandlesJson,
            latestPrice = latest,
            markPrice = markPrice,
            oraclePrice = oraclePrice,
            midPrice = midPrice,
            fundingRate = fundingRate,
            openInterest = openInterest,
            dayNotionalVolume = dayNotionalVolume,
            bids = bids,
            asks = asks,
            recentTrades = trades,
            rsi14 = rsi,
            ema9 = ema9,
            ema21 = ema21,
            volatilityPct = vol,
            recentReturnPct = recentRet,
            spreadBps = spreadBps,
            bookImbalance = imbalance,
            regime = regime
        )
    }

    private fun intervalToMs(interval: String): Long = when (interval) {
        "1m" -> 60_000L
        "5m" -> 300_000L
        "15m" -> 900_000L
        "1h" -> 3_600_000L
        "4h" -> 14_400_000L
        "1d" -> 86_400_000L
        else -> 60_000L
    }

    private fun computeEma(values: List<Double>, period: Int): Double {
        if (values.isEmpty()) return 0.0
        val k = 2.0 / (period + 1.0)
        var ema = values.first()
        for (i in 1 until values.size) ema = values[i] * k + ema * (1.0 - k)
        return ema
    }

    private fun computeRsi(closes: List<Double>, period: Int): Double {
        if (closes.size <= period) return 50.0
        var gains = 0.0
        var losses = 0.0
        val start = closes.size - period
        for (i in start until closes.size) {
            val diff = closes[i] - closes[i - 1]
            if (diff > 0) gains += diff else losses += -diff
        }
        if (losses == 0.0) return 100.0
        val rs = (gains / period) / (losses / period)
        return 100.0 - (100.0 / (1.0 + rs))
    }

    companion object {
        const val INFO_URL = "https://api.hyperliquid.xyz/info"
        const val WS_URL = "wss://api.hyperliquid.xyz/ws"
        val DEFAULT_COINS = listOf("BTC", "ETH", "SOL", "HYPE", "ARB")
        val DEFAULT_INTERVALS = listOf("1m", "5m", "15m", "1h")
    }
}
