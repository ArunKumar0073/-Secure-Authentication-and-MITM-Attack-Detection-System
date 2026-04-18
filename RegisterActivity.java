package com.mitm.app;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONObject;

public class RegisterActivity extends AppCompatActivity {

    EditText etUser, etPass, etConf;
    Button btnReg;
    TextView tvStatus, tvLogin;
    ProgressBar pb;
    ImageView ivQR;
    LinearLayout layoutQR;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        etUser   = findViewById(R.id.etUser);
        etPass   = findViewById(R.id.etPass);
        etConf   = findViewById(R.id.etConf);
        btnReg   = findViewById(R.id.btnReg);
        tvStatus = findViewById(R.id.tvStatus);
        tvLogin  = findViewById(R.id.tvLogin);
        pb       = findViewById(R.id.pb);
        ivQR     = findViewById(R.id.ivQR);
        layoutQR = findViewById(R.id.layoutQR);

        btnReg.setOnClickListener(v -> doRegister());

        tvLogin.setOnClickListener(v ->
                startActivity(new Intent(RegisterActivity.this, LoginActivity.class)));
    }

    void doRegister() {
        String u = etUser.getText().toString().trim();
        String p = etPass.getText().toString().trim();
        String c = etConf.getText().toString().trim();

        if (u.isEmpty()) { showStatus("Username daalein", false); return; }
        if (p.isEmpty()) { showStatus("Password daalein", false); return; }
        if (c.isEmpty()) { showStatus("Confirm password daalein", false); return; }
        if (u.length() < 3) { showStatus("Username min 3 characters", false); return; }
        if (p.length() < 6) { showStatus("Password min 6 characters", false); return; }
        if (!p.equals(c))   { showStatus("Passwords match nahi karte", false); return; }

        // Local duplicate check
        SharedPreferences usersDb = getSharedPreferences("users_db", MODE_PRIVATE);
        if (!usersDb.getString("user_" + u + "_pass", "").isEmpty()) {
            showStatus("Ye username already exist karta hai", false);
            return;
        }

        setLoading(true);

        // Try online register
        ApiClient.register(u, p, new ApiClient.CB() {
            @Override
            public void ok(JSONObject d) {
                runOnUiThread(() -> {
                    setLoading(false);
                    try {
                        boolean success = d.optBoolean("success", false);
                        if (success) {
                            // Online + offline dono save karo
                            saveLocally(u, p);
                            onSuccess(u, d.optString("qr_code_base64", ""));
                        } else {
                            showStatus(d.optString("message", "Register fail"), false);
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
                    // Server offline — local mein save karo
                    saveLocally(u, p);
                    onSuccess(u, "");
                    showStatus("Server offline. Local account bana diya. Login karo!", true);
                });
            }
        });
    }

    void saveLocally(String u, String p) {
        getSharedPreferences("users_db", MODE_PRIVATE).edit()
                .putString("user_" + u + "_pass", p)
                .apply();
    }

    void onSuccess(String u, String qrB64) {
        showStatus("Account ban gaya! Ab Login karein.", true);

        if (!qrB64.isEmpty()) {
            try {
                byte[] bytes = Base64.decode(qrB64, Base64.DEFAULT);
                Bitmap bm = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bm != null) {
                    ivQR.setImageBitmap(bm);
                    layoutQR.setVisibility(View.VISIBLE);
                }
            } catch (Exception ignored) {}
        }

        btnReg.setText("Login Page Pe Jao");
        btnReg.setEnabled(true);
        btnReg.setOnClickListener(v ->
                startActivity(new Intent(RegisterActivity.this, LoginActivity.class)));
    }

    void showStatus(String msg, boolean ok) {
        tvStatus.setText(msg);
        tvStatus.setTextColor(ok ? 0xFF2ea043 : 0xFFf85149);
        tvStatus.setVisibility(View.VISIBLE);
    }

    void setLoading(boolean on) {
        pb.setVisibility(on ? View.VISIBLE : View.GONE);
        btnReg.setEnabled(!on);
        btnReg.setText(on ? "Registering..." : "Create Account");
    }
}