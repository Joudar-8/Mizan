package com.mizan.finance

import com.mizan.finance.data.FioTokenVault
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FioTokenVaultValidationTest {
    @Test
    fun acceptsExactly64AlphanumericCharacters() {
        assertTrue(FioTokenVault.isValidToken("A".repeat(64)))
        assertTrue(FioTokenVault.isValidToken("0123456789".repeat(6) + "ABCD"))
    }

    @Test
    fun rejectsWrongLengthAndNonAlphanumericCharacters() {
        assertFalse(FioTokenVault.isValidToken("A".repeat(63)))
        assertFalse(FioTokenVault.isValidToken("A".repeat(65)))
        assertFalse(FioTokenVault.isValidToken("A".repeat(63) + " "))
        assertFalse(FioTokenVault.isValidToken("A".repeat(63) + "/"))
    }
}
