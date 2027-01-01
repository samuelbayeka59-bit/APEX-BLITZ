package com.example.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class RemoteVersionConfig(
    val latestVersion: String = BuildConfig.VERSION_NAME,
    val forceUpdate: Boolean = false,
    val playStorePublished: Boolean = false,
    val huaweiStoreUrl: String = "",
    val amazonStoreUrl: String = "",
    val officialSiteApkUrl: String = DEFAULT_OFFICIAL_APK_URL,
    val enforceOfficialStoreOrigin: Boolean = false,
    val message: String = DEFAULT_UPDATE_MESSAGE
) {
    companion object {
        const val DEFAULT_OFFICIAL_APK_URL =
            "https://apex-blitz.samuelbayeka59.workers.dev/download/apex-blitz-latest.apk"
        const val DEFAULT_UPDATE_MESSAGE =
            "Une nouvelle version d'Apex Blitz est disponible ! Téléchargez-la maintenant pour continuer à jouer (votre progression est sauvegardée)."
    }
}

enum class BlockingReason {
    NONE,
    FORCE_UPDATE,
    UNAUTHORIZED_INSTALL_ORIGIN
}

data class UpdateGateState(
    val isChecking: Boolean = false,
    val reason: BlockingReason = BlockingReason.NONE,
    val config: RemoteVersionConfig = RemoteVersionConfig(),
    val isDownloadingApk: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadPercent: Int = 0,
    val statusError: String? = null,
    val readyApkFile: File? = null
)

/**
 * Checks Firestore `app_config/version`, verifies install origin safely,
 * and handles prioritized redirects (Play -> Huawei -> Amazon -> official HTTPS APK installer).
 */
class AppUpdateManager(private val context: Context) {

    private val _state = MutableStateFlow(UpdateGateState())
    val state: StateFlow<UpdateGateState> = _state.asStateFlow()

    suspend fun checkForUpdateAndOrigin() {
        _state.value = _state.value.copy(isChecking = true, statusError = null)
        val config = fetchRemoteVersionConfig()
        val installedVersion = getInstalledVersionName()
        val needsForceUpdate = config.forceUpdate && compareVersions(config.latestVersion, installedVersion) > 0
        val unauthorizedOrigin = config.enforceOfficialStoreOrigin && isUnauthorizedInstallOrigin(context)

        val reason = when {
            needsForceUpdate -> BlockingReason.FORCE_UPDATE
            unauthorizedOrigin -> BlockingReason.UNAUTHORIZED_INSTALL_ORIGIN
            else -> BlockingReason.NONE
        }

        _state.value = _state.value.copy(
            isChecking = false,
            config = config,
            reason = reason
        )
    }

    private suspend fun fetchRemoteVersionConfig(): RemoteVersionConfig {
        return withContext(Dispatchers.IO) {
            try {
                if (FirebaseApp.getApps(context).isEmpty()) {
                    return@withContext RemoteVersionConfig()
                }
                val dbId = context.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
                val snapshot = db.collection("app_config").document("version").get().await()
                if (!snapshot.exists()) return@withContext RemoteVersionConfig()
                RemoteVersionConfig(
                    latestVersion = snapshot.getString("latest_version")?.trim().orEmpty()
                        .ifEmpty { BuildConfig.VERSION_NAME },
                    forceUpdate = snapshot.getBoolean("force_update") ?: false,
                    playStorePublished = snapshot.getBoolean("play_store_published") ?: false,
                    huaweiStoreUrl = snapshot.getString("huawei_store_url")?.trim().orEmpty(),
                    amazonStoreUrl = snapshot.getString("amazon_store_url")?.trim().orEmpty(),
                    officialSiteApkUrl = snapshot.getString("official_site_apk_url")?.trim().orEmpty()
                        .ifEmpty { RemoteVersionConfig.DEFAULT_OFFICIAL_APK_URL },
                    enforceOfficialStoreOrigin = snapshot.getBoolean("enforce_store_origin") ?: false,
                    message = snapshot.getString("message")?.trim().orEmpty()
                        .ifEmpty { RemoteVersionConfig.DEFAULT_UPDATE_MESSAGE }
                )
            } catch (_: Exception) {
                RemoteVersionConfig()
            }
        }
    }

    suspend fun triggerUpdateAction() {
        val cfg = _state.value.config
        _state.value = _state.value.copy(statusError = null)

        // Priority 1: Google Play Store
        if (cfg.playStorePublished && isPackageInstalled(PKG_PLAY_STORE)) {
            if (openPlayStoreListing()) return
        }

        // Priority 2: Huawei AppGallery
        if (isValidHttpsUrl(cfg.huaweiStoreUrl) && isPackageInstalled(PKG_HUAWEI_STORE)) {
            if (openExternalUrl(cfg.huaweiStoreUrl)) return
        }

        // Priority 3: Amazon Appstore
        if (isValidHttpsUrl(cfg.amazonStoreUrl) && isPackageInstalled(PKG_AMAZON_STORE)) {
            if (openExternalUrl(cfg.amazonStoreUrl)) return
        }

        // Priority 4: Official HTTPS APK download + FileProvider installer
        if (!isValidHttpsUrl(cfg.officialSiteApkUrl)) {
            _state.value = _state.value.copy(
                statusError = "Lien de téléchargement officiel invalide. Réessayez plus tard."
            )
            return
        }

        // If unknown sources permission is missing on Android 8+, guide user safely first.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                _state.value = _state.value.copy(
                    statusError = "Autorisez l'installation depuis cette source puis appuyez de nouveau sur METTRE À JOUR."
                )
                return
            } catch (_: Exception) {
                // Fall through to downloading or opening URL directly
            }
        }

        downloadAndInstallApk(cfg.officialSiteApkUrl)
    }

    private suspend fun downloadAndInstallApk(apkUrl: String) {
        _state.value = _state.value.copy(
            isDownloadingApk = true,
            downloadProgress = 0f,
            downloadPercent = 0,
            statusError = null
        )

        val resultFile = withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(apkUrl)
                if (!url.protocol.equals("https", ignoreCase = true)) {
                    throw SecurityException("Only HTTPS APK downloads are allowed.")
                }
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                val targetFile = File(updatesDir, "apex-blitz-update.apk")
                if (targetFile.exists()) targetFile.delete()

                connection = (url.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    requestMethod = "GET"
                }
                val code = connection.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }
                val finalProtocol = connection.url?.protocol
                if (!finalProtocol.equals("https", ignoreCase = true)) {
                    throw SecurityException("Redirected to non-HTTPS URL.")
                }

                val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: -1L
                BufferedInputStream(connection.inputStream).use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var read: Int
                        var lastPercent = -1
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPercent) {
                                    lastPercent = pct
                                    _state.value = _state.value.copy(
                                        downloadProgress = pct / 100f,
                                        downloadPercent = pct
                                    )
                                }
                            }
                        }
                        output.flush()
                    }
                }
                _state.value = _state.value.copy(
                    isDownloadingApk = false,
                    downloadProgress = 1f,
                    downloadPercent = 100,
                    readyApkFile = targetFile
                )
                targetFile
            } catch (_: Exception) {
                _state.value = _state.value.copy(
                    isDownloadingApk = false,
                    statusError = "Téléchargement impossible pour l'instant. Ouverture de la page officielle..."
                )
                null
            } finally {
                connection?.disconnect()
            }
        }

        if (resultFile != null && resultFile.exists()) {
            launchApkInstaller(resultFile)
        } else {
            openExternalUrl(apkUrl)
        }
    }

    private fun launchApkInstaller(apkFile: File) {
        try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
        } catch (_: Exception) {
            _state.value = _state.value.copy(
                statusError = "Impossible de lancer l'installateur automatiquement."
            )
        }
    }

    private fun openPlayStoreListing(): Boolean {
        val pkg = context.packageName
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
            .setPackage(PKG_PLAY_STORE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(marketIntent)
            true
        } catch (_: ActivityNotFoundException) {
            openExternalUrl("https://play.google.com/store/apps/details?id=$pkg")
        }
    }

    private fun openExternalUrl(url: String): Boolean {
        if (!isValidHttpsUrl(url)) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun isPackageInstalled(pkgName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(pkgName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(pkgName, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun getInstalledVersionName(): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName ?: BuildConfig.VERSION_NAME
        } catch (_: Exception) {
            BuildConfig.VERSION_NAME
        }
    }

    companion object {
        const val PKG_PLAY_STORE = "com.android.vending"
        const val PKG_HUAWEI_STORE = "com.huawei.appmarket"
        const val PKG_AMAZON_STORE = "com.amazon.venezia"

        val ALLOWED_INSTALLER_PACKAGES = setOf(
            PKG_PLAY_STORE,
            PKG_HUAWEI_STORE,
            PKG_AMAZON_STORE
        )

        /**
         * Compares dotted semantic versions like "1.0.2.5" vs "1.0.2.4".
         * Returns > 0 if v1 > v2, 0 if equal, < 0 if v1 < v2.
         */
        fun compareVersions(v1: String, v2: String): Int {
            val parts1 = v1.trim().removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
            val parts2 = v2.trim().removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(parts1.size, parts2.size)
            for (i in 0 until maxLen) {
                val p1 = parts1.getOrElse(i) { 0 }
                val p2 = parts2.getOrElse(i) { 0 }
                if (p1 != p2) return p1.compareTo(p2)
            }
            return 0
        }

        fun isValidHttpsUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return false
            return try {
                val parsed = URL(trimmed)
                parsed.protocol.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
            } catch (_: Exception) {
                false
            }
        }

        /**
         * Debug/emulator-safe install origin check.
         * Returns true ONLY when release build is explicitly installed outside official stores.
         */
        fun isUnauthorizedInstallOrigin(context: Context): Boolean {
            val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            if (isDebuggable || BuildConfig.DEBUG) return false
            val installer = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getInstallerPackageName(context.packageName)
                }
            } catch (_: Exception) {
                null
            }
            if (installer.isNullOrBlank()) return false // Sideload check only flags known third-party transfer apps unless enforced
            return installer !in ALLOWED_INSTALLER_PACKAGES
        }
    }
}
