package com.lumen.player.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.lumen.player.BuildConfig
import java.io.File
import java.security.MessageDigest

data class IntegrityReport(
    val ok: Boolean,
    val reason: String = "",
    val runtimeCertSha256: String = ""
)

/**
 * Runtime integrity & update APK signature verifier.
 * Detects third-party APK repackaging, signature replacement, or injected debuggable flags in Release builds,
 * and ensures downloaded update APKs carry the same official signing certificate before installer launch.
 */
object AppIntegrityGuard {

    private const val EXPECTED_PACKAGE_NAME = "com.lumen.player"

    fun verify(context: Context): IntegrityReport {
        val runtimeCert = getInstalledCertSha256(context)
        if (BuildConfig.DEBUG) {
            return IntegrityReport(ok = true, runtimeCertSha256 = runtimeCert)
        }

        if (context.packageName != EXPECTED_PACKAGE_NAME) {
            return IntegrityReport(
                ok = false,
                reason = "Application ID mismatch (${context.packageName})",
                runtimeCertSha256 = runtimeCert
            )
        }

        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggable) {
            return IntegrityReport(
                ok = false,
                reason = "Release build tampered with debuggable flag",
                runtimeCertSha256 = runtimeCert
            )
        }

        val expectedCert = BuildConfig.EXPECTED_CERT_SHA256.trim()
        if (expectedCert.isNotBlank() && !runtimeCert.equals(expectedCert, ignoreCase = true)) {
            return IntegrityReport(
                ok = false,
                reason = "Signing certificate mismatch",
                runtimeCertSha256 = runtimeCert
            )
        }

        return IntegrityReport(ok = true, runtimeCertSha256 = runtimeCert)
    }

    fun verifyUpdateApkMatchesApp(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || !apkFile.isFile) return false
        val currentCert = getInstalledCertSha256(context)
        if (currentCert.isBlank()) return false
        val updateCert = getArchiveCertSha256(context, apkFile)
        return updateCert.isNotBlank() && updateCert.equals(currentCert, ignoreCase = true)
    }

    private fun getInstalledCertSha256(context: Context): String {
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
            }
        }.getOrNull()
        return extractCertSha256(pkgInfo)
    }

    private fun getArchiveCertSha256(context: Context, apkFile: File): String {
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
            }
        }.getOrNull()
        return extractCertSha256(pkgInfo)
    }

    private fun extractCertSha256(pkgInfo: PackageInfo?): String {
        val signingInfo = pkgInfo?.signingInfo ?: return ""
        val signers = if (signingInfo.hasMultipleSigners()) {
            signingInfo.apkContentsSigners
        } else {
            signingInfo.signingCertificateHistory
        }
        val firstCert = signers?.firstOrNull() ?: return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(firstCert.toByteArray())
        return digest.joinToString("") { "%02X".format(it) }
    }
}
