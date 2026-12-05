package com.example.data.remote

import android.graphics.BitmapFactory
import android.util.Log
import com.example.util.CnicMatchValidator
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

data class GeminiCnicExtractionResult(
    val fullName: String = "",
    val cnicDigits: String = "",
    val dateOfBirth: String = "",
    val issueDate: String = "",
    val expiryDate: String = "",
    val gender: String = "",
    val rawText: String = "",
    val usedGemini: Boolean = false
)

data class GeminiProductCopyResult(
    val suggestedTitle: String,
    val suggestedDescription: String
)

object GeminiAiService {
    private const val TAG = "GeminiAiService"
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val cnicSchema = Schema.obj(
        properties = mapOf(
            "fullName" to Schema.string("Cardholder legal full name only (never Father Name / Husband Name), or empty string if unreadable."),
            "cnicDigits" to Schema.string("Exact 13 digits of Identity Number (digits only, no dashes), or empty string if unreadable."),
            "dateOfBirth" to Schema.string("Date of birth formatted strictly as yyyy-MM-dd, or empty string if unreadable."),
            "issueDate" to Schema.string("Date of issue formatted strictly as yyyy-MM-dd, or empty string if unreadable."),
            "expiryDate" to Schema.string("Date of expiry formatted strictly as yyyy-MM-dd, or empty string if unreadable."),
            "gender" to Schema.string("Gender: 'male' or 'female', or empty string if unclear."),
            "rawText" to Schema.string("Key readable text lines from the CNIC in English and Urdu.")
        ),
        optionalProperties = emptyList()
    )

    private val productCopySchema = Schema.obj(
        properties = mapOf(
            "suggestedTitle" to Schema.string("Clear, concise, high-converting e-commerce product title (5-12 words, no spam or all-caps)."),
            "suggestedDescription" to Schema.string("Polished, accurate 2-4 sentence product description highlighting key benefits and features for Pakistani buyers.")
        ),
        optionalProperties = emptyList()
    )

    private val primaryCnicModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = cnicSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackCnicModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = cnicSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val primaryProductModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = productCopySchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackProductModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = productCopySchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    suspend fun analyzeCnicWithGemini(
        frontBytes: ByteArray?,
        backBytes: ByteArray?
    ): GeminiCnicExtractionResult = withContext(Dispatchers.IO) {
        if (frontBytes == null && backBytes == null) {
            return@withContext GeminiCnicExtractionResult()
        }
        val frontBitmap = frontBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        val backBitmap = backBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        if (frontBitmap == null && backBitmap == null) {
            return@withContext GeminiCnicExtractionResult()
        }

        val prompt = buildString {
            appendLine("You are an expert NADRA Pakistani CNIC (National Identity Card / Smart Card) document OCR system.")
            appendLine("Read both English and Urdu text carefully from the provided CNIC front and/or back image(s).")
            appendLine("STRICT RULES:")
            appendLine("1. fullName: Extract ONLY the cardholder's personal Name ('Name' / 'نام'). NEVER extract 'Father Name', 'Husband Name', 'ولدیت', or 'شوہر کا نام' as fullName. Use proper Title Case if in English, or preserve readable Latin spelling if printed.")
            appendLine("2. cnicDigits: Extract the exact 13-digit Identity Number (digits only, e.g. 3520212345671) from 'Identity Number' / 'شناختی کارڈ نمبر' or back/barcode area. Must be strictly 13 digits; return empty string if not clearly readable.")
            appendLine("3. Dates: On NADRA cards, dates appear as dd.MM.yyyy or dd/MM/yyyy or dd-MM-yyyy. Convert Date of Birth ('تاریخ پیدائش'), Date of Issue ('تاریخ اجراء'), and Date of Expiry ('تاریخ تنسیخ') strictly into yyyy-MM-dd format.")
            appendLine("4. gender: Return 'male' if M/Male/مرد or 13th digit is odd; 'female' if F/Female/عورت or 13th digit is even; empty string if uncertain.")
            appendLine("5. NEVER guess or fabricate any unreadable field. If a field is blurry, cropped, or obscured, return an empty string \"\".")
        }

        val requestContent = content {
            if (frontBitmap != null) image(frontBitmap)
            if (backBitmap != null) image(backBitmap)
            text(prompt)
        }

        val rawJson = executeWithFailover(
            primary = primaryCnicModel,
            fallback = fallbackCnicModel,
            input = requestContent
        )
        parseCnicAiJson(rawJson)
    }

    suspend fun generateProductCopyWithAi(
        title: String,
        category: String,
        currentDescription: String,
        pricePkr: Int?,
        imageBytes: List<ByteArray>
    ): GeminiProductCopyResult = withContext(Dispatchers.IO) {
        val bitmaps = imageBytes.take(3).mapNotNull { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
        }
        val prompt = buildString {
            appendLine("Generate a crisp, trustworthy e-commerce product title and description for a Pakistani online marketplace seller.")
            appendLine("Category: ${category.ifBlank { "General" }}")
            if (title.isNotBlank()) appendLine("Seller draft title: $title")
            if (pricePkr != null && pricePkr > 0) appendLine("Price: PKR $pricePkr")
            if (currentDescription.isNotBlank()) appendLine("Seller notes: $currentDescription")
            appendLine("Rules:")
            appendLine("- Be accurate to the product details and photos provided. Do not invent unverified brand names or specs.")
            appendLine("- Keep suggestedTitle clear and natural (no ALL CAPS, no 'Best'/'#1' buzzwords).")
            appendLine("- Write suggestedDescription in clear, helpful English (2-4 sentences) highlighting material/use/key benefits.")
        }

        val requestContent = content {
            bitmaps.forEach { image(it) }
            text(prompt)
        }

        val rawJson = executeWithFailover(
            primary = primaryProductModel,
            fallback = fallbackProductModel,
            input = requestContent
        )
        parseProductCopyAiJson(rawJson)
    }

    private suspend fun executeWithFailover(
        primary: com.google.firebase.ai.GenerativeModel,
        fallback: com.google.firebase.ai.GenerativeModel,
        input: Content
    ): String {
        val firstTry = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                streamText(primary, input)
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.w(TAG, "Primary model timed out, failing over to $FALLBACK_MODEL")
                null
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (isTransientFailoverError(e)) {
                Log.w(TAG, "Primary model transient error (${e.javaClass.simpleName}), failing over to $FALLBACK_MODEL", e)
                null
            } else {
                throw e
            }
        }

        if (!firstTry.isNullOrBlank()) return firstTry

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            streamText(fallback, input)
        }
    }

    private suspend fun streamText(
        model: com.google.firebase.ai.GenerativeModel,
        input: Content
    ): String {
        val sb = StringBuilder()
        model.generateContentStream(input).collect { chunk ->
            chunk.text?.let { sb.append(it) }
        }
        return sb.toString().trim()
    }

    internal fun isTransientFailoverError(error: Throwable): Boolean {
        if (error is TimeoutCancellationException ||
            error is RequestTimeoutException ||
            error is QuotaExceededException
        ) {
            return true
        }
        if (error is ServerException) {
            val msg = error.message.orEmpty()
            return msg.contains("429") || msg.contains("503") || msg.contains("504")
        }
        val msg = error.message.orEmpty().lowercase()
        return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
            msg.contains("quota") || msg.contains("timeout")
    }

    internal fun parseCnicAiJson(rawJson: String): GeminiCnicExtractionResult {
        val obj = extractFlatJsonStrings(rawJson) ?: return GeminiCnicExtractionResult()
        val rawDigits = obj["cnicDigits"].orEmpty().filter { it.isDigit() }
        val validDigits = if (CnicMatchValidator.isValidPakistaniCnicNumber(rawDigits)) rawDigits else ""
        val dob = normalizeIsoDate(obj["dateOfBirth"].orEmpty())
        val issue = normalizeIsoDate(obj["issueDate"].orEmpty())
        val expiry = normalizeIsoDate(obj["expiryDate"].orEmpty())
        val name = obj["fullName"].orEmpty().trim()
            .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            .orEmpty()
        val genderRaw = obj["gender"].orEmpty().trim().lowercase()
        val gender = when {
            genderRaw == "male" || genderRaw == "m" -> "male"
            genderRaw == "female" || genderRaw == "f" -> "female"
            else -> ""
        }
        val rawText = obj["rawText"].orEmpty().trim()
        return GeminiCnicExtractionResult(
            fullName = name,
            cnicDigits = validDigits,
            dateOfBirth = dob,
            issueDate = issue,
            expiryDate = expiry,
            gender = gender,
            rawText = rawText,
            usedGemini = true
        )
    }

    internal fun parseProductCopyAiJson(rawJson: String): GeminiProductCopyResult {
        val obj = extractFlatJsonStrings(rawJson)
            ?: throw IllegalArgumentException("AI returned invalid product copy JSON")
        val title = obj["suggestedTitle"].orEmpty().trim()
        val desc = obj["suggestedDescription"].orEmpty().trim()
        require(title.isNotBlank() || desc.isNotBlank()) {
            "AI returned empty product suggestions"
        }
        return GeminiProductCopyResult(
            suggestedTitle = title,
            suggestedDescription = desc
        )
    }

    private fun extractFlatJsonStrings(rawJson: String): Map<String, String>? {
        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null

        val result = LinkedHashMap<String, String>()
        var i = start + 1

        fun skipWsAndComma() {
            while (i < end && (cleaned[i].isWhitespace() || cleaned[i] == ',')) i++
        }

        fun readQuotedString(): String? {
            if (i >= end || cleaned[i] != '"') return null
            i++
            val sb = StringBuilder()
            while (i < end) {
                val c = cleaned[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= end) return null
                        when (val esc = cleaned[i++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 <= end) {
                                    val hex = cleaned.substring(i, i + 4)
                                    hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                    i += 4
                                }
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            return null
        }

        while (i < end) {
            skipWsAndComma()
            if (i >= end) break
            val key = readQuotedString() ?: break
            while (i < end && cleaned[i].isWhitespace()) i++
            if (i >= end || cleaned[i] != ':') break
            i++
            while (i < end && cleaned[i].isWhitespace()) i++
            if (i >= end) break
            val value = if (cleaned[i] == '"') {
                readQuotedString().orEmpty()
            } else {
                val valStart = i
                while (i < end && cleaned[i] != ',' && cleaned[i] != '}') i++
                val token = cleaned.substring(valStart, i).trim()
                if (token.equals("null", ignoreCase = true)) "" else token
            }
            result[key] = value
        }
        return if (result.isEmpty() && cleaned.substring(start + 1, end).isNotBlank()) null else result
    }

    private fun normalizeIsoDate(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isBlank() || cleaned.equals("null", ignoreCase = true)) return ""
        if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleaned)) return cleaned
        val dmy = Regex("^(\\d{1,2})[./-](\\d{1,2})[./-](\\d{4})$").find(cleaned)
        if (dmy != null) {
            val d = dmy.groupValues[1].padStart(2, '0')
            val m = dmy.groupValues[2].padStart(2, '0')
            val y = dmy.groupValues[3]
            return "$y-$m-$d"
        }
        return ""
    }
}
