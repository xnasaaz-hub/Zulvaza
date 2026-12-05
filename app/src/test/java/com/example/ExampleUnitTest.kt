package com.example

import com.example.util.CnicMatchValidator
import com.example.util.Formatters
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
        assertEquals(com.example.data.model.PasswordStrength.MEDIUM, medium)
        assertEquals(com.example.data.model.PasswordStrength.STRONG, strong)
    }

    @Test
    fun githubUpdateManager_selectsMatchingSignatureApkAndComparesVersions() {
        val assets = listOf(
            com.example.data.remote.ReleaseApkAssetCandidate(
                name = "zulvaza-seller-v1.3.0-debug.apk",
                downloadUrl = "https://example.com/debug.apk",
                sizeBytes = 12_000_000L
            ),
            com.example.data.remote.ReleaseApkAssetCandidate(
                name = "zulvaza-seller-v1.3.0-release.apk",
                downloadUrl = "https://example.com/release.apk",
                sizeBytes = 10_000_000L
            )
        )

        val debugPick = com.example.data.remote.GitHubUpdateManager.selectBestApkAsset(assets, isCurrentDebugBuild = true)
        assertEquals("zulvaza-seller-v1.3.0-debug.apk", debugPick?.asset?.name)
        assertTrue(debugPick?.isCompatibleSignature == true)

        val releasePick = com.example.data.remote.GitHubUpdateManager.selectBestApkAsset(assets, isCurrentDebugBuild = false)
        assertEquals("zulvaza-seller-v1.3.0-release.apk", releasePick?.asset?.name)
        assertTrue(releasePick?.isCompatibleSignature == true)

        val releaseOnlyFallbackForDebug = com.example.data.remote.GitHubUpdateManager.selectBestApkAsset(
            listOf(assets[1]),
            isCurrentDebugBuild = true
        )
        assertFalse(releaseOnlyFallbackForDebug?.isCompatibleSignature ?: true)

        assertTrue(com.example.data.remote.GitHubUpdateManager.isReleaseNewer("1.3.0", 4, "1.2.0", 3))
        assertTrue(com.example.data.remote.GitHubUpdateManager.isReleaseNewer("1.2.0", 4, "1.2.0", 3))
        assertFalse(com.example.data.remote.GitHubUpdateManager.isReleaseNewer("1.2.0", 3, "1.2.0", 3))

        val abiAssets = listOf(
            com.example.data.remote.ReleaseApkAssetCandidate(
                name = "zulvaza-seller-v1.3.5-armeabi-v7a-release.apk",
                downloadUrl = "https://example.com/armeabi.apk",
                sizeBytes = 20_000_000L
            ),
            com.example.data.remote.ReleaseApkAssetCandidate(
                name = "zulvaza-seller-v1.3.5-arm64-v8a-release.apk",
                downloadUrl = "https://example.com/arm64.apk",
                sizeBytes = 22_000_000L
            )
        )
        val arm64Pick = com.example.data.remote.GitHubUpdateManager.selectBestApkAsset(
            candidates = abiAssets,
            isCurrentDebugBuild = false,
            supportedAbis = listOf("arm64-v8a", "armeabi-v7a")
        )
        assertEquals("zulvaza-seller-v1.3.5-arm64-v8a-release.apk", arm64Pick?.asset?.name)
    }

    @Test
    fun githubUpdateManager_selectsHighestReleaseWithApkAcrossPublishedReleases() {
        val v120 = com.example.data.remote.GitHubReleaseInfo(
            tagName = "v1.2.0-b2",
            versionName = "1.2.0",
            buildCode = 2,
            releaseTitle = "v1.2.0",
            releaseNotes = "",
            publishedAt = "2026-11-27T00:00:00Z",
            htmlUrl = "https://github.com/xnasaaz-hub/Zulvaza-Seller-Center/releases/tag/v1.2.0-b2",
            apkDownloadUrl = "https://example.com/v1.2.0.apk",
            apkFileName = "zulvaza-seller-v1.2.0-release.apk",
            apkSizeBytes = 25_000_000L,
            isDebugApkAsset = false,
            isCompatibleSignature = true,
            isNewerThanCurrent = false
        )
        val v130 = v120.copy(
            tagName = "v1.3.0-b3",
            versionName = "1.3.0",
            buildCode = 3,
            apkDownloadUrl = "https://example.com/v1.3.0.apk",
            apkFileName = "zulvaza-seller-v1.3.0-release.apk",
            isNewerThanCurrent = true
        )
        val v140NoApk = v120.copy(
            tagName = "v1.4.0-b4",
            versionName = "1.4.0",
            buildCode = 4,
            apkDownloadUrl = null,
            apkFileName = null,
            apkSizeBytes = 0L,
            isNewerThanCurrent = true
        )

        val picked = com.example.data.remote.GitHubUpdateManager.selectHighestRelease(
            listOf(v120, v140NoApk, v130)
        )
        assertEquals("v1.3.0-b3", picked?.tagName)
        assertEquals("zulvaza-seller-v1.3.0-release.apk", picked?.apkFileName)

        val universalPick = com.example.data.remote.GitHubUpdateManager.selectBestApkAsset(
            candidates = listOf(
                com.example.data.remote.ReleaseApkAssetCandidate(
                    name = "zulvaza-seller-v1.3.0-release.apk",
                    downloadUrl = "https://example.com/zulvaza-seller-v1.3.0-release.apk",
                    sizeBytes = 28_000_000L
                )
            ),
            isCurrentDebugBuild = false,
            supportedAbis = listOf("arm64-v8a")
        )
        assertEquals("zulvaza-seller-v1.3.0-release.apk", universalPick?.asset?.name)
        assertTrue(universalPick?.isCompatibleSignature == true)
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
        assertEquals("87300", com.example.util.LocationHelper.lookupPakistanPostalCode("Quetta", "Balochistan", "Sariab Road"))
        assertEquals("54000", com.example.util.LocationHelper.lookupPakistanPostalCode("Lahore", "Punjab", "Gulberg III"))
        assertEquals("74200", com.example.util.LocationHelper.lookupPakistanPostalCode("Karachi", "Sindh", "Clifton"))
        assertEquals("44000", com.example.util.LocationHelper.lookupPakistanPostalCode("Islamabad", "ICT", "F-7"))
        assertEquals("", com.example.util.LocationHelper.lookupPakistanPostalCode("UnknownCityXYZ", "", ""))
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

        val phone = com.example.data.model.ActiveDeviceSession(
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
        val goodReport = com.example.util.CnicVisionProcessor.analyzeLumaGrid(luma, w, h, null)
        assertTrue(goodReport.quadDetected)
        assertTrue(goodReport.sharpnessOk)
        assertFalse(goodReport.isTooDark)
        assertFalse(goodReport.hasGlare)

        // Flat dark frame -> blurry, too dark, no quad
        val darkFlat = IntArray(w * h) { 20 }
        val darkReport = com.example.util.CnicVisionProcessor.analyzeLumaGrid(darkFlat, w, h, null)
        assertFalse(darkReport.quadDetected)
        assertTrue(darkReport.isTooDark)
        assertTrue(darkReport.isBlurry)

        // Invalid concave / tiny quad rejection
        val badQuad = com.example.util.CardQuad(
            topLeft = com.example.util.NormalizedPoint(0.4f, 0.4f),
            topRight = com.example.util.NormalizedPoint(0.45f, 0.4f),
            bottomRight = com.example.util.NormalizedPoint(0.45f, 0.44f),
            bottomLeft = com.example.util.NormalizedPoint(0.4f, 0.44f)
        )
        assertFalse(com.example.util.CnicVisionProcessor.isValidCardQuad(badQuad))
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
        val normA = com.example.util.FaceVerificationEngine.normalizeCentralOvalLuma(patternA, w, h)
        val normB = normA.copyOf()
        val gradA = com.example.util.FaceVerificationEngine.extractNormalizedGradientGrid(normA, w, h)
        val gradB = com.example.util.FaceVerificationEngine.extractNormalizedGradientGrid(normB, w, h)

        val sameEdge = com.example.util.FaceVerificationEngine.computeCosineSimilarity(gradA, gradB)
        val sameZncc = com.example.util.FaceVerificationEngine.computeZeroMeanNormalizedCrossCorrelation(normA, normB)
        val matchScore = com.example.util.FaceVerificationEngine.combineBiometricSignals(sameEdge, sameZncc, 0.96f)
        assertTrue(matchScore >= 90f)
        assertEquals(
            com.example.data.model.FaceMatchVerdict.MATCH,
            com.example.util.FaceVerificationEngine.classifyMatchVerdict(matchScore)
        )

        val inverted = FloatArray(normA.size) { -normA[it] }
        val gradInv = com.example.util.FaceVerificationEngine.extractNormalizedGradientGrid(inverted, w, h)
        val diffEdge = com.example.util.FaceVerificationEngine.computeCosineSimilarity(gradA, gradInv)
        val diffZncc = com.example.util.FaceVerificationEngine.computeZeroMeanNormalizedCrossCorrelation(normA, inverted)
        val mismatchScore = com.example.util.FaceVerificationEngine.combineBiometricSignals(diffEdge, diffZncc, 0.2f)
        assertTrue(mismatchScore < 50f)
        assertEquals(
            com.example.data.model.FaceMatchVerdict.NO_MATCH,
            com.example.util.FaceVerificationEngine.classifyMatchVerdict(mismatchScore)
        )
    }

    @Test
    fun biometricCryptoVault_aesGcmRoundTripAndTamperRejection() {
        val keyGen = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }
        val key1 = keyGen.generateKey()
        val key2 = keyGen.generateKey()
        val secretBytes = "cnic-sensitive-biometric-payload-3520212345671".toByteArray()

        val encrypted = com.example.util.BiometricCryptoVault.encryptWithKey(key1, secretBytes)
        val decrypted = com.example.util.BiometricCryptoVault.decryptWithKey(key1, encrypted)
        assertTrue(secretBytes.contentEquals(decrypted))

        // Tampering ciphertext must fail authentication tag verification
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
        var threwOnTamper = false
        try {
            com.example.util.BiometricCryptoVault.decryptWithKey(key1, tampered)
        } catch (_: Exception) {
            threwOnTamper = true
        }
        assertTrue(threwOnTamper)

        // Wrong key must fail decryption
        var threwOnWrongKey = false
        try {
            com.example.util.BiometricCryptoVault.decryptWithKey(key2, encrypted)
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

        val parsed = com.example.data.remote.GeminiAiService.parseCnicAiJson(validJson)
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

        val parsedInvalid = com.example.data.remote.GeminiAiService.parseCnicAiJson(invalidJson)
        assertTrue(parsedInvalid.usedGemini)
        assertEquals("", parsedInvalid.fullName)
        assertEquals("", parsedInvalid.cnicDigits)
        assertEquals("", parsedInvalid.dateOfBirth)
        assertEquals("", parsedInvalid.issueDate)
        assertEquals("", parsedInvalid.expiryDate)
        assertEquals("", parsedInvalid.gender)

        val shortCnic = """{"cnicDigits": "352021234567"}"""
        assertEquals("", com.example.data.remote.GeminiAiService.parseCnicAiJson(shortCnic).cnicDigits)
    }

    @Test
    fun geminiProductCopyJsonParser_extractsSuggestionsAndRejectsEmptyOutput() {
        val validJson = """
            {
              "suggestedTitle": "Handcrafted Leather Wallet for Men",
              "suggestedDescription": "Made from full-grain leather with neat stitching and 6 card slots for everyday carry."
            }
        """.trimIndent()
        val result = com.example.data.remote.GeminiAiService.parseProductCopyAiJson(validJson)
        assertEquals("Handcrafted Leather Wallet for Men", result.suggestedTitle)
        assertTrue(result.suggestedDescription.contains("full-grain leather"))

        var threwOnEmpty = false
        try {
            com.example.data.remote.GeminiAiService.parseProductCopyAiJson("""{"suggestedTitle": "", "suggestedDescription": ""}""")
        } catch (_: IllegalArgumentException) {
            threwOnEmpty = true
        }
        assertTrue(threwOnEmpty)
    }
}
