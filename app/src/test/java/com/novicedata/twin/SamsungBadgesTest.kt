package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Test

/** Samsung's badge warehouse (27.b.8.11.47): the merge of its counts with the shade's tally. */
class SamsungBadgesTest {
    private val kakao = "com.kakao.talk"
    private val mail = "com.example.mail"

    @Test fun `a provider count replaces the tally for its package`() {
        assertEquals(mapOf(kakao to 173, mail to 2),
            SamsungBadges.mergeCounts(mapOf(kakao to 3, mail to 2), mapOf(kakao to 173), emptyMap()))
    }

    @Test fun `a provider count with no tally still shows`() {
        assertEquals(mapOf(kakao to 173),
            SamsungBadges.mergeCounts(emptyMap(), mapOf(kakao to 173), emptyMap()))
    }

    @Test fun `a provider count of zero clears the tally`() {
        assertEquals(emptyMap<String, Int>(),
            SamsungBadges.mergeCounts(mapOf(kakao to 3), mapOf(kakao to 0), emptyMap()))
    }

    @Test fun `a package the provider says nothing about keeps its tally`() {
        assertEquals(mapOf(kakao to 3, mail to 5),
            SamsungBadges.mergeCounts(mapOf(kakao to 3), mapOf(mail to 5), emptyMap()))
    }

    @Test fun `no provider rows leaves the tally untouched`() {
        val posted = mapOf(kakao to 3, mail to 2)
        assertEquals(posted, SamsungBadges.mergeCounts(posted, emptyMap(), emptyMap()))
    }

    @Test fun `a cleared provider count stays hidden until it rises past what was cleared`() {
        assertEquals(emptyMap<String, Int>(),
            SamsungBadges.mergeCounts(emptyMap(), mapOf(kakao to 173), mapOf(kakao to 173)))
        assertEquals(mapOf(kakao to 174),
            SamsungBadges.mergeCounts(emptyMap(), mapOf(kakao to 174), mapOf(kakao to 173)))
    }

    @Test fun `profile copies keep their tally`() {
        assertEquals(mapOf("$kakao@10" to 4, kakao to 173),
            SamsungBadges.mergeCounts(mapOf("$kakao@10" to 4, kakao to 3), mapOf(kakao to 173), emptyMap()))
    }

    @Test fun `a provider count is exact, so its key never shows a dot`() {
        assertEquals(setOf(mail),
            SamsungBadges.mergeDots(setOf(kakao, mail), mapOf(kakao to 173)))
    }

    @Test fun `a zero provider count leaves the dot alone, the badge itself is gone with the count`() {
        assertEquals(setOf(kakao),
            SamsungBadges.mergeDots(setOf(kakao), mapOf(kakao to 0)))
    }

    @Test fun `a cleared entry lives only while the provider still holds at or below what was cleared`() {
        assertEquals(mapOf(kakao to 173),
            SamsungBadges.pruneCleared(mapOf(kakao to 173, mail to 5), mapOf(kakao to 100, mail to 6)))
        assertEquals(emptyMap<String, Int>(),
            SamsungBadges.pruneCleared(mapOf(kakao to 173), emptyMap()))
        assertEquals(emptyMap<String, Int>(),
            SamsungBadges.pruneCleared(mapOf(kakao to 173), mapOf(kakao to 0)))
    }
}
