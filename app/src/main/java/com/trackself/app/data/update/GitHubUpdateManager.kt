package com.trackself.app.data.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.trackself.app.BuildConfig
import com.trackself.app.data.prefs.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** A last check in the future means the clock was set back: check again instead of waiting. */
internal fun isAutoCheckDue(lastCheckedAt: Long, now: Long): Boolean =
    lastCheckedAt > now || now - lastCheckedAt >= GitHubUpdateManager.AUTO_CHECK_COOLDOWN_MS

/** Android's `optString` turns an explicit JSON null into "null": only keep real strings. */
internal fun cleanJsonString(value: Any?): String = (value as? String)?.trim().orEmpty()

private fun JSONObject.optCleanString(key: String): String = cleanJsonString(opt(key))

class GitHubUpdateManager(
    private val context: Context,
    private val preferences: UserPreferences,
    private val appScope: CoroutineScope,
    private val githubRepo: String = BuildConfig.GITHUB_REPO,
    val currentVersion: String = BuildConfig.VERSION_NAME
) {
    private val checkMutex = Mutex()
    private val downloadMutex = Mutex()

    private val _state = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val state: StateFlow<UpdateCheckState> = _state.asStateFlow()

    private val _popupRelease = MutableStateFlow<GitHubReleaseInfo?>(null)
    val popupRelease: StateFlow<GitHubReleaseInfo?> = _popupRelease.asStateFlow()

    fun checkForUpdates(manual: Boolean) {
        appScope.launch(Dispatchers.IO) {
            if (!checkMutex.tryLock()) return@launch
            try {
                if (_state.value is UpdateCheckState.Downloading) return@launch

                if (!manual) {
                    val lastCheckedAt = preferences.getLastUpdateCheckAt()
                    if (!isAutoCheckDue(lastCheckedAt, System.currentTimeMillis())) {
                        return@launch
                    }
                } else {
                    _state.value = UpdateCheckState.Checking
                }

                val release = fetchLatestRelease()
                preferences.setLastUpdateCheckAt(System.currentTimeMillis())

                if (release == null) {
                    _state.value = if (manual) {
                        UpdateCheckState.UpToDate(currentVersion)
                    } else {
                        UpdateCheckState.Idle
                    }
                    return@launch
                }

                if (SemVer.isNewerVersion(currentVersion, release.versionName)) {
                    _state.value = UpdateCheckState.UpdateAvailable(release)
                    val dismissedTag = preferences.getDismissedUpdateTag()
                    if (manual || dismissedTag != release.tagName) {
                        _popupRelease.value = release
                    }
                } else {
                    _state.value = if (manual) {
                        UpdateCheckState.UpToDate(currentVersion)
                    } else {
                        UpdateCheckState.Idle
                    }
                }
            } catch (e: RateLimitException) {
                _state.value = if (manual) {
                    UpdateCheckState.Error("Limite GitHub atteinte, réessaie plus tard.")
                } else {
                    UpdateCheckState.Idle
                }
            } catch (_: IOException) {
                _state.value = if (manual) {
                    UpdateCheckState.Error("Impossible de vérifier les mises à jour (vérifie ta connexion).")
                } else {
                    UpdateCheckState.Idle
                }
            } catch (_: Exception) {
                _state.value = if (manual) {
                    UpdateCheckState.Error("Impossible de vérifier les mises à jour pour le moment.")
                } else {
                    UpdateCheckState.Idle
                }
            } finally {
                checkMutex.unlock()
            }
        }
    }

    fun showUpdatePopup(release: GitHubReleaseInfo) {
        _popupRelease.value = release
    }

    fun dismissPopup() {
        _popupRelease.value = null
    }

    fun ignoreRelease(tagName: String) {
        _popupRelease.value = null
        appScope.launch(Dispatchers.IO) {
            preferences.setDismissedUpdateTag(tagName)
        }
    }

    fun downloadAndInstall(
        release: GitHubReleaseInfo,
        onRequestInstallPermission: () -> Unit,
        onOpenBrowserFallback: (String) -> Unit
    ) {
        val downloadUrl = release.apkDownloadUrl
        if (downloadUrl.isNullOrBlank() || !isAllowedGitHubUrl(downloadUrl)) {
            onOpenBrowserFallback(release.htmlUrl)
            return
        }

        appScope.launch(Dispatchers.IO) {
            if (!downloadMutex.tryLock()) return@launch
            try {
                _state.value = UpdateCheckState.Downloading(release, progress = null)
                val apkFile = downloadApkFile(release, downloadUrl)
                _state.value = UpdateCheckState.ReadyToInstall(release, apkFile)
                withContext(Dispatchers.Main) {
                    installDownloadedApk(apkFile, onRequestInstallPermission)
                }
            } catch (_: Exception) {
                _state.value = UpdateCheckState.Error(
                    "Échec du téléchargement de la mise à jour."
                )
            } finally {
                downloadMutex.unlock()
            }
        }
    }

    fun installDownloadedApk(
        apkFile: File,
        onRequestInstallPermission: () -> Unit
    ) {
        if (!apkFile.exists()) {
            _state.value = UpdateCheckState.Error("Le fichier APK téléchargé est introuvable.")
            return
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            onRequestInstallPermission()
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    private fun fetchLatestRelease(): GitHubReleaseInfo? {
        val endpoint = "https://api.github.com/repos/$githubRepo/releases/latest"
        val connection = openGitHubConnection(endpoint, accept = "application/vnd.github+json")
        return try {
            val code = connection.responseCode
            when (code) {
                HttpURLConnection.HTTP_NOT_FOUND -> return null
                HttpURLConnection.HTTP_FORBIDDEN -> throw RateLimitException()
                in 200..299 -> Unit
                else -> throw IOException("GitHub HTTP $code")
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseReleaseJson(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseReleaseJson(jsonText: String): GitHubReleaseInfo? {
        val json = JSONObject(jsonText)
        if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
            return null
        }
        val tagName = json.optCleanString("tag_name")
        if (tagName.isEmpty()) return null

        val versionName = normalizeReleaseTag(tagName)
        if (versionName.isEmpty()) return null
        val title = json.optCleanString("name").ifEmpty { "TrackSelf v$versionName" }
        val notes = json.optCleanString("body")
        val rawHtmlUrl = json.optCleanString("html_url")
        val htmlUrl = if (isAllowedGitHubUrl(rawHtmlUrl)) {
            rawHtmlUrl
        } else {
            "https://github.com/$githubRepo/releases"
        }

        val assetsArray = json.optJSONArray("assets")
        val assets = buildList {
            if (assetsArray != null) {
                for (i in 0 until assetsArray.length()) {
                    val obj = assetsArray.optJSONObject(i) ?: continue
                    val name = obj.optCleanString("name")
                    val url = obj.optCleanString("browser_download_url")
                    val size = obj.optLong("size", -1L)
                    if (name.isNotEmpty() && url.isNotEmpty()) {
                        add(ReleaseApkAsset(name = name, downloadUrl = url, sizeBytes = size))
                    }
                }
            }
        }
        val bestApk = selectBestApkAsset(assets)

        return GitHubReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            title = title,
            releaseNotes = notes,
            htmlUrl = htmlUrl,
            apkDownloadUrl = bestApk?.downloadUrl,
            apkFileName = bestApk?.name,
            apkSizeBytes = bestApk?.sizeBytes?.takeIf { it > 0L }
        )
    }

    private fun downloadApkFile(release: GitHubReleaseInfo, initialUrl: String): File {
        val updatesDir = File(context.cacheDir, "apk_updates")
        if (!updatesDir.exists()) {
            updatesDir.mkdirs()
        } else {
            updatesDir.listFiles()?.forEach { it.delete() }
        }

        val partFile = File(updatesDir, "trackself-update.apk.part")
        val finalFile = File(updatesDir, "trackself-update.apk")

        var currentUrl = initialUrl
        var redirects = 0
        var connection: HttpsURLConnection? = null

        try {
            while (true) {
                if (!isAllowedGitHubUrl(currentUrl)) {
                    throw SecurityException("URL de redirection non autorisée.")
                }
                val conn = openGitHubConnection(currentUrl, accept = "application/octet-stream")
                connection = conn
                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    if (redirects >= MAX_REDIRECTS) {
                        throw IOException("Trop de redirections.")
                    }
                    val location = conn.getHeaderField("Location")
                        ?: throw IOException("Redirection invalide.")
                    val nextUrl = URL(URL(currentUrl), location).toString()
                    conn.disconnect()
                    connection = null
                    currentUrl = nextUrl
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    throw IOException("HTTP $code lors du téléchargement.")
                }

                val declaredLength = conn.contentLengthLong.takeIf { it > 0L }
                    ?: release.apkSizeBytes
                if (declaredLength != null && declaredLength > MAX_APK_BYTES) {
                    throw IOException("APK trop volumineux.")
                }

                var totalRead = 0L
                var lastProgressEmit = -1
                val buffer = ByteArray(16 * 1024)

                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalRead += read
                            if (totalRead > MAX_APK_BYTES) {
                                throw IOException("Taille maximale d'APK dépassée.")
                            }
                            output.write(buffer, 0, read)
                            if (declaredLength != null && declaredLength > 0L) {
                                val pct = ((totalRead * 100L) / declaredLength).toInt().coerceIn(0, 100)
                                if (pct != lastProgressEmit) {
                                    lastProgressEmit = pct
                                    _state.value = UpdateCheckState.Downloading(
                                        release = release,
                                        progress = pct / 100f
                                    )
                                }
                            }
                        }
                    }
                }
                break
            }

            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            return finalFile
        } catch (e: Exception) {
            partFile.delete()
            finalFile.delete()
            throw e
        } finally {
            connection?.disconnect()
        }
    }

    private fun openGitHubConnection(urlString: String, accept: String): HttpsURLConnection {
        if (!isAllowedGitHubUrl(urlString)) {
            throw SecurityException("Domaine non autorisé.")
        }
        val conn = (URL(urlString).openConnection() as HttpsURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", accept)
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "TrackSelf/$currentVersion")
        }
        return conn
    }

    private class RateLimitException : IOException()

    companion object {
        const val AUTO_CHECK_COOLDOWN_MS: Long = 12L * 60 * 60 * 1000
        const val MAX_APK_BYTES: Long = 100L * 1024 * 1024
        private const val MAX_REDIRECTS = 5
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 20_000
    }
}
