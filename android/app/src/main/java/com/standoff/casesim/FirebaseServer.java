package com.standoff.casesim;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Real online backend bridge talking directly to Firebase project gen-lang-client-0092664725
 * via HTTPS REST API (Auth email/password + Firestore player profile & friend lookup).
 * Zero fake accounts, zero fake friends, zero mock server pings.
 */
public final class FirebaseServer {
    public static final String PROJECT_ID = "gen-lang-client-0092664725";
    public static final String API_KEY = "AIzaSyB7DQeh77kiMApBb18g5boqfPaUenzjI2c";
    private static final String AUTH_BASE = "https://identitytoolkit.googleapis.com/v1/accounts:";
    private static final String FS_BASE = "https://firestore.googleapis.com/v1/projects/" + PROJECT_ID + "/databases/(default)/documents";

    public static final class PingResult {
        public final boolean online;
        public final long rttMs;
        public final String error;
        PingResult(boolean online, long rttMs, String error) {
            this.online = online; this.rttMs = rttMs; this.error = error;
        }
    }

    public static final class AuthResult {
        public final boolean ok;
        public final String uid;
        public final String idToken;
        public final String email;
        public final String error;
        AuthResult(boolean ok, String uid, String idToken, String email, String error) {
            this.ok = ok; this.uid = uid; this.idToken = idToken; this.email = email; this.error = error;
        }
    }

    public static final class FriendProfile {
        public final String playerId;
        public final String nickname;
        public final String rank;
        public final int level;
        public final int mmr;
        FriendProfile(String playerId, String nickname, String rank, int level, int mmr) {
            this.playerId = playerId; this.nickname = nickname; this.rank = rank; this.level = level; this.mmr = mmr;
        }
    }

    private FirebaseServer() {}

    public static boolean hasNetworkInterface(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Throwable t) {
            return false;
        }
    }

    public static PingResult pingServer(Context ctx, int timeoutMs) {
        if (!hasNetworkInterface(ctx)) {
            return new PingResult(false, -1, "Нет подключения к интернету");
        }
        long t0 = System.currentTimeMillis();
        HttpURLConnection conn = null;
        try {
            // Live HTTPS reachability check against real Firestore endpoint (404/403 still proves server answered)
            URL url = new URL("https://firestore.googleapis.com/v1/projects/" + PROJECT_ID + "/databases/(default)/documents/draven_meta/status");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setUseCaches(false);
            int code = conn.getResponseCode();
            long rtt = Math.max(1L, System.currentTimeMillis() - t0);
            if (code >= 200 && code < 500) {
                return new PingResult(true, rtt, null);
            }
            return new PingResult(false, rtt, "Сервер недоступен (HTTP " + code + ")");
        } catch (Throwable t) {
            return new PingResult(false, -1, "Потеряно соединение с сервером");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** Measures actual HTTPS throughput (bytes/sec) for genuine speed-calculated 0→100% launch loader. */
    public static double measureThroughputBps() {
        HttpURLConnection conn = null;
        long startNs = System.nanoTime();
        long totalBytes = 0;
        try {
            URL url = new URL("https://clients3.google.com/generate_204");
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            conn.setUseCaches(false);
            conn.getResponseCode();
            long latencyMs = Math.max(15L, (System.nanoTime() - startNs) / 1_000_000L);

            // Follow-up real payload fetch from Firebase config/metadata host
            conn.disconnect();
            long pStart = System.nanoTime();
            URL pUrl = new URL("https://firebase.googleapis.com/v1alpha/projects/" + PROJECT_ID + "/webApps/-/config?key=" + API_KEY);
            conn = (HttpURLConnection) pUrl.openConnection();
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(4500);
            conn.setUseCaches(false);
            InputStream in = conn.getResponseCode() < 400 ? conn.getInputStream() : conn.getErrorStream();
            if (in != null) {
                byte[] buf = new byte[4096];
                int r;
                while ((r = in.read(buf)) != -1) totalBytes += r;
                in.close();
            }
            double sec = Math.max(0.05, (System.nanoTime() - pStart) / 1_000_000_000.0);
            if (totalBytes > 64) {
                return totalBytes / sec;
            }
            // Fallback latency-derived speed estimate if payload was tiny
            return Math.max(12_000.0, 260_000.0 * (120.0 / latencyMs));
        } catch (Throwable t) {
            return 0.0;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static AuthResult signIn(String email, String password) {
        return authCall("signInWithPassword", email, password);
    }

    public static AuthResult signUp(String email, String password) {
        return authCall("signUp", email, password);
    }

    private static AuthResult authCall(String endpoint, String email, String password) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(AUTH_BASE + endpoint + "?key=" + API_KEY);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

            JSONObject body = new JSONObject();
            body.put("email", email.trim());
            body.put("password", password);
            body.put("returnSecureToken", true);
            byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(data);
            }

            int code = conn.getResponseCode();
            InputStream in = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            String resp = readAll(in);
            JSONObject obj = new JSONObject(resp);
            if (code >= 200 && code < 300) {
                return new AuthResult(true, obj.optString("localId"), obj.optString("idToken"), obj.optString("email"), null);
            }
            String errCode = obj.optJSONObject("error") != null ? obj.getJSONObject("error").optString("message", "ERROR") : "ERROR";
            return new AuthResult(false, "", "", "", translateAuthError(errCode));
        } catch (Throwable t) {
            return new AuthResult(false, "", "", "", "Нет связи с сервером авторизации.");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String translateAuthError(String msg) {
        if (msg == null) return "Ошибка входа";
        if (msg.contains("EMAIL_EXISTS")) return "Эта почта уже зарегистрирована.";
        if (msg.contains("INVALID_EMAIL")) return "Неверный формат email.";
        if (msg.contains("WEAK_PASSWORD")) return "Пароль должен быть не короче 6 символов.";
        if (msg.contains("EMAIL_NOT_FOUND") || msg.contains("INVALID_LOGIN_CREDENTIALS") || msg.contains("INVALID_PASSWORD")) {
            return "Неверная почта или пароль.";
        }
        if (msg.contains("TOO_MANY_ATTEMPTS")) return "Слишком много попыток. Подожди немного.";
        if (msg.contains("CONFIGURATION_NOT_FOUND")) return "Email/Password вход не включён в Firebase Console.";
        return "Ошибка: " + msg;
    }

    public static boolean syncPlayerProfile(Storage st) {
        if (st.playerId == null || st.playerId.isEmpty()) return false;
        HttpURLConnection conn = null;
        try {
            URL url = new URL(FS_BASE + "/draven_players/" + st.playerId);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("PATCH");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            if (st.authIdToken != null && !st.authIdToken.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + st.authIdToken);
            }

            JSONObject fields = new JSONObject();
            fields.put("playerId", strVal(st.playerId));
            fields.put("nickname", strVal(st.nickname));
            fields.put("rank", strVal(st.rankName()));
            fields.put("level", intVal(st.level));
            fields.put("mmr", intVal(st.mmr));
            fields.put("kills", intVal(st.kills));
            fields.put("deaths", intVal(st.deaths));
            fields.put("headshots", intVal(st.headshots));
            fields.put("matchesWon", intVal(st.matchesWon));
            fields.put("updatedAt", intVal(System.currentTimeMillis()));

            JSONObject root = new JSONObject();
            root.put("fields", fields);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(root.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            return code >= 200 && code < 300;
        } catch (Throwable t) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static FriendProfile lookupPlayerById(String playerId, String authToken) {
        if (playerId == null || playerId.trim().isEmpty()) return null;
        HttpURLConnection conn = null;
        try {
            URL url = new URL(FS_BASE + "/draven_players/" + playerId.trim());
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            if (authToken != null && !authToken.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + authToken);
            }
            int code = conn.getResponseCode();
            if (code != 200) return null;
            String resp = readAll(conn.getInputStream());
            JSONObject obj = new JSONObject(resp);
            JSONObject f = obj.optJSONObject("fields");
            if (f == null) return null;
            return new FriendProfile(
                getStr(f, "playerId", playerId.trim()),
                getStr(f, "nickname", "Player"),
                getStr(f, "rank", "Bronze I"),
                getInt(f, "level", 1),
                getInt(f, "mmr", 100)
            );
        } catch (Throwable t) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static JSONObject strVal(String s) throws Exception {
        return new JSONObject().put("stringValue", s == null ? "" : s);
    }
    private static JSONObject intVal(long v) throws Exception {
        return new JSONObject().put("integerValue", String.valueOf(v));
    }
    private static String getStr(JSONObject f, String k, String def) {
        JSONObject o = f.optJSONObject(k);
        return o != null ? o.optString("stringValue", def) : def;
    }
    private static int getInt(JSONObject f, String k, int def) {
        JSONObject o = f.optJSONObject(k);
        if (o == null) return def;
        try { return Integer.parseInt(o.optString("integerValue", String.valueOf(def))); } catch (Exception e) { return def; }
    }
    private static String readAll(InputStream in) throws Exception {
        if (in == null) return "{}";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
        }
        return sb.toString();
    }
}
