package com.atakmap.android.plugintemplate.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class ReportLogTest {

    private final ReportLog<String> log = new ReportLog<>();
    private final long now = 1_700_000_000_000L;

    @Test public void followsOneReport() {
        assertEquals("", log.text("fire", now));
        log.sending("fire");
        assertEquals("Sending", log.text("fire", now));
        log.sent("fire", now);
        assertEquals("Sent just now", log.text("fire", now + 59_000));
        assertTrue(log.text("fire", now + 61_000).matches("Sent \\d\\d:\\d\\d"));
        assertEquals("another button is untouched", ReportLog.State.NONE, log.state("road"));
        assertEquals(1, log.sentCount());
    }

    @Test public void failedReportsWaitForARetry() {
        log.sending("fire");
        log.failed("fire", "a");
        assertEquals("Not sent, retry", log.text("fire", now));
        log.sending("fire");
        log.failed("fire", "b");
        assertEquals("2 not sent, retry", log.text("fire", now));
        assertEquals(2, log.failedCount());

        assertEquals(Arrays.asList("a", "b"), log.takeFailed("fire"));
        assertFalse(log.hasFailed("fire"));
        log.sending("fire");
        log.sending("fire");
        log.sent("fire", now);
        assertEquals("one is still on its way", ReportLog.State.SENDING, log.state("fire"));
        log.failed("fire", "b");
        assertEquals("a failure shows even when another was sent", ReportLog.State.FAILED, log.state("fire"));
    }

    @Test public void missingPhotosAreRetriedWithoutCountingTwice() {
        log.sending("road");
        log.sentWithoutPhotos("road", "a", now);
        assertEquals("Retry photo", log.text("road", now));
        log.takeFailed("road");
        log.sending("road");
        log.photosFailed("road", "a");
        assertEquals("Retry photo", log.text("road", now));
        log.takeFailed("road");
        log.sending("road");
        log.photosSent("road");
        assertEquals(ReportLog.State.SENT, log.state("road"));
        assertEquals(1, log.sentCount());
    }

    @Test public void clearForgetsEverything() {
        log.sending("fire");
        log.failed("fire", "a");
        assertEquals(Collections.singletonList("a"), log.takeAllFailed());
        log.clear();
        assertEquals(0, log.failedCount());
        assertEquals(ReportLog.State.NONE, log.state("fire"));
    }

    @Test public void oneReportCanBeForgottenAndTheRestStays() {
        log.failed("fire", "may have arrived");
        log.failed("fire", "never left");
        assertEquals(Arrays.asList("may have arrived", "never left"), log.failedReports("fire"));
        assertEquals("looking takes nothing out", 2, log.failedCount());

        log.removeFailed("fire", "may have arrived");
        assertEquals("Not sent, retry", log.text("fire", now));
        assertEquals(Collections.singletonList("never left"), log.takeFailed("fire"));
        assertEquals(Collections.emptyList(), log.failedReports("unknown button"));
    }

    @Test public void forgettingAReportKeepsThePhotoCountRight() {
        log.sentWithoutPhotos("road", "photo missing", now);
        log.failed("road", "never left");
        assertEquals("2 not sent, retry", log.text("road", now));
        log.removeFailed("road", "never left");
        assertEquals("Retry photo", log.text("road", now));
    }
}
