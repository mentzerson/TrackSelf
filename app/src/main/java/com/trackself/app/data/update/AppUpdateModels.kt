package com.trackself.app.data.update

import java.io.File
import java.net.URI
import java.util.Locale

private val TAG_LEADING_NOISE_REGEX = Regex("^[vV.\\s]+(?=\\d)")

fun normalizeReleaseTag(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val stripped = trimmed.replaceFirst(TAG_LEADING_NOISE_REGEX, "").trim()
    return if (stripped.all { it == 'v' || it == 'V' || it == '.' || it.isWhitespace() }) "" else stripped
}

data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int
) : Comparable<SemVer> {

    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    companion object {
        fun parse(raw: String): SemVer? {
            val cleaned = normalizeReleaseTag(raw)
                .substringBefore('-')
                .substringBefore('+')
                .trim()
            if (cleaned.isEmpty()) return null

            val parts = cleaned.split('.')
            if (parts.size !in 2..3) return null

            val major = parts[0].toIntOrNull()?.takeIf { it >= 0 } ?: return null
            val minor = parts[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
            val patch = if (parts.size == 3) {
                parts[2].toIntOrNull()?.takeIf { it >= 0 } ?: return null
            } else {
                0
            }
            return SemVer(major = major, minor = minor, patch = patch)
        }

        fun isNewerVersion(current: String, candidate: String): Boolean {
            val currentVer = parse(current) ?: return false
            val candidateVer = parse(candidate) ?: return false
            return candidateVer > currentVer
        }
    }
}

data class ReleaseApkAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long?
)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val currentVersion: String) : UpdateCheckState
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckState
    data class Downloading(val release: GitHubReleaseInfo, val progress: Float?) : UpdateCheckState
    data class ReadyToInstall(val release: GitHubReleaseInfo, val apkFile: File) : UpdateCheckState
    data class Error(val message: String) : UpdateCheckState
}

private val ALLOWED_GITHUB_HOSTS = setOf(
    "github.com",
    "api.github.com",
    "objects.githubusercontent.com",
    "release-assets.githubusercontent.com",
    "uploads.github.com"
)

fun isAllowedGitHubUrl(rawUrl: String): Boolean {
    return try {
        val uri = URI(rawUrl.trim())
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase(Locale.ROOT)?.trim() ?: return false
        if (host.isEmpty()) return false
        host in ALLOWED_GITHUB_HOSTS ||
            host.endsWith(".githubusercontent.com") ||
            host.endsWith(".github.com")
    } catch (_: Exception) {
        false
    }
}

fun selectBestApkAsset(assets: List<ReleaseApkAsset>): ReleaseApkAsset? {
    val validApks = assets.filter { asset ->
        asset.name.lowercase(Locale.ROOT).endsWith(".apk") &&
            isAllowedGitHubUrl(asset.downloadUrl)
    }
    if (validApks.isEmpty()) return null

    return validApks.firstOrNull { asset ->
        val lower = asset.name.lowercase(Locale.ROOT)
        lower.contains("release") && !lower.contains("unsigned")
    } ?: validApks.first()
}
