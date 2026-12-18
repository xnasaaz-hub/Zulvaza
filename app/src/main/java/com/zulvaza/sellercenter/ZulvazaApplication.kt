package com.zulvaza.sellercenter

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.key.Keyer
import coil.memory.MemoryCache
import coil.request.Options
import com.zulvaza.sellercenter.data.remote.ZulvazaHttpClientFactory
import com.zulvaza.sellercenter.util.NotificationHelper
import com.zulvaza.sellercenter.util.ensureFirebaseInitialized
import com.zulvaza.sellercenter.worker.ApkUpdateCheckWorker

class ZulvazaApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        ensureFirebaseInitialized(this)
        NotificationHelper.ensureChannel(this)
        ApkUpdateCheckWorker.schedulePeriodic(this)
    }

    override fun newImageLoader(): ImageLoader {
        val okHttp = ZulvazaHttpClientFactory.create(
            connectTimeoutSec = 15L,
            readTimeoutSec = 30L,
            writeTimeoutSec = 30L,
            pingIntervalSec = 20L
        )

        val builder = ImageLoader.Builder(this)
            .okHttpClient(okHttp)
            .components {
                add(SupabaseSignedUrlKeyer())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .crossfade(180)

        runCatching {
            val dir = cacheDir.resolve("coil_image_cache")
            DiskCache.Builder()
                .directory(dir)
                .maxSizeBytes(50L * 1024L * 1024L)
                .build()
        }.getOrNull()?.let { cache ->
            builder.diskCache(cache)
        }

        return builder.build()
    }
}

/**
 * Strips short-lived `?token=...` query parameters from Supabase signed storage URLs so Coil
 * serves cached store banners, logos, and product thumbnails instantaneously across sessions.
 */
private class SupabaseSignedUrlKeyer : Keyer<String> {
    override fun key(data: String, options: Options): String? {
        if (data.contains("/storage/v1/object/sign/")) {
            val base = data.substringBefore('?')
            if (base.isNotBlank()) return base
        }
        return null
    }
}
