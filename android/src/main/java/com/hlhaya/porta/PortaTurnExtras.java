package com.hlhaya.porta;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Pure Java state holder for message queueing, interrupted partial replies, live generation
 * timing, and a bounded non-content diagnostic event ring buffer (plus sensitive scrubber).
 */
public final class PortaTurnExtras {
    static final int MAX_QUEUE = 8;
    private static final int MAX_EVENTS = 24;
    private static final Pattern SK_TOKEN = Pattern.compile("\\bsk-[A-Za-z0-9_-]{8,}");
    private static final Pattern BEARER_TOKEN = Pattern.compile("(?i)\\bBearer\\s+[A-Za-z0-9._\\-=+/:]{8,}");
    private static final Pattern JWT_TOKEN = Pattern.compile("\\beyJ[A-Za-z0-9_-]{6,}\\.[A-Za-z0-9_-]{6,}\\.[A-Za-z0-9_-]{6,}");
    private static final Pattern EMAIL_ADDR = Pattern.compile("[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}");

    public static final class Partial {
        public final String prompt;
        public final String text;
        public final String thought;
        public final long elapsedMs;

        Partial(String prompt, String text, String thought, long elapsedMs) {
            this.prompt = prompt == null ? "" : prompt;
            this.text = text == null ? "" : text;
            this.thought = thought == null ? "" : thought;
            this.elapsedMs = Math.max(0L, elapsedMs);
        }
    }

    private final List<String> queue = new ArrayList<>();
    private final ArrayDeque<String> events = new ArrayDeque<>();
    private boolean queuePaused;
    private Partial interrupted;
    private long turnStartedMs;
    private long lastTurnMs;

    public boolean enqueue(String raw) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty() || text.length() > DraftMaterial.MAX_DRAFT || queue.size() >= MAX_QUEUE) {
            return false;
        }
        queue.add(text);
        recordEvent("queue:add");
        return true;
    }

    public String remove(int index) {
        if (index < 0 || index >= queue.size()) return null;
        return queue.remove(index);
    }

    public String takeAt(int index) {
        if (index < 0 || index >= queue.size()) return null;
        String item = queue.remove(index);
        if (queue.isEmpty()) queuePaused = false;
        return item;
    }

    public void clearQueue() {
        queue.clear();
        queuePaused = false;
    }

    public void pauseQueue() {
        if (!queue.isEmpty()) queuePaused = true;
    }

    public void resumeQueue() {
        queuePaused = false;
    }

    public String pollIfActive() {
        if (queuePaused || queue.isEmpty()) return null;
        return queue.remove(0);
    }

    public List<String> queuedSnapshot() {
        return new ArrayList<>(queue);
    }

    public boolean isQueuePaused() {
        return queuePaused;
    }

    public void saveInterrupted(String prompt, String text, String thought, long elapsedMs) {
        if (text == null || text.trim().isEmpty()) return;
        interrupted = new Partial(prompt, text, thought, elapsedMs);
        recordEvent("turn:interrupted");
    }

    public void clearInterrupted() {
        interrupted = null;
    }

    public Partial interrupted() {
        return interrupted;
    }

    public void markTurnStart() {
        turnStartedMs = System.currentTimeMillis();
    }

    public long finishTurn() {
        long elapsed = turnStartedMs > 0L ? Math.max(0L, System.currentTimeMillis() - turnStartedMs) : 0L;
        lastTurnMs = elapsed;
        turnStartedMs = 0L;
        return elapsed;
    }

    public long turnStartedMs() {
        return turnStartedMs;
    }

    public long lastTurnMs() {
        return lastTurnMs;
    }

    public void clearChatTransient() {
        clearQueue();
        interrupted = null;
        turnStartedMs = 0L;
    }

    public void recordEvent(String tag) {
        if (tag == null || tag.trim().isEmpty()) return;
        String stamp = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        String clean = scrubSensitive(tag.trim());
        if (clean.length() > 96) clean = clean.substring(0, 96);
        synchronized (events) {
            while (events.size() >= MAX_EVENTS) events.removeFirst();
            events.addLast(stamp + " " + clean);
        }
    }

    public List<String> recentEvents() {
        synchronized (events) {
            return new ArrayList<>(events);
        }
    }

    public JSONObject toRuntimeJson() throws JSONException {
        JSONArray qArr = new JSONArray();
        for (String item : queue) qArr.put(item);
        JSONObject obj = new JSONObject()
            .put("turnStartedMs", turnStartedMs)
            .put("lastTurnMs", lastTurnMs)
            .put("queuePaused", queuePaused)
            .put("queued", qArr);
        if (interrupted != null) {
            obj.put("interrupted", new JSONObject()
                .put("prompt", interrupted.prompt)
                .put("text", interrupted.text)
                .put("thought", interrupted.thought)
                .put("elapsedMs", interrupted.elapsedMs));
        }
        return obj;
    }

    public static String continuePrompt(Partial partial) {
        if (partial == null || partial.text.trim().isEmpty()) return "请继续刚才中断的回答。";
        String tail = partial.text.trim();
        if (tail.length() > 160) tail = tail.substring(tail.length() - 160);
        return "你刚才的回答中断了，结尾停在：\n「" + tail + "」\n请紧接此处继续完成剩余内容，不要重复已输出部分。";
    }

    public static String scrubSensitive(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String out = SK_TOKEN.matcher(raw).replaceAll("[REDACTED_KEY]");
        out = BEARER_TOKEN.matcher(out).replaceAll("Bearer [REDACTED]");
        out = JWT_TOKEN.matcher(out).replaceAll("[REDACTED_JWT]");
        out = EMAIL_ADDR.matcher(out).replaceAll("[REDACTED_EMAIL]");
        return out;
    }
}
