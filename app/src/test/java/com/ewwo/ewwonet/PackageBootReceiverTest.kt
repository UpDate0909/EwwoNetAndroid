package com.ewwo.ewwonet

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageBootReceiverTest {
    @Test
    fun packageReplacedAlwaysAutoStarts() {
        assertTrue(PackageBootReceiver.shouldAutoStart(PackageBootReceiver.ACTION_MY_PACKAGE_REPLACED, false))
        assertTrue(PackageBootReceiver.shouldAutoStart(PackageBootReceiver.ACTION_MY_PACKAGE_REPLACED, true))
    }

    @Test
    fun bootCompletedRespectsManualStop() {
        assertTrue(PackageBootReceiver.shouldAutoStart(PackageBootReceiver.ACTION_BOOT_COMPLETED, false))
        assertFalse(PackageBootReceiver.shouldAutoStart(PackageBootReceiver.ACTION_BOOT_COMPLETED, true))
        assertTrue(PackageBootReceiver.shouldAutoStart(PackageBootReceiver.ACTION_QUICKBOOT_POWERON, false))
        assertFalse(PackageBootReceiver.shouldAutoStart(PackageBootReceiver.ACTION_QUICKBOOT_POWERON, true))
    }

    @Test
    fun unrelatedActionIgnored() {
        assertFalse(PackageBootReceiver.shouldAutoStart("android.intent.action.AIRPLANE_MODE", false))
        assertFalse(PackageBootReceiver.shouldAutoStart(null, false))
    }
}
