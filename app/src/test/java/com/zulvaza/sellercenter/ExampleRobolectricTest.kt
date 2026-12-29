package com.zulvaza.sellercenter

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.zulvaza.sellercenter.data.local.SessionStore
import com.zulvaza.sellercenter.data.model.DeepLinkDestination
import com.zulvaza.sellercenter.util.Formatters
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ZULVAZA Seller Center", appName)
  }

  @Test
  fun `app lock 5 digit pin lifecycle hashes verifies toggles and deletes`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = SessionStore(context)

    assertFalse(store.hasAppPin())
    assertFalse(store.isAppPinEnabled())
    assertFalse(store.isAppBiometricEnabled())

    store.setAppPin("48291", enabled = true, biometricEnabled = true)
    assertTrue(store.hasAppPin())
    assertTrue(store.isAppPinEnabled())
    assertTrue(store.isAppBiometricEnabled())
    assertTrue(store.verifyAppPin("48291"))
    assertFalse(store.verifyAppPin("12345"))

    store.setAppBiometricEnabled(false)
    assertFalse(store.isAppBiometricEnabled())
    store.setAppBiometricEnabled(true)
    assertTrue(store.isAppBiometricEnabled())

    store.setAppPinEnabled(false)
    assertTrue(store.hasAppPin())
    assertFalse(store.isAppPinEnabled())

    store.deleteAppPin()
    assertFalse(store.hasAppPin())
    assertFalse(store.isAppPinEnabled())
    assertFalse(store.isAppBiometricEnabled())
    assertFalse(store.verifyAppPin("48291"))

    // Biometric availability check never throws on Robolectric / non-biometric devices
    val avail = com.zulvaza.sellercenter.util.BiometricAuthHelper.checkAvailability(context)
    assertTrue(avail in com.zulvaza.sellercenter.util.BiometricAvailability.entries)
  }

  @Test
  fun `push notification dedupe is scoped per user account and session clear resets push state`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = SessionStore(context)

    assertFalse(store.checkAndRecordPushDedupe(userId = "user-alpha", dedupeKey = "product_approved:evt-1"))
    assertTrue(store.checkAndRecordPushDedupe(userId = "user-alpha", dedupeKey = "product_approved:evt-1"))
    // Same event key for another seller account is independent
    assertFalse(store.checkAndRecordPushDedupe(userId = "user-beta", dedupeKey = "product_approved:evt-1"))

    store.savePendingFcmToken("fcm-token-123")
    store.setDeviceRegisteredForPush(true)
    assertEquals("fcm-token-123", store.loadPendingFcmToken())
    assertTrue(store.isDeviceRegisteredForPush())

    store.clearSession()
    assertEquals(null, store.loadPendingFcmToken())
    assertFalse(store.isDeviceRegisteredForPush())
  }

  @Test
  fun `device id persists stably under zulvaza-seller-device across logout`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = SessionStore(context)

    val firstId = store.getOrCreateDeviceId()
    assertTrue(firstId.isNotBlank())
    store.clearSession()
    val secondId = store.getOrCreateDeviceId()
    assertEquals(firstId, secondId)

    val prefs = context.getSharedPreferences("zulvaza_device_prefs", Context.MODE_PRIVATE)
    assertEquals(firstId, prefs.getString("zulvaza-seller-device", null))
  }

  @Test
  fun `seller sessions json parses mobile and web rows accurately`() {
    val rawJson = """
      [
        {
          "id": "row-phone-1",
          "device_id": "dev-android-uuid",
          "device_type": "Mobile",
          "os": "Android 14",
          "browser": "ZULVAZA App · Samsung SM-A515F",
          "user_agent": "ZulvazaSeller/1.3 Android 14",
          "ip_address": "103.255.4.12",
          "city": "Quetta",
          "country": "Pakistan",
          "is_online": true,
          "last_seen_at": "2026-11-28T10:00:00.123456+00:00",
          "created_at": "2026-11-20T08:30:00Z"
        },
        {
          "id": "row-web-2",
          "device_id": "dev-web-uuid",
          "device_type": "Desktop",
          "os": "Windows 11",
          "browser": "Chrome 130",
          "ip_address": "182.176.22.9",
          "city": "",
          "country": "",
          "is_online": true,
          "last_seen_at": "2026-11-28T09:58:00Z",
          "created_at": "2026-11-25T14:15:00+00"
        }
      ]
    """.trimIndent()

    val sessions = com.zulvaza.sellercenter.data.remote.SupabaseClient.parseSellerSessionsJson(
      rawJson = rawJson,
      currentDeviceId = "dev-android-uuid"
    )
    assertEquals(2, sessions.size)

    val phone = sessions[0]
    assertEquals("row-phone-1", phone.rowId)
    assertEquals("Mobile", phone.deviceType)
    assertEquals("Android 14", phone.os)
    assertEquals("ZULVAZA App · Samsung SM-A515F", phone.browser)
    assertEquals("Quetta, Pakistan", phone.locationDisplay)
    assertTrue(phone.isCurrentDevice)
    assertTrue(phone.isCurrentlyOnline(phone.lastSeenEpochSec + 74L))
    assertFalse(phone.isCurrentlyOnline(phone.lastSeenEpochSec + 75L))

    val desktop = sessions[1]
    assertEquals("row-web-2", desktop.rowId)
    assertEquals("Desktop", desktop.deviceType)
    assertEquals("Unknown location", desktop.locationDisplay)
    assertFalse(desktop.isCurrentDevice)
  }

  @Test
  fun `main activity launches cleanly without crashing on startup`() {
    val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    assertTrue(activity != null && !activity.isFinishing)
    controller.pause().stop().destroy()
  }

  @Test
  fun `startup helpers handle network, workmanager, and deep links safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.zulvaza.sellercenter.util.NetworkMonitor.isCurrentlyOnline(context)
    com.zulvaza.sellercenter.worker.ApkUpdateCheckWorker.schedulePeriodic(context)
    assertNull(Formatters.parseDeepLink(null))
    assertEquals(
      DeepLinkDestination.PRODUCTS,
      Formatters.parseDeepLink(Uri.parse("zulvazaseller://products"))
    )
    assertEquals(
      DeepLinkDestination.FORGOT_PASSWORD,
      Formatters.parseDeepLink(Uri.parse("zulvazaseller://forgot-password"))
    )

    // Strict HTTPS App Links allowlist
    assertEquals(
      DeepLinkDestination.LOGIN,
      Formatters.parseDeepLink(Uri.parse("https://sellercenter.zulvaza.com/seller/login"))
    )
    assertEquals(
      DeepLinkDestination.SIGNUP,
      Formatters.parseDeepLink(Uri.parse("https://sellercenter.zulvaza.com/seller/signup"))
    )
    assertEquals(
      DeepLinkDestination.FORGOT_PASSWORD,
      Formatters.parseDeepLink(Uri.parse("https://sellercenter.zulvaza.com/seller/forgot-password"))
    )

    // Reject query params, fragments, non-HTTPS, outside hosts, and non-auth paths
    assertNull(Formatters.parseDeepLink(Uri.parse("https://sellercenter.zulvaza.com/seller/login?token=abc")))
    assertNull(Formatters.parseDeepLink(Uri.parse("https://sellercenter.zulvaza.com/seller/signup#access_token=123")))
    assertNull(Formatters.parseDeepLink(Uri.parse("http://sellercenter.zulvaza.com/seller/login")))
    assertNull(Formatters.parseDeepLink(Uri.parse("https://zulvaza.com/seller/login")))
    assertNull(Formatters.parseDeepLink(Uri.parse("https://sellercenter.zulvaza.com/auth/session")))
    assertNull(Formatters.parseDeepLink(Uri.parse("https://sellercenter.zulvaza.com/shop/test")))
    assertNull(Formatters.parseDeepLink(Uri.parse("https://sellercenter.zulvaza.com/")))
  }

  @Test
  fun `unread server notifications dispatch system notifications with icon, permission gate, and dedupe`() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    val shadowNm = org.robolectric.Shadows.shadowOf(nm)
    val shadowApp = org.robolectric.Shadows.shadowOf(app)
    val store = SessionStore(app)

    val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
      timeZone = java.util.TimeZone.getTimeZone("UTC")
    }.format(java.util.Date())

    val unreadItem = com.zulvaza.sellercenter.data.model.SellerNotificationItem(
      id = "notif-unread-1",
      eventKey = com.zulvaza.sellercenter.data.model.NotificationEventKey.PRODUCT_APPROVED,
      heading = "Product Approved",
      message = "Your AirPods listing is now live.",
      path = "/products",
      createdAt = nowIso,
      readAt = null
    )
    val readItem = unreadItem.copy(
      id = "notif-read-2",
      heading = "Already Read",
      readAt = nowIso
    )

    // When POST_NOTIFICATIONS is denied, nothing is posted and dedupe is NOT consumed
    shadowApp.denyPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    val blockedCount = com.zulvaza.sellercenter.util.NotificationHelper.dispatchUnreadServerNotifications(
      context = app,
      sessionStore = store,
      userId = "seller-123",
      items = listOf(unreadItem, readItem),
      fetchImages = false
    )
    assertEquals(0, blockedCount)
    assertEquals(0, shadowNm.allNotifications.size)

    // Once POST_NOTIFICATIONS is granted, unread recent item posts with ic_notification_zulvaza
    shadowApp.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    val postedCount = com.zulvaza.sellercenter.util.NotificationHelper.dispatchUnreadServerNotifications(
      context = app,
      sessionStore = store,
      userId = "seller-123",
      items = listOf(unreadItem, readItem),
      fetchImages = false
    )
    assertEquals(1, postedCount)
    assertEquals(1, shadowNm.allNotifications.size)
    val postedNotif = shadowNm.allNotifications.first()
    assertEquals(R.drawable.ic_notification_zulvaza, postedNotif.smallIcon.resId)

    // Repeating sync does NOT duplicate the same notification
    val secondCount = com.zulvaza.sellercenter.util.NotificationHelper.dispatchUnreadServerNotifications(
      context = app,
      sessionStore = store,
      userId = "seller-123",
      items = listOf(unreadItem, readItem),
      fetchImages = false
    )
    assertEquals(0, secondCount)
    assertEquals(1, shadowNm.allNotifications.size)
  }

  @Test
  fun `guest mode persists workspace, images, drafts, and clears local storage cleanly`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sessionStore = SessionStore(context)
    val guestStore = com.zulvaza.sellercenter.data.local.GuestLocalStore(context)

    assertFalse(sessionStore.isGuestModeActive())
    sessionStore.setGuestModeActive(true)
    assertTrue(sessionStore.isGuestModeActive())

    val logoUri = guestStore.saveMediaBytes(
      com.zulvaza.sellercenter.data.local.GuestLocalStore.CATEGORY_STORE_MEDIA,
      "fake-logo-bytes".toByteArray(),
      "jpg"
    )
    val prodImgUri = guestStore.saveMediaBytes(
      com.zulvaza.sellercenter.data.local.GuestLocalStore.CATEGORY_PRODUCT_IMAGES,
      "fake-product-image-bytes".toByteArray(),
      "png"
    )
    assertTrue(logoUri.startsWith("file://"))
    assertTrue(prodImgUri.startsWith("file://"))

    val data = com.zulvaza.sellercenter.data.local.GuestWorkspaceData(
      verification = com.zulvaza.sellercenter.data.model.SellerVerification(
        sellerId = com.zulvaza.sellercenter.data.local.GuestLocalStore.GUEST_SELLER_ID,
        status = com.zulvaza.sellercenter.data.model.VerificationStatus.APPROVED,
        details = com.zulvaza.sellercenter.data.model.SellerIdentityDetails(
          fullName = "Ali Guest",
          city = "Lahore"
        )
      ),
      store = com.zulvaza.sellercenter.data.model.SellerStore(
        sellerId = com.zulvaza.sellercenter.data.local.GuestLocalStore.GUEST_SELLER_ID,
        shopName = "Ali Local Mart",
        slug = "ali-local-mart",
        logoPath = logoUri
      ),
      products = listOf(
        com.zulvaza.sellercenter.data.model.ProductItem(
          id = "guest-prod-1",
          sellerId = com.zulvaza.sellercenter.data.local.GuestLocalStore.GUEST_SELLER_ID,
          name = "Wireless Earbuds",
          description = "Saved locally",
          price = 2500.0,
          stock = 12,
          sales = 0,
          status = com.zulvaza.sellercenter.data.model.ProductStatus.APPROVED,
          imagePaths = listOf(prodImgUri),
          productCode = "1234567890",
          category = "Electronics"
        )
      ),
      drafts = listOf(
        com.zulvaza.sellercenter.data.model.ProductDraft(
          id = "guest-draft-1",
          sellerId = com.zulvaza.sellercenter.data.local.GuestLocalStore.GUEST_SELLER_ID,
          name = "Draft Watch",
          price = 1999.0,
          stock = 5,
          category = "Accessories & Jewelry",
          imagePaths = listOf(prodImgUri)
        )
      )
    )

    guestStore.saveWorkspace(data)
    val loaded = guestStore.loadWorkspace()
    assertEquals("Ali Local Mart", loaded.store.shopName)
    assertEquals(logoUri, loaded.store.logoPath)
    assertEquals(1, loaded.products.size)
    assertEquals("Wireless Earbuds", loaded.products.first().name)
    assertEquals(listOf(prodImgUri), loaded.products.first().imagePaths)
    assertEquals(1, loaded.drafts.size)
    assertEquals("Draft Watch", loaded.drafts.first().name)
    assertTrue(guestStore.calculateStorageUsageBytes() > 0L)
    assertTrue(guestStore.readOwnedMediaBytes(prodImgUri)?.isNotEmpty() == true)

    // Deleting an external path outside guest media root is safely ignored
    guestStore.deleteMediaIfOwned("/tmp/non_owned_path.jpg")

    // Clearing guest data removes workspace and media cleanly
    guestStore.clearAllGuestData()
    val cleared = guestStore.loadWorkspace()
    assertTrue(cleared.products.isEmpty())
    assertTrue(cleared.drafts.isEmpty())
    assertNull(guestStore.readOwnedMediaBytes(prodImgUri))
    assertEquals(0L, guestStore.calculateStorageUsageBytes())

    sessionStore.setGuestModeActive(false)
    assertFalse(sessionStore.isGuestModeActive())
  }
}
