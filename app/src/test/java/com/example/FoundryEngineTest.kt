package com.example

import com.example.engine.BpeTokenizerEngine
import com.example.engine.NanoTransformer
import com.example.engine.TransformerConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class FoundryEngineTest {

    private val testTexts = listOf(
        "<SYS> HYPERLIQUID <REGIME> trending_up <MKT> BTC-PERP ema9 above ema21 rsi 60 <DECISION> LONG",
        "<SYS> HYPERLIQUID <REGIME> trending_down <MKT> ETH-PERP ema9 below ema21 rsi 35 <DECISION> SHORT",
        "<SYS> HYPERLIQUID <REGIME> ranging <MKT> SOL-PERP funding neutral open interest flat <DECISION> HOLD"
    )

    @Test
    fun bpeTokenizer_trainsMerges_andRoundTripsSpecialTokens() {
        val tok = BpeTokenizerEngine.train("bpe-test", testTexts, targetVocabSize = 120)
        assertTrue("Vocab should grow via real BPE merges", tok.merges.isNotEmpty())
        assertTrue("Vocab size should match idToToken", tok.vocabSize == tok.idToToken.size)

        val prompt = "<SYS> HYPERLIQUID <MKT> BTC-PERP <DECISION> LONG"
        val ids = tok.encode(prompt, addBos = true, addEos = false)
        val decoded = tok.decode(ids)
        assertTrue("Decoded output must preserve <SYS>", decoded.contains("<SYS>"))
        assertTrue("Decoded output must preserve LONG", decoded.contains("LONG"))
    }

    @Test
    fun nanoTransformer_realBackpropReducesLoss_andCheckpointReloadsExactWeights() {
        val tok = BpeTokenizerEngine.train("bpe-chk", testTexts, targetVocabSize = 120)
        val cfg = TransformerConfig(
            vocabSize = tok.vocabSize,
            dModel = 16,
            nHeads = 2,
            nLayers = 1,
            seqLen = 12,
            dFf = 32
        )
        val model = NanoTransformer(cfg, seed = 42L)
        val encoded = tok.encode(testTexts.first(), addBos = true, addEos = true)
        val inp = encoded.dropLast(1).take(12).toIntArray()
        val tgt = encoded.drop(1).take(12).toIntArray()
        val batch = listOf(Triple(inp, tgt, 0))

        val first = model.trainBatch(batch, learningRate = 0.02f)
        var last = first
        repeat(19) {
            last = model.trainBatch(batch, learningRate = 0.02f)
        }
        assertTrue("Real AdamW training must reduce loss: first=${first.totalLoss} last=${last.totalLoss}", last.totalLoss < first.totalLoss)

        val tmp = File.createTempFile("tug7_test", ".tug7")
        try {
            val (bytes, sha) = model.saveCheckpoint(tmp)
            assertTrue("Checkpoint must be non-empty", bytes > 0)
            assertEquals("SHA-256 hex length must be 64", 64, sha.length)

            val reloaded = NanoTransformer.loadCheckpoint(tmp)
            val (origProbs, _) = model.predictAction(inp)
            val (reloadProbs, _) = reloaded.predictAction(inp)
            for (i in origProbs.indices) {
                assertTrue("Reloaded predictions must match", abs(origProbs[i] - reloadProbs[i]) < 1e-5f)
            }
        } finally {
            tmp.delete()
        }
    }
}
