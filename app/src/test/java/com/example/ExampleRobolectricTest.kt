package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SessionStore
import com.example.data.model.NotificationType
import com.example.data.model.SellerNotificationItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    store.setAppPin("48291", enabled = true)
    assertTrue(store.hasAppPin())
    assertTrue(store.isAppPinEnabled())
    assertTrue(store.verifyAppPin("48291"))
    assertFalse(store.verifyAppPin("12345"))

    store.setAppPinEnabled(false)
    assertTrue(store.hasAppPin())
    assertFalse(store.isAppPinEnabled())

    store.deleteAppPin()
    assertFalse(store.hasAppPin())
    assertFalse(store.isAppPinEnabled())
    assertFalse(store.verifyAppPin("48291"))
  }

  @Test
  fun `notifications are scoped per user account`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = SessionStore(context)

    val userANotification = SellerNotificationItem(
      id = "notif_a_1",
      title = "Verification Approved",
      message = "Seller store verified",
      type = NotificationType.VERIFICATION,
      createdAtEpochMs = 1000L,
      isRead = false,
      targetRoute = "verification"
    )
    store.saveNotifications(listOf(userANotification), userId = "user-alpha")

    val alphaLoaded = store.loadNotifications(userId = "user-alpha")
    val betaLoaded = store.loadNotifications(userId = "user-beta")

    assertEquals(1, alphaLoaded.size)
    assertEquals("notif_a_1", alphaLoaded.first().id)
    assertTrue(betaLoaded.isEmpty())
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

    val sessions = com.example.data.remote.SupabaseClient.parseSellerSessionsJson(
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
}
