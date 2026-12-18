package com.babudivana.maya

import com.babudivana.maya.licensing.LicenseConstants
import com.babudivana.maya.licensing.LicenseCrypto
import com.babudivana.maya.licensing.LicenseRulesEngine
import com.babudivana.maya.licensing.LicenseStatus
import com.babudivana.maya.licensing.LicenseTier
import com.babudivana.maya.licensing.SupportInquiryType
import com.babudivana.maya.licensing.UserLicenseRecord
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class LicenseSystemUnitTest {

    @Test
    fun ownerEmailVerified_grantsLifetimeOwnerEntitlements() {
        val ent = LicenseRulesEngine.resolveEntitlements(
            record = null,
            signedInEmail = LicenseConstants.VERIFIED_OWNER_EMAIL,
            emailVerified = true
        )
        assertEquals(LicenseTier.OWNER, ent.effectiveTier)
        assertEquals(LicenseStatus.ACTIVE, ent.effectiveStatus)
        assertTrue(ent.hasOwnerAccess)
        assertTrue(ent.hasPremiumAccess)
        assertTrue(ent.canManageLicenses)
        assertNull(ent.remainingDays)
    }

    @Test
    fun unverifiedOwnerEmail_isBlockedFromOwnerAccess() {
        val ent = LicenseRulesEngine.resolveEntitlements(
            record = null,
            signedInEmail = LicenseConstants.VERIFIED_OWNER_EMAIL,
            emailVerified = false
        )
        assertEquals(LicenseTier.FREE, ent.effectiveTier)
        assertFalse(ent.hasOwnerAccess)
        assertFalse(ent.hasPremiumAccess)
    }

    @Test
    fun activeCustomerPremium_resolvesRemainingDaysAndAccess() {
        val now = 1_700_000_000_000L
        val record = UserLicenseRecord(
            userId = "cust_1",
            licenseUsername = "alice",
            tier = "PREMIUM",
            status = "ACTIVE",
            planName = "Monthly Premium",
            maxDevices = 2,
            expiresAt = Timestamp(Date(now + 10L * 86_400_000L))
        )
        val ent = LicenseRulesEngine.resolveEntitlements(
            record = record,
            signedInEmail = "alice@example.com",
            emailVerified = true,
            nowMs = now
        )
        assertEquals(LicenseTier.PREMIUM, ent.effectiveTier)
        assertEquals(LicenseStatus.ACTIVE, ent.effectiveStatus)
        assertTrue(ent.hasPremiumAccess)
        assertFalse(ent.hasOwnerAccess)
        assertEquals(10L, ent.remainingDays)
    }

    @Test
    fun expiredCustomerSubscription_losesPremiumAccess() {
        val now = 1_700_000_000_000L
        val record = UserLicenseRecord(
            userId = "cust_2",
            tier = "PREMIUM",
            status = "ACTIVE",
            expiresAt = Timestamp(Date(now - 60_000L))
        )
        val ent = LicenseRulesEngine.resolveEntitlements(
            record = record,
            signedInEmail = "bob@example.com",
            emailVerified = true,
            nowMs = now
        )
        assertEquals(LicenseStatus.EXPIRED, ent.effectiveStatus)
        assertFalse(ent.hasPremiumAccess)
        assertEquals(0L, ent.remainingDays)
    }

    @Test
    fun suspendedAndRevokedLicenses_blockPremiumAccess() {
        val suspended = LicenseRulesEngine.resolveEntitlements(
            record = UserLicenseRecord(userId = "u1", tier = "PREMIUM", status = "SUSPENDED"),
            signedInEmail = "u1@example.com",
            emailVerified = true
        )
        assertEquals(LicenseStatus.SUSPENDED, suspended.effectiveStatus)
        assertFalse(suspended.hasPremiumAccess)

        val revoked = LicenseRulesEngine.resolveEntitlements(
            record = UserLicenseRecord(userId = "u2", tier = "LIFETIME", status = "REVOKED"),
            signedInEmail = "u2@example.com",
            emailVerified = true
        )
        assertEquals(LicenseStatus.REVOKED, revoked.effectiveStatus)
        assertFalse(revoked.hasPremiumAccess)
    }

    @Test
    fun offlineGracePolicy_respectsExpiryWindow() {
        val now = 1_700_000_000_000L
        val record = UserLicenseRecord(
            userId = "u3",
            tier = "PREMIUM",
            status = "ACTIVE",
            expiresAt = Timestamp(Date(now + 20L * 86_400_000L))
        )
        val withinGrace = LicenseRulesEngine.resolveEntitlements(
            record = record,
            signedInEmail = "u3@example.com",
            emailVerified = true,
            nowMs = now,
            isOffline = true,
            lastVerifiedMs = now - 2L * 3600_000L,
            offlineGraceHours = 72
        )
        assertTrue(withinGrace.hasPremiumAccess)
        assertTrue(withinGrace.isOfflineGrace)

        val pastGrace = LicenseRulesEngine.resolveEntitlements(
            record = record,
            signedInEmail = "u3@example.com",
            emailVerified = true,
            nowMs = now,
            isOffline = true,
            lastVerifiedMs = now - 80L * 3600_000L,
            offlineGraceHours = 72
        )
        assertFalse(pastGrace.hasPremiumAccess)
        assertTrue(pastGrace.offlineGraceExpired)
        assertEquals(LicenseStatus.VERIFICATION_REQUIRED, pastGrace.effectiveStatus)
    }

    @Test
    fun passwordHashing_isSaltedPbkdf2AndVerifiesConstantly() {
        val h1 = LicenseCrypto.hashPasscode("StrongPass!123")
        val h2 = LicenseCrypto.hashPasscode("StrongPass!123")
        assertNotEquals(h1.saltBase64, h2.saltBase64)
        assertNotEquals(h1.hashBase64, h2.hashBase64)
        assertTrue(LicenseCrypto.verifyPasscode("StrongPass!123", h1.saltBase64, h1.hashBase64))
        assertFalse(LicenseCrypto.verifyPasscode("WrongPass!123", h1.saltBase64, h1.hashBase64))
    }

    @Test
    fun activationCode_generationMaskingAndSha256() {
        val code = LicenseCrypto.generateActivationCode()
        assertTrue(code.startsWith("MAYA-"))
        assertEquals(19, code.length)
        val hash = LicenseCrypto.sha256Hex(LicenseCrypto.normalizeActivationCode(code))
        assertEquals(64, hash.length)
        assertTrue(LicenseCrypto.maskActivationCode(code).contains("••••"))
    }

    @Test
    fun validationAndWhatsAppLinkMatchVerifiedSupportNumber() {
        assertNotNull(LicenseRulesEngine.validatePasswordStrength("weak"))
        assertNull(LicenseRulesEngine.validatePasswordStrength("MayaOwner!2026"))
        assertNotNull(LicenseRulesEngine.validateUsername("ab"))
        assertNull(LicenseRulesEngine.validateUsername(LicenseConstants.DEFAULT_OWNER_USERNAME))

        val url = LicenseRulesEngine.buildWhatsAppSupportUrl(
            inquiry = SupportInquiryType.PURCHASE_PREMIUM,
            planName = "Yearly Premium",
            username = "test_user"
        )
        assertTrue(url.startsWith("https://wa.me/919875128744?text="))
    }
}
