package com.zulvaza.sellercenter

import com.zulvaza.sellercenter.data.model.ActiveDeviceSession
import com.zulvaza.sellercenter.data.model.NotificationEventKey
import com.zulvaza.sellercenter.data.model.PasswordStrength
import com.zulvaza.sellercenter.data.remote.DashboardApiClient
import com.zulvaza.sellercenter.data.remote.GeminiAiService
import com.zulvaza.sellercenter.data.remote.SellerAuthCodeResult
import com.zulvaza.sellercenter.util.ApkUpdateManager
import com.zulvaza.sellercenter.util.BiometricCryptoVault
import com.zulvaza.sellercenter.util.CardQuad
import com.zulvaza.sellercenter.util.CnicMatchValidator
import com.zulvaza.sellercenter.util.CnicVisionProcessor
import com.zulvaza.sellercenter.util.FaceVerificationEngine
import com.zulvaza.sellercenter.util.Formatters
import com.zulvaza.sellercenter.util.LocationHelper
import com.zulvaza.sellercenter.util.NormalizedPoint
import com.zulvaza.sellercenter.util.NotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun cnicFormattingAndExtraction_workCorrectly() {
        val rawText = """
            PAKISTAN NATIONAL IDENTITY CARD
            Name: Muhammad Ali Khan
            Identity Number 35202-1234567-1
            Date of Issue 12.05.2020
            Date of Expiry 12.05.2030
        """.trimIndent()

        assertEquals("3520212345671", CnicMatchValidator.extractCnicDigits(rawText))
        val dates = CnicMatchValidator.extractIsoDates(rawText)
        assertTrue(dates.contains("2020-05-12"))
        assertTrue(dates.contains("2030-05-12"))
    }

    @Test
    fun cnicPlausibility_rejectsBlankWallAndAcceptsRealCardText() {
        assertFalse(CnicMatchValidator.isPlausibleCnicFrame("Front", "", 0))
        assertFalse(CnicMatchValidator.isPlausibleCnicFrame("Front", "hello world", 1))
        assertTrue(
            CnicMatchValidator.isPlausibleCnicFrame(
                "Front",
                "ISLAMIC REPUBLIC OF PAKISTAN\n35202-1234567-1\nName Ali Raza",
                3
            )
        )
        assertTrue(
            CnicMatchValidator.isPlausibleCnicFrame(
                "Back",
                "Current Address Lahore\nRegistrar General of Pakistan\n35202-1234567-1",
                3
            )
        )
    }

    @Test
    fun cnicValidation_blocksMismatchingDetailsAndPassesMatchingDetails() {
        val frontText = "ISLAMIC REPUBLIC OF PAKISTAN Name: Ali Raza Identity Number 35202-1234567-1 Date of Birth 01/01/1995 Date of Issue 10/04/2021 Date of Expiry 10/04/2031"
        val backText = "Permanent Address House 12 Lahore 35202-1234567-1"

        val validResult = CnicMatchValidator.validateAgainstEnteredDetails(
            fullName = "Ali Raza",
            cnicDigits = "35202-1234567-1",
            issueDateIso = "2021-04-10",
            expiryDateIso = "2031-04-10",
            frontText = frontText,
            backText = backText
        )
        assertTrue(validResult.isMatch)
        assertTrue(validResult.mismatches.isEmpty())

        val mismatchResult = CnicMatchValidator.validateAgainstEnteredDetails(
            fullName = "Usman Tariq",
            cnicDigits = "42101-9999999-9",
            issueDateIso = "2022-01-01",
            expiryDateIso = "2035-01-01",
            frontText = frontText,
            backText = backText
        )
        assertFalse(mismatchResult.isMatch)
        assertTrue(mismatchResult.mismatches.any { it.contains("CNIC Number") })
        assertTrue(mismatchResult.mismatches.any { it.contains("Full Legal Name") })
        assertTrue(mismatchResult.mismatches.any { it.contains("Issue Date") || it.contains("Expiry Date") })
    }

    @Test
    fun formatCnicAndPkr_workCorrectly() {
        assertEquals("35202-1234567-1", Formatters.formatCnicDisplay("3520212345671"))
        assertTrue(Formatters.formatPkr(500.0).contains("500"))
    }

    @Test
    fun cnicDetailsExtraction_populatesNameDobIssueExpiryAndGender() {
        val frontText = """
            ISLAMIC REPUBLIC OF PAKISTAN
            National Identity Card
            Name: Ayesha Siddiqui
            Gender: Female
            Identity Number: 35202-7654321-2
            Date of Birth: 14.08.1997
            Date of Issue: 05.03.2020
            Date of Expiry: 05.03.2030
        """.trimIndent()
        val backText = "Permanent Address: Gulberg III, Lahore"

        val extracted = CnicMatchValidator.extractCnicDetails(frontText, backText)
        assertEquals("Ayesha Siddiqui", extracted.fullName)
        assertEquals("3520276543212", extracted.cnicDigits)
        assertEquals("1997-08-14", extracted.dateOfBirth)
        assertEquals("2020-03-05", extracted.issueDate)
        assertEquals("2030-03-05", extracted.expiryDate)
        assertEquals("female", extracted.gender)
    }

    @Test
    fun whatsappPrefixStrippingAndE164_workCorrectly() {
        assertEquals("3001234567", Formatters.stripPakistanPrefix("+923001234567"))
        assertEquals("3001234567", Formatters.stripPakistanPrefix("03001234567"))
        assertTrue(Formatters.isValidPakistanE164("+92" + Formatters.stripPakistanPrefix("03001234567")))
    }

    @Test
    fun storeUsername_validationReservedWordsAndSuggestions_workCorrectly() {
        assertTrue(Formatters.isValidStoreUsernameFormat("ahmed-tech"))
        assertTrue(Formatters.isValidStoreUsernameFormat("shop123"))
        assertFalse(Formatters.isValidStoreUsernameFormat("ab"))
        assertFalse(Formatters.isValidStoreUsernameFormat("-ahmed"))
        assertFalse(Formatters.isValidStoreUsernameFormat("ahmed-"))
        assertFalse(Formatters.isValidStoreUsernameFormat("ahmed--pk"))
        assertFalse(Formatters.isValidStoreUsernameFormat("Ahmed_PK"))

        assertTrue(Formatters.isReservedStoreUsername("admin"))
        assertTrue(Formatters.isReservedStoreUsername("zulvaza"))
        assertTrue(Formatters.isReservedStoreUsername("SELLER-CENTER"))
        assertFalse(Formatters.isReservedStoreUsername("ahmed-electronics"))

        assertEquals("genzs-electrical-pk", Formatters.generateStoreUsernameFromName("Genzs Electrical PK!"))

        val suggestions = Formatters.buildUsernameSuggestions("My Very Long Store Name Here", "my-very-long-store-name-here")
        assertTrue(suggestions.isNotEmpty())
        assertTrue(suggestions.all { it.length in 3..30 && Formatters.isValidStoreUsernameFormat(it) && !Formatters.isReservedStoreUsername(it) })
    }

    @Test
    fun passwordStrength_scoresSymbolCharacters() {
        val medium = Formatters.evaluatePasswordStrength("Test1234")
        val strong = Formatters.evaluatePasswordStrength("Test1234!")
        assertEquals(PasswordStrength.MEDIUM, medium)
        assertEquals(PasswordStrength.STRONG, strong)
    }

    @Test
    fun cnicMatchSummary_capturesFaceAndMatchOutcome() {
        val extracted = CnicMatchValidator.extractCnicDetails(
            frontText = "PAKISTAN Name: Ali Raza 35202-1234567-1",
            backText = "Lahore"
        )
        val validation = CnicMatchValidator.validateAgainstEnteredDetails(
            fullName = "Ali Raza",
            cnicDigits = "3520212345671",
            issueDateIso = "2020-01-01",
            expiryDateIso = "2030-01-01",
            frontText = "PAKISTAN Name: Ali Raza 35202-1234567-1",
            backText = "Lahore"
        )
        val summary = CnicMatchValidator.buildMatchSummary(extracted, validation, faceDetectedOnFront = true)
        assertTrue(summary.contains("front_face_ok"))
        assertTrue(summary.contains("ocr_cnic_found"))
        assertTrue(summary.contains("match_passed"))
    }

    @Test
    fun formatIsoToDmyDisplay_formatsCorrectly() {
        assertEquals("14/08/1997", Formatters.formatIsoToDmyDisplay("1997-08-14"))
        assertEquals("05/03/2030", Formatters.formatIsoToDmyDisplay("05/03/2030"))
        assertEquals("", Formatters.formatIsoToDmyDisplay(""))
    }

    @Test
    fun cnicOcr_extractsMultilineNameSkippingUrduAndFallback() {
        val rawCnic = """
            PAKISTAN
            National Identity Card
            Name
            نام
            Muhammad Bilal Qureshi
            Father Name
            Tariq Qureshi
            Identity Number 54400-1234567-3
            Date of Birth 02.11.1994
            Date of Issue 10.01.2022
            Date of Expiry 10.01.2032
        """.trimIndent()
        val extracted = CnicMatchValidator.extractCnicDetails(rawCnic, "")
        assertEquals("Muhammad Bilal Qureshi", extracted.fullName)
        assertEquals("5440012345673", extracted.cnicDigits)
        assertEquals("1994-11-02", extracted.dateOfBirth)
    }

    @Test
    fun cnicUrduDigitsNormalizationAndWrongSideDetection_workCorrectly() {
        val urduCnic = "۵۴۴۰۰-۱۲۳۴۵۶۷-۳"
        assertEquals("54400-1234567-3", CnicMatchValidator.normalizeUrduDigits(urduCnic))
        assertEquals("5440012345673", CnicMatchValidator.extractCnicDigits(urduCnic))

        // Back side scanned while Front is expected -> detects wrong side
        assertTrue(
            CnicMatchValidator.isWrongCnicSide(
                expectedSide = "Front",
                rawText = "Current Address Quetta Permanent Address Balochistan Registrar General of Pakistan",
                hasFaceDetected = false
            )
        )
        // Front side scanned while Back is expected -> detects wrong side
        assertTrue(
            CnicMatchValidator.isWrongCnicSide(
                expectedSide = "Back",
                rawText = "ISLAMIC REPUBLIC OF PAKISTAN National Identity Card Father Name Tariq Date of Birth",
                hasFaceDetected = true
            )
        )
        // Matching side -> does not trigger flip prompt
        assertFalse(
            CnicMatchValidator.isWrongCnicSide(
                expectedSide = "Front",
                rawText = "ISLAMIC REPUBLIC OF PAKISTAN National Identity Card Name Ali Raza Date of Birth",
                hasFaceDetected = true
            )
        )
    }

    @Test
    fun pakistanPostalCodeFallbackLookup_resolvesMajorCities() {
        assertEquals("87300", LocationHelper.lookupPakistanPostalCode("Quetta", "Balochistan", "Sariab Road"))
        assertEquals("54000", LocationHelper.lookupPakistanPostalCode("Lahore", "Punjab", "Gulberg III"))
        assertEquals("74200", LocationHelper.lookupPakistanPostalCode("Karachi", "Sindh", "Clifton"))
        assertEquals("44000", LocationHelper.lookupPakistanPostalCode("Islamabad", "ICT", "F-7"))
        assertEquals("", LocationHelper.lookupPakistanPostalCode("UnknownCityXYZ", "", ""))
    }

    @Test
    fun urduCnicExtractionValidationAndSideDetection_workCorrectly() {
        val urduFront = """
            اسلامی جمہوریہ پاکستان
            قومی شناختی کارڈ
            نام: محمد بلال
            جنس: مرد
            شناختی نمبر: ۵۴۴۰۰-۱۲۳۴۵۶۷-۳
            تاریخ پیدائش: ۱۴.۰۸.۱۹۹۷
            تاریخ اجراء: ۱۰.۰۴.۲۰۲۰
            تاریخ تنسیخ: ۱۰.۰۴.۲۰۳۰
        """.trimIndent()
        val urduBack = """
            موجودہ پتہ: کوئٹہ، بلوچستان
            مستقل پتہ: سریاب روڈ کوئٹہ
            ۵۴۴۰۰-۱۲۳۴۵۶۷-۳
        """.trimIndent()

        assertTrue(CnicMatchValidator.isPlausibleCnicFrame("Front", urduFront, 2))
        assertTrue(CnicMatchValidator.isPlausibleCnicFrame("Back", urduBack, 2))
        assertTrue(
            CnicMatchValidator.isWrongCnicSide(
                expectedSide = "Front",
                rawText = urduBack,
                hasFaceDetected = false
            )
        )
        assertFalse(
            CnicMatchValidator.isWrongCnicSide(
                expectedSide = "Front",
                rawText = urduFront,
                hasFaceDetected = true
            )
        )

        val extracted = CnicMatchValidator.extractCnicDetails(urduFront, urduBack)
        assertEquals("محمد بلال", extracted.fullName)
        assertEquals("5440012345673", extracted.cnicDigits)
        assertEquals("male", extracted.gender)
        assertEquals("1997-08-14", extracted.dateOfBirth)
        assertEquals("2020-04-10", extracted.issueDate)
        assertEquals("2030-04-10", extracted.expiryDate)

        val femaleMatch = CnicMatchValidator.extractCnicDetails("نام: عائشہ خان\nجنس: عورت\n35202-7654321-2", "")
        assertEquals("female", femaleMatch.gender)
        assertEquals("عائشہ خان", femaleMatch.fullName)

        val validation = CnicMatchValidator.validateAgainstEnteredDetails(
            fullName = "محمد بلال",
            cnicDigits = "54400-1234567-3",
            issueDateIso = "2020-04-10",
            expiryDateIso = "2030-04-10",
            frontText = urduFront,
            backText = urduBack
        )
        assertTrue(validation.isMatch)
        assertTrue(validation.mismatches.isEmpty())
    }

    @Test
    fun activeDeviceSession_applies75SecondOnlineRuleAndLocationDisplay() {
        val lastSeenIso = "2026-11-28T10:00:00.123456+00:00"
        val createdIso = "2026-11-20T08:30:00+00"
        val lastSeenEpoch = Formatters.parseIsoEpochSec(lastSeenIso)
        val createdEpoch = Formatters.parseIsoEpochSec(createdIso)

        assertTrue(lastSeenEpoch > 0L)
        assertTrue(createdEpoch > 0L)
        assertTrue(lastSeenEpoch > createdEpoch)

        val phone = ActiveDeviceSession(
            rowId = "row-phone-1",
            deviceId = "dev-android-uuid",
            deviceType = "Mobile",
            os = "Android 14",
            browser = "ZULVAZA App · Samsung SM-A515F",
            ipAddress = "103.255.4.12",
            city = "Quetta",
            country = "Pakistan",
            isOnlineRaw = true,
            lastSeenAtIso = lastSeenIso,
            createdAtIso = createdIso,
            lastSeenEpochSec = lastSeenEpoch,
            createdAtEpochSec = createdEpoch,
            isCurrentDevice = true
        )

        assertEquals("Quetta, Pakistan", phone.locationDisplay)
        assertTrue(phone.isCurrentlyOnline(lastSeenEpoch + 74L))
        assertFalse(phone.isCurrentlyOnline(lastSeenEpoch + 75L))
        assertFalse(phone.copy(isOnlineRaw = false).isCurrentlyOnline(lastSeenEpoch + 10L))

        val unknownLocDesktop = phone.copy(
            deviceType = "Desktop",
            city = "",
            country = "null",
            isCurrentDevice = false
        )
        assertEquals("Unknown location", unknownLocDesktop.locationDisplay)
    }

    @Test
    fun cnicStrictValidation_rejectsLeadingZeroAndRepeatingDigits() {
        assertTrue(CnicMatchValidator.isValidPakistaniCnicNumber("35202-1234567-1"))
        assertTrue(CnicMatchValidator.isValidPakistaniCnicNumber("۵۴۴۰۰-۱۲۳۴۵۶۷-۳"))
        assertFalse(CnicMatchValidator.isValidPakistaniCnicNumber("05202-1234567-1"))
        assertFalse(CnicMatchValidator.isValidPakistaniCnicNumber("11111-1111111-1"))
        assertFalse(CnicMatchValidator.isValidPakistaniCnicNumber("35202-123456"))
    }

    @Test
    fun cnicVisionProcessor_detectsRectangularCardQuadAndQualityFlags() {
        val w = 160
        val h = 120
        val luma = IntArray(w * h) { 35 } // dark background around card
        // Draw bright crisp rectangular card inside expected frame [12..148, 18..102]
        for (y in 20..100) {
            for (x in 14..146) {
                // Checkerboard micro-texture inside card to simulate text lines & edges
                luma[y * w + x] = if ((x + y * 2) % 4 == 0) 145 else 205
            }
        }
        val goodReport = CnicVisionProcessor.analyzeLumaGrid(luma, w, h, null)
        assertTrue(goodReport.quadDetected)
        assertTrue(goodReport.sharpnessOk)
        assertFalse(goodReport.isTooDark)
        assertFalse(goodReport.hasGlare)

        // Flat dark frame -> blurry, too dark, no quad
        val darkFlat = IntArray(w * h) { 20 }
        val darkReport = CnicVisionProcessor.analyzeLumaGrid(darkFlat, w, h, null)
        assertFalse(darkReport.quadDetected)
        assertTrue(darkReport.isTooDark)
        assertTrue(darkReport.isBlurry)

        // Invalid concave / tiny quad rejection
        val badQuad = CardQuad(
            topLeft = NormalizedPoint(0.4f, 0.4f),
            topRight = NormalizedPoint(0.45f, 0.4f),
            bottomRight = NormalizedPoint(0.45f, 0.44f),
            bottomLeft = NormalizedPoint(0.4f, 0.44f)
        )
        assertFalse(CnicVisionProcessor.isValidCardQuad(badQuad))
    }

    @Test
    fun faceVerificationEngine_scoresMatchingVsDifferentPatternsAccurately() {
        val w = 64
        val h = 64
        val patternA = FloatArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if (((x - 22) * (x - 22) + (y - 24) * (y - 24) < 36) ||
                ((x - 42) * (x - 42) + (y - 24) * (y - 24) < 36)
            ) 40f else 185f
        }
        val normA = FaceVerificationEngine.normalizeCentralOvalLuma(patternA, w, h)
        val normB = normA.copyOf()
        val gradA = FaceVerificationEngine.extractNormalizedGradientGrid(normA, w, h)
        val gradB = FaceVerificationEngine.extractNormalizedGradientGrid(normB, w, h)

        val sameEdge = FaceVerificationEngine.computeCosineSimilarity(gradA, gradB)
        val sameZncc = FaceVerificationEngine.computeZeroMeanNormalizedCrossCorrelation(normA, normB)
        val matchScore = FaceVerificationEngine.combineBiometricSignals(sameEdge, sameZncc, 0.96f)
        assertTrue(matchScore >= 90f)
        assertEquals(
            com.zulvaza.sellercenter.data.model.FaceMatchVerdict.MATCH,
            FaceVerificationEngine.classifyMatchVerdict(matchScore)
        )

        val inverted = FloatArray(normA.size) { -normA[it] }
        val gradInv = FaceVerificationEngine.extractNormalizedGradientGrid(inverted, w, h)
        val diffEdge = FaceVerificationEngine.computeCosineSimilarity(gradA, gradInv)
        val diffZncc = FaceVerificationEngine.computeZeroMeanNormalizedCrossCorrelation(normA, inverted)
        val mismatchScore = FaceVerificationEngine.combineBiometricSignals(diffEdge, diffZncc, 0.2f)
        assertTrue(mismatchScore < 50f)
        assertEquals(
            com.zulvaza.sellercenter.data.model.FaceMatchVerdict.NO_MATCH,
            FaceVerificationEngine.classifyMatchVerdict(mismatchScore)
        )
    }

    @Test
    fun biometricCryptoVault_aesGcmRoundTripAndTamperRejection() {
        val keyGen = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }
        val key1 = keyGen.generateKey()
        val key2 = keyGen.generateKey()
        val secretBytes = "cnic-sensitive-biometric-payload-3520212345671".toByteArray()

        val encrypted = BiometricCryptoVault.encryptWithKey(key1, secretBytes)
        val decrypted = BiometricCryptoVault.decryptWithKey(key1, encrypted)
        assertTrue(secretBytes.contentEquals(decrypted))

        // Tampering ciphertext must fail authentication tag verification
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
        var threwOnTamper = false
        try {
            BiometricCryptoVault.decryptWithKey(key1, tampered)
        } catch (_: Exception) {
            threwOnTamper = true
        }
        assertTrue(threwOnTamper)

        // Wrong key must fail decryption
        var threwOnWrongKey = false
        try {
            BiometricCryptoVault.decryptWithKey(key2, encrypted)
        } catch (_: Exception) {
            threwOnWrongKey = true
        }
        assertTrue(threwOnWrongKey)
    }

    @Test
    fun geminiCnicJsonParser_extractsValidEnglishUrduAndRejectsInvalidValues() {
        val validJson = """
            {
              "fullName": "Muhammad Ali Raza",
              "cnicDigits": "35202-1234567-1",
              "dateOfBirth": "14.08.1997",
              "issueDate": "10/04/2021",
              "expiryDate": "2031-04-10",
              "gender": "male",
              "rawText": "ISLAMIC REPUBLIC OF PAKISTAN\nنام محمد علی رضا"
            }
        """.trimIndent()

        val parsed = GeminiAiService.parseCnicAiJson(validJson)
        assertTrue(parsed.usedGemini)
        assertEquals("Muhammad Ali Raza", parsed.fullName)
        assertEquals("3520212345671", parsed.cnicDigits)
        assertEquals("1997-08-14", parsed.dateOfBirth)
        assertEquals("2021-04-10", parsed.issueDate)
        assertEquals("2031-04-10", parsed.expiryDate)
        assertEquals("male", parsed.gender)

        val invalidJson = """
            {
              "fullName": "null",
              "cnicDigits": "1111111111111",
              "dateOfBirth": "",
              "issueDate": "unreadable",
              "expiryDate": "",
              "gender": "unknown",
              "rawText": ""
            }
        """.trimIndent()

        val parsedInvalid = GeminiAiService.parseCnicAiJson(invalidJson)
        assertTrue(parsedInvalid.usedGemini)
        assertEquals("", parsedInvalid.fullName)
        assertEquals("", parsedInvalid.cnicDigits)
        assertEquals("", parsedInvalid.dateOfBirth)
        assertEquals("", parsedInvalid.issueDate)
        assertEquals("", parsedInvalid.expiryDate)
        assertEquals("", parsedInvalid.gender)

        val shortCnic = """{"cnicDigits": "352021234567"}"""
        assertEquals("", GeminiAiService.parseCnicAiJson(shortCnic).cnicDigits)
    }

    @Test
    fun cnicAgeValidation_checksExactCalendarDate18PlusAndLeapYears() {
        assertTrue(CnicMatchValidator.isAtLeast18YearsOld("2008-12-09", todayIso = "2026-12-09"))
        assertFalse(CnicMatchValidator.isAtLeast18YearsOld("2008-12-10", todayIso = "2026-12-09"))
        assertTrue(CnicMatchValidator.isAtLeast18YearsOld("2000-01-01", todayIso = "2026-12-09"))
        assertFalse(CnicMatchValidator.isAtLeast18YearsOld("2008-02-29", todayIso = "2026-02-28"))
        assertTrue(CnicMatchValidator.isAtLeast18YearsOld("2008-02-29", todayIso = "2026-03-01"))
        assertFalse(CnicMatchValidator.isAtLeast18YearsOld("2008-02-30", todayIso = "2026-12-09"))
        assertFalse(CnicMatchValidator.isAtLeast18YearsOld("", todayIso = "2026-12-09"))
    }

    @Test
    fun notificationAllowlistAndDedupeKeys_sanitizeAndScopeProperly() {
        assertEquals("/products", NotificationHelper.sanitizeAllowlistedPath("/products"))
        assertEquals("/settings/verification", NotificationHelper.sanitizeAllowlistedPath("/settings/verification/"))
        assertEquals("/settings/devices", NotificationHelper.sanitizeAllowlistedPath("/settings/devices?tab=active"))
        assertEquals("/notifications", NotificationHelper.sanitizeAllowlistedPath("/notifications"))
        assertEquals("/app-update", NotificationHelper.sanitizeAllowlistedPath("/app-update"))

        assertEquals(null, NotificationHelper.sanitizeAllowlistedPath("https://evil.example.com/products"))
        assertEquals(null, NotificationHelper.sanitizeAllowlistedPath("/admin"))
        assertEquals(null, NotificationHelper.sanitizeAllowlistedPath(""))
        assertEquals(null, NotificationHelper.sanitizeAllowlistedPath(null))

        assertEquals(
            "app_update_available:12",
            NotificationHelper.buildNotificationDedupeKey(
                eventKey = "app_update_available",
                eventId = "evt-99",
                versionCode = "12",
                title = "Update",
                body = "New version"
            )
        )
        assertEquals(
            "product_approved:evt-42",
            NotificationHelper.buildNotificationDedupeKey(
                eventKey = "product_approved",
                eventId = "evt-42",
                versionCode = null,
                title = "Approved",
                body = "Live now"
            )
        )
    }

    @Test
    fun dashboardApiParsers_handleNotificationsUpdatesDevicesAndVerificationErrors() {
        val notificationsJson = """
            {
              "notifications": [
                {
                  "id": "notif-1",
                  "event_key": "product_approved",
                  "heading": "Product Approved",
                  "message": "Wireless Earbuds is now live.",
                  "image_url": "https://cdn.zulvaza.com/earbuds.jpg",
                  "created_at": "2026-12-09T10:15:00Z",
                  "read_at": null,
                  "data": { "path": "/products", "product_id": "p-1" }
                }
              ]
            }
        """.trimIndent()
        val parsedList = DashboardApiClient.parseNotificationsResponse(notificationsJson)
        assertEquals(1, parsedList.size)
        val item = parsedList.first()
        assertEquals("notif-1", item.id)
        assertEquals(NotificationEventKey.PRODUCT_APPROVED, item.eventKey)
        assertEquals("Product Approved", item.heading)
        assertEquals("https://cdn.zulvaza.com/earbuds.jpg", item.imageUrl)
        assertEquals("/products", item.path)
        assertFalse(item.isRead)

        val updateJson = """
            {
              "update_available": true,
              "release": {
                "package_name": "com.zulvaza.sellercenter",
                "version_code": 29,
                "version_name": "1.4.0",
                "apk_url": "https://cdn.zulvaza.com/releases/seller-1.4.0.apk",
                "release_notes": "Faster uploads and push alerts.",
                "mandatory": true
              }
            }
        """.trimIndent()
        val parsedUpdate = DashboardApiClient.parseAppUpdateResponse(updateJson)
        assertTrue(parsedUpdate.updateAvailable)
        assertEquals("com.zulvaza.sellercenter", parsedUpdate.release?.packageName)
        assertEquals(29, parsedUpdate.release?.versionCode)
        assertEquals("1.4.0", parsedUpdate.release?.versionName)
        assertTrue(parsedUpdate.release?.mandatory == true)

        val devRes = DashboardApiClient.parseDeviceRegistrationResponse(
            """{"recorded":true,"revoked":true}"""
        )
        assertTrue(devRes.recorded)
        assertTrue(devRes.revoked)

        val dupErr = DashboardApiClient.mapVerificationErrorMessage(
            statusCode = 409,
            body = """{"error":"Duplicate CNIC already registered"}"""
        )
        assertTrue(dupErr.contains("CNIC", ignoreCase = true))
        val ageErr = DashboardApiClient.mapVerificationErrorMessage(
            statusCode = 400,
            body = """{"error":"Seller must be at least 18 years old"}"""
        )
        assertTrue(ageErr.contains("18"))
    }

    @Test
    fun appUpdateUrlAndResendAuthCodeParsers_workCorrectly() {
        val url = DashboardApiClient.buildAppUpdateCheckUrl(
            baseUrl = "https://dashboard.zulvaza.com",
            currentVersionCode = 29L,
            packageName = "com.zulvaza.sellercenter"
        )
        assertEquals(
            "https://dashboard.zulvaza.com/api/public/app-update?current_version=29&package_name=com.zulvaza.sellercenter",
            url
        )

        assertEquals(
            SellerAuthCodeResult.Success,
            DashboardApiClient.parseSellerAuthCodeResult(200, """{"ok":true}""")
        )

        val okFalse = DashboardApiClient.parseSellerAuthCodeResult(
            200,
            """{"ok":false,"error":"Please wait 45 seconds before requesting another code."}"""
        )
        assertTrue(okFalse is SellerAuthCodeResult.ApiError)
        assertEquals(
            "Please wait 45 seconds before requesting another code.",
            (okFalse as SellerAuthCodeResult.ApiError).message
        )

        val rateLimited = DashboardApiClient.parseSellerAuthCodeResult(
            429,
            """{"error":"Too many attempts. Wait 60s."}"""
        )
        assertTrue(rateLimited is SellerAuthCodeResult.ApiError)
        assertEquals(429, (rateLimited as SellerAuthCodeResult.ApiError).statusCode)
        assertEquals("Too many attempts. Wait 60s.", rateLimited.message)

        val dupAccount = DashboardApiClient.parseSellerAuthCodeResult(
            400,
            """{"error":"An account with this email already exists."}"""
        )
        assertTrue(dupAccount is SellerAuthCodeResult.ApiError)
        assertEquals(400, (dupAccount as SellerAuthCodeResult.ApiError).statusCode)
        assertEquals("An account with this email already exists.", dupAccount.message)

        val fallback = DashboardApiClient.parseSellerAuthCodeResult(500, "not-json")
        assertTrue(fallback is SellerAuthCodeResult.ApiError)
        assertEquals("Unable to send code (500)", (fallback as SellerAuthCodeResult.ApiError).message)
    }

    @Test
    fun apkUpdateValidator_enforcesPackageVersionAndSigningSha256Match() {
        val validCerts = setOf("a1b2c3d4e5f6")
        assertEquals(
            null,
            ApkUpdateManager.validateApkArchiveMetadata(
                archivePackageName = "com.zulvaza.sellercenter",
                expectedPackageName = "com.zulvaza.sellercenter",
                archiveVersionCode = 29L,
                installedVersionCode = 28L,
                archiveCertDigests = validCerts,
                installedCertDigests = validCerts
            )
        )

        assertFalse(
            ApkUpdateManager.validateApkArchiveMetadata(
                archivePackageName = "com.other.app",
                expectedPackageName = "com.zulvaza.sellercenter",
                archiveVersionCode = 29L,
                installedVersionCode = 28L,
                archiveCertDigests = validCerts,
                installedCertDigests = validCerts
            ) == null
        )

        assertFalse(
            ApkUpdateManager.validateApkArchiveMetadata(
                archivePackageName = "com.zulvaza.sellercenter",
                expectedPackageName = "com.zulvaza.sellercenter",
                archiveVersionCode = 28L,
                installedVersionCode = 28L,
                archiveCertDigests = validCerts,
                installedCertDigests = validCerts
            ) == null
        )

        assertFalse(
            ApkUpdateManager.validateApkArchiveMetadata(
                archivePackageName = "com.zulvaza.sellercenter",
                expectedPackageName = "com.zulvaza.sellercenter",
                archiveVersionCode = 29L,
                installedVersionCode = 28L,
                archiveCertDigests = setOf("different"),
                installedCertDigests = validCerts
            ) == null
        )
    }

    @Test
    fun productCategoryLabel_andDraftDefaults() {
        assertEquals(
            "Electronics › Smartphones",
            com.zulvaza.sellercenter.data.model.formatCategoryLabel("Electronics", "Smartphones")
        )
        assertEquals(
            "Electronics",
            com.zulvaza.sellercenter.data.model.formatCategoryLabel("Electronics", "")
        )
        assertEquals(
            "",
            com.zulvaza.sellercenter.data.model.formatCategoryLabel("", "Smartphones")
        )

        val item = com.zulvaza.sellercenter.data.model.ProductItem(
            id = "p1",
            sellerId = "s1",
            name = "Phone",
            description = "Nice smartphone description",
            price = 45000.0,
            stock = 10,
            sales = 0,
            status = com.zulvaza.sellercenter.data.model.ProductStatus.PENDING,
            category = "Electronics",
            subcategory = "Smartphones"
        )
        assertEquals("Electronics › Smartphones", item.categoryLabel)

        val oldDraft = com.zulvaza.sellercenter.data.model.ProductDraft(
            id = "d1",
            sellerId = "s1",
            name = "Legacy Draft"
        )
        assertEquals("", oldDraft.category)
        assertEquals("", oldDraft.subcategory)
    }

    @Test
    fun sellerLoginParser_handles200_401_429_503_and404() {
        val successJson = """
            {
              "access_token": "tok-access-1",
              "refresh_token": "tok-refresh-1",
              "expires_in": 3600,
              "expires_at": 1893456000,
              "token_type": "bearer",
              "user": { "id": "user-1", "email": "seller@zulvaza.com" }
            }
        """.trimIndent()
        val ok = DashboardApiClient.parseSellerLoginResponse(200, successJson)
        assertTrue(ok is com.zulvaza.sellercenter.data.model.SellerLoginApiResult.Success)
        val okSession = (ok as com.zulvaza.sellercenter.data.model.SellerLoginApiResult.Success).session
        assertEquals("tok-access-1", okSession.accessToken)
        assertEquals("tok-refresh-1", okSession.refreshToken)
        assertEquals("user-1", okSession.userId)
        assertEquals("seller@zulvaza.com", okSession.email)

        val wrong = DashboardApiClient.parseSellerLoginResponse(
            401,
            """{"error":"Incorrect password","locked":false}"""
        )
        assertTrue(wrong is com.zulvaza.sellercenter.data.model.SellerLoginApiResult.WrongPassword)
        assertEquals("Incorrect password", (wrong as com.zulvaza.sellercenter.data.model.SellerLoginApiResult.WrongPassword).message)

        val locked429 = DashboardApiClient.parseSellerLoginResponse(
            429,
            """{"error":"Too many attempts","locked":true}""",
            retryAfterHeader = "900"
        )
        assertTrue(locked429 is com.zulvaza.sellercenter.data.model.SellerLoginApiResult.Locked)
        assertEquals(900, (locked429 as com.zulvaza.sellercenter.data.model.SellerLoginApiResult.Locked).retryAfterSeconds)

        val unavailable503 = DashboardApiClient.parseSellerLoginResponse(
            503,
            """{"error":"Auth provider unreachable"}"""
        )
        assertTrue(unavailable503 is com.zulvaza.sellercenter.data.model.SellerLoginApiResult.ServerUnavailable)

        val err404 = DashboardApiClient.parseSellerLoginResponse(
            404,
            "not json",
            endpointUrl = "https://sellercenter.zulvaza.com/api/public/seller-login"
        )
        assertTrue(err404 is com.zulvaza.sellercenter.data.model.SellerLoginApiResult.Error)
        val msg404 = (err404 as com.zulvaza.sellercenter.data.model.SellerLoginApiResult.Error).message
        assertTrue(msg404.contains("404"))
        assertTrue(msg404.contains("sellercenter.zulvaza.com"))

        val unverifiedSent = DashboardApiClient.parseSellerLoginResponse(
            403,
            """{"error":"Email not verified","locked":false,"email_unverified":true,"code_sent":true}"""
        )
        assertTrue(unverifiedSent is com.zulvaza.sellercenter.data.model.SellerLoginApiResult.EmailUnverified)
        val us = unverifiedSent as com.zulvaza.sellercenter.data.model.SellerLoginApiResult.EmailUnverified
        assertTrue(us.codeSent)
        assertEquals("Email not verified", us.message)

        val unverifiedNotSent = DashboardApiClient.parseSellerLoginResponse(
            403,
            """{"error":"Please wait 45 seconds before requesting a new code.","locked":false,"email_unverified":true,"code_sent":false}"""
        )
        assertTrue(unverifiedNotSent is com.zulvaza.sellercenter.data.model.SellerLoginApiResult.EmailUnverified)
        val uns = unverifiedNotSent as com.zulvaza.sellercenter.data.model.SellerLoginApiResult.EmailUnverified
        assertFalse(uns.codeSent)
        assertEquals("Please wait 45 seconds before requesting a new code.", uns.message)

        val forbiddenOther = DashboardApiClient.parseSellerLoginResponse(
            403,
            """{"error":"Access denied","locked":false,"email_unverified":false}"""
        )
        assertTrue(forbiddenOther is com.zulvaza.sellercenter.data.model.SellerLoginApiResult.Error)
    }

    @Test
    fun sellerSecurityParser_sortsNewestFirstCaps100AndFlagsWarnings() {
        val rawEvents = (1..105).joinToString(",") { i ->
            val evType = when (i) {
                10 -> "login_locked"
                20 -> "backup_code_used"
                else -> "password_changed"
            }
            val ts = "2026-12-%02dT10:00:00Z".format((i % 28) + 1)
            """{"id":"e-$i","event":"$evType","label":"Label $i","detail":"Detail $i","ip":"1.2.3.4","device":"Android","created_at":"$ts"}"""
        }
        val json = """
            {
              "authenticator": true,
              "backup_codes_left": 6,
              "backup_codes_total": 8,
              "events": [$rawEvents]
            }
        """.trimIndent()
        val parsed = DashboardApiClient.parseSellerSecurityResponse(json)
        assertTrue(parsed.authenticator)
        assertEquals(6, parsed.backupCodesLeft)
        assertEquals(8, parsed.backupCodesTotal)
        assertEquals(100, parsed.events.size)
        // Newest-first ordering
        assertTrue(parsed.events.first().createdAt >= parsed.events.last().createdAt)
        val lockEv = parsed.events.firstOrNull { it.event == "login_locked" }
        val backupEv = parsed.events.firstOrNull { it.event == "backup_code_used" }
        val normalEv = parsed.events.firstOrNull { it.event == "password_changed" }
        assertTrue(lockEv?.isWarning == true)
        assertTrue(backupEv?.isWarning == true)
        assertFalse(normalEv?.isWarning == true)
    }

    @Test
    fun backupCodesLogoutOthersAndRecoveryParsers_workCorrectly() {
        val codesJson = """{"codes":["ABCD-1234","EFGH-5678","IJKL-9012","MNOP-3456","QRST-7890","UVWX-1357","YZAB-2468","CDEF-9753"]}"""
        val codes = DashboardApiClient.parseBackupCodesResponse(codesJson)
        assertEquals(8, codes.size)
        assertEquals("ABCD-1234", codes.first())

        val removed = DashboardApiClient.parseLogoutOthersResponse("""{"removed":2}""")
        assertEquals(2, removed)

        val recoveryOk = DashboardApiClient.parseSellerRecoveryResponse("""{"recovered":true,"authenticator_removed":true}""")
        assertTrue(recoveryOk.recovered)
        assertTrue(recoveryOk.authenticatorRemoved)

        val recoveryFail = DashboardApiClient.parseSellerRecoveryResponse("""{"recovered":false,"authenticator_removed":false}""")
        assertFalse(recoveryFail.recovered)
        assertFalse(recoveryFail.authenticatorRemoved)
    }

    @Test
    fun notificationBulkActionParsers_andAppUpdatePreservation() {
        assertTrue(DashboardApiClient.parseNotificationActionBool("""{"read":true}""", "read"))
        assertFalse(DashboardApiClient.parseNotificationActionBool("""{"read":false}""", "read"))
        assertTrue(DashboardApiClient.parseNotificationActionBool("""{"deleted":true}""", "deleted"))
        assertFalse(DashboardApiClient.parseNotificationActionBool("""{"error":"Unauthorized"}""", "deleted"))

        val inboxJson = """
            {
              "notifications": [
                {
                  "id": "upd-1",
                  "event_key": "app_update_available",
                  "heading": "App Update Available",
                  "message": "Version 2.0 is ready.",
                  "created_at": "2026-12-20T12:00:00Z",
                  "read_at": null,
                  "data": { "path": "/app-update" }
                }
              ]
            }
        """.trimIndent()
        val parsed = DashboardApiClient.parseNotificationsResponse(inboxJson)
        assertEquals(1, parsed.size)
        assertEquals(NotificationEventKey.APP_UPDATE_AVAILABLE, parsed.first().eventKey)
        assertEquals("/app-update", parsed.first().path)
    }

    @Test
    fun secureScreenFlagController_restoresExactPriorStateOnNestedExit() {
        val c1 = com.zulvaza.sellercenter.ui.components.SecureScreenFlagController()
        assertTrue(c1.onEnter(currentlySecure = false))
        assertEquals(1, c1.activeScreenCount())
        assertTrue(c1.onEnter(currentlySecure = true))
        assertEquals(2, c1.activeScreenCount())
        // Closing one sensitive screen keeps FLAG_SECURE active
        assertTrue(c1.onExit())
        assertEquals(1, c1.activeScreenCount())
        // Closing last sensitive screen restores prior false state
        assertFalse(c1.onExit())
        assertEquals(0, c1.activeScreenCount())

        // If window was already secure before entering, exiting restores true
        val c2 = com.zulvaza.sellercenter.ui.components.SecureScreenFlagController()
        assertTrue(c2.onEnter(currentlySecure = true))
        assertTrue(c2.onExit())
    }

    @Test
    fun secureTokenVault_aesGcmRoundTripAndTamperRejection() {
        val keyGen = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }
        val key = keyGen.generateKey()
        val otherKey = keyGen.generateKey()
        val raw = "jwt.access.token.sample.payload".toByteArray(Charsets.UTF_8)

        val encrypted = com.zulvaza.sellercenter.util.SecureTokenVault.encryptWithKey(key, raw)
        assertFalse(raw.contentEquals(encrypted))
        val decrypted = com.zulvaza.sellercenter.util.SecureTokenVault.decryptWithKey(key, encrypted)
        assertEquals("jwt.access.token.sample.payload", String(decrypted, Charsets.UTF_8))

        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0x0F).toByte()
        var failed = false
        try {
            com.zulvaza.sellercenter.util.SecureTokenVault.decryptWithKey(key, tampered)
        } catch (_: Exception) {
            failed = true
        }
        assertTrue(failed)

        var wrongKeyFailed = false
        try {
            com.zulvaza.sellercenter.util.SecureTokenVault.decryptWithKey(otherKey, encrypted)
        } catch (_: Exception) {
            wrongKeyFailed = true
        }
        assertTrue(wrongKeyFailed)
    }
}
