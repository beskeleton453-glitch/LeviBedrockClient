package com.leviclient.bedrock.network;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.widget.Toast;
import com.leviclient.bedrock.model.NetworkMode;

public class UnifiedNetworkManager {
    public static final int REQ_VPN_PERMISSION = 4001;

    public static boolean needsVpnConsent(Context context, NetworkMode mode) {
        if (mode == NetworkMode.CAPTURE) return false;
        return VpnService.prepare(context) != null;
    }

    public static void requestVpnConsent(Activity activity) {
        Intent intent = VpnService.prepare(activity);
        if (intent != null) activity.startActivityForResult(intent, REQ_VPN_PERMISSION);
    }

    public static void startNetwork(Context context, NetworkMode mode) {
        if (mode == NetworkMode.CAPTURE) {
            stopService(context, BedrockVpnService.class, BedrockVpnService.ACTION_STOP);
            startServiceCompat(context, CaptureProxyService.class, CaptureProxyService.ACTION_START);
        } else {
            // Cả VPN và Unified đều chạy CaptureProxyService để luôn có IP:19132 kết nối
            startServiceCompat(context, BedrockVpnService.class, BedrockVpnService.ACTION_START);
            startServiceCompat(context, CaptureProxyService.class, CaptureProxyService.ACTION_START);
        }
    }

    private static void startServiceCompat(Context context, Class<?> cls, String action) {
        Intent i = new Intent(context, cls);
        i.setAction(action);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.startForegroundService(i);
        } else {
            context.startService(i);
        }
    }

    private static void stopService(Context context, Class<?> cls, String action) {
        Intent i = new Intent(context, cls);
        i.setAction(action);
        context.startService(i);
    }

    public static void stopAll(Context context) {
        stopService(context, BedrockVpnService.class, BedrockVpnService.ACTION_STOP);
        stopService(context, CaptureProxyService.class, CaptureProxyService.ACTION_STOP);
    }

    public static String getCopyableIp() {
        return NetworkUtils.getLocalIpv4Address();
    }

    public static void copyProxyIpToClipboard(Context context) {
        String ip = getCopyableIp();
        ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("LeviBedrock IP", ip));
            Toast.makeText(context, "Đã copy IP: " + ip + " (Cổng: " + CaptureProxyService.boundPort + ")", Toast.LENGTH_LONG).show();
        }
    }

    public static String getProxyAddressDisplay() {
        return NetworkUtils.getLocalIpv4Address() + ":" + CaptureProxyService.boundPort;
    }

    public static String getStatusText() {
        boolean vpn = BedrockVpnService.isRunning;
        boolean cap = CaptureProxyService.isRunning;
        String proxyAddr = getProxyAddressDisplay();
        String pktStats = "TCP:" + CaptureProxyService.tcpPacketsRelayed
                + " UDP:" + CaptureProxyService.udpPacketsRelayed;

        if (vpn && cap) {
            return "Active | IP: " + proxyAddr + " (" + pktStats + ") [Chạm để copy]";
        }
        if (vpn) {
            return "VPN Active (10.8.0.2:" + CaptureProxyService.boundPort + ")";
        }
        if (cap) {
            return "Relay Active | IP: " + proxyAddr + " (" + pktStats + ") [Chạm để copy]";
        }
        if (CaptureProxyService.lastError != null && !CaptureProxyService.lastError.isEmpty()) {
            return "Lỗi Capture: " + CaptureProxyService.lastError;
        }
        if (BedrockVpnService.lastError != null && !BedrockVpnService.lastError.isEmpty()) {
            return "Lỗi VPN: " + BedrockVpnService.lastError;
        }
        return "Đã tắt mạng (IP máy: " + NetworkUtils.getLocalIpv4Address() + ")";
    }
}
