package com.example.data.export

import com.example.domain.model.DrawRecord
import com.example.domain.model.LearningLogEntry
import com.example.domain.model.LotteryType
import com.example.domain.model.ModelKind
import com.example.domain.model.ModelRunLog
import com.example.domain.model.SuggestedTicket
import com.example.domain.model.SuggestionBatch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ImportResult(
    val validDraws: List<DrawRecord>,
    val rejectedLines: Int,
    val summary: String,
    val metadataRejectedCount: Int = 0,
    val sourceUrl: String? = null,
    val datasetName: String? = null,
)

object DataSerializer {

    fun ticketsToJson(tickets: List<SuggestedTicket>): String {
        val arr = JSONArray()
        tickets.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("index", t.index)
                    put("mainNumbers", JSONArray(t.mainNumbers))
                    put("bonusNumbers", JSONArray(t.bonusNumbers))
                    put("modelKind", t.modelKind.name)
                    put("rationale", t.rationale)
                    put("evenOddLabel", t.evenOddLabel)
                    put("lowHighLabel", t.lowHighLabel)
                    put("sumValue", t.sumValue)
                    put("pairScore", t.pairScore)
                }
            )
        }
        return arr.toString()
    }

    fun ticketsFromJson(json: String): List<SuggestedTicket> {
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val mainArr = obj.optJSONArray("mainNumbers") ?: return@mapNotNull null
                val bonusArr = obj.optJSONArray("bonusNumbers") ?: return@mapNotNull null
                val modelName = obj.optString("modelKind", ModelKind.ENSEMBLE.name)
                val kind = ModelKind.entries.firstOrNull { it.name == modelName } ?: ModelKind.ENSEMBLE
                SuggestedTicket(
                    index = obj.optInt("index", i + 1),
                    mainNumbers = (0 until mainArr.length()).map { mainArr.getInt(it) },
                    bonusNumbers = (0 until bonusArr.length()).map { bonusArr.getInt(it) },
                    modelKind = kind,
                    rationale = obj.optString("rationale"),
                    evenOddLabel = obj.optString("evenOddLabel"),
                    lowHighLabel = obj.optString("lowHighLabel"),
                    sumValue = obj.optInt("sumValue"),
                    pairScore = obj.optDouble("pairScore", 0.0),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun exportFullJson(
        draws: List<DrawRecord>,
        batches: List<SuggestionBatch>,
        modelRuns: List<ModelRunLog>,
        logs: List<LearningLogEntry>,
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", "1.0")
        root.put("exportedAt", isoNow())
        root.put("system", "CYBER LOTTO INTELLIGENCE AI - V1.0")

        val drawsArr = JSONArray()
        draws.sortedByDescending { it.drawDate }.forEach { d ->
            drawsArr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("lotteryType", d.lotteryType.name)
                    put("drawDate", d.drawDate)
                    put("mainNumbers", JSONArray(d.mainNumbers))
                    put("bonusNumbers", JSONArray(d.bonusNumbers))
                    put("sourceName", d.sourceName)
                    put("sourceUrl", d.sourceUrl)
                    put("fetchedAtMillis", d.fetchedAtMillis)
                    put("verified", d.verified)
                }
            )
        }
        root.put("draws", drawsArr)

        val batchArr = JSONArray()
        batches.forEach { b ->
            batchArr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("lotteryType", b.lotteryType.name)
                    put("modelVersion", b.modelVersion)
                    put("basedOnDrawCount", b.basedOnDrawCount)
                    put("createdAtMillis", b.createdAtMillis)
                    put("status", b.status.name)
                    put("tickets", JSONArray(ticketsToJson(b.tickets)))
                    if (b.evaluatedDrawDate != null) {
                        put("evaluatedDrawDate", b.evaluatedDrawDate)
                        put("bestMainHits", b.bestMainHits)
                        put("bestBonusHits", b.bestBonusHits)
                        put("calibrationNote", b.calibrationNote)
                    }
                }
            )
        }
        root.put("suggestionBatches", batchArr)

        val runArr = JSONArray()
        modelRuns.forEach { r ->
            runArr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("lotteryType", r.lotteryType.name)
                    put("modelVersion", r.modelVersion)
                    put("drawCount", r.drawCount)
                    put("evaluatedDraws", r.evaluatedDraws)
                    put("bestModelName", r.bestModelName)
                    put("bestAvgMainHits", r.bestAvgMainHits)
                    put("randomAvgMainHits", r.randomAvgMainHits)
                    put("deltaVsRandom", r.deltaVsRandom)
                    put("pValue", r.pValue)
                    put("hasProvenAdvantage", r.hasProvenAdvantage)
                    put("createdAtMillis", r.createdAtMillis)
                    put("notes", r.notes)
                }
            )
        }
        root.put("modelRuns", runArr)

        val logArr = JSONArray()
        logs.forEach { l ->
            logArr.put(
                JSONObject().apply {
                    put("id", l.id)
                    put("lotteryType", l.lotteryType.name)
                    put("category", l.category)
                    put("title", l.title)
                    put("detail", l.detail)
                    put("createdAtMillis", l.createdAtMillis)
                }
            )
        }
        root.put("learningLogs", logArr)

        return root.toString(2)
    }

    fun exportDrawsCsv(draws: List<DrawRecord>): String {
        val sb = StringBuilder()
        sb.appendLine("lotteryType,drawDate,mainNumbers,bonusNumbers,sourceName,sourceUrl,verified")
        draws.sortedWith(compareBy<DrawRecord> { it.lotteryType.name }.thenByDescending { it.drawDate })
            .forEach { d ->
                val main = d.mainNumbers.joinToString("-")
                val bonus = d.bonusNumbers.joinToString("-")
                val src = d.sourceName.replace(",", ";")
                val url = d.sourceUrl.replace(",", "%2C")
                sb.appendLine("${d.lotteryType.name},${d.drawDate},$main,$bonus,$src,$url,${d.verified}")
            }
        return sb.toString()
    }

    /**
     * Parses pasted or imported CSV or JSON text into validated DrawRecords.
     * Supports:
     * - JSON exported by this app or array of {drawDate/date, mainNumbers/numbers, bonusNumbers/stars/luckyNumber}
     * - CSV lines: `YYYY-MM-DD,1-2-3-4-5,6-7` or `YYYY-MM-DD,1,2,3,4,5,6,7` or `EUROMILLIONS,YYYY-MM-DD,1-2-3-4-5,6-7`
     * - Swiss date format `DD.MM.YYYY`
     */
    fun importDraws(
        rawText: String,
        defaultLottery: LotteryType,
        sourceName: String = "Benutzerimport (verifiziert)",
        allowHistorical: Boolean = false,
    ): ImportResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return ImportResult(emptyList(), 0, "Eingabe ist leer.")
        }
        val now = System.currentTimeMillis()
        val accepted = mutableListOf<DrawRecord>()
        var rejected = 0
        var metadataRejected = 0
        var rootSourceUrl: String? = null
        var rootDatasetName: String? = null

        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            var rootLottery = defaultLottery
            val array = runCatching {
                if (trimmed.startsWith("{")) {
                    val obj = JSONObject(trimmed)
                    val ds = obj.optString("dataset").takeIf { it.isNotBlank() }
                    if (ds != null) {
                        rootDatasetName = ds
                        rootLottery = parseLotteryType(ds, defaultLottery)
                    }
                    rootSourceUrl = obj.optString("source").takeIf { it.isNotBlank() }
                    metadataRejected = obj.optJSONObject("validation")?.optInt("rejected_records", 0) ?: 0
                    obj.optJSONArray("draws") ?: JSONArray().apply { put(obj) }
                } else {
                    JSONArray(trimmed)
                }
            }.getOrNull() ?: return ImportResult(emptyList(), 1, "Ungültiges JSON-Format.")

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i)
                if (obj == null) {
                    rejected++
                    continue
                }
                val typeStr = obj.optString("lotteryType", rootLottery.name)
                val type = parseLotteryType(typeStr, rootLottery)
                val date = normalizeDate(obj.optString("drawDate").ifBlank { obj.optString("date") })
                val mainArr = obj.optJSONArray("mainNumbers")
                    ?: obj.optJSONArray("main_numbers")
                    ?: obj.optJSONArray("numbers")
                val bonusArr = obj.optJSONArray("bonusNumbers")
                    ?: obj.optJSONArray("lucky_stars")
                    ?: obj.optJSONArray("stars")
                val main = if (mainArr != null) {
                    (0 until mainArr.length()).mapNotNull { mainArr.optString(it).toIntOrNull() }
                } else {
                    emptyList()
                }
                val bonus = when {
                    bonusArr != null -> (0 until bonusArr.length()).mapNotNull { bonusArr.optString(it).toIntOrNull() }
                    obj.has("complementary_number") && !obj.isNull("complementary_number") -> {
                        val c = obj.optInt("complementary_number", -1)
                        if (c > 0) listOf(c) else emptyList()
                    }
                    obj.has("luckyNumber") && !obj.isNull("luckyNumber") -> listOfNotNull(obj.optInt("luckyNumber", -1).takeIf { it > 0 })
                    obj.has("glueckszahl") && !obj.isNull("glueckszahl") -> listOfNotNull(obj.optInt("glueckszahl", -1).takeIf { it > 0 })
                    else -> emptyList()
                }
                if (date == null) {
                    rejected++
                    continue
                }
                val rec = DrawRecord(
                    id = "${if (type == LotteryType.EUROMILLIONS) "EM" else "SL"}_$date",
                    lotteryType = type,
                    drawDate = date,
                    mainNumbers = main.sorted(),
                    bonusNumbers = bonus.sorted(),
                    sourceName = obj.optString("sourceName").ifBlank { sourceName },
                    sourceUrl = obj.optString("sourceUrl").ifBlank { rootSourceUrl ?: type.officialUrl },
                    fetchedAtMillis = now,
                    verified = true,
                )
                val valid = if (allowHistorical) rec.isHistoricallyValid() else rec.isFormatValid()
                if (valid) accepted.add(rec) else rejected++
            }
        } else {
            val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
            lines.forEach { line ->
                if (line.startsWith("lotteryType", ignoreCase = true) || line.startsWith("DrawDate", ignoreCase = true) || line.startsWith("date", ignoreCase = true)) {
                    return@forEach
                }
                val parts = line.split(',', ';').map { it.trim().removeSurrounding("\"") }
                if (parts.size < 3) {
                    rejected++
                    return@forEach
                }
                val firstAsType = LotteryType.entries.firstOrNull { it.name.equals(parts[0], ignoreCase = true) }
                val type = firstAsType ?: defaultLottery
                val startIdx = if (firstAsType != null) 1 else 0
                val date = normalizeDate(parts.getOrNull(startIdx).orEmpty())
                if (date == null) {
                    rejected++
                    return@forEach
                }
                val rest = parts.drop(startIdx + 1)
                val (main, bonus) = if (rest.size >= 2 && (rest[0].contains("-") || rest[0].contains(" "))) {
                    val m = rest[0].split("-", " ").mapNotNull { it.trim().toIntOrNull() }.sorted()
                    val b = rest[1].split("-", " ").mapNotNull { it.trim().toIntOrNull() }.sorted()
                    m to b
                } else {
                    val nums = rest.mapNotNull { it.toIntOrNull() }
                    val m = nums.take(type.mainCount).sorted()
                    val b = nums.drop(type.mainCount).take(type.bonusCount).sorted()
                    m to b
                }
                val rec = DrawRecord(
                    id = "${if (type == LotteryType.EUROMILLIONS) "EM" else "SL"}_$date",
                    lotteryType = type,
                    drawDate = date,
                    mainNumbers = main,
                    bonusNumbers = bonus,
                    sourceName = rest.getOrNull(2)?.takeIf { !it.all { ch -> ch.isDigit() } } ?: sourceName,
                    sourceUrl = type.officialUrl,
                    fetchedAtMillis = now,
                    verified = true,
                )
                val valid = if (allowHistorical) rec.isHistoricallyValid() else rec.isFormatValid()
                if (valid) accepted.add(rec) else rejected++
            }
        }

        val deduped = accepted.distinctBy { "${it.lotteryType.name}_${it.drawDate}" }
        val summary = "${deduped.size} Ziehungen gültig importiert" + if (rejected > 0) " ($rejected abgelehnt)." else "."
        return ImportResult(
            validDraws = deduped,
            rejectedLines = rejected,
            summary = summary,
            metadataRejectedCount = metadataRejected,
            sourceUrl = rootSourceUrl,
            datasetName = rootDatasetName,
        )
    }

    private fun parseLotteryType(raw: String, fallback: LotteryType): LotteryType {
        val norm = raw.trim().uppercase(Locale.US)
        return when (norm) {
            "SWISS_LOTTO", "SWISSLOTTO", "SWISS LOTTO" -> LotteryType.SWISS_LOTTO
            "EUROMILLIONS", "EURO_MILLIONS", "EURO MILLIONS" -> LotteryType.EUROMILLIONS
            else -> LotteryType.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
        }
    }

    private fun normalizeDate(raw: String): String? {
        val t = raw.trim().take(12)
        if (Regex("""^\d{4}-\d{2}-\d{2}$""").matches(t)) return t
        val swissMatch = Regex("""^(\d{2})\.(\d{2})\.(\d{4})$""").matchEntire(t)
        if (swissMatch != null) {
            return "${swissMatch.groupValues[3]}-${swissMatch.groupValues[2]}-${swissMatch.groupValues[1]}"
        }
        val ukFormat = runCatching {
            val d = SimpleDateFormat("dd-MMM-yyyy", Locale.ENGLISH).parse(t) ?: return@runCatching null
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d)
        }.getOrNull()
        return ukFormat
    }

    private fun isoNow(): String {
        return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
    }
}
