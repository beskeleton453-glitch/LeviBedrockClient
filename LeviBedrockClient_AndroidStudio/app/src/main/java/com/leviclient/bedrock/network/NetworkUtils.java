package com.leviclient.bedrock.network;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

public class NetworkUtils {

    public static String getLocalIpv4Address() {
        String wifiCandidate = null;
        String otherCandidate = null;
        String tunCandidate = null;

        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface iface = ifaces.nextElement();
                if (iface == null || !iface.isUp() || iface.isLoopback()) {
                    continue;
                }
                String name = iface.getName() != null ? iface.getName().toLowerCase() : "";
                Enumeration<InetAddress> addrs = iface.getInetAddresses();
                while (addrs != null && addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        String ip = addr.getHostAddress();
                        if (ip == null || ip.startsWith("127.")) continue;
                        if (name.startsWith("wlan") || name.startsWith("ap")
                                || name.startsWith("eth") || name.startsWith("en")) {
                            if (wifiCandidate == null) wifiCandidate = ip;
                        } else if (name.startsWith("tun") || name.startsWith("ppp")) {
                            if (tunCandidate == null) tunCandidate = ip;
                        } else {
                            if (otherCandidate == null) otherCandidate = ip;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }

        if (wifiCandidate != null) return wifiCandidate;
        if (otherCandidate != null) return otherCandidate;
        if (tunCandidate != null) return tunCandidate;
        if (BedrockVpnService.isRunning) return "10.8.0.2";
        return "127.0.0.1";
    }
}
