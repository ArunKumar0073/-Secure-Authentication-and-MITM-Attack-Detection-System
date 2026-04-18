package com.mitm.app;

public class ArpEntry {
    public final String ip, mac, iface, flags;
    public boolean suspicious = false;
    public String reason = "";

    public ArpEntry(String ip, String mac, String iface, String flags) {
        this.ip = ip;
        this.mac = mac.toLowerCase();
        this.iface = iface;
        this.flags = flags;
    }
}