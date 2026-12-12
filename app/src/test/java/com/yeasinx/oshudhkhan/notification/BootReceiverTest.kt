package com.yeasinx.oshudhkhan.notification

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootReceiverTest {
    @Test
    fun restoreRemindersAtBootAndWhenThisAppIsUpdated() {
        assertTrue(shouldRestoreReminderAlarms(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(shouldRestoreReminderAlarms(Intent.ACTION_MY_PACKAGE_REPLACED))
        assertFalse(shouldRestoreReminderAlarms(Intent.ACTION_PACKAGE_REPLACED))
        assertFalse(shouldRestoreReminderAlarms(null))
    }
}
