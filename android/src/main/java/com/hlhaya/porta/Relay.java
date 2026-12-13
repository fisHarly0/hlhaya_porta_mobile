package com.hlhaya.porta;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONArray;
import org.json.JSONObject;

final class Relay {
    static class Problem extends Exception {
        Problem(String message) { super(message); }
    }

    static String base(String input) throws Problem {
        try {
            URI u = new URI(input.trim());
            if ("https".equalsIgnoreCase(u.getScheme()) && u.getHost() != null &&
                    u.getRawUserInfo() == null && u.getRawQuery() == null &&
                    u.getRawFragment() == null && u.getPort() != 0 && u.getPort() <= 65535 &&
                    u.getRawPath().matches("(/[a-zA-Z0-9_-]+)*/?")) {
                String url = u.toASCIIString().replaceFirst("/$", "");
                return url.endsWith("/v1") ? url : url + "/v1";
            }
        } catch (Exception ignored) { }
        throw new Problem("请输入 HTTPS 服务地址，可包含 /v1，不能含账号、参数或片段。");
    }

    static void checkKey(String key) throws Problem {
        if (!key.matches("[!-~]{1,1024}")) throw new Problem("请填写有效的 API Key，不要包含空格。");
    }

    static String[] models(JSONObject data) throws Problem {
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        JSONArray rows = data.optJSONArray("data");
        if (rows != null) for (int i = 0; i < rows.length() && ids.size() < 500; i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null || !(row.opt("id") instanceof String)) continue;
            String id = row.optString("id").trim();
            if (validModel(id)) ids.add(id);
        }
        if (ids.isEmpty()) throw new Problem("未返回可用模型。可手动填写模型 ID 后保存。");
        return ids.toArray(new String[0]);
    }

    static boolean validModel(String value) {
        return !value.isEmpty() && value.length() <= 160 && !value.matches("(?s).*\\p{Cntrl}.*");
    }

    static String usage(JSONObject data) throws Problem {
        boolean wallet = data.opt("balance") instanceof Number;
        Object value = data.opt(wallet ? "balance" : "remaining");
        if (!(value instanceof Number)) throw new Problem("此密钥没有可显示的余额或剩余额度。");
        if (!wallet && "unrestricted".equals(data.optString("mode")) &&
                ((Number) value).doubleValue() == -1) return "订阅额度不限";
        String unit = data.optString("unit", "");
        return (wallet ? "钱包余额  " : "剩余额度  ") + value +
                (unit.matches("[A-Z]{3}") ? " " + unit : "");
    }

    static String answer(JSONObject data) throws Problem {
        JSONArray choices = data.optJSONArray("choices");
        JSONObject first = choices == null ? null : choices.optJSONObject(0);
        JSONObject msg = first == null ? null : first.optJSONObject("message");
        Object content = msg == null ? null : msg.opt("content");
        if (!(content instanceof String) || ((String) content).trim().isEmpty())
            throw new Problem("模型没有返回文本。请核对模型及协议，再决定是否重发。");
        if (((String) content).length() > 64000) throw new Problem("回复太长，请缩小提问范围。");
        return (String) content;
    }

    static JSONObject payload(String model, JSONArray history, String prompt) throws Exception {
        JSONArray messages = new JSONArray();
        // 只发完整的最近十轮，未完成请求不会被当成已经回答。
        for (int i = Math.max(0, history.length() - 20); i < history.length(); i++)
            messages.put(history.getJSONObject(i));
        messages.put(message("user", prompt));
        return new JSONObject().put("model", model).put("stream", false).put("messages", messages);
    }

    static JSONObject message(String role, String text) throws Exception {
        return new JSONObject().put("role", role).put("content", text);
    }

    static Problem status(int code) {
        if (code == 401 || code == 403) return new Problem("密钥无效或没有访问权限，请核对模型设置。");
        if (code == 402) return new Problem("可用余额不足，请向服务商核对。");
        if (code == 404) return new Problem("服务未提供该接口。请核对地址、模型和协议。");
        if (code == 429) return new Problem("请求太频繁或额度已用完，请稍后再试。");
        if (code >= 300 && code < 400) return new Problem("已阻止跳转，请直接填写最终的 HTTPS 地址。");
        return new Problem("服务返回 HTTP " + code + "，请检查设置。");
    }

    private volatile HttpsURLConnection active;
    private volatile boolean cancelled;
    void stop() {
        cancelled = true;
        HttpsURLConnection c = active;
        if (c != null) c.disconnect();
    }

    JSONObject call(String address, String key, String route, JSONObject body) throws Exception {
        checkKey(key);
        URL url = new URL(base(address) + "/" + route);
        HttpsURLConnection c = (HttpsURLConnection) url.openConnection();
        active = c;
        try {
            if (cancelled) throw new InterruptedException();
            c.setConnectTimeout(12000);
            c.setReadTimeout(body == null ? 20000 : 90000);
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setRequestProperty("Authorization", "Bearer " + key);
            c.setRequestProperty("Accept", "application/json");
            if (body != null) {
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                c.setRequestMethod("POST");
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(bytes.length);
                if (cancelled) throw new InterruptedException();
                try (OutputStream out = c.getOutputStream()) { out.write(bytes); }
            }
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) throw status(code);
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream buf = new ByteArrayOutputStream()) {
                byte[] block = new byte[8192];
                for (int n; (n = in.read(block)) != -1;) {
                    if (cancelled) throw new InterruptedException();
                    if (buf.size() + n > 2097152) throw new Problem("服务响应超过 2 MiB。");
                    buf.write(block, 0, n);
                }
                return new JSONObject(buf.toString("UTF-8"));
            }
        } finally {
            active = null;
            c.disconnect();
        }
    }
}
