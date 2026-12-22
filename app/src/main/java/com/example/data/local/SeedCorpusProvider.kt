package com.example.data.local

import com.example.network.HyperliquidClient

/**
 * Official source interface definitions ONLY.
 * Zero synthetic/invented corpus documents — real material MUST be acquired and validated first
 * (Priority 1 · Steps 1-4) before building training corpora (Step 5) or training (Steps 6-8).
 * Exclusive market source: Hyperliquid (NO Binance, NO CoinGecko).
 */
object SeedCorpusProvider {

    fun initialSources(): List<ExternalSourceEntity> = listOf(
        ExternalSourceEntity(
            name = "Hyperliquid Official Info API",
            sourceType = "HYPERLIQUID_INFO",
            baseUrl = HyperliquidClient.INFO_URL,
            contractVersion = "hl-info-v1",
            status = "UNCONFIGURED",
            lastMessage = "Fuente EXCLUSIVA de mercado (velas, L2 book, trades, funding, OI). Sin ejecución ni claves privadas."
        ),
        ExternalSourceEntity(
            name = "Hyperliquid Official WebSocket",
            sourceType = "HYPERLIQUID_WS",
            baseUrl = HyperliquidClient.WS_URL,
            contractVersion = "hl-ws-v1",
            status = "OFFLINE",
            lastMessage = "Stream en tiempo real de l2Book, trades y activeAssetCtx."
        ),
        ExternalSourceEntity(
            name = "TUG777-CORE (Complementario)",
            sourceType = "CORE_API",
            baseUrl = "http://127.0.0.1:9000",
            contractVersion = "core-contract-v1",
            status = "OFFLINE",
            lastMessage = "Opcional y complementario · No requerido para operar Foundry con Hyperliquid."
        )
    )
}
