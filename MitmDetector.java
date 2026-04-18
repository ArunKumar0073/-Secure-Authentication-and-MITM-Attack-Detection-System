package com.mitm.app;

import android.content.Context;
import android.net.DhcpInfo;
import android.net.wifi.WifiManager;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.*;

public class MitmDetector {

    private static final String[] VM_OUI = {
            "00:50:56", "00:0c:29", "08:00:27", "0a:00:27", "52:54:00"
    };

    public static class Result {
        public List<ArpEntry> entries = new ArrayList<>();
        public boolean attacked = false;
        public int suspCount = 0;
        public String summary = "";
        public List<String> alerts = new ArrayList<>();
        public String gatewayIp = "—";
        public String myIp = "—";
        public long ms = 0;
        public boolean isDemo = false;
    }

    private final Context ctx;
    public MitmDetector(Context ctx) { this.ctx = ctx; }

    public Result scan() {
        Result r = new Result();
        long t0 = System.currentTimeMillis();

        WifiManager wm = (WifiManager) ctx.getApplicationContext()
                .getSystemService(Context.WIFI_SERVICE);
        if (wm != null) {
            DhcpInfo d = wm.getDhcpInfo();
            r.gatewayIp = intToIp(d.gateway);
            r.myIp = intToIp(d.ipAddress);
        }

        r.entries = readArp();

        if (r.entries.isEmpty()) {
            r.entries = demo(r.gatewayIp);
            r.isDemo = true;
            r.alerts.add("ℹ️ DEMO MODE: Physical WiFi device pe real data milega.");
        }

        checkDupIp(r);
        checkDupMac(r);
        checkGateway(r);
        checkVmMac(r);
        checkIncomplete(r);

        for (ArpEntry e : r.entries) if (e.suspicious) r.suspCount++;

        if (r.attacked)
            r.summary = "🚨 MITM ATTACK DETECTED! " + r.suspCount + " suspicious!";
        else if (r.suspCount > 0)
            r.summary = "⚠️ " + r.suspCount + " suspicious entries!";
        else
            r.summary = "✅ Network safe. " + r.entries.size() + " devices.";

        r.ms = System.currentTimeMillis() - t0;
        return r;
    }

    private List<ArpEntry> readArp() {
        List<ArpEntry> list = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader("/proc/net/arp"))) {
            String line; boolean skip = true;
            while ((line = br.readLine()) != null) {
                if (skip) { skip = false; continue; }
                String[] c = line.trim().split("\\s+");
                if (c.length >= 6 && !c[3].equals("00:00:00:00:00:00"))
                    list.add(new ArpEntry(c[0], c[3], c[5], c[2]));
            }
        } catch (IOException ignored) {}
        return list;
    }

    private void checkDupIp(Result r) {
        Map<String, List<ArpEntry>> m = new LinkedHashMap<>();
        for (ArpEntry e : r.entries)
            m.computeIfAbsent(e.ip, k -> new ArrayList<>()).add(e);
        for (Map.Entry<String, List<ArpEntry>> me : m.entrySet()) {
            if (me.getValue().size() > 1) {
                r.attacked = true;
                StringBuilder sb = new StringBuilder("🚨 ARP SPOOFING!\nIP " + me.getKey() + ":\n");
                for (ArpEntry e : me.getValue()) {
                    e.suspicious = true; e.reason = "Duplicate IP!";
                    sb.append("  MAC: ").append(e.mac).append("\n");
                }
                r.alerts.add(sb.toString().trim());
            }
        }
    }

    private void checkDupMac(Result r) {
        Map<String, List<ArpEntry>> m = new LinkedHashMap<>();
        for (ArpEntry e : r.entries)
            if (!e.mac.startsWith("ff:ff"))
                m.computeIfAbsent(e.mac, k -> new ArrayList<>()).add(e);
        for (Map.Entry<String, List<ArpEntry>> me : m.entrySet()) {
            if (me.getValue().size() > 1) {
                r.attacked = true;
                StringBuilder sb = new StringBuilder("🚨 MAC CLONING!\nMAC " + me.getKey() + ":\n");
                for (ArpEntry e : me.getValue()) {
                    e.suspicious = true; e.reason = "Duplicate MAC!";
                    sb.append("  IP: ").append(e.ip).append("\n");
                }
                r.alerts.add(sb.toString().trim());
            }
        }
    }

    private void checkGateway(Result r) {
        if (r.gatewayIp.equals("—")) return;
        String first = null;
        for (ArpEntry e : r.entries) {
            if (e.ip.equals(r.gatewayIp)) {
                if (first == null) { first = e.mac; }
                else if (!first.equals(e.mac)) {
                    r.attacked = true; e.suspicious = true;
                    e.reason = "Gateway MAC conflict!";
                    r.alerts.add("🚨 GATEWAY HIJACK!\n" + r.gatewayIp +
                            "\n  MAC1: " + first + "\n  MAC2: " + e.mac);
                }
            }
        }
    }

    private void checkVmMac(Result r) {
        for (ArpEntry e : r.entries) {
            for (String oui : VM_OUI) {
                if (e.mac.startsWith(oui)) {
                    e.suspicious = true; e.reason = "Virtual Machine MAC!";
                    if (e.ip.equals(r.gatewayIp)) {
                        r.attacked = true;
                        r.alerts.add("🚨 VM MITM! Gateway " + e.ip +
                                " VM ka hai!\n  MAC: " + e.mac);
                    } else {
                        r.alerts.add("⚠️ VM Device: " + e.ip + " (" + e.mac + ")");
                    }
                }
            }
        }
    }

    private void checkIncomplete(Result r) {
        for (ArpEntry e : r.entries) {
            if (e.flags.equals("0x0")) {
                e.suspicious = true; e.reason = "Incomplete ARP!";
                r.alerts.add("⚠️ Incomplete ARP: " + e.ip);
            }
        }
    }

    private List<ArpEntry> demo(String gw) {
        String g = (gw.equals("—") || gw.contains("0.0.0")) ? "192.168.1.1" : gw;
        List<ArpEntry> d = new ArrayList<>();
        d.add(new ArpEntry(g, "a8:29:48:a8:9c:54", "wlan0", "0x2"));
        d.add(new ArpEntry("192.168.1.100", "62:79:77:80:bb:47", "wlan0", "0x2"));
        d.add(new ArpEntry("192.168.1.102", "3c:a0:67:f9:3a:9d", "wlan0", "0x2"));
        d.add(new ArpEntry("192.168.1.103", "6a:80:a2:0c:83:7a", "wlan0", "0x2"));
        d.add(new ArpEntry("192.168.56.1",  "0a:00:27:00:00:07", "eth0",  "0x2"));
        return d;
    }

    private String intToIp(int ip) {
        return (ip&0xFF)+"."+((ip>>8)&0xFF)+"."+((ip>>16)&0xFF)+"."+((ip>>24)&0xFF);
    }
}