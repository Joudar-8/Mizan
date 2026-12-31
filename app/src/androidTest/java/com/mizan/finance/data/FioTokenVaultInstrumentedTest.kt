package com.mizan.finance.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FioTokenVaultInstrumentedTest {
    @Test
    fun tokenIsEncryptedAtRestAndCanBeRemoved() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = FioTokenVault(context)
        val token = "A1".repeat(32)
        vault.clear()

        vault.save(token)
        assertEquals(token, vault.read())

        val stored = context.getSharedPreferences("mizan_secure_bank_credentials", Context.MODE_PRIVATE)
            .getString("fio_api_token_ciphertext", null)
        assertNotEquals(token, stored)
        assertEquals(false, stored?.contains(token) == true)

        vault.clear()
        assertNull(vault.read())
    }
}
