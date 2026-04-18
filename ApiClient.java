package com.mitm.app;

import org.json.JSONObject;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import okhttp3.*;

public class ApiClient {

    // ✅ APNA IP YAHAN DAALO (CMD > ipconfig > IPv4 Address)
    static final String BASE = "http://192.168.219.19:9000";

    private static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build();

    private static final MediaType JSON =
            MediaType.get("application/json; charset=utf-8");

    public interface CB {
        void ok(JSONObject d);
        void err(String msg);
    }

    // ── REGISTER ──────────────────────────────────────────────
    public static void register(String u, String p, CB cb) {
        try {
            JSONObject b = new JSONObject();
            b.put("username", u);
            b.put("password", p);
            fire(BASE + "/api/register/", b, cb);
        } catch (Exception e) {
            cb.err("App Error: " + e.getMessage());
        }
    }

    // ── LOGIN ─────────────────────────────────────────────────
    public static void login(String u, String p, String otp, CB cb) {
        try {
            JSONObject b = new JSONObject();
            b.put("username", u);
            b.put("password", p);
            if (otp != null && !otp.trim().isEmpty()) {
                b.put("otp_code", otp.trim());
            }
            fire(BASE + "/api/login/", b, cb);
        } catch (Exception e) {
            cb.err("App Error: " + e.getMessage());
        }
    }

    // ── INTERNAL FIRE ─────────────────────────────────────────
    private static void fire(String url, JSONObject body, CB cb) {
        Request req = new Request.Builder()
                .url(url)
                .post(RequestBody.create(body.toString(), JSON))
                .build();

        HTTP.newCall(req).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                cb.err("Server se connect nahi hua!\n\n" +
                        "Check karo:\n" +
                        "1. python manage.py runserver 0.0.0.0:8000 chal raha hai?\n" +
                        "2. Phone aur PC ek WiFi pe hain?\n" +
                        "3. IP sahi hai? → " + BASE + "\n" +
                        "4. Windows Firewall mein port 8000 open hai?\n\n" +
                        "Error: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String raw = "";
                try {
                    raw = response.body().string();
                    cb.ok(new JSONObject(raw));
                } catch (Exception e) {
                    cb.err("Response parse error: " + raw);
                }
            }
        });
    }
}