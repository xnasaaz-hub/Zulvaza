package com.zulvaza.sellercenter.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.location.Geocoder
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.zulvaza.sellercenter.data.model.DeepLinkDestination
import com.zulvaza.sellercenter.data.model.PasswordStrength
import com.zulvaza.sellercenter.data.remote.NetworkReachability
import com.zulvaza.sellercenter.data.remote.SupabaseConfig
import com.zulvaza.sellercenter.data.remote.ZulvazaHttpClientFactory
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.OutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

/**
 * Formats 13 raw CNIC digits into 12345-1234567-1 visually while keeping cursor mapping exact.
 */
class CnicVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text.filter { it.isDigit() }.take(13)
        val out = buildString {
            for (i in raw.indices) {
                if (i == 5 || i == 12) append('-')
                append(raw[i])
            }
        }
        val offsetTranslator = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val clamped = offset.coerceIn(0, raw.length)
                return when {
                    clamped <= 5 -> clamped
                    clamped <= 12 -> clamped + 1
                    else -> clamped + 2
                }.coerceAtMost(out.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, out.length)
                return when {
                    clamped <= 5 -> clamped
                    clamped <= 13 -> clamped - 1
                    else -> clamped - 2
                }.coerceIn(0, raw.length)
            }
        }
        return TransformedText(AnnotatedString(out), offsetTranslator)
    }
}

object Formatters {

    fun formatPkr(amount: Double): String {
        val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-PK"))
        formatter.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        return "Rs. ${formatter.format(amount)}"
    }

    fun sanitizeCnicDigits(input: String): String =
        input.filter { it.isDigit() }.take(13)

    fun formatCnicDisplay(rawInput: String): String {
        val digits = sanitizeCnicDigits(rawInput)
        val sb = StringBuilder()
        digits.forEachIndexed { index, c ->
            if (index == 5 || index == 12) sb.append('-')
            sb.append(c)
        }
        return sb.toString()
    }

    fun isValidCnic(rawInput: String): Boolean =
        sanitizeCnicDigits(rawInput).length == 13

    /**
     * Converts user input into Pakistan E.164 format (+923XXXXXXXXX).
     */
    fun normalizePakistanPhoneToE164(input: String): String {
        val digits = input.filter { it.isDigit() }
        return when {
            digits.startsWith("92") && digits.length >= 12 -> "+$digits"
            digits.startsWith("0") && digits.length >= 11 -> "+92${digits.drop(1)}"
            digits.startsWith("3") && digits.length >= 10 -> "+92$digits"
            input.trim().startsWith("+92") -> "+$digits"
            digits.isEmpty() -> ""
            else -> "+92$digits"
        }
    }

    /**
     * Converts stored E.164 or raw input into 11-digit local Pakistan format (0XXXXXXXXXX).
     */
    fun formatLocalPakistanPhone(e164OrRaw: String): String {
        val digits = e164OrRaw.filter { it.isDigit() }
        return when {
            digits.startsWith("92") && digits.length >= 12 -> "0${digits.drop(2)}".take(11)
            digits.startsWith("0") -> digits.take(11)
            digits.startsWith("3") -> "0$digits".take(11)
            else -> digits.take(11)
        }
    }

    fun sanitizeLocalPakistanPhone(rawInput: String): String {
        return rawInput.filter { it.isDigit() }.take(11)
    }

    fun isValidLocalPakistanPhone(localDigits: String): Boolean =
        Regex("^0\\d{10}$").matches(localDigits)

    /**
     * Strips +92 prefix for clean editing in +92 prefixed fields.
     */
    fun stripPakistanPrefix(e164OrRaw: String): String {
        val digits = e164OrRaw.filter { it.isDigit() }
        return when {
            digits.startsWith("92") -> digits.drop(2).take(10)
            digits.startsWith("0") -> digits.drop(1).take(10)
            else -> digits.take(10)
        }
    }

    fun isValidPakistanE164(e164: String): Boolean =
        Regex("^\\+923\\d{9}$").matches(e164)

    fun evaluatePasswordStrength(password: String): PasswordStrength {
        if (password.isEmpty()) return PasswordStrength.EMPTY
        if (password.length < 8) return PasswordStrength.WEAK
        var score = 0
        if (password.length >= 10) score++
        if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
        if (password.any { it.isDigit() }) score++
        if (password.any { !it.isLetterOrDigit() }) score++
        return when {
            score >= 3 -> PasswordStrength.STRONG
            score >= 1 -> PasswordStrength.MEDIUM
            else -> PasswordStrength.WEAK
        }
    }

    fun slugify(text: String): String {
        return text.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { "item" }
    }

    fun buildProductShareUrl(productName: String, productCode: String): String {
        val slug = slugify(productName)
        val code = productCode.ifBlank { generateProductCode10() }
        return "${SupabaseConfig.WEB_BASE_URL}/$slug-$code"
    }

    val STORE_USERNAME_REGEX = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")

    val RESERVED_STORE_USERNAMES: Set<String> = setOf(
        "admin", "administrator", "zulvaza", "support", "shop", "store",
        "api", "official", "seller", "sellers", "seller-center", "help",
        "root", "system", "verify", "verification", "dashboard", "login",
        "signup", "auth", "settings", "www", "mail", "team", "staff"
    )

    fun sanitizeStoreUsernameTyping(raw: String): String {
        return raw.lowercase(Locale.US)
            .filter { (it in 'a'..'z') || (it in '0'..'9') || it == '-' }
            .take(30)
    }

    fun generateStoreUsernameFromName(storeName: String): String {
        return storeName.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(30)
            .trimEnd('-')
    }

    fun isValidStoreUsernameFormat(username: String): Boolean {
        return username.length in 3..30 && STORE_USERNAME_REGEX.matches(username)
    }

    fun isReservedStoreUsername(username: String): Boolean {
        return username.lowercase(Locale.US) in RESERVED_STORE_USERNAMES
    }

    fun buildUsernameSuggestions(storeName: String, currentUsername: String): List<String> {
        val cleaned = generateStoreUsernameFromName(storeName.ifBlank { currentUsername })
            .take(21)
            .trimEnd('-')
            .ifBlank { "my-shop" }
        return listOf(
            "$cleaned-pk",
            "$cleaned-store",
            "$cleaned-official",
            "$cleaned-shop"
        ).filter { it.length in 3..30 && STORE_USERNAME_REGEX.matches(it) && !isReservedStoreUsername(it) }
    }

    fun generateProductCode10(): String {
        val first = Random.nextInt(1, 10)
        val rest = (1..9).map { Random.nextInt(0, 10) }.joinToString("")
        return "$first$rest"
    }

    fun parseIsoEpochSec(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        var cleaned = iso.trim().replace(" ", "T")
        cleaned = Regex("\\.(\\d{3})\\d*").replace(cleaned) { ".${it.groupValues[1]}" }
        if (Regex("[+-]\\d{2}$").containsMatchIn(cleaned)) {
            cleaned += ":00"
        }
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US)
                parser.timeZone = TimeZone.getTimeZone("UTC")
                val date = parser.parse(cleaned)
                if (date != null) return date.time / 1000L
            } catch (_: Exception) {
            }
        }
        return 0L
    }

    fun formatSessionTimestamp(epochSec: Long, rawIso: String? = null): String {
        val resolvedSec = if (epochSec > 0L) epochSec else parseIsoEpochSec(rawIso)
        if (resolvedSec <= 0L) return "Unknown"
        val out = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        out.timeZone = TimeZone.getDefault()
        return out.format(Date(resolvedSec * 1000L))
    }

    fun formatIsoTimestamp(iso: String?): String {
        if (iso.isNullOrBlank()) return "—"
        val epochSec = parseIsoEpochSec(iso)
        if (epochSec > 0L) {
            val out = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            out.timeZone = TimeZone.getDefault()
            return out.format(Date(epochSec * 1000L))
        }
        return iso.take(16).replace('T', ' ')
    }

    fun formatMillisToIsoDate(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(millis))
    }

    fun formatIsoToDmyDisplay(isoOrDmy: String?): String {
        val raw = isoOrDmy?.trim().orEmpty()
        if (raw.isBlank()) return ""
        val isoMatch = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(raw)
        if (isoMatch != null) {
            val (y, m, d) = isoMatch.destructured
            return "$d/$m/$y"
        }
        val dmyMatch = Regex("^(\\d{2})[./-](\\d{2})[./-](\\d{4})$").matchEntire(raw)
        if (dmyMatch != null) {
            val (d, m, y) = dmyMatch.destructured
            return "$d/$m/$y"
        }
        return raw
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        return try {
            val hints = mapOf(EncodeHintType.MARGIN to 2)
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(
                        x,
                        y,
                        if (matrix.get(x, y)) AndroidColor.parseColor("#0F1F4B") else AndroidColor.WHITE
                    )
                }
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveQrToGallery(context: Context, content: String): Boolean = withContext(Dispatchers.IO) {
        val qr = generateQrBitmap(content, 720) ?: return@withContext false
        val paddedSize = 800
        val exportBitmap = Bitmap.createBitmap(paddedSize, paddedSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(exportBitmap)
        canvas.drawColor(AndroidColor.WHITE)
        canvas.drawBitmap(qr, 40f, 40f, null)

        val fileName = "ZULVAZA_2FA_QR_${System.currentTimeMillis()}.png"
        val resolver = context.contentResolver
        return@withContext try {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ZULVAZA")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false
            var out: OutputStream? = null
            try {
                out = resolver.openOutputStream(uri) ?: return@withContext false
                val compressed = exportBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
                if (!compressed) return@withContext false
            } finally {
                runCatching { out?.close() }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun parseDeepLink(uri: Uri?): DeepLinkDestination? {
        if (uri == null) return null
        if (!uri.query.isNullOrBlank() || !uri.fragment.isNullOrBlank()) return null
        return runCatching {
            val scheme = uri.scheme?.lowercase(Locale.US).orEmpty()
            when {
                scheme == "https" -> {
                    if (!uri.host.equals(SupabaseConfig.SELLER_CENTER_HOST, ignoreCase = true)) {
                        return@runCatching null
                    }
                    val normalizedPath = uri.path.orEmpty().trim().trimEnd('/').lowercase(Locale.US)
                    when (normalizedPath) {
                        "/seller/login" -> DeepLinkDestination.LOGIN
                        "/seller/signup" -> DeepLinkDestination.SIGNUP
                        "/seller/forgot-password" -> DeepLinkDestination.FORGOT_PASSWORD
                        else -> null
                    }
                }
                scheme == SupabaseConfig.DEEP_LINK_SCHEME -> {
                    val internalPath = ("/" + uri.host.orEmpty() + uri.path.orEmpty())
                        .trim()
                        .trimEnd('/')
                        .lowercase(Locale.US)
                    when (internalPath) {
                        "/login", "/seller/login" -> DeepLinkDestination.LOGIN
                        "/signup", "/seller/signup" -> DeepLinkDestination.SIGNUP
                        "/forgot-password", "/seller/forgot-password" -> DeepLinkDestination.FORGOT_PASSWORD
                        "/onboarding", "/verification" -> DeepLinkDestination.ONBOARDING
                        "/products" -> DeepLinkDestination.PRODUCTS
                        "/store" -> DeepLinkDestination.STORE
                        "/dashboard" -> DeepLinkDestination.DASHBOARD
                        else -> null
                    }
                }
                else -> null
            }
        }.getOrNull()
    }
}

data class ReverseGeocodeResult(
    val city: String = "",
    val street: String = "",
    val state: String = "",
    val address: String = "",
    val zipCode: String = ""
)

object LocationHelper {
    private val httpClient by lazy {
        ZulvazaHttpClientFactory.create(
            connectTimeoutSec = 15L,
            readTimeoutSec = 20L,
            writeTimeoutSec = 20L,
            pingIntervalSec = 0L
        )
    }

    fun isLocationServiceEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            runCatching {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        }
    }

    @Suppress("DEPRECATION")
    suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double
    ): ReverseGeocodeResult = withContext(Dispatchers.IO) {
        var androidResult = ReverseGeocodeResult()
        try {
            if (Geocoder.isPresent()) {
                val geocoder = Geocoder(context, Locale.getDefault())
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                val addr = addresses?.firstOrNull()
                if (addr != null) {
                    val city = addr.locality ?: addr.subAdminArea ?: ""
                    val state = addr.adminArea ?: ""
                    val street = listOfNotNull(addr.subThoroughfare, addr.thoroughfare)
                        .joinToString(" ")
                        .ifBlank { addr.featureName ?: "" }
                    val zip = addr.postalCode?.filter { it.isDigit() }?.take(5) ?: ""
                    val full = (0..addr.maxAddressLineIndex)
                        .mapNotNull { addr.getAddressLine(it) }
                        .joinToString(", ")
                    androidResult = ReverseGeocodeResult(
                        city = city,
                        street = street,
                        state = state,
                        address = full,
                        zipCode = zip
                    )
                }
            }
        } catch (_: Exception) {
        }

        // Return early only if all primary fields including zipCode are populated
        if (androidResult.city.isNotBlank() &&
            androidResult.state.isNotBlank() &&
            androidResult.address.isNotBlank() &&
            androidResult.zipCode.isNotBlank()
        ) {
            return@withContext androidResult
        }

        // Nominatim enrichment/fallback (reliably supplies postcode & administrative divisions)
        try {
            val req = Request.Builder()
                .url("https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$latitude&lon=$longitude")
                .header("User-Agent", "ZulvazaSellerAndroid/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val addressObj = json.optJSONObject("address")
                    val nomCity = addressObj?.optString("city")
                        ?.ifBlank { addressObj.optString("town") }
                        ?.ifBlank { addressObj.optString("village") }
                        ?.ifBlank { addressObj.optString("county") }
                        .orEmpty()
                    val nomStreet = listOf(
                        addressObj?.optString("house_number").orEmpty(),
                        addressObj?.optString("road").orEmpty(),
                        addressObj?.optString("suburb").orEmpty()
                    ).filter { it.isNotBlank() }.joinToString(", ")
                    val nomState = addressObj?.optString("state").orEmpty()
                    val nomZip = addressObj?.optString("postcode").orEmpty().filter { it.isDigit() }.take(5)
                    val nomDisplay = json.optString("display_name")
                    val resolvedCity = androidResult.city.ifBlank { nomCity }
                    val resolvedState = androidResult.state.ifBlank { nomState }
                    val resolvedAddress = androidResult.address.ifBlank { nomDisplay }
                    val resolvedZip = androidResult.zipCode
                        .ifBlank { nomZip }
                        .ifBlank { lookupPakistanPostalCode(resolvedCity, resolvedState, resolvedAddress) }
                    return@withContext ReverseGeocodeResult(
                        city = resolvedCity,
                        street = androidResult.street.ifBlank { nomStreet },
                        state = resolvedState,
                        address = resolvedAddress,
                        zipCode = resolvedZip
                    )
                }
            }
        } catch (_: Exception) {
        }
        val fallbackZip = androidResult.zipCode.ifBlank {
            lookupPakistanPostalCode(androidResult.city, androidResult.state, androidResult.address)
        }
        androidResult.copy(zipCode = fallbackZip)
    }

    fun lookupPakistanPostalCode(city: String, state: String = "", address: String = ""): String {
        val haystack = listOf(city, state, address)
            .joinToString(" ")
            .lowercase(Locale.US)
        if (haystack.isBlank()) return ""
        return PAKISTAN_CITY_POSTCODES.entries.firstOrNull { (key, _) ->
            haystack.contains(key)
        }?.value.orEmpty()
    }

    private val PAKISTAN_CITY_POSTCODES = linkedMapOf(
        "quetta" to "87300",
        "gwadar" to "91200",
        "turbat" to "92600",
        "khuzdar" to "89100",
        "zhob" to "85200",
        "sibi" to "82000",
        "chaman" to "86000",
        "loralai" to "84800",
        "hub" to "90250",
        "pishin" to "86300",
        "lahore" to "54000",
        "karachi" to "74200",
        "islamabad" to "44000",
        "rawalpindi" to "46000",
        "peshawar" to "25000",
        "faisalabad" to "38000",
        "multan" to "60000",
        "sialkot" to "51310",
        "gujranwala" to "52250",
        "hyderabad" to "71000",
        "sukkur" to "65200",
        "bahawalpur" to "63100",
        "abbottabad" to "22010",
        "mardan" to "23200",
        "sargodha" to "40100",
        "jhelum" to "49600",
        "gujrat" to "50700",
        "mirpur" to "10250",
        "muzaffarabad" to "13100",
        "gilgit" to "15100",
        "skardu" to "16100",
        "dera ghazi khan" to "32200",
        "rahim yar khan" to "64200",
        "sahiwal" to "57000",
        "okara" to "56300",
        "larkana" to "77150",
        "nawabshah" to "67450",
        "swat" to "19200",
        "mingora" to "19130",
        "kohat" to "26000",
        "bannu" to "28100",
        "dera ismail khan" to "29050",
        "balochistan" to "87300",
        "punjab" to "54000",
        "sindh" to "74200",
        "khyber pakhtunkhwa" to "25000",
        "kpk" to "25000"
    )
}

object NetworkMonitor {
    @Suppress("DEPRECATION")
    fun isCurrentlyOnline(context: Context): Boolean {
        val cm = runCatching {
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        }.getOrNull() ?: return true
        val activeOnline = runCatching {
            val activeCaps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
            activeCaps != null && activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
        if (activeOnline) return true
        return runCatching {
            cm.allNetworks.any { net ->
                val caps = cm.getNetworkCapabilities(net) ?: return@any false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
        }.getOrDefault(false) || NetworkReachability.wasRecentlyReachable()
    }

    fun observeIsOnline(context: Context): Flow<Boolean> = callbackFlow {
        val cm = runCatching {
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        }.getOrNull()
        if (cm == null) {
            trySend(true)
            awaitClose { }
            return@callbackFlow
        }

        fun hasAnyInternet(): Boolean {
            val activeOnline = runCatching {
                val activeCaps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
                activeCaps != null && activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }.getOrDefault(false)
            if (activeOnline) return true
            @Suppress("DEPRECATION")
            return runCatching {
                cm.allNetworks.any { net ->
                    val caps = cm.getNetworkCapabilities(net) ?: return@any false
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }
            }.getOrDefault(false)
        }

        var offlineDebounceJob: Job? = null

        fun emitOnlineNow() {
            offlineDebounceJob?.cancel()
            offlineDebounceJob = null
            trySend(true)
        }

        fun scheduleOfflineCheck() {
            if (hasAnyInternet()) {
                emitOnlineNow()
                return
            }
            offlineDebounceJob?.cancel()
            offlineDebounceJob = launch {
                delay(1800L)
                val nowOnline = hasAnyInternet() || NetworkReachability.wasRecentlyReachable(withinMs = 5_000L)
                trySend(nowOnline)
            }
        }

        val initialOnline = runCatching {
            hasAnyInternet() || NetworkReachability.wasRecentlyReachable()
        }.getOrDefault(true)
        trySend(initialOnline)

        val reachabilityJob = launch {
            NetworkReachability.reachabilityEvents.collect {
                emitOnlineNow()
            }
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                emitOnlineNow()
            }

            override fun onLost(network: Network) {
                scheduleOfflineCheck()
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    emitOnlineNow()
                } else {
                    scheduleOfflineCheck()
                }
            }
        }

        val callbackRegistered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                cm.registerDefaultNetworkCallback(callback)
                true
            } else {
                false
            }
        }.getOrDefault(false)

        awaitClose {
            offlineDebounceJob?.cancel()
            reachabilityJob.cancel()
            if (callbackRegistered) {
                runCatching {
                    cm.unregisterNetworkCallback(callback)
                }
            }
        }
    }.catch { emit(true) }.distinctUntilChanged()
}
