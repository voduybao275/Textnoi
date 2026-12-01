package com.textnoi.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class SyncApi {

    private SyncApi() {
    }

    static List<String> fetch(String endpoint) throws IOException, JSONException {
        HttpURLConnection connection = open(endpoint, "GET");
        try {
            JSONObject json = request(connection, null);
            JSONArray items = json.optJSONArray("items");
            List<String> texts = new ArrayList<>();
            if (items != null) {
                for (int i = 0; i < items.length(); i++) {
                    texts.add(items.optString(i, ""));
                }
            }
            return texts;
        } finally {
            connection.disconnect();
        }
    }

    static int push(String endpoint, List<String> texts) throws IOException, JSONException {
        JSONArray items = new JSONArray();
        for (String text : texts) {
            items.put(text);
        }
        JSONObject payload = new JSONObject();
        payload.put("items", items);

        HttpURLConnection connection = open(endpoint, "POST");
        try {
            JSONObject json = request(connection, payload.toString());
            return json.optInt("saved", texts.size());
        } finally {
            connection.disconnect();
        }
    }

    private static JSONObject request(HttpURLConnection connection, String body)
            throws IOException, JSONException {
        connection.setRequestProperty("Accept", "application/json");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);

        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }

        int code = connection.getResponseCode();
        String response = read(code >= 400 ? connection.getErrorStream() : connection.getInputStream());

        JSONObject json = null;
        try {
            json = new JSONObject(response);
        } catch (JSONException ignored) {
            // Fall through to the HTTP status error below.
        }
        if (code != HttpURLConnection.HTTP_OK) {
            String message = json != null ? json.optString("error") : "";
            throw new IOException(message.isEmpty() ? "Máy chủ trả về mã lỗi " + code : message);
        }
        if (json == null) {
            throw new IOException("Máy chủ không trả về JSON hợp lệ");
        }
        if (!json.optBoolean("ok")) {
            throw new IOException(json.optString("error", "Máy chủ báo lỗi"));
        }
        return json;
    }

    private static HttpURLConnection open(String endpoint, String method) throws IOException {
        URL url = new URL(endpoint.trim());
        String protocol = url.getProtocol();
        if (!"http".equals(protocol) && !"https".equals(protocol)) {
            throw new IOException("URL phải bắt đầu bằng http:// hoặc https://");
        }
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod(method);
        return connection;
    }

    private static String read(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
        }
        return builder.toString();
    }
}
