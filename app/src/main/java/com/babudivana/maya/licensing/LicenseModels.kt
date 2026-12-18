package com.babudivana.maya.licensing

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object LicenseConstants {
    const val OWNER_DISPLAY_NAME = "Babu Divana rtx"
    const val DEFAULT_OWNER_USERNAME = "djbkbabudivana-cell"
    const val VERIFIED_OWNER_EMAIL = "djbkbabudivana@gmail.com"
    const val SUPPORT_PHONE_DISPLAY = "+91 9875128744"
    const val SUPPORT_WHATSAPP_DIGITS = "919875128744"
    const val SUPPORT_WHATSAPP_BASE_URL = "https://wa.me/919875128744"
    const val DEFAULT_OFFLINE_GRACE_HOURS = 72
    const val HASH_ALGORITHM = "PBKDF2-HMAC-SHA256"

    const val OWNER_PLAN_ID = "owner_lifetime"
    const val FREE_PLAN_ID = "free_tier"
}

enum class LicenseTier(val code: String, val label: String) {
    FREE("FREE", "Free User"),
    PREMIUM("PREMIUM", "Premium Subscriber"),
    LIFETIME("LIFETIME", "Lifetime Customer"),
    OWNER("OWNER", "Lifetime Professional Owner");

    companion object {
        fun fromCode(code: String?): LicenseTier =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: FREE
    }
}

enum class LicenseStatus(val code: String, val label: String) {
    FREE("FREE", "Free Tier"),
    ACTIVE("ACTIVE", "Active"),
    EXPIRED("EXPIRED", "Expired"),
    SUSPENDED("SUSPENDED", "Suspended"),
    REVOKED("REVOKED", "Revoked"),
    VERIFICATION_REQUIRED("VERIFICATION_REQUIRED", "Verification Required");

    companion object {
        fun fromCode(code: String?): LicenseStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: FREE
    }
}

enum class PaymentVerificationStatus(val code: String, val label: String) {
    NONE("NONE", "None"),
    PENDING_VERIFICATION("PENDING_VERIFICATION", "Pending Verification"),
    VERIFIED("VERIFIED", "Verified"),
    REJECTED("REJECTED", "Rejected"),
    NOT_REQUIRED("NOT_REQUIRED", "Owner Lifetime (Not Required)");

    companion object {
        fun fromCode(code: String?): PaymentVerificationStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: NONE
    }
}

enum class SupportInquiryType(val label: String, val messageTemplate: String) {
    NEW_LICENSE("Request a New License", "Hello Babu Divana rtx, I would like to request a new MAYA AI Premium license."),
    PURCHASE_PREMIUM("Purchase Premium", "Hello Babu Divana rtx, I would like to purchase a MAYA AI Premium plan."),
    ACTIVATE_EXISTING("Activate Existing License", "Hello Babu Divana rtx, I need help activating my existing MAYA AI license."),
    RENEW_SUBSCRIPTION("Renew Subscription", "Hello Babu Divana rtx, I would like to renew my MAYA AI Premium subscription."),
    REPORT_PROBLEM("Report Activation Problem", "Hello Babu Divana rtx, I am experiencing an activation problem in MAYA AI."),
    GENERAL_SUPPORT("Contact License Support", "Hello Babu Divana rtx, I need MAYA AI license support.")
}

@Keep
@IgnoreExtraProperties
data class LicensePublicConfig(
    val ownerBrand: String = LicenseConstants.OWNER_DISPLAY_NAME,
    val supportPhone: String = LicenseConstants.SUPPORT_PHONE_DISPLAY,
    val lifetimeCustomerEnabled: Boolean = true,
    val offlineGraceHours: Int = LicenseConstants.DEFAULT_OFFLINE_GRACE_HOURS,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LicenseOwnerPrivate(
    val ownerUid: String = "",
    val ownerName: String = LicenseConstants.OWNER_DISPLAY_NAME,
    val ownerUsername: String = LicenseConstants.DEFAULT_OWNER_USERNAME,
    val passcodeHash: String = "",
    val passcodeSalt: String = "",
    val hashAlgorithm: String = LicenseConstants.HASH_ALGORITHM,
    val setupCompleted: Boolean = false,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LicensePlan(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val tier: String = "PREMIUM",
    val durationDays: Int = 30,
    val priceInr: Int = 0,
    val maxDevices: Int = 2,
    val isActive: Boolean = true,
    val isLifetime: Boolean = false,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivationCodeRecord(
    @DocumentId val id: String = "",
    val codeHash: String = "",
    val codePreview: String = "",
    val planId: String = "",
    val planName: String = "",
    val tier: String = "PREMIUM",
    val durationDays: Int = 30,
    val maxDevices: Int = 2,
    val status: String = "UNUSED",
    val assignedEmail: String = "",
    val createdByUid: String = "",
    val redeemedByUid: String = "",
    val redeemedByUsername: String = "",
    val createdAt: Timestamp? = null,
    val redeemedAt: Timestamp? = null,
    val codeExpiresAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserLicenseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val licenseUsername: String = "",
    val email: String = "",
    val tier: String = "FREE",
    val status: String = "FREE",
    val planId: String = LicenseConstants.FREE_PLAN_ID,
    val planName: String = "Free Tier",
    val activationCodeHash: String = "",
    val maxDevices: Int = 1,
    val expiresAt: Timestamp? = null,
    val lastVerifiedAt: Timestamp? = null,
    val paymentStatus: String = "NONE",
    val passcodeHash: String = "",
    val passcodeSalt: String = "",
    val hashAlgorithm: String = LicenseConstants.HASH_ALGORITHM,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RegisteredDeviceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceIdHash: String = "",
    val deviceModel: String = "",
    val androidVersion: String = "",
    val appVersion: String = "",
    val status: String = "ACTIVE",
    val registeredAt: Timestamp? = null,
    val lastSeenAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivationHistoryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actorUid: String = "",
    val action: String = "",
    val detail: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentInquiryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val planId: String = "",
    val planName: String = "",
    val amountInr: Int = 0,
    val referenceNote: String = "",
    val status: String = "PENDING_VERIFICATION",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class LicenseEntitlements(
    val effectiveTier: LicenseTier = LicenseTier.FREE,
    val effectiveStatus: LicenseStatus = LicenseStatus.FREE,
    val hasPremiumAccess: Boolean = false,
    val hasOwnerAccess: Boolean = false,
    val canUseAlwaysOnVoice: Boolean = false,
    val canUseOnlinePriorityBrain: Boolean = false,
    val canUseAdvancedBackup: Boolean = false,
    val canManageLicenses: Boolean = false,
    val isOfflineGrace: Boolean = false,
    val offlineGraceExpired: Boolean = false,
    val remainingDays: Long? = null,
    val maxDevices: Int = 1,
    val statusMessage: String = "Free Tier active."
)

data class DefaultPlanSeed(
    val id: String,
    val name: String,
    val description: String,
    val tier: String,
    val durationDays: Int,
    val priceInr: Int,
    val maxDevices: Int,
    val isLifetime: Boolean
)

object LicenseRulesEngine {

    val DEFAULT_PLANS = listOf(
        DefaultPlanSeed(
            id = "monthly_premium",
            name = "Monthly Premium",
            description = "30 days of Always-On Voice Mode, Online Priority AI Brain, and Cloud Backup.",
            tier = "PREMIUM",
            durationDays = 30,
            priceInr = 199,
            maxDevices = 2,
            isLifetime = false
        ),
        DefaultPlanSeed(
            id = "quarterly_premium",
            name = "Quarterly Premium",
            description = "90 days of full MAYA AI Premium access across up to 2 authorized devices.",
            tier = "PREMIUM",
            durationDays = 90,
            priceInr = 499,
            maxDevices = 2,
            isLifetime = false
        ),
        DefaultPlanSeed(
            id = "half_yearly_premium",
            name = "Half-Yearly Premium",
            description = "180 days of full MAYA AI Premium access across up to 3 authorized devices.",
            tier = "PREMIUM",
            durationDays = 180,
            priceInr = 899,
            maxDevices = 3,
            isLifetime = false
        ),
        DefaultPlanSeed(
            id = "yearly_premium",
            name = "Yearly Premium",
            description = "365 days of full MAYA AI Premium access with priority support.",
            tier = "PREMIUM",
            durationDays = 365,
            priceInr = 1499,
            maxDevices = 3,
            isLifetime = false
        ),
        DefaultPlanSeed(
            id = "lifetime_customer",
            name = "Lifetime Customer License",
            description = "One-time customer license (when enabled by Owner) with permanent Premium features.",
            tier = "LIFETIME",
            durationDays = 0,
            priceInr = 3999,
            maxDevices = 4,
            isLifetime = true
        )
    )

    fun resolveEntitlements(
        record: UserLicenseRecord?,
        signedInEmail: String?,
        emailVerified: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        isOffline: Boolean = false,
        lastVerifiedMs: Long = 0L,
        offlineGraceHours: Int = LicenseConstants.DEFAULT_OFFLINE_GRACE_HOURS
    ): LicenseEntitlements {
        val isVerifiedOwnerEmail = emailVerified &&
            signedInEmail.equals(LicenseConstants.VERIFIED_OWNER_EMAIL, ignoreCase = true)

        if (isOffline) {
            val graceWindowMs = offlineGraceHours.coerceAtLeast(0) * 3600_000L
            val graceValid = lastVerifiedMs > 0L && (nowMs - lastVerifiedMs) <= graceWindowMs
            if (!graceValid && !isVerifiedOwnerEmail) {
                return LicenseEntitlements(
                    effectiveTier = LicenseTier.FREE,
                    effectiveStatus = LicenseStatus.VERIFICATION_REQUIRED,
                    isOfflineGrace = false,
                    offlineGraceExpired = true,
                    statusMessage = "Offline grace period expired. Connect to the internet to verify your license."
                )
            }
        }

        // Lifetime Professional Owner always keeps Owner entitlements when signed in as verified Owner
        if (isVerifiedOwnerEmail || (record != null && LicenseTier.fromCode(record.tier) == LicenseTier.OWNER && LicenseStatus.fromCode(record.status) == LicenseStatus.ACTIVE)) {
            return LicenseEntitlements(
                effectiveTier = LicenseTier.OWNER,
                effectiveStatus = LicenseStatus.ACTIVE,
                hasPremiumAccess = true,
                hasOwnerAccess = true,
                canUseAlwaysOnVoice = true,
                canUseOnlinePriorityBrain = true,
                canUseAdvancedBackup = true,
                canManageLicenses = true,
                isOfflineGrace = isOffline,
                remainingDays = null,
                maxDevices = (record?.maxDevices ?: 10).coerceAtLeast(5),
                statusMessage = if (isOffline) {
                    "Lifetime Professional Owner (Offline Grace Mode)."
                } else {
                    "Lifetime Professional Owner License active."
                }
            )
        }

        if (record == null) {
            return LicenseEntitlements(
                effectiveTier = LicenseTier.FREE,
                effectiveStatus = LicenseStatus.FREE,
                statusMessage = "Free User tier active. Activate a license to unlock Premium features."
            )
        }

        val tier = LicenseTier.fromCode(record.tier)
        val rawStatus = LicenseStatus.fromCode(record.status)

        if (rawStatus == LicenseStatus.SUSPENDED) {
            return LicenseEntitlements(
                effectiveTier = tier,
                effectiveStatus = LicenseStatus.SUSPENDED,
                statusMessage = "License suspended. Contact License Support for assistance."
            )
        }
        if (rawStatus == LicenseStatus.REVOKED) {
            return LicenseEntitlements(
                effectiveTier = LicenseTier.FREE,
                effectiveStatus = LicenseStatus.REVOKED,
                statusMessage = "License revoked by administrator."
            )
        }

        if (tier == LicenseTier.LIFETIME && rawStatus == LicenseStatus.ACTIVE) {
            return LicenseEntitlements(
                effectiveTier = LicenseTier.LIFETIME,
                effectiveStatus = LicenseStatus.ACTIVE,
                hasPremiumAccess = true,
                canUseAlwaysOnVoice = true,
                canUseOnlinePriorityBrain = true,
                canUseAdvancedBackup = true,
                isOfflineGrace = isOffline,
                remainingDays = null,
                maxDevices = record.maxDevices.coerceAtLeast(1),
                statusMessage = if (isOffline) "Lifetime Customer License (Offline Grace Mode)." else "Lifetime Customer License active."
            )
        }

        if (tier == LicenseTier.PREMIUM && rawStatus == LicenseStatus.ACTIVE) {
            val expMs = record.expiresAt?.toDate()?.time
            if (expMs != null && expMs <= nowMs) {
                return LicenseEntitlements(
                    effectiveTier = LicenseTier.PREMIUM,
                    effectiveStatus = LicenseStatus.EXPIRED,
                    hasPremiumAccess = false,
                    remainingDays = 0L,
                    maxDevices = record.maxDevices.coerceAtLeast(1),
                    statusMessage = "Subscription expired. Renew your plan to restore Premium access."
                )
            }
            val remaining = expMs?.let { computeRemainingDays(it, nowMs) }
            return LicenseEntitlements(
                effectiveTier = LicenseTier.PREMIUM,
                effectiveStatus = LicenseStatus.ACTIVE,
                hasPremiumAccess = true,
                canUseAlwaysOnVoice = true,
                canUseOnlinePriorityBrain = true,
                canUseAdvancedBackup = true,
                isOfflineGrace = isOffline,
                remainingDays = remaining,
                maxDevices = record.maxDevices.coerceAtLeast(1),
                statusMessage = if (isOffline) {
                    "Premium active (Offline Grace Mode)."
                } else {
                    if (remaining != null) "Premium active ($remaining days remaining)." else "Premium active."
                }
            )
        }

        return LicenseEntitlements(
            effectiveTier = LicenseTier.FREE,
            effectiveStatus = rawStatus,
            statusMessage = "Free User tier active. Activate a license to unlock Premium features."
        )
    }

    fun computeRemainingDays(expiryMs: Long, nowMs: Long = System.currentTimeMillis()): Long {
        val diff = expiryMs - nowMs
        if (diff <= 0L) return 0L
        return (diff + 86_399_999L) / 86_400_000L
    }

    fun validateUsername(username: String): String? {
        val trimmed = username.trim()
        if (trimmed.length < 3) return "Username must be at least 3 characters."
        if (trimmed.length > 40) return "Username cannot exceed 40 characters."
        if (!trimmed.matches(Regex("^[a-zA-Z0-9._-]+$"))) {
            return "Username can contain only letters, digits, dots, underscores, and hyphens."
        }
        return null
    }

    fun validatePasswordStrength(password: String): String? {
        if (password.length < 10) return "Password must be at least 10 characters long."
        if (!password.any { it.isUpperCase() }) return "Password must include at least one uppercase letter."
        if (!password.any { it.isLowerCase() }) return "Password must include at least one lowercase letter."
        if (!password.any { it.isDigit() }) return "Password must include at least one number."
        if (!password.any { !it.isLetterOrDigit() }) return "Password must include at least one special character."
        return null
    }

    fun buildWhatsAppSupportUrl(
        inquiry: SupportInquiryType,
        planName: String? = null,
        username: String? = null
    ): String {
        val details = buildString {
            append(inquiry.messageTemplate)
            if (!planName.isNullOrBlank()) append(" Plan: ").append(planName.trim()).append(".")
            if (!username.isNullOrBlank()) append(" License Username: ").append(username.trim()).append(".")
        }
        val encoded = URLEncoder.encode(details, StandardCharsets.UTF_8.name())
        return "${LicenseConstants.SUPPORT_WHATSAPP_BASE_URL}?text=$encoded"
    }
}
