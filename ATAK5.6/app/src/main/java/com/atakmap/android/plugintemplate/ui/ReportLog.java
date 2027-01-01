package com.atakmap.android.plugintemplate.ui;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What happened to the reports of each button while ATAK is open: how many are being sent,
 * when the last one arrived, and which ones failed and can be tried again. Nothing is written
 * to disk, so this is a retry list and not an offline queue.
 *
 * <p>Use it from one thread. Pure Java, so it's unit-tested off-device.</p>
 *
 * @param <T> the report itself, kept for the retry
 */
public final class ReportLog<T> {

    public enum State { NONE, SENDING, SENT, FAILED }

    private static final long JUST_NOW_MS = 60_000;

    private static final class Entry<T> {
        int sending;
        long sentAt;
        final List<T> failed = new ArrayList<>();
        /** Those of them that did arrive, and only miss their photos. */
        final List<T> photosOnly = new ArrayList<>();
    }

    private final Map<String, Entry<T>> entries = new HashMap<>();
    private int sentCount;

    private Entry<T> entry(String id) {
        return entries.computeIfAbsent(id, key -> new Entry<>());
    }

    public void sending(String id) {
        entry(id).sending++;
    }

    public void sent(String id, long now) {
        Entry<T> e = entry(id);
        e.sending = Math.max(0, e.sending - 1);
        e.sentAt = now;
        sentCount++;
    }

    /** The report itself had arrived before; only its photos were still to be sent. */
    public void photosSent(String id) {
        Entry<T> e = entry(id);
        e.sending = Math.max(0, e.sending - 1);
    }

    public void failed(String id, T report) {
        Entry<T> e = entry(id);
        e.sending = Math.max(0, e.sending - 1);
        e.failed.add(report);
    }

    /** The report arrived but its photos didn't: counted as sent, and kept for a retry. */
    public void sentWithoutPhotos(String id, T report, long now) {
        sent(id, now);
        entry(id).failed.add(report);
        entry(id).photosOnly.add(report);
    }

    /** A retry of only the photos failed again. */
    public void photosFailed(String id, T report) {
        failed(id, report);
        entry(id).photosOnly.add(report);
    }

    public boolean hasFailed(String id) {
        Entry<T> e = entries.get(id);
        return e != null && !e.failed.isEmpty();
    }

    /** The failed reports of one button, which stay in the list. */
    public List<T> failedReports(String id) {
        Entry<T> e = entries.get(id);
        return e == null ? Collections.emptyList() : new ArrayList<>(e.failed);
    }

    /** Forget one failed report. */
    public void removeFailed(String id, T report) {
        Entry<T> e = entries.get(id);
        if (e == null) return;
        e.failed.remove(report);
        e.photosOnly.remove(report);
    }

    /** Take the failed reports of one button out of the list, to send or to delete them. */
    public List<T> takeFailed(String id) {
        Entry<T> e = entries.get(id);
        if (e == null || e.failed.isEmpty()) return Collections.emptyList();
        List<T> taken = new ArrayList<>(e.failed);
        e.failed.clear();
        e.photosOnly.clear();
        return taken;
    }

    /** Every failed report of every button. */
    public List<T> takeAllFailed() {
        List<T> taken = new ArrayList<>();
        for (String id : entries.keySet()) taken.addAll(takeFailed(id));
        return taken;
    }

    public int failedCount() {
        int count = 0;
        for (Entry<T> e : entries.values()) count += e.failed.size();
        return count;
    }

    public int sentCount() {
        return sentCount;
    }

    public void clear() {
        entries.clear();
        sentCount = 0;
    }

    public State state(String id) {
        Entry<T> e = entries.get(id);
        if (e == null) return State.NONE;
        if (e.sending > 0) return State.SENDING;
        if (!e.failed.isEmpty()) return State.FAILED;
        return e.sentAt > 0 ? State.SENT : State.NONE;
    }

    /** The small line on the button, or "" when there is nothing to say. */
    public String text(String id, long now) {
        Entry<T> e = entries.get(id);
        switch (state(id)) {
            case SENDING:
                return "Sending";
            case FAILED:
                if (e.photosOnly.size() == e.failed.size()) return "Retry photo";
                return e.failed.size() == 1
                        ? "Not sent, retry" : e.failed.size() + " not sent, retry";
            case SENT:
                return now - e.sentAt < JUST_NOW_MS ? "Sent just now"
                        : "Sent " + new SimpleDateFormat("HH:mm", Locale.US).format(new Date(e.sentAt));
            default:
                return "";
        }
    }
}
