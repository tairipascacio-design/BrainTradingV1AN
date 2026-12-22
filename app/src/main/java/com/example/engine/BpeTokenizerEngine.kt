package com.example.engine

import com.example.data.local.FoundryStorage
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Genuine versioned Byte-Pair Encoding (BPE) tokenizer combining language subwords
 * and structured quantitative trading markers.
 */
class BpeTokenizerEngine(
    val versionTag: String,
    val vocab: Map<String, Int>,
    val idToToken: List<String>,
    val merges: List<Pair<String, String>>,
    val specialTokens: List<String>
) {
    val vocabSize: Int get() = idToToken.size
    val padId: Int get() = vocab[TOK_PAD] ?: 0
    val bosId: Int get() = vocab[TOK_BOS] ?: 1
    val eosId: Int get() = vocab[TOK_EOS] ?: 2
    val unkId: Int get() = vocab[TOK_UNK] ?: 3

    private val mergeRank: Map<Pair<String, String>, Int> =
        merges.withIndex().associate { it.value to it.index }

    private val specialSet: Set<String> = specialTokens.toSet()

    fun encode(text: String, addBos: Boolean = false, addEos: Boolean = false): IntArray {
        val tokens = encodeToPieces(text, addBos, addEos)
        return IntArray(tokens.size) { vocab[tokens[it]] ?: unkId }
    }

    fun encodeToPieces(text: String, addBos: Boolean = false, addEos: Boolean = false): List<String> {
        val out = mutableListOf<String>()
        if (addBos) out.add(TOK_BOS)

        val preTokens = splitPreservingSpecials(text.trim())
        for (tok in preTokens) {
            if (tok.isEmpty()) continue
            if (tok in specialSet) {
                out.add(tok)
            } else {
                val pieces = applyBpeToWord(tok.lowercase())
                out.addAll(pieces)
            }
        }

        if (addEos) out.add(TOK_EOS)
        return out
    }

    fun decode(ids: IntArray): String {
        val sb = StringBuilder()
        for (id in ids) {
            val piece = idToToken.getOrNull(id) ?: TOK_UNK
            if (piece == TOK_PAD || piece == TOK_BOS || piece == TOK_EOS) continue
            if (piece.endsWith("</w>")) {
                sb.append(piece.removeSuffix("</w>")).append(' ')
            } else if (piece in specialSet) {
                if (sb.isNotEmpty() && sb.last() != ' ') sb.append(' ')
                sb.append(piece).append(' ')
            } else {
                sb.append(piece)
            }
        }
        return sb.toString().trim().replace(Regex("\\s+"), " ")
    }

    private fun applyBpeToWord(word: String): List<String> {
        val chars = word.map { it.toString() }.toMutableList()
        if (chars.isEmpty()) return emptyList()
        chars[chars.lastIndex] = chars.last() + "</w>"

        while (chars.size >= 2) {
            var bestRank = Int.MAX_VALUE
            var bestIdx = -1
            for (i in 0 until chars.size - 1) {
                val pair = chars[i] to chars[i + 1]
                val rank = mergeRank[pair]
                if (rank != null && rank < bestRank) {
                    bestRank = rank
                    bestIdx = i
                }
            }
            if (bestIdx == -1) break
            val merged = chars[bestIdx] + chars[bestIdx + 1]
            chars[bestIdx] = merged
            chars.removeAt(bestIdx + 1)
        }
        return chars
    }

    fun toJson(): String {
        val root = JSONObject()
        root.put("versionTag", versionTag)
        root.put("vocabSize", vocabSize)
        root.put("specialTokens", JSONArray(specialTokens))
        val vocabArr = JSONArray()
        idToToken.forEach { vocabArr.put(it) }
        root.put("idToToken", vocabArr)
        val mergesArr = JSONArray()
        merges.forEach { (a, b) ->
            mergesArr.put(JSONArray().put(a).put(b))
        }
        root.put("merges", mergesArr)
        return root.toString()
    }

    fun saveTo(file: File): String {
        val json = toJson()
        file.parentFile?.mkdirs()
        file.writeText(json, Charsets.UTF_8)
        return FoundryStorage.sha256Text(json)
    }

    companion object {
        const val TOK_PAD = "<PAD>"
        const val TOK_BOS = "<BOS>"
        const val TOK_EOS = "<EOS>"
        const val TOK_UNK = "<UNK>"

        val SPECIAL_TOKENS = listOf(
            TOK_PAD, TOK_BOS, TOK_EOS, TOK_UNK,
            "<SYS>", "<MKT>", "<TS>", "<OPEN>", "<HIGH>", "<LOW>", "<CLOSE>",
            "<VOL>", "<RSI>", "<EMA>", "<REGIME>", "<DECISION>",
            "LONG", "SHORT", "HOLD", "REDUCE", "CLOSE",
            "<REASON>", "<SCORE>", "<RET>",
            "<BIN_NEG>", "<BIN_FLAT>", "<BIN_POS>"
        )

        val ACTIONS = listOf("LONG", "SHORT", "HOLD", "REDUCE", "CLOSE")

        fun actionToIndex(action: String): Int =
            ACTIONS.indexOf(action.uppercase()).takeIf { it >= 0 } ?: 2 // default HOLD

        fun indexToAction(index: Int): String =
            ACTIONS.getOrElse(index) { "HOLD" }

        /**
         * Structured representation for numeric & temporal market snapshots.
         */
        fun formatMarketPrompt(
            symbol: String,
            regime: String,
            rsi: Double,
            ema9: Double,
            ema21: Double,
            volatilityPct: Double,
            recentReturnPct: Double
        ): String {
            val rsiBucket = when {
                rsi >= 70.0 -> "rsi_overbought"
                rsi <= 30.0 -> "rsi_oversold"
                rsi >= 55.0 -> "rsi_bullish"
                rsi <= 45.0 -> "rsi_bearish"
                else -> "rsi_neutral"
            }
            val emaCross = if (ema9 > ema21) "ema9 above ema21" else "ema9 below ema21"
            val volTag = when {
                volatilityPct >= 1.2 -> "volatility high"
                volatilityPct >= 0.45 -> "volatility normal"
                else -> "volatility low"
            }
            val retBin = when {
                recentReturnPct > 0.25 -> "<BIN_POS>"
                recentReturnPct < -0.25 -> "<BIN_NEG>"
                else -> "<BIN_FLAT>"
            }
            return "<SYS> <REGIME> ${regime.lowercase()} <MKT> ${symbol.lowercase()} $emaCross $rsiBucket rsi ${rsi.toInt()} $volTag <RET> $retBin <DECISION>"
        }

        private fun splitPreservingSpecials(text: String): List<String> {
            val result = mutableListOf<String>()
            val specialSet = SPECIAL_TOKENS.toSet()
            val rawParts = text.split(Regex("\\s+"))
            for (part in rawParts) {
                if (part.isEmpty()) continue
                if (part in specialSet) {
                    result.add(part)
                } else {
                    // Preserve punctuation cleanly as word fragments
                    val cleaned = part.replace(Regex("[^a-zA-Z0-9_<>.-]"), "")
                    if (cleaned.isNotEmpty()) result.add(cleaned)
                }
            }
            return result
        }

        /**
         * Real Byte-Pair Encoding training loop over corpus documents.
         */
        fun train(
            versionTag: String,
            documents: List<String>,
            targetVocabSize: Int
        ): BpeTokenizerEngine {
            val wordCounts = mutableMapOf<List<String>, Int>()
            val charVocab = linkedSetOf<String>()
            val specialSet = SPECIAL_TOKENS.toSet()

            for (doc in documents) {
                for (tok in splitPreservingSpecials(doc)) {
                    if (tok in specialSet) continue
                    val w = tok.lowercase()
                    if (w.isEmpty()) continue
                    val symbols = w.map { it.toString() }.toMutableList()
                    symbols[symbols.lastIndex] = symbols.last() + "</w>"
                    symbols.forEach { charVocab.add(it) }
                    wordCounts[symbols] = (wordCounts[symbols] ?: 0) + 1
                }
            }

            val idToToken = mutableListOf<String>()
            SPECIAL_TOKENS.forEach { if (it !in idToToken) idToToken.add(it) }
            charVocab.forEach { if (it !in idToToken) idToToken.add(it) }

            val merges = mutableListOf<Pair<String, String>>()
            val maxVocab = targetVocabSize.coerceAtLeast(idToToken.size)

            while (idToToken.size < maxVocab) {
                val pairFreq = mutableMapOf<Pair<String, String>, Int>()
                for ((syms, count) in wordCounts) {
                    if (syms.size < 2) continue
                    for (i in 0 until syms.size - 1) {
                        val p = syms[i] to syms[i + 1]
                        pairFreq[p] = (pairFreq[p] ?: 0) + count
                    }
                }
                val bestEntry = pairFreq.maxByOrNull { it.value } ?: break
                if (bestEntry.value < 2) break

                val (a, b) = bestEntry.key
                val merged = a + b
                merges.add(a to b)
                if (merged !in idToToken) {
                    idToToken.add(merged)
                }

                // Rewrite wordCounts with merged pair
                val updated = mutableMapOf<List<String>, Int>()
                for ((syms, count) in wordCounts) {
                    val next = mutableListOf<String>()
                    var i = 0
                    while (i < syms.size) {
                        if (i < syms.size - 1 && syms[i] == a && syms[i + 1] == b) {
                            next.add(merged)
                            i += 2
                        } else {
                            next.add(syms[i])
                            i += 1
                        }
                    }
                    updated[next] = (updated[next] ?: 0) + count
                }
                wordCounts.clear()
                wordCounts.putAll(updated)
            }

            val vocab = idToToken.withIndex().associate { it.value to it.index }
            return BpeTokenizerEngine(
                versionTag = versionTag,
                vocab = vocab,
                idToToken = idToToken,
                merges = merges,
                specialTokens = SPECIAL_TOKENS
            )
        }

        fun loadFrom(file: File): BpeTokenizerEngine {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val versionTag = root.getString("versionTag")
            val specialsArr = root.getJSONArray("specialTokens")
            val specials = List(specialsArr.length()) { specialsArr.getString(it) }
            val vocabArr = root.getJSONArray("idToToken")
            val idToToken = List(vocabArr.length()) { vocabArr.getString(it) }
            val mergesArr = root.getJSONArray("merges")
            val merges = List(mergesArr.length()) {
                val p = mergesArr.getJSONArray(it)
                p.getString(0) to p.getString(1)
            }
            val vocab = idToToken.withIndex().associate { it.value to it.index }
            return BpeTokenizerEngine(versionTag, vocab, idToToken, merges, specials)
        }
    }
}
