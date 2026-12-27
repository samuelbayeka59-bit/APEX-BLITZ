package com.example.game

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Asynchronous HTTPS image fetcher and memory cache for Firebase-driven sponsor ad textures.
 * Never blocks the OpenGL ES render thread: `getOrRequestBitmap(url)` returns immediately and triggers
 * a background fetch on first miss.
 */
object AdTextureCache {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val bitmapCache = ConcurrentHashMap<String, Bitmap>()
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val failedUntilMs = ConcurrentHashMap<String, Long>()

    fun getOrRequestBitmap(url: String): Bitmap? {
        val clean = url.trim()
        if (!clean.startsWith("https://", ignoreCase = true)) return null
        val cached = bitmapCache[clean]
        if (cached != null && !cached.isRecycled) return cached
        val now = System.currentTimeMillis()
        val retryAfter = failedUntilMs[clean] ?: 0L
        if (now < retryAfter) return null
        if (!inFlight.add(clean)) return null

        scope.launch {
            try {
                val request = Request.Builder()
                    .url(clean)
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        failedUntilMs[clean] = System.currentTimeMillis() + 60_000L
                        return@use
                    }
                    val bytes = response.body?.bytes()
                    if (bytes == null || bytes.isEmpty() || bytes.size > 4 * 1024 * 1024) {
                        failedUntilMs[clean] = System.currentTimeMillis() + 60_000L
                        return@use
                    }
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 512) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    if (decoded != null) {
                        if (bitmapCache.size >= 24) {
                            val oldest = bitmapCache.keys.firstOrNull()
                            if (oldest != null) bitmapCache.remove(oldest)
                        }
                        bitmapCache[clean] = decoded
                    } else {
                        failedUntilMs[clean] = System.currentTimeMillis() + 60_000L
                    }
                }
            } catch (e: Exception) {
                Log.w("AdTextureCache", "Failed loading ad texture $clean: ${e.message}")
                failedUntilMs[clean] = System.currentTimeMillis() + 60_000L
            } finally {
                inFlight.remove(clean)
            }
        }
        return null
    }
}
