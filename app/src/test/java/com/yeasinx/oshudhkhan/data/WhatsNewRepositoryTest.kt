package com.yeasinx.oshudhkhan.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WhatsNewRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun updatedInstallShowsUntilDismissedAndNewNoticesStillAppear() = runBlocking {
        val file = folder.root.resolve("whats_new.preferences_pb")
        withRepository(file, existingInstall = true) { repo ->
            assertTrue(repo.isVisible(REMINDER_NOTICE).first())
            // Leaving the screen without dismissing the notice doesn't mark it handled.
            assertTrue(repo.isVisible(REMINDER_NOTICE).first())
            repo.dismiss(REMINDER_NOTICE)
            assertFalse(repo.isVisible(REMINDER_NOTICE).first())
        }
        withRepository(file, existingInstall = true) { restarted ->
            assertFalse(restarted.isVisible(REMINDER_NOTICE).first())
            assertTrue(restarted.isVisible("next-feature").first())
        }
    }

    @Test
    fun freshInstallSkipsThisNoticeEvenAfterAHotfix() = runBlocking {
        val file = folder.root.resolve("whats_new.preferences_pb")
        withRepository(file, existingInstall = false) { repo ->
            assertFalse(repo.isVisible(REMINDER_NOTICE).first())
        }
        withRepository(file, existingInstall = true) { upgraded ->
            assertFalse(upgraded.isVisible(REMINDER_NOTICE).first())
        }
    }

    private suspend fun withRepository(
        file: File,
        existingInstall: Boolean,
        block: suspend (WhatsNewRepository) -> Unit
    ) {
        val job = SupervisorJob()
        try {
            val store = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job),
                produceFile = { file }
            )
            block(WhatsNewRepository(store) { existingInstall })
        } finally {
            job.cancelAndJoin()
        }
    }

    private companion object {
        const val REMINDER_NOTICE = "reminder-end-dates"
    }
}
