package com.mizan.finance.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FioRequestThrottleStoreTest {
    @Test
    fun requestIntervalSurvivesStoreRecreationAndAppRestart() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("mizan_fio_request_throttle", Context.MODE_PRIVATE)
            .edit().clear().commit()

        val token = "B".repeat(64)
        val firstProcessStore = FioRequestThrottleStore(context)
        assertEquals(100_000L, firstProcessStore.reserveNextRequest(token, 100_000L, 30_000L))

        // A newly constructed store represents a fresh app process.
        val afterRestartStore = FioRequestThrottleStore(context)
        assertEquals(130_000L, afterRestartStore.reserveNextRequest(token, 100_100L, 30_000L))
        assertEquals(160_000L, FioRequestThrottleStore(context).reserveNextRequest(token, 130_000L, 30_000L))
    }
}
