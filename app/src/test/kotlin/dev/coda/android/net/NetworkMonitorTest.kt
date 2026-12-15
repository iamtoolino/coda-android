package dev.coda.android.net

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkMonitorTest {
    /** Online is INTERNET without a detected captive portal; VALIDATED is not required (LAN-only Wi-Fi). */
    @Test fun onlineIsInternetWithoutACaptivePortal() {
        assertTrue("internet (validated or not)", NetworkMonitor.usable(internet = true, captivePortal = false))
        assertFalse("captive portal", NetworkMonitor.usable(internet = true, captivePortal = true))
        assertFalse("no internet capability", NetworkMonitor.usable(internet = false, captivePortal = false))
        assertFalse("no internet capability, portal", NetworkMonitor.usable(internet = false, captivePortal = true))
    }

    /** Waiting screens try again each time the default network becomes validated, not on every update of a validated one. */
    @Test fun becomingValidatedIsReportedOncePerTime() {
        val validation = Validation<String>()
        assertFalse(validation.update("wifi", false))
        assertTrue("validated", validation.update("wifi", true))
        assertFalse("a signal update", validation.update("wifi", true))
        assertFalse("the internet behind it drops", validation.update("wifi", false))
        assertTrue("and returns", validation.update("wifi", true))
        assertTrue("another validated network", validation.update("cell", true))
        assertFalse(validation.update("wifi", false))
        assertTrue("back on an earlier network", validation.update("wifi", true))
        validation.lost()
        assertTrue(validation.update("wifi", true))
    }
}
