package com.vanilletee.peek.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Manages app setup requirements: link handling and permissions.
 *
 * This manager provides utilities to check and configure the app's ability to:
 * - Handle TikTok and Instagram links via App Links
 * - Access notification permissions for download notifications
 *
 * Android 12+ Restrictions:
 * On Android 12 (API 31) and above, apps cannot programmatically force ownership
 * of web domains they don't control. Users must manually enable "Open supported links"
 * in the system settings for the app.
 *
 * Principles applied:
 * - SRP: Centralizes setup verification and configuration logic
 * - Least Astonishment: Explicitly handles Android's App Link restrictions
 * - KISS: Simple check/request interface
 * - Principle of Least Privilege: Only requests necessary permissions
 *
 * @see DomainVerificationManager for Android 12+ domain verification
 */
object AppSetupManager {

    /**
     * Checks if the app is approved to handle the required web domains.
     *
     * On Android 12+ (API 31+):
     * - Apps cannot programmatically "force" ownership of external domains
     * - Users MUST manually enable "Open supported links" in app settings
     * - This method checks if user has granted this permission
     *
     * On Android 11 and below:
     * - Intent filters usually suffice or prompt via disambiguation dialog
     * - Returns true by default
     *
     * Verified Domains:
     * - www.tiktok.com
     * - www.instagram.com
     *
     * Domain States:
     * - DOMAIN_STATE_NONE (0): Not configured
     * - DOMAIN_STATE_SELECTED (1): User manually approved (what we check for)
     * - DOMAIN_STATE_VERIFIED (2): Verified via Digital Asset Links (unlikely for external domains)
     *
     * @param context Android context for accessing system services
     * @return true if link handling is allowed, false if user needs to enable it manually
     */
    fun isLinkHandlingAllowed(context: Context): Boolean {
        // Pre-Android 12: No explicit domain verification required
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return true
        }

        return checkDomainVerificationStatus(context)
    }

    /**
     * Checks the domain verification status for Android 12+.
     *
     * @param context Android context
     * @return true if any key domain is selected or verified, false otherwise
     */
    private fun checkDomainVerificationStatus(context: Context): Boolean {
        val manager = context.getSystemService(DomainVerificationManager::class.java)
            ?: return true // Service unavailable, assume allowed

        return try {
            val userState = manager.getDomainVerificationUserState(context.packageName)
                ?: return true // No state available, assume allowed

            val hostToStateMap = userState.hostToStateMap

            // Check key domains - if TikTok is enabled, usually all configured domains are
            val tiktokState = hostToStateMap["www.tiktok.com"]

            tiktokState == DomainVerificationUserState.DOMAIN_STATE_SELECTED ||
                   tiktokState == DomainVerificationUserState.DOMAIN_STATE_VERIFIED
        } catch (e: Exception) {
            // If verification check fails, assume allowed to avoid blocking functionality
            true
        }
    }

    /**
     * Opens the system settings for "Open by default" / App Links configuration.
     *
     * On Android 12+ (API 31+):
     * - Opens ACTION_APP_OPEN_BY_DEFAULT_SETTINGS
     * - Shows dedicated App Links settings screen
     * - User can enable "Open supported links" toggle
     *
     * On Android 11 and below:
     * - Opens ACTION_APPLICATION_DETAILS_SETTINGS
     * - Shows general app info screen
     *
     * @param context Android context
     */
    fun openLinkSettings(context: Context) {
        val intent = createLinkSettingsIntent(context)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // Fallback to general app settings if specific intent fails
            openGeneralAppSettings(context)
        }
    }

    /**
     * Creates the appropriate intent for link settings based on Android version.
     *
     * @param context Android context
     * @return Intent to open link settings
     */
    private fun createLinkSettingsIntent(context: Context): Intent {
        val packageUri = Uri.parse("package:${context.packageName}")

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, packageUri)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
        }
    }

    /**
     * Opens the general app settings as a fallback.
     *
     * @param context Android context
     */
    private fun openGeneralAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        context.startActivity(intent)
    }

    /**
     * Checks if notification permission is granted.
     *
     * Required for:
     * - Download completion notifications
     * - Download progress notifications
     *
     * On Android 13+ (API 33+):
     * - POST_NOTIFICATIONS permission is required
     * - Must be explicitly requested at runtime
     *
     * On Android 12 and below:
     * - Notifications are allowed by default
     * - No explicit permission required
     *
     * @param context Android context
     * @return true if notification permission is granted or not required, false otherwise
     */
    fun hasNotificationPermission(context: Context): Boolean {
        // Pre-Android 13: Notifications allowed by default
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true
        }

        return checkNotificationPermission(context)
    }

    /**
     * Checks the POST_NOTIFICATIONS permission status for Android 13+.
     *
     * @param context Android context
     * @return true if permission is granted, false otherwise
     */
    private fun checkNotificationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Opens the system settings for app notifications.
     *
     * Allows users to manually enable notification permissions if previously denied.
     *
     * @param context Android context
     */
    fun openNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }

        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // Fallback to general settings if specific intent fails
            openGeneralAppSettings(context)
        }
    }
}
