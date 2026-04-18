package com.mitm.app;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.*;
import java.util.ArrayList;
import java.util.List;

public class DashboardActivity extends AppCompatActivity {

    TextView tvWelcome, tvJwt, tvScanStatus, tvThreat, tvGw, tvMyIp, tvScanMs;
    Button btnScan, btnLogout;
    ProgressBar pb;
    LinearLayout layoutResults, layoutAlertBox, layoutAlertRows;
    RecyclerView rv;
    String username = "", token = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        // Safe intent read
        Intent intent = getIntent();
        if (intent != null) {
            username = intent.getStringExtra("username");
            token    = intent.getStringExtra("token");
        }
        if (username == null || username.isEmpty()) username = "User";
        if (token == null)    token = "";

        // Token missing? Login pe bhejo
        if (token.isEmpty()) {
            Toast.makeText(this, "Session expired, please login again", Toast.LENGTH_SHORT).show();
            goLogin();
            return;
        }

        // Views bind karo
        tvWelcome       = findViewById(R.id.tvWelcome);
        tvJwt           = findViewById(R.id.tvJwt);
        tvScanStatus    = findViewById(R.id.tvScanStatus);
        tvThreat        = findViewById(R.id.tvThreat);
        tvGw            = findViewById(R.id.tvGw);
        tvMyIp          = findViewById(R.id.tvMyIp);
        tvScanMs        = findViewById(R.id.tvScanMs);
        btnScan         = findViewById(R.id.btnScan);
        btnLogout       = findViewById(R.id.btnLogout);
        pb              = findViewById(R.id.pb);
        layoutResults   = findViewById(R.id.layoutResults);
        layoutAlertBox  = findViewById(R.id.layoutAlertBox);
        layoutAlertRows = findViewById(R.id.layoutAlertRows);
        rv              = findViewById(R.id.rv);

        if (rv != null) {
            rv.setLayoutManager(new LinearLayoutManager(this));
            rv.setNestedScrollingEnabled(false);
        }

        // Header set karo
        tvWelcome.setText("Namaste, " + username + " \uD83D\uDC4B");
        String shortTok = token.length() > 35
                ? token.substring(0, 15) + "..." + token.substring(token.length() - 8)
                : token;
        tvJwt.setText("JWT: " + shortTok);

        btnScan.setOnClickListener(v -> runScan());
        btnLogout.setOnClickListener(v -> doLogout());
    }

    // ═══════════════════════════════════════════
    //  MITM SCAN
    // ═══════════════════════════════════════════
    void runScan() {
        btnScan.setEnabled(false);
        btnScan.setText("Scanning...");
        pb.setVisibility(View.VISIBLE);
        tvScanStatus.setText("\uD83D\uDD0D Network scan ho raha hai...");
        tvScanStatus.setVisibility(View.VISIBLE);
        tvThreat.setVisibility(View.GONE);
        layoutResults.setVisibility(View.GONE);
        layoutAlertBox.setVisibility(View.GONE);

        new Thread(() -> {
            MitmDetector.Result result;
            try {
                result = new MitmDetector(DashboardActivity.this).scan();
            } catch (Exception e) {
                result = new MitmDetector.Result();
                result.summary  = "Scan error: " + e.getMessage();
                result.entries  = new ArrayList<>();
                result.alerts   = new ArrayList<>();
                result.gatewayIp = "—";
                result.myIp     = "—";
            }
            final MitmDetector.Result finalR = result;
            runOnUiThread(() -> showResult(finalR));
        }).start();
    }

    void showResult(MitmDetector.Result r) {
        // Buttons reset
        btnScan.setEnabled(true);
        btnScan.setText("\uD83D\uDD0D  DETECT MITM ATTACK");
        pb.setVisibility(View.GONE);

        // Status + scan time
        tvScanStatus.setText(r.summary);
        tvScanMs.setText("Scan time: " + r.ms + "ms" + (r.isDemo ? "  [DEMO]" : ""));
        tvScanMs.setVisibility(View.VISIBLE);

        // Gateway + My IP
        tvGw.setText("Gateway: "  + r.gatewayIp);
        tvMyIp.setText("My IP:  " + r.myIp);

        // Threat badge
        tvThreat.setVisibility(View.VISIBLE);
        if (r.attacked) {
            tvThreat.setText("   \uD83D\uDEA8  ATTACK DETECTED   ");
            tvThreat.setBackgroundColor(0xFFcc0000);
        } else if (r.suspCount > 0) {
            tvThreat.setText("   \u26A0\uFE0F  SUSPICIOUS   ");
            tvThreat.setBackgroundColor(0xFFe65100);
        } else {
            tvThreat.setText("   \u2705  NETWORK SAFE   ");
            tvThreat.setBackgroundColor(0xFF1b5e20);
        }
        tvThreat.setTextColor(Color.WHITE);

        // Alert rows
        layoutAlertRows.removeAllViews();
        if (r.alerts != null && !r.alerts.isEmpty()) {
            layoutAlertBox.setVisibility(View.VISIBLE);
            for (String alert : r.alerts) {
                TextView tv = new TextView(this);
                tv.setText(alert);
                tv.setTextColor(r.attacked ? 0xFFff8a80 : 0xFFfff176);
                tv.setTextSize(12f);
                tv.setPadding(0, 8, 0, 8);
                layoutAlertRows.addView(tv);

                // Divider
                View div = new View(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 1);
                lp.setMargins(0, 4, 0, 4);
                div.setLayoutParams(lp);
                div.setBackgroundColor(0x33ffffff);
                layoutAlertRows.addView(div);
            }
        } else {
            layoutAlertBox.setVisibility(View.GONE);
        }

        // ARP Table
        layoutResults.setVisibility(View.VISIBLE);
        if (rv != null) {
            rv.setAdapter(new ArpAdapter(r.entries));
        }

        // Attack dialog
        if (r.attacked) {
            StringBuilder msg = new StringBuilder();
            if (r.alerts != null) {
                for (String a : r.alerts) msg.append("\u2022 ").append(a).append("\n\n");
            }
            msg.append("Turant WiFi disconnect karo!");

            new AlertDialog.Builder(this)
                    .setTitle("\uD83D\uDEA8 MITM Attack Detected!")
                    .setMessage(msg.toString())
                    .setPositiveButton("Samajh gaya", null)
                    .setNegativeButton("Re-scan", (d, w) -> runScan())
                    .setCancelable(false)
                    .show();
        }
    }

    void doLogout() {
        getSharedPreferences("auth", MODE_PRIVATE).edit().clear().apply();
        goLogin();
    }

    void goLogin() {
        Intent i = new Intent(this, LoginActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    // ═══════════════════════════════════════════
    //  ARP TABLE ADAPTER
    // ═══════════════════════════════════════════
    static class ArpAdapter extends RecyclerView.Adapter<ArpAdapter.VH> {
        final List<ArpEntry> data;

        ArpAdapter(List<ArpEntry> d) {
            this.data = (d != null) ? d : new ArrayList<>();
        }

        @Override
        public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_arp, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(VH h, int pos) {
            ArpEntry e = data.get(pos);
            h.ip.setText(e.ip);
            h.mac.setText(e.mac);
            h.iface.setText(e.iface);

            if (e.suspicious) {
                h.status.setText("\u26A0\uFE0F SUSPECT");
                h.status.setTextColor(0xFFff5252);
                if (h.reason != null) {
                    h.reason.setText(e.reason);
                    h.reason.setVisibility(View.VISIBLE);
                }
                h.itemView.setBackgroundColor(0xFF1a0000);
            } else {
                h.status.setText("\u2705 OK");
                h.status.setTextColor(0xFF69f0ae);
                if (h.reason != null) h.reason.setVisibility(View.GONE);
                h.itemView.setBackgroundColor(0xFF0d1117);
            }
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            TextView ip, mac, iface, status, reason;

            VH(View v) {
                super(v);
                ip     = v.findViewById(R.id.tvIp);
                mac    = v.findViewById(R.id.tvMac);
                iface  = v.findViewById(R.id.tvIface);
                status = v.findViewById(R.id.tvStatus);
                reason = v.findViewById(R.id.tvReason);
            }
        }
    }
}