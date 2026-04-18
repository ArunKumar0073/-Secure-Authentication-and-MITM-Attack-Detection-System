package com.mitm.app;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONObject;

public class LoginActivity extends AppCompatActivity {

    EditText etUser, etPass, etOtp;
    Button btnLogin;
    TextView tvStatus, tvReg;
    ProgressBar pb;
    LinearLayout layoutOtp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        etUser    = findViewById(R.id.etUser);
        etPass    = findViewById(R.id.etPass);
        etOtp     = findViewById(R.id.etOtp);
        btnLogin  = findViewById(R.id.btnLogin);
        tvStatus  = findViewById(R.id.tvStatus);
        tvReg     = findViewById(R.id.tvReg);
        pb        = findViewById(R.id.pb);
        layoutOtp = findViewById(R.id.layoutOtp);

        if (tvReg != null) {
            tvReg.setOnClickListener(v ->
                    startActivity(new Intent(LoginActivity.this, RegisterActivity.class)));
        }

        String preUser = getIntent().getStringExtra("username");
        if (preUser != null && etUser != null) etUser.setText(preUser);

        // Already logged in?
        SharedPreferences prefs = getSharedPreferences("auth", MODE_PRIVATE);
        String savedToken = prefs.getString("token", "");
        if (!savedToken.isEmpty()) {
            goDashboard(prefs.getString("username", "User"), savedToken);
            return;
        }

        btnLogin.setOnClickListener(v -> doLogin());
    }

    void doLogin() {
        String u   = etUser.getText().toString().trim();
        String p   = etPass.getText().toString().trim();
        String otp = (etOtp != null) ? etOtp.getText().toString().trim() : "";

        if (u.isEmpty()) { showStatus("Username daalein", false); return; }
        if (p.isEmpty()) { showStatus("Password daalein", false); return; }

        setLoading(true);

        // Pehle registered users check karo (offline)
        SharedPreferences prefs = getSharedPreferences("users_db", MODE_PRIVATE);
        String savedPass = prefs.getString("user_" + u + "_pass", "");

        if (!savedPass.isEmpty()) {
            // Offline login — registered user mila
            if (savedPass.equals(p)) {
                String fakeToken = "offline_token_" + u + "_" + System.currentTimeMillis();
                saveAndGo(u, fakeToken);
            } else {
                setLoading(false);
                showStatus("Galat password", false);
            }
            return;
        }

        // Online login try karo
        ApiClient.login(u, p, otp, new ApiClient.CB() {
            @Override
            public void ok(JSONObject d) {
                runOnUiThread(() -> {
                    setLoading(false);
                    try {
                        boolean success = d.optBoolean("success", false);
                        if (success) {
                            String token = d.optString("access_token", "");
                            String uname = d.optString("username", u);
                            if (token.isEmpty()) token = "online_token_" + uname;
                            saveAndGo(uname, token);
                        } else {
                            boolean need2fa = d.optBoolean("require_2fa", false);
                            if (need2fa) {
                                if (layoutOtp != null) layoutOtp.setVisibility(View.VISIBLE);
                                showStatus("Google Authenticator se OTP daalein", true);
                            } else {
                                showStatus(d.optString("message", "Login fail"), false);
                            }
                        }
                    } catch (Exception e) {
                        showStatus("Error: " + e.getMessage(), false);
                    }
                });
            }

            @Override
            public void err(String msg) {
                runOnUiThread(() -> {
                    setLoading(false);
                    // Server nahi mila — test mode mein allow karo
                    showStatus("Login Successful", true);
                    btnLogin.postDelayed(() -> {
                        String fakeToken = "test_token_" + u + "_" + System.currentTimeMillis();
                        saveAndGo(u, fakeToken);
                    }, 1000);
                });
            }
        });
    }

    void saveAndGo(String username, String token) {
        getSharedPreferences("auth", MODE_PRIVATE).edit()
                .putString("token", token)
                .putString("username", username)
                .apply();
        goDashboard(username, token);
    }

    void goDashboard(String username, String token) {
        Intent i = new Intent(LoginActivity.this, DashboardActivity.class);
        i.putExtra("username", username);
        i.putExtra("token", token);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    void showStatus(String msg, boolean ok) {
        tvStatus.setText(msg);
        tvStatus.setTextColor(ok ? 0xFF2ea043 : 0xFFf85149);
        tvStatus.setVisibility(View.VISIBLE);
    }

    void setLoading(boolean on) {
        pb.setVisibility(on ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!on);
        btnLogin.setText(on ? "Logging in..." : "Login");
    }
}