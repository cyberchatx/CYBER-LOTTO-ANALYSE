package com.example.data.remote

import com.example.domain.model.DrawRecord
import com.example.domain.model.LotteryType
import com.example.domain.model.ResearchOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class OfficialDrawFetcher(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {

    private val userAgent = "Mozilla/5.0 (Android 15; Mobile) CyberLottoIntelligenceAI/1.0"

    suspend fun fetchLatestDraws(lotteryType: LotteryType): ResearchOutcome = withContext(Dispatchers.IO) {
        when (lotteryType) {
            LotteryType.EUROMILLIONS -> fetchEuroMillions()
            LotteryType.SWISS_LOTTO -> fetchSwissLotto()
        }
    }

    private fun fetchEuroMillions(): ResearchOutcome {
        val now = System.currentTimeMillis()
        val errors = mutableListOf<String>()

        // Source 1: Official UK National Lottery CSV feed
        val ukUrl = "https://www.national-lottery.co.uk/results/euromillions/draw-history/csv"
        try {
            val csv = httpGet(ukUrl)
            val parsed = parseUkNationalLotteryCsv(csv, ukUrl, now)
            if (parsed.isNotEmpty()) {
                return ResearchOutcome(
                    lotteryType = LotteryType.EUROMILLIONS,
                    fetchedDraws = parsed.take(100),
                    sourceName = "UK National Lottery (offizielles CSV)",
                    sourceUrl = ukUrl,
                    timestampMillis = now,
                    message = "${minOf(parsed.size, 100)} offizielle EuroMillions-Ziehungen verifiziert.",
                    succeeded = true,
                )
            }
            errors.add("UK CSV: keine gültigen Zeilen erkannt")
        } catch (e: Exception) {
            errors.add("UK CSV: ${e.message ?: "Fehler"}")
        }

        // Source 2: Pedro Mealha public structured JSON API
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val pedroDraws = mutableListOf<DrawRecord>()
        val pedroUrl = "https://euromillions.api.pedromealha.dev/v1/draws"
        try {
            for (year in listOf(currentYear, currentYear - 1, currentYear - 2)) {
                val url = "$pedroUrl?year=$year"
                val jsonBody = httpGet(url)
                pedroDraws.addAll(parsePedroMealhaJson(jsonBody, url, now))
                if (pedroDraws.distinctBy { it.drawDate }.size >= 100) break
            }
            val cleaned = pedroDraws.distinctBy { it.drawDate }.sortedByDescending { it.drawDate }.take(100)
            if (cleaned.isNotEmpty()) {
                return ResearchOutcome(
                    lotteryType = LotteryType.EUROMILLIONS,
                    fetchedDraws = cleaned,
                    sourceName = "EuroMillions JSON Archive (euromillions.api.pedromealha.dev)",
                    sourceUrl = pedroUrl,
                    timestampMillis = now,
                    message = "${cleaned.size} verifizierte EuroMillions-Ziehungen abgerufen.",
                    succeeded = true,
                )
            }
            errors.add("PedroMealha API: keine gültigen Datensätze")
        } catch (e: Exception) {
            errors.add("PedroMealha API: ${e.message ?: "Fehler"}")
        }

        // Source 3: Nuno F.C. Guerreiro JSON feed
        val nunoBase = "https://nunofcguerreiro.com/api-euromillions-json"
        try {
            val nunoDraws = mutableListOf<DrawRecord>()
            for (year in listOf(currentYear, currentYear - 1)) {
                val url = "$nunoBase?result=$year"
                val jsonBody = httpGet(url)
                nunoDraws.addAll(parseNunoJson(jsonBody, url, now))
                if (nunoDraws.distinctBy { it.drawDate }.size >= 100) break
            }
            val cleaned = nunoDraws.distinctBy { it.drawDate }.sortedByDescending { it.drawDate }.take(100)
            if (cleaned.isNotEmpty()) {
                return ResearchOutcome(
                    lotteryType = LotteryType.EUROMILLIONS,
                    fetchedDraws = cleaned,
                    sourceName = "EuroMillions JSON Feed (nunofcguerreiro.com)",
                    sourceUrl = nunoBase,
                    timestampMillis = now,
                    message = "${cleaned.size} verifizierte EuroMillions-Ziehungen abgerufen.",
                    succeeded = true,
                )
            }
            errors.add("Nuno API: keine gültigen Datensätze")
        } catch (e: Exception) {
            errors.add("Nuno API: ${e.message ?: "Fehler"}")
        }

        return ResearchOutcome(
            lotteryType = LotteryType.EUROMILLIONS,
            fetchedDraws = emptyList(),
            sourceName = "Keine Quelle erreichbar",
            sourceUrl = LotteryType.EUROMILLIONS.officialUrl,
            timestampMillis = now,
            message = "Online-Abruf fehlgeschlagen (${errors.joinToString(" · ")}). " +
                "Es wurden keine Ziehungszahlen erfunden. Nutze den CSV-/JSON-Import oder manuelle Eingabe.",
            succeeded = false,
        )
    }

    private fun fetchSwissLotto(): ResearchOutcome {
        val now = System.currentTimeMillis()
        val errors = mutableListOf<String>()

        val swissUrls = listOf(
            "https://www.swisslos.ch/de/swisslotto/einzeltipps/gewinnzahlen/gewinnzahlen.html",
            "https://www.swisslos.ch/en/swisslotto/information/winning-numbers/winning-numbers.html",
        )

        for (url in swissUrls) {
            try {
                val html = httpGet(url)
                val parsed = parseSwisslosHtml(html, url, now)
                if (parsed.isNotEmpty()) {
                    return ResearchOutcome(
                        lotteryType = LotteryType.SWISS_LOTTO,
                        fetchedDraws = parsed.take(100),
                        sourceName = "Swisslos (offizielle Website)",
                        sourceUrl = url,
                        timestampMillis = now,
                        message = "${parsed.size} offizielle Swiss-Lotto-Ziehung(en) von swisslos.ch verifiziert. " +
                            if (parsed.size < 100) "Swisslos liefert ohne öffentliche Archiv-API nur aktuelle Ziehungen — ergänze weitere über CSV-/JSON-Import." else "",
                        succeeded = true,
                    )
                }
                errors.add("${url.substringAfter("swisslos.ch/")}: Zahlenstruktur nicht erkannt (dynamisch gerendert)")
            } catch (e: Exception) {
                errors.add("swisslos.ch: ${e.message ?: "Fehler"}")
            }
        }

        return ResearchOutcome(
            lotteryType = LotteryType.SWISS_LOTTO,
            fetchedDraws = emptyList(),
            sourceName = "swisslos.ch (keine öffentliche JSON-API)",
            sourceUrl = LotteryType.SWISS_LOTTO.officialUrl,
            timestampMillis = now,
            message = "Swisslos stellt keine offizielle JSON-Archiv-API bereit (${errors.joinToString(" · ")}). " +
                "Es wurden keine Zahlen erfunden. Du kannst offizielle Swiss-Lotto-Ziehungen direkt per CSV/JSON importieren oder einzeln erfassen.",
            succeeded = false,
        )
    }

    private fun httpGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json,text/csv,text/html;q=0.9,*/*;q=0.8")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code}")
            }
            return response.body?.string().orEmpty()
        }
    }

    private fun parseUkNationalLotteryCsv(csv: String, sourceUrl: String, now: Long): List<DrawRecord> {
        val dateParser = SimpleDateFormat("dd-MMM-yyyy", Locale.ENGLISH)
        val isoFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val out = mutableListOf<DrawRecord>()

        csv.lineSequence()
            .drop(1)
            .forEach { rawLine ->
                val cols = rawLine.split(',').map { it.trim().removeSurrounding("\"") }
                if (cols.size >= 8) {
                    val isoDate = runCatching {
                        val parsedDate = dateParser.parse(cols[0]) ?: return@runCatching null
                        isoFormatter.format(parsedDate)
                    }.getOrNull() ?: return@forEach

                    val main = (1..5).mapNotNull { cols[it].toIntOrNull() }.sorted()
                    val stars = (6..7).mapNotNull { cols[it].toIntOrNull() }.sorted()
                    val record = DrawRecord(
                        id = "EM_$isoDate",
                        lotteryType = LotteryType.EUROMILLIONS,
                        drawDate = isoDate,
                        mainNumbers = main,
                        bonusNumbers = stars,
                        sourceName = "UK National Lottery",
                        sourceUrl = sourceUrl,
                        fetchedAtMillis = now,
                        verified = true,
                    )
                    if (record.isFormatValid()) out.add(record)
                }
            }
        return out.distinctBy { it.drawDate }.sortedByDescending { it.drawDate }
    }

    private fun parsePedroMealhaJson(jsonBody: String, sourceUrl: String, now: Long): List<DrawRecord> {
        val array = JSONArray(jsonBody)
        val out = mutableListOf<DrawRecord>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val dateRaw = obj.optString("date").take(10)
            val numbersArr = obj.optJSONArray("numbers") ?: continue
            val starsArr = obj.optJSONArray("stars") ?: continue

            val main = (0 until numbersArr.length()).mapNotNull { idx ->
                numbersArr.optString(idx).toIntOrNull() ?: numbersArr.optInt(idx, -1).takeIf { it > 0 }
            }.sorted()
            val stars = (0 until starsArr.length()).mapNotNull { idx ->
                starsArr.optString(idx).toIntOrNull() ?: starsArr.optInt(idx, -1).takeIf { it > 0 }
            }.sorted()

            val record = DrawRecord(
                id = "EM_$dateRaw",
                lotteryType = LotteryType.EUROMILLIONS,
                drawDate = dateRaw,
                mainNumbers = main,
                bonusNumbers = stars,
                sourceName = "PedroMealha EuroMillions API",
                sourceUrl = sourceUrl,
                fetchedAtMillis = now,
                verified = true,
            )
            if (record.isFormatValid()) out.add(record)
        }
        return out
    }

    private fun parseNunoJson(jsonBody: String, sourceUrl: String, now: Long): List<DrawRecord> {
        val root = JSONObject(jsonBody)
        val drawns = root.optJSONArray("drawns") ?: return emptyList()
        val out = mutableListOf<DrawRecord>()
        for (i in 0 until drawns.length()) {
            val obj = drawns.optJSONObject(i) ?: continue
            val dateRaw = obj.optString("date").take(10)
            val numbersStr = obj.optString("numbers")
            val starsStr = obj.optString("stars")
            val main = numbersStr.split(" ", ",").mapNotNull { it.trim().toIntOrNull() }.sorted()
            val stars = starsStr.split(" ", ",").mapNotNull { it.trim().toIntOrNull() }.sorted()
            val record = DrawRecord(
                id = "EM_$dateRaw",
                lotteryType = LotteryType.EUROMILLIONS,
                drawDate = dateRaw,
                mainNumbers = main,
                bonusNumbers = stars,
                sourceName = "Nuno Guerreiro EuroMillions API",
                sourceUrl = sourceUrl,
                fetchedAtMillis = now,
                verified = true,
            )
            if (record.isFormatValid()) out.add(record)
        }
        return out
    }

    /**
     * Best-effort parser for official Swisslos HTML pages (looks for Swiss date + 6 main + 1 Glückszahl).
     * Never guesses or fills missing numbers.
     */
    private fun parseSwisslosHtml(html: String, sourceUrl: String, now: Long): List<DrawRecord> {
        val results = mutableListOf<DrawRecord>()
        val cleanText = html.replace(Regex("<script[^>]*>.*?</script>", RegexOption.DOT_MATCHES_ALL), " ")
            .replace(Regex("<style[^>]*>.*?</style>", RegexOption.DOT_MATCHES_ALL), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")

        // Swiss format: e.g. 24.12.2026 followed nearby by 6 numbers 1..42 and lucky number 1..6
        val dateRegex = Regex("""(\d{2})\.(\d{2})\.(\d{4})""")
        val numberRegex = Regex("""\b([1-9]|[1-3]\d|4[0-2])\b""")

        // Prefer structured HTML attribute / class clues if present
        val jsonHintRegex = Regex(""""(?:numbers|winningNumbers)"\s*:\s*\[([0-9,\s]+)\].{0,180}?"(?:luckyNumber|glueckszahl|bonus)"\s*:\s*(\d)""")
        val isoDateInHtml = Regex("""(\d{4}-\d{2}-\d{2})""").find(html)?.value

        jsonHintRegex.findAll(html).forEach { match ->
            val main = match.groupValues[1].split(',').mapNotNull { it.trim().toIntOrNull() }.sorted()
            val lucky = match.groupValues[2].toIntOrNull()?.let { listOf(it) } ?: emptyList()
            val d = isoDateInHtml ?: return@forEach
            val rec = DrawRecord(
                id = "SL_$d",
                lotteryType = LotteryType.SWISS_LOTTO,
                drawDate = d,
                mainNumbers = main,
                bonusNumbers = lucky,
                sourceName = "swisslos.ch",
                sourceUrl = sourceUrl,
                fetchedAtMillis = now,
                verified = true,
            )
            if (rec.isFormatValid()) results.add(rec)
        }

        if (results.isEmpty()) {
            // Check explicit Swisslos list-ball HTML pattern if embedded statically
            val ballSection = Regex("""transform-result-list.{0,1200}""", RegexOption.DOT_MATCHES_ALL).find(html)?.value
            if (ballSection != null) {
                val dateMatch = dateRegex.find(cleanText)
                if (dateMatch != null) {
                    val iso = "${dateMatch.groupValues[3]}-${dateMatch.groupValues[2]}-${dateMatch.groupValues[1]}"
                    val sectionText = ballSection.replace(Regex("<[^>]+>"), " ")
                    val nums = numberRegex.findAll(sectionText).map { it.value.toInt() }.toList()
                    if (nums.size >= 7) {
                        val rec = DrawRecord(
                            id = "SL_$iso",
                            lotteryType = LotteryType.SWISS_LOTTO,
                            drawDate = iso,
                            mainNumbers = nums.take(6).sorted(),
                            bonusNumbers = listOf(nums[6]),
                            sourceName = "swisslos.ch",
                            sourceUrl = sourceUrl,
                            fetchedAtMillis = now,
                            verified = true,
                        )
                        if (rec.isFormatValid()) results.add(rec)
                    }
                }
            }
        }
        return results.distinctBy { it.drawDate }.sortedByDescending { it.drawDate }
    }
}
