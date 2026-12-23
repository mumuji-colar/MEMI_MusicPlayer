package com.mmc.merimusicplayer.core.player.persistence

import com.mmc.merimusicplayer.data.local.media.LocalMediaMetadataWriteOutcome
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSingleSongWriteOutcomeTest {
    @Test
    fun `single song edits accept committed audio and verified sidecar writes`() {
        assertTrue(isAcceptedSingleSongWriteOutcome(LocalMediaMetadataWriteOutcome.SUCCESS))
        assertTrue(isAcceptedSingleSongWriteOutcome(LocalMediaMetadataWriteOutcome.SIDECAR_ONLY))
    }

    @Test
    fun `single song edits reject unwritten and failed writes`() {
        for (outcome in LocalMediaMetadataWriteOutcome.entries) {
            if (outcome == LocalMediaMetadataWriteOutcome.SUCCESS ||
                outcome == LocalMediaMetadataWriteOutcome.SIDECAR_ONLY
            ) continue
            assertFalse("$outcome must not be published", isAcceptedSingleSongWriteOutcome(outcome))
        }
    }
}
