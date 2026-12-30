package com.deepwork.blocker.domain

import com.deepwork.blocker.data.prefs.FocusPreferences
import com.deepwork.blocker.data.prefs.FocusSettingsState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProofValidatorAndStateTest {

    @Test
    fun `rejects short explanation under 40 characters`() {
        val result = ProofValidator.validate(
            category = "Client Work",
            explanation = "Need instagram now please",
            proofImagePath = "/tmp/valid.jpg",
            proofReference = null,
            imageFileChecker = { true }
        )
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("40 characters") })
    }

    @Test
    fun `rejects repeated character gibberish and keyboard mash`() {
        val repeated = ProofValidator.validate(
            category = "CA Study",
            explanation = "aaaaaaa bbbbbbb ccccccc ddddddd eeeeeee fffffff ggggggg",
            proofImagePath = "/tmp/valid.jpg",
            proofReference = null,
            imageFileChecker = { true }
        )
        assertFalse(repeated.isValid)

        val mash = ProofValidator.validate(
            category = "CA Study",
            explanation = "asdfghjkl qwertyuiop need to check something urgent right now today",
            proofImagePath = "/tmp/valid.jpg",
            proofReference = null,
            imageFileChecker = { true }
        )
        assertFalse(mash.isValid)
    }

    @Test
    fun `rejects missing image and invalid reference`() {
        val result = ProofValidator.validate(
            category = "Client Work",
            explanation = "Need to reply to client message regarding invoice approval for Q4 audit.",
            proofImagePath = null,
            proofReference = "abc",
            imageFileChecker = { false }
        )
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("Attach a valid proof photo") })
    }

    @Test
    fun `accepts valid explanation with structured reference ID`() {
        val result = ProofValidator.validate(
            category = "Client Work",
            explanation = "Need to confirm design approval sent by client on Instagram DM for delivery.",
            proofImagePath = null,
            proofReference = "INV-2026-409",
            imageFileChecker = { false }
        )
        assertTrue(result.isValid)
        assertTrue(result.errors.isEmpty())
    }

    @Test
    fun `accepts valid explanation with verified image file`() {
        val result = ProofValidator.validate(
            category = "CA Study",
            explanation = "Watching an urgent ICAI tax amendment lecture link shared by my faculty.",
            proofImagePath = "/data/user/0/com.deepwork.blocker/files/proofs/proof_1.jpg",
            proofReference = null,
            imageFileChecker = { true }
        )
        assertTrue(result.isValid)
    }

    @Test
    fun `anti-bypass settings lock enforces 24-hour cooldown and 10-minute override`() {
        val now = 1_700_000_000_000L
        val locked = FocusSettingsState(strictLockProtection = true)
        assertFalse(locked.canModifyProtectedSettings(now))

        val duringCooldown = locked.copy(
            settingsCooldownTargetMillis = now + FocusPreferences.COOLDOWN_DURATION_MS
        )
        assertFalse(duringCooldown.canModifyProtectedSettings(now + 10_000L))
        assertTrue(duringCooldown.canModifyProtectedSettings(now + FocusPreferences.COOLDOWN_DURATION_MS + 1_000L))

        val withOverride = locked.copy(
            settingsOverrideUntilMillis = now + FocusPreferences.EMERGENCY_PASS_DURATION_MS
        )
        assertTrue(withOverride.canModifyProtectedSettings(now + 60_000L))
        assertFalse(withOverride.canModifyProtectedSettings(now + FocusPreferences.EMERGENCY_PASS_DURATION_MS + 1_000L))
    }
}
