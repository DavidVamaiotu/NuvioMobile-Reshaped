package com.nuvio.app.features.autosync.bubble

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AutoSyncBubbleToastsTest {
    @Test
    fun workingShowsWhatIsHappeningNow() {
        assertEquals(
            "Analyzing…" to null,
            AutoSyncBubbleToasts.split(AutoSyncBubbleKind.Working, "Auto Sync • Analyzing…"),
        )
        assertEquals(
            "Syncing to the audio instead…" to null,
            AutoSyncBubbleToasts.split(
                AutoSyncBubbleKind.Working,
                "Auto Sync • No match found • syncing to the audio instead…",
            ),
        )
    }

    @Test
    fun failureKeepsTheRestAsItsExplanation() {
        assertEquals(
            "No embedded subtitles to compare with" to "Subtitle timing not changed",
            AutoSyncBubbleToasts.split(
                AutoSyncBubbleKind.Failure,
                "Auto Sync • No embedded subtitles to compare with • subtitle timing not changed",
            ),
        )
        assertEquals(
            "Subtitles synced" to null,
            AutoSyncBubbleToasts.split(AutoSyncBubbleKind.Success, "Auto Sync • Subtitles synced"),
        )
    }

    @Test
    fun audioSyncMessagesWithoutPartsStayWhole() {
        val text = "Couldn't confirm subtitle sync, restored original timing"
        assertEquals(text to null, AutoSyncBubbleToasts.split(AutoSyncBubbleKind.Failure, text))
    }

    @Test
    fun onlyPostsWhenTurnedOnAndAPlayerIsShowing() {
        var saved: Boolean? = null
        AutoSyncBubbleToasts.installPersistence(load = { false }, save = { saved = it })
        AutoSyncBubbleToasts.attachHost()
        try {
            assertFalse(AutoSyncBubbleToasts.post(AutoSyncBubbleKind.Working, "Auto Sync • Analyzing…"))

            AutoSyncBubbleToasts.setEnabled(true)
            assertEquals(true, saved)
            assertTrue(AutoSyncBubbleToasts.post(AutoSyncBubbleKind.Working, "Auto Sync • Analyzing…"))
            val working = AutoSyncBubbleToasts.current.value!!
            assertTrue(AutoSyncBubbleToasts.post(AutoSyncBubbleKind.Success, "Auto Sync • Subtitles synced"))
            val done = AutoSyncBubbleToasts.current.value!!
            assertEquals(working.session, done.session)

            // A new message after a result starts a new bubble.
            assertTrue(AutoSyncBubbleToasts.post(AutoSyncBubbleKind.Working, "Auto Sync • Analyzing…"))
            assertTrue(AutoSyncBubbleToasts.current.value!!.session != done.session)

            AutoSyncBubbleToasts.finished(done.id) // stale: leaves the new bubble alone
            assertTrue(AutoSyncBubbleToasts.current.value != null)
        } finally {
            AutoSyncBubbleToasts.detachHost()
            AutoSyncBubbleToasts.setEnabled(false)
        }
        assertNull(AutoSyncBubbleToasts.current.value)
        assertFalse(AutoSyncBubbleToasts.post(AutoSyncBubbleKind.Working, "Auto Sync • Analyzing…"))
    }

    @Test
    fun aMessageDuringTheFadeStartsAFreshBubble() {
        AutoSyncBubbleToasts.installPersistence(load = { true }, save = {})
        AutoSyncBubbleToasts.attachHost()
        try {
            assertTrue(AutoSyncBubbleToasts.post(AutoSyncBubbleKind.Working, "Auto Sync • Analyzing…"))
            val working = AutoSyncBubbleToasts.current.value!!
            AutoSyncBubbleToasts.leaving(working.session) // the timed-out bubble starts fading

            assertTrue(AutoSyncBubbleToasts.post(AutoSyncBubbleKind.Working, "Auto Sync • Analyzing…"))
            val fresh = AutoSyncBubbleToasts.current.value!!
            assertTrue(fresh.session != working.session)

            AutoSyncBubbleToasts.finished(working.id) // the old fade ends: the new bubble stays
            assertEquals(fresh, AutoSyncBubbleToasts.current.value)

            // The fresh run keeps its later messages in one bubble.
            assertTrue(AutoSyncBubbleToasts.post(AutoSyncBubbleKind.Success, "Auto Sync • Subtitles synced"))
            assertEquals(fresh.session, AutoSyncBubbleToasts.current.value!!.session)
        } finally {
            AutoSyncBubbleToasts.detachHost()
            AutoSyncBubbleToasts.setEnabled(false)
        }
    }

    @Test
    fun dismissWorkingClearsWorkingBubbleWithoutAffectingResultBubbles() {
        AutoSyncBubbleToasts.installPersistence(load = { true }, save = {})
        AutoSyncBubbleToasts.attachHost()
        try {
            assertTrue(AutoSyncBubbleToasts.post(AutoSyncBubbleKind.Working, "Auto Sync • Analyzing…"))
            val firstWorking = AutoSyncBubbleToasts.current.value!!
            AutoSyncBubbleToasts.dismissWorking()
            assertNull(AutoSyncBubbleToasts.current.value)

            // A later working bubble starts a clean session.
            assertTrue(AutoSyncBubbleToasts.post(AutoSyncBubbleKind.Working, "Auto Sync • Analyzing…"))
            val nextWorking = AutoSyncBubbleToasts.current.value!!
            assertTrue(nextWorking.session != firstWorking.session)

            // Success and Failure result bubbles are never wiped by dismissWorking().
            assertTrue(AutoSyncBubbleToasts.post(AutoSyncBubbleKind.Success, "Auto Sync • Subtitles synced"))
            val success = AutoSyncBubbleToasts.current.value!!
            AutoSyncBubbleToasts.dismissWorking()
            assertEquals(success, AutoSyncBubbleToasts.current.value)

            assertTrue(AutoSyncBubbleToasts.post(AutoSyncBubbleKind.Failure, "Auto Sync • Could not sync"))
            val failure = AutoSyncBubbleToasts.current.value!!
            AutoSyncBubbleToasts.dismissWorking()
            assertEquals(failure, AutoSyncBubbleToasts.current.value)
        } finally {
            AutoSyncBubbleToasts.detachHost()
            AutoSyncBubbleToasts.setEnabled(false)
        }
    }
}
