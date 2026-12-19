package com.zulvaza.sellercenter.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.min

data class CnicMatchValidationResult(
    val isMatch: Boolean,
    val mismatches: List<String> = emptyList()
)

data class ExtractedCnicDetails(
    val fullName: String = "",
    val cnicDigits: String = "",
    val dateOfBirth: String = "",
    val issueDate: String = "",
    val expiryDate: String = "",
    val gender: String = "male",
    val address: String = ""
)

object CnicMatchValidator {

    private val FRONT_KEYWORDS = setOf(
        "PAKISTAN", "ISLAMIC", "REPUBLIC", "NATIONAL", "IDENTITY", "CARD",
        "NAME", "FATHER", "HUSBAND", "GENDER", "COUNTRY", "STAY", "BIRTH",
        "DATE", "ISSUE", "EXPIRY", "NICOP", "NADRA"
    )

    private val URDU_FRONT_KEYWORDS = setOf(
        "پاکستان", "اسلامی", "جمہوریہ", "قومی", "شناختی", "کارڈ", "نام",
        "ولدیت", "والد", "شوہر", "جنس", "تاریخ", "پیدائش", "اجراء",
        "تنسیخ", "میعاد", "نمبر"
    )

    private val BACK_KEYWORDS = setOf(
        "REGISTRAR", "GENERAL", "PAKISTAN", "CURRENT", "PERMANENT",
        "ADDRESS", "SIGNATURE", "HOLDER", "IDENTITY", "CARD", "GOVT",
        "ISSUING", "AUTHORITY", "NADRA", "LOST", "POST"
    )

    private val URDU_BACK_KEYWORDS = setOf(
        "پتہ", "موجودہ", "مستقل", "رجسٹرار", "جنرل", "دستخط", "حامل",
        "ضلع", "تحصیل", "ڈاکخانہ", "گمشدہ"
    )

    private val NON_NAME_WORDS = setOf(
        "PAKISTAN", "ISLAMIC", "REPUBLIC", "NATIONAL", "IDENTITY", "CARD",
        "NAME", "FATHER", "HUSBAND", "GENDER", "COUNTRY", "STAY", "BIRTH",
        "DATE", "ISSUE", "EXPIRY", "NICOP", "NADRA", "GOVT", "HOLDER",
        "SIGNATURE", "REGISTRAR", "GENERAL", "NUMBER", "MALE", "FEMALE",
        "PAK", "OF", "THE", "LIFETIME"
    )

    private val URDU_NON_NAME_WORDS = setOf(
        "پاکستان", "اسلامی", "جمہوریہ", "قومی", "شناختی", "کارڈ",
        "نام", "پورا", "ولدیت", "والد", "کا", "شوہر", "سرپرست",
        "جنس", "مرد", "عورت", "خاتون", "مذکر", "مونث", "مؤنث",
        "ملک", "قیام", "تاریخ", "پیدائش", "اجراء", "تنسیخ", "میعاد",
        "تاحیات", "نمبر", "پتہ", "موجودہ", "مستقل", "دستخط",
        "رجسٹرار", "جنرل", "حکومت", "کی"
    )

    private val URDU_CHAR_REGEX = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\uFB50-\\uFDFF\\uFE70-\\uFEFF]")
    private val BIDI_CONTROL_REGEX = Regex("[\\u200E\\u200F\\u202A-\\u202E\\u061C]")
    private val CNIC_REGEX = Regex("\\b(\\d{5})[-\\s._·]?(\\d{7})[-\\s._·]?(\\d)\\b")
    private val CNIC_FUZZY_REGEX = Regex("(?<![A-Za-z0-9])([0-9OoQqDlI|SsBbZzGg]{5})[-\\s._·]([0-9OoQqDlI|SsBbZzGg]{7})[-\\s._·]([0-9OoQqDlI|SsBbZzGg])(?![A-Za-z0-9])")
    private val DATE_DMY_REGEX = Regex("\\b(\\d{1,2})\\s*[./\\-\\\\,;_·]\\s*(\\d{1,2})\\s*[./\\-\\\\,;_·]\\s*(\\d{4})\\b")
    private val DATE_YMD_REGEX = Regex("\\b(\\d{4})\\s*[./\\-\\\\,;_·]\\s*(\\d{1,2})\\s*[./\\-\\\\,;_·]\\s*(\\d{1,2})\\b")

    fun normalizeUrduDigits(raw: String): String {
        if (raw.isEmpty()) return raw
        val cleaned = raw.replace(BIDI_CONTROL_REGEX, "")
        val sb = StringBuilder(cleaned.length)
        for (ch in cleaned) {
            when (ch) {
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
                '\u06D4', '\u066B', '\u066C' -> sb.append('.')
                '\u060D' -> sb.append('/')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun repairOcrDigits(token: String): String {
        val sb = StringBuilder(token.length)
        for (ch in token) {
            when (ch) {
                'O', 'o', 'Q', 'D' -> sb.append('0')
                'I', 'l', '|' -> sb.append('1')
                'S', 's' -> sb.append('5')
                'B' -> sb.append('8')
                'Z', 'z' -> sb.append('2')
                'G' -> sb.append('6')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun containsUrduScript(raw: String): Boolean = URDU_CHAR_REGEX.containsMatchIn(raw)

    fun extractCnicDigits(rawText: String): String? {
        val cleaned = normalizeUrduDigits(rawText)
            .replace('O', '0')
            .replace('o', '0')
        val directMatch = CNIC_REGEX.find(cleaned)
        if (directMatch != null) {
            val candidate = directMatch.groupValues[1] + directMatch.groupValues[2] + directMatch.groupValues[3]
            if (isValidPakistaniCnicNumber(candidate)) return candidate
        }
        CNIC_FUZZY_REGEX.findAll(normalizeUrduDigits(rawText)).forEach { m ->
            val repaired = repairOcrDigits(m.groupValues[1] + m.groupValues[2] + m.groupValues[3])
            if (isValidPakistaniCnicNumber(repaired)) return repaired
        }
        val compact = Regex("\\b\\d{13}\\b").find(cleaned.replace("-", "").replace(" ", "").replace(".", ""))
        return compact?.value?.takeIf { isValidPakistaniCnicNumber(it) } ?: compact?.value
    }

    fun isValidPakistaniCnicNumber(rawInput: String): Boolean {
        val digits = normalizeUrduDigits(rawInput).filter { it.isDigit() }
        if (digits.length != 13) return false
        if (digits.first() !in '1'..'9') return false
        if (digits.toSet().size <= 1) return false
        return true
    }

    private val ISO_DATE_EXACT_REGEX = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")

    /**
     * Exact calendar-date age verification: returns true only when [dobIso] (YYYY-MM-DD) is a valid
     * calendar date and at least 18 full calendar years have elapsed on [todayIso] (or device today).
     */
    fun isAtLeast18YearsOld(dobIso: String, todayIso: String? = null): Boolean {
        val dobParts = parseStrictIsoYmd(dobIso.trim()) ?: return false
        val todayParts = if (!todayIso.isNullOrBlank()) {
            parseStrictIsoYmd(todayIso.trim()) ?: return false
        } else {
            val cal = Calendar.getInstance()
            Triple(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        val (dobYear, dobMonth, dobDay) = dobParts
        val (todayYear, todayMonth, todayDay) = todayParts
        if (dobYear > todayYear) return false

        val yearDiff = todayYear - dobYear
        return when {
            yearDiff > 18 -> true
            yearDiff < 18 -> false
            todayMonth > dobMonth -> true
            todayMonth < dobMonth -> false
            else -> todayDay >= dobDay
        }
    }

    private fun parseStrictIsoYmd(raw: String): Triple<Int, Int, Int>? {
        val match = ISO_DATE_EXACT_REGEX.matchEntire(raw) ?: return null
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val parsed = runCatching { sdf.parse(raw) }.getOrNull() ?: return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { time = parsed }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val rawY = match.groupValues[1].toIntOrNull() ?: return null
        val rawM = match.groupValues[2].toIntOrNull() ?: return null
        val rawD = match.groupValues[3].toIntOrNull() ?: return null
        if (y != rawY || m != rawM || d != rawD) return null
        return Triple(y, m, d)
    }

    fun extractAllCnicDigits(rawText: String): List<String> {
        val normalized = normalizeUrduDigits(rawText)
        val cleaned = normalized
            .replace('O', '0')
            .replace('o', '0')
        val formatted = CNIC_REGEX.findAll(cleaned)
            .map { it.groupValues[1] + it.groupValues[2] + it.groupValues[3] }
            .toMutableList()
        CNIC_FUZZY_REGEX.findAll(normalized).forEach { m ->
            val repaired = repairOcrDigits(m.groupValues[1] + m.groupValues[2] + m.groupValues[3])
            if (isValidPakistaniCnicNumber(repaired)) formatted += repaired
        }
        Regex("\\b\\d{13}\\b").findAll(cleaned.replace("-", "").replace(" ", "").replace(".", "")).forEach { m ->
            formatted += m.value
        }
        return formatted.distinct()
    }

    fun extractIsoDates(rawText: String): List<String> {
        val normalized = repairOcrDatesInText(normalizeUrduDigits(rawText))
        val found = linkedSetOf<String>()
        DATE_DMY_REGEX.findAll(normalized).forEach { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return@forEach
            val month = m.groupValues[2].toIntOrNull() ?: return@forEach
            val year = m.groupValues[3].toIntOrNull() ?: return@forEach
            if (day in 1..31 && month in 1..12 && year in 1920..2099) {
                found += String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
            }
        }
        DATE_YMD_REGEX.findAll(normalized).forEach { m ->
            val year = m.groupValues[1].toIntOrNull() ?: return@forEach
            val month = m.groupValues[2].toIntOrNull() ?: return@forEach
            val day = m.groupValues[3].toIntOrNull() ?: return@forEach
            if (day in 1..31 && month in 1..12 && year in 1920..2099) {
                found += String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
            }
        }
        return found.toList()
    }

    private fun repairOcrDatesInText(raw: String): String {
        return raw.replace(
            Regex("\\b([0-9OoIl|]{1,4})\\s*([./\\-\\\\,;_·])\\s*([0-9OoIl|]{1,2})\\s*([./\\-\\\\,;_·])\\s*([0-9OoIl|]{2,4})\\b")
        ) { m ->
            val p1 = repairOcrDigits(m.groupValues[1])
            val p2 = repairOcrDigits(m.groupValues[3])
            val p3 = repairOcrDigits(m.groupValues[5])
            "$p1.${p2}.$p3"
        }
    }

    fun extractCnicDetails(frontText: String, backText: String): ExtractedCnicDetails {
        val combined = listOf(frontText, backText).filter { it.isNotBlank() }.joinToString("\n")
        val cnicDigits = extractCnicDigits(combined).orEmpty()

        val primaryDateSource = frontText.ifBlank { combined }
        val labeledDates = extractLabeledDates(primaryDateSource)
        val sortedDates = extractIsoDates(primaryDateSource).distinct().sorted()

        var dob = labeledDates.dob
        var issueDate = labeledDates.issueDate
        var expiryDate = labeledDates.expiryDate

        val remaining = sortedDates.filter { it != dob && it != issueDate && it != expiryDate }
        if (dob.isBlank() || issueDate.isBlank() || expiryDate.isBlank()) {
            when {
                sortedDates.size >= 3 -> {
                    if (dob.isBlank()) dob = sortedDates.first()
                    if (issueDate.isBlank()) {
                        issueDate = sortedDates.firstOrNull { it != dob && it != expiryDate } ?: sortedDates[1]
                    }
                    if (expiryDate.isBlank()) {
                        expiryDate = sortedDates.lastOrNull { it != dob && it != issueDate } ?: sortedDates.last()
                    }
                }
                remaining.size == 2 -> {
                    val firstYear = remaining[0].take(4).toIntOrNull() ?: 2000
                    if (dob.isBlank() && firstYear <= 2008) {
                        dob = remaining[0]
                        if (issueDate.isBlank()) issueDate = remaining[1]
                    } else {
                        if (issueDate.isBlank()) issueDate = remaining[0]
                        if (expiryDate.isBlank()) expiryDate = remaining[1]
                    }
                }
                remaining.size == 1 -> {
                    val yr = remaining[0].take(4).toIntOrNull() ?: 2000
                    if (dob.isBlank() && yr <= 2008) {
                        dob = remaining[0]
                    } else if (issueDate.isBlank()) {
                        issueDate = remaining[0]
                    } else if (expiryDate.isBlank()) {
                        expiryDate = remaining[0]
                    }
                }
            }
        }

        val gender = detectGenderFromOcr(combined, cnicDigits)
        val fullName = extractNameFromOcr(frontText.ifBlank { combined })
        val address = extractAddressFromOcr(backText.ifBlank { combined })

        return ExtractedCnicDetails(
            fullName = fullName,
            cnicDigits = cnicDigits,
            dateOfBirth = dob,
            issueDate = issueDate,
            expiryDate = expiryDate,
            gender = gender,
            address = address
        )
    }

    private fun extractAddressFromOcr(rawBackText: String): String {
        if (rawBackText.isBlank()) return ""
        val lines = rawBackText.lines()
            .map { it.replace(BIDI_CONTROL_REGEX, "").trim() }
            .filter { it.isNotBlank() }

        for (i in lines.indices) {
            val line = lines[i]
            val upper = line.uppercase(Locale.US)
            val isAddressHeader = upper.contains("CURRENT ADDRESS") ||
                upper.contains("PERMANENT ADDRESS") ||
                (upper.contains("ADDRESS") && !upper.contains("REGISTRAR")) ||
                line.contains("موجودہ پتہ") ||
                line.contains("مستقل پتہ") ||
                line.startsWith("پتہ")
            if (isAddressHeader) {
                val inline = line.substringAfter(':', "").trim()
                val collected = mutableListOf<String>()
                if (inline.length >= 4) collected += inline
                for (offset in 1..2) {
                    val next = lines.getOrNull(i + offset).orEmpty()
                    val nextUpper = next.uppercase(Locale.US)
                    if (next.isBlank()) continue
                    if (nextUpper.contains("PERMANENT") ||
                        nextUpper.contains("REGISTRAR") ||
                        nextUpper.contains("SIGNATURE") ||
                        nextUpper.contains("LOST") ||
                        nextUpper.contains("HOLDER") ||
                        next.contains("رجسٹرار") ||
                        next.contains("دستخط") ||
                        next.contains("مستقل پتہ") ||
                        extractCnicDigits(next) != null
                    ) {
                        break
                    }
                    collected += next
                }
                val joined = collected.joinToString(", ")
                    .replace(Regex("\\s{2,}"), " ")
                    .trim(' ', ',', '-', ':')
                if (joined.length >= 6) return joined.take(180)
            }
        }
        return ""
    }

    private data class LabeledCnicDates(
        val dob: String = "",
        val issueDate: String = "",
        val expiryDate: String = ""
    )

    private fun extractLabeledDates(rawText: String): LabeledCnicDates {
        val lines = normalizeUrduDigits(rawText)
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        var dob = ""
        var issueDate = ""
        var expiryDate = ""

        for (i in lines.indices) {
            val line = lines[i]
            val upper = line.uppercase(Locale.US)
            val dateInSameOrNext = extractIsoDates(line).firstOrNull()
                ?: lines.getOrNull(i + 1)?.let { nextLine ->
                    extractIsoDates(nextLine).firstOrNull()
                }
                ?: ""

            if (dateInSameOrNext.isBlank()) continue

            when {
                dob.isBlank() && (
                    upper.contains("BIRTH") ||
                        upper.contains("D.O.B") ||
                        Regex("\\bDOB\\b").containsMatchIn(upper) ||
                        line.contains("پیدائش")
                    ) -> {
                    dob = dateInSameOrNext
                }
                issueDate.isBlank() && (
                    upper.contains("ISSUE") ||
                        upper.contains("ISSUED") ||
                        upper.contains("D.O.I") ||
                        Regex("\\bDOI\\b").containsMatchIn(upper) ||
                        line.contains("اجراء") ||
                        line.contains("اجرا")
                    ) -> {
                    issueDate = dateInSameOrNext
                }
                expiryDate.isBlank() && (
                    upper.contains("EXPIRY") ||
                        upper.contains("EXPIRE") ||
                        upper.contains("D.O.E") ||
                        Regex("\\b(DOE|EXP|VALID\\s+UNTIL)\\b").containsMatchIn(upper) ||
                        line.contains("تنسیخ") ||
                        line.contains("میعاد")
                    ) -> {
                    expiryDate = dateInSameOrNext
                }
            }
        }
        return LabeledCnicDates(dob = dob, issueDate = issueDate, expiryDate = expiryDate)
    }

    private fun detectGenderFromOcr(rawText: String, cnicDigits: String): String {
        val upper = rawText.uppercase(Locale.US)
        return when {
            Regex("\\bFEMALE\\b").containsMatchIn(upper) ||
                Regex("GENDER\\s*[:\\-]?\\s*F\\b").containsMatchIn(upper) ||
                upper.contains("W/O") ||
                upper.contains("D/O") ||
                rawText.contains("عورت") ||
                rawText.contains("خاتون") ||
                rawText.contains("مونث") ||
                rawText.contains("مؤنث") ||
                rawText.contains("زوجہ") ||
                rawText.contains("بنت") -> "female"
            Regex("\\bMALE\\b").containsMatchIn(upper) ||
                Regex("GENDER\\s*[:\\-]?\\s*M\\b").containsMatchIn(upper) ||
                upper.contains("S/O") ||
                rawText.contains("مرد") ||
                rawText.contains("مذکر") ||
                Regex("(^|\\s)ولد(\\s|$)").containsMatchIn(rawText) -> "male"
            cnicDigits.length == 13 -> {
                val lastDigit = cnicDigits.last().digitToIntOrNull()
                if (lastDigit != null && lastDigit % 2 == 0) "female" else "male"
            }
            else -> "male"
        }
    }

    private fun extractNameFromOcr(frontText: String): String {
        val lines = frontText.lines()
            .map { it.replace(BIDI_CONTROL_REGEX, "").trim() }
            .filter { it.isNotBlank() }

        var urduFallbackName = ""

        // Pass 1: Explicit English "Name" label (prefers Latin name on bilingual cards)
        for (i in lines.indices) {
            val line = lines[i]
            val upper = line.uppercase(Locale.US)
            val isEnglishNameHeader = Regex("^[NH][A4R][MNB][E3]\\b.*").matches(upper) &&
                !upper.contains("FATHER") &&
                !upper.contains("HUSBAND")
            if (isEnglishNameHeader) {
                val inline = line.substringAfter(':', "").trim()
                if (inline.length >= 3 && isLikelyLatinPersonName(inline)) {
                    return formatDisplayName(inline)
                }
                val afterWord = line.replace(Regex("(?i)^[NH][A4R][MNB][E3]\\b[:\\s-]*"), "").trim()
                if (afterWord.length >= 3 && isLikelyLatinPersonName(afterWord)) {
                    return formatDisplayName(afterWord)
                }
                for (offset in 1..2) {
                    val candidate = lines.getOrNull(i + offset).orEmpty()
                    val candUpper = candidate.uppercase(Locale.US)
                    if (candUpper.contains("FATHER") || candUpper.contains("HUSBAND")) break
                    if (isLikelyLatinPersonName(candidate)) {
                        return formatDisplayName(candidate)
                    }
                    if (urduFallbackName.isBlank() && isLikelyUrduPersonName(candidate)) {
                        urduFallbackName = formatDisplayName(candidate)
                    }
                }
            }
        }

        // Pass 2: Explicit Urdu "نام" label
        for (i in lines.indices) {
            val line = lines[i]
            val isUrduFatherOrHusband = line.contains("والد") ||
                line.contains("ولدیت") ||
                line.contains("شوہر") ||
                line.contains("سرپرست")
            val isUrduNameHeader = (line == "نام" ||
                line.startsWith("نام:") ||
                line.startsWith("نام :") ||
                line.startsWith("نام ") ||
                line.startsWith("پورا نام")) && !isUrduFatherOrHusband
            if (isUrduNameHeader) {
                val inlineColon = line.substringAfter(':', "").trim()
                val afterLabel = if (inlineColon.isNotBlank()) {
                    inlineColon
                } else {
                    line.removePrefix("پورا نام").removePrefix("نام").trim()
                }
                if (afterLabel.length >= 2 && isLikelyAnyPersonName(afterLabel)) {
                    val formatted = formatDisplayName(afterLabel)
                    if (!containsUrduScript(formatted)) return formatted
                    if (urduFallbackName.isBlank()) urduFallbackName = formatted
                }
                for (offset in 1..2) {
                    val candidate = lines.getOrNull(i + offset).orEmpty()
                    if (candidate.contains("والد") || candidate.contains("ولدیت") || candidate.contains("شوہر")) break
                    if (isLikelyLatinPersonName(candidate)) {
                        return formatDisplayName(candidate)
                    }
                    if (urduFallbackName.isBlank() && isLikelyUrduPersonName(candidate)) {
                        urduFallbackName = formatDisplayName(candidate)
                    }
                }
            }
        }

        // Pass 3: Fallback Latin name heuristic when label is missing
        for (i in lines.indices) {
            val line = lines[i]
            val upper = line.uppercase(Locale.US)
            if (upper.contains("FATHER") || upper.contains("HUSBAND")) break
            if (isLikelyLatinPersonName(line)) {
                val words = line.uppercase(Locale.US)
                    .split(Regex("[^A-Z]+"))
                    .filter { it.length >= 2 }
                if (words.size in 2..4 && words.all { it !in NON_NAME_WORDS }) {
                    return formatDisplayName(line)
                }
            }
        }

        // Pass 4: Fallback Urdu name heuristic when label was missed
        if (urduFallbackName.isBlank()) {
            for (line in lines) {
                if (line.contains("والد") || line.contains("ولدیت") || line.contains("شوہر")) break
                if (isLikelyUrduPersonName(line)) {
                    val words = extractUrduWords(line)
                    if (words.size in 2..4 && words.all { it !in URDU_NON_NAME_WORDS }) {
                        return formatDisplayName(line)
                    }
                }
            }
        }

        return urduFallbackName
    }

    private fun isLikelyAnyPersonName(candidate: String): Boolean {
        return isLikelyLatinPersonName(candidate) || isLikelyUrduPersonName(candidate)
    }

    private fun isLikelyLatinPersonName(candidate: String): Boolean {
        if (normalizeUrduDigits(candidate).any { it.isDigit() }) return false
        val words = candidate.uppercase(Locale.US)
            .split(Regex("[^A-Z]+"))
            .filter { it.length >= 2 }
        if (words.isEmpty() || words.size > 5) return false
        return words.any { it !in NON_NAME_WORDS }
    }

    private fun isLikelyUrduPersonName(candidate: String): Boolean {
        if (!containsUrduScript(candidate)) return false
        if (normalizeUrduDigits(candidate).any { it.isDigit() }) return false
        val words = extractUrduWords(candidate)
        if (words.isEmpty() || words.size > 5) return false
        return words.any { it !in URDU_NON_NAME_WORDS }
    }

    private fun extractUrduWords(raw: String): List<String> {
        return raw.split(Regex("\\s+"))
            .map { token ->
                token.filter { ch ->
                    ch in '\u0600'..'\u06FF' ||
                        ch in '\u0750'..'\u077F' ||
                        ch in '\uFB50'..'\uFDFF' ||
                        ch in '\uFE70'..'\uFEFF'
                }
            }
            .filter { it.length >= 2 }
    }

    private fun formatDisplayName(raw: String): String {
        val cleanedLatin = raw.replace(Regex("[^A-Za-z\\s.-]"), "")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        if (cleanedLatin.isNotEmpty() && cleanedLatin.joinToString("").length >= 2) {
            return cleanedLatin.joinToString(" ") { word ->
                word.lowercase(Locale.US).replaceFirstChar { c ->
                    if (c.isLowerCase()) c.titlecase(Locale.US) else c.toString()
                }
            }
        }
        return extractUrduWords(raw).joinToString(" ")
    }

    fun isPlausibleCnicFrame(
        sideLabel: String,
        rawText: String,
        lineCount: Int
    ): Boolean {
        val upper = rawText.uppercase(Locale.US)
        val tokens = upper.split(Regex("[^A-Z0-9]+")).filter { it.length >= 3 }.toSet()
        val urduTokens = extractUrduWords(rawText).toSet()
        val hasCnicNumber = extractCnicDigits(rawText) != null
        val dates = extractIsoDates(rawText)

        return if (sideLabel.equals("Front", ignoreCase = true)) {
            val frontMatches = tokens.count { it in FRONT_KEYWORDS } + urduTokens.count { it in URDU_FRONT_KEYWORDS }
            lineCount >= 2 && (hasCnicNumber || frontMatches >= 2 || (frontMatches >= 1 && dates.isNotEmpty()))
        } else {
            val backMatches = tokens.count { it in BACK_KEYWORDS } + urduTokens.count { it in URDU_BACK_KEYWORDS }
            lineCount >= 2 && (hasCnicNumber || backMatches >= 1 || dates.isNotEmpty())
        }
    }

    /**
     * Returns true when OCR strongly indicates the user is holding up the opposite side of the CNIC
     * (e.g., Back side shown during Front scan or Front side shown during Back scan).
     */
    fun isWrongCnicSide(expectedSide: String, rawText: String, hasFaceDetected: Boolean): Boolean {
        val upper = rawText.uppercase(Locale.US)
        val tokens = upper.split(Regex("[^A-Z0-9]+")).filter { it.length >= 3 }.toSet()
        val urduTokens = extractUrduWords(rawText).toSet()
        return if (expectedSide.equals("Front", ignoreCase = true)) {
            val hasBackCues = tokens.contains("REGISTRAR") ||
                tokens.contains("ADDRESS") ||
                tokens.contains("CURRENT") ||
                tokens.contains("PERMANENT") ||
                urduTokens.contains("پتہ") ||
                urduTokens.contains("موجودہ") ||
                urduTokens.contains("مستقل") ||
                urduTokens.contains("رجسٹرار")
            val hasFrontIdentityCues = tokens.contains("NAME") ||
                tokens.contains("FATHER") ||
                tokens.contains("HUSBAND") ||
                tokens.contains("BIRTH") ||
                urduTokens.contains("نام") ||
                urduTokens.contains("پیدائش") ||
                urduTokens.contains("ولدیت")
            hasBackCues && !hasFrontIdentityCues && !hasFaceDetected
        } else {
            val hasFrontCues = (tokens.contains("FATHER") ||
                tokens.contains("HUSBAND") ||
                tokens.contains("BIRTH") ||
                urduTokens.contains("پیدائش") ||
                urduTokens.contains("ولدیت")) &&
                hasFaceDetected
            val hasBackCues = tokens.contains("ADDRESS") ||
                tokens.contains("REGISTRAR") ||
                tokens.contains("CURRENT") ||
                tokens.contains("PERMANENT") ||
                urduTokens.contains("پتہ") ||
                urduTokens.contains("موجودہ") ||
                urduTokens.contains("مستقل")
            hasFrontCues && !hasBackCues
        }
    }

    fun validateAgainstEnteredDetails(
        fullName: String,
        cnicDigits: String,
        issueDateIso: String,
        expiryDateIso: String,
        frontText: String?,
        backText: String?
    ): CnicMatchValidationResult {
        val mismatches = mutableListOf<String>()
        val combinedText = listOfNotNull(frontText, backText)
            .joinToString("\n")
            .trim()

        if (combinedText.isBlank()) {
            return CnicMatchValidationResult(isMatch = true)
        }

        val detectedCnics = extractAllCnicDigits(combinedText)
        val normalizedInputCnic = Formatters.sanitizeCnicDigits(cnicDigits)
        if (detectedCnics.isNotEmpty() && normalizedInputCnic.length == 13 && normalizedInputCnic !in detectedCnics) {
            val firstDetected = Formatters.formatCnicDisplay(detectedCnics.first())
            mismatches += "CNIC Number does not match the scanned CNIC card ($firstDetected). Check digits or re-scan."
        }

        val frontSource = frontText ?: combinedText
        val frontUpper = frontSource.uppercase(Locale.US)
        val alphaCharCount = frontUpper.count { it in 'A'..'Z' }
        val cardWords = frontUpper
            .split(Regex("[^A-Z]+"))
            .filter { it.length >= 2 }
        val nameTokens = fullName.uppercase(Locale.US)
            .split(Regex("[^A-Z]+"))
            .filter { it.length >= 3 && it !in setOf("BIN", "BINT", "MRS", "MR") }

        val urduNameTokens = extractUrduWords(fullName)
        val urduCardWords = extractUrduWords(frontSource)

        if (urduNameTokens.isNotEmpty() && urduCardWords.size >= 3) {
            val matchedUrdu = urduNameTokens.count { token ->
                urduCardWords.any { word -> word == token || word.contains(token) || token.contains(word) }
            }
            if (matchedUrdu < 1) {
                mismatches += "Full Legal Name does not match the Urdu name detected on the scanned CNIC card."
            }
        } else if (alphaCharCount >= 24 && cardWords.size >= 4 && nameTokens.isNotEmpty()) {
            val matchedTokens = nameTokens.count { token ->
                cardWords.any { word -> fuzzyWordMatches(token, word) }
            }
            if (matchedTokens < 1) {
                mismatches += "Full Legal Name does not match the name detected on the scanned CNIC card. Check spelling against your CNIC."
            }
        }

        val combinedUpper = combinedText.uppercase(Locale.US)
        val isLifetimeCard = combinedUpper.contains("LIFETIME") || combinedText.contains("تاحیات")
        val cardDates = extractIsoDates(combinedText)
        val modernCardDates = cardDates.filter { date ->
            val year = date.take(4).toIntOrNull() ?: 0
            year >= 2005
        }
        if (modernCardDates.size >= 2) {
            val issueMatches = issueDateIso in modernCardDates
            val expiryMatches = isLifetimeCard || expiryDateIso in modernCardDates
            if (!issueMatches && !expiryMatches) {
                mismatches += "Issue Date or Expiry Date does not match the dates scanned on your CNIC (${modernCardDates.joinToString(", ")})."
            } else if (!issueMatches && modernCardDates.size >= 3) {
                mismatches += "Issue Date ($issueDateIso) was not matched on the scanned CNIC dates (${modernCardDates.joinToString(", ")})."
            } else if (!isLifetimeCard && !expiryMatches && modernCardDates.size >= 3) {
                mismatches += "Expiry Date ($expiryDateIso) was not matched on the scanned CNIC dates (${modernCardDates.joinToString(", ")})."
            }
        }

        return CnicMatchValidationResult(
            isMatch = mismatches.isEmpty(),
            mismatches = mismatches
        )
    }

    fun buildMatchSummary(
        extracted: ExtractedCnicDetails,
        validation: CnicMatchValidationResult,
        faceDetectedOnFront: Boolean
    ): String {
        val parts = mutableListOf<String>()
        parts += if (faceDetectedOnFront) "front_face_ok" else "front_face_unconfirmed"
        if (extracted.cnicDigits.length == 13) parts += "ocr_cnic_found"
        if (extracted.fullName.isNotBlank()) parts += "ocr_name_found"
        parts += if (validation.isMatch) "match_passed" else "match_failed(${validation.mismatches.size})"
        return parts.joinToString("|")
    }

    private fun fuzzyWordMatches(target: String, candidate: String): Boolean {
        if (target == candidate) return true
        val normTarget = normalizeOcrLetters(target)
        val normCand = normalizeOcrLetters(candidate)
        if (normTarget == normCand) return true
        if (normTarget.length >= 4 && (normCand.contains(normTarget) || normTarget.contains(normCand))) {
            return true
        }
        val dist = levenshtein(normTarget, normCand)
        return when {
            normTarget.length <= 3 -> dist == 0
            normTarget.length <= 6 -> dist <= 1
            else -> dist <= 2
        }
    }

    private fun normalizeOcrLetters(input: String): String {
        return input
            .replace('0', 'O')
            .replace('1', 'I')
            .replace('5', 'S')
            .replace('8', 'B')
            .replace('2', 'Z')
            .replace('6', 'G')
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }
}
