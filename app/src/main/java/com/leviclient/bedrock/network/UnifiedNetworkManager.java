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
        if (mode != NetworkMode.VPN) return false;
        return VpnService.prepare(context) != null;
    }

    public static void requestVpnConsent(Activity activity) {
        Intent intent = VpnService.prepare(activity);
        if (intent != null) activity.startActivityForResult(intent, REQ_VPN_PERMISSION);
    }

    public static void startNetwork(Context context, NetworkMode mode) {
        if (mode == NetworkMode.MITM_CLOUDBURST) {
            stopService(context, BedrockVpnService.class, BedrockVpnService.ACTION_STOP);
            stopService(context, CaptureProxyService.class, CaptureProxyService.ACTION_STOP);
            startServiceCompat(context, BedrockMitmProxyService.class, BedrockMitmProxyService.ACTION_START);
        } else if (mode == NetworkMode.CAPTURE) {
            stopService(context, BedrockVpnService.class, BedrockVpnService.ACTION_STOP);
            stopService(context, BedrockMitmProxyService.class, BedrockMitmProxyService.ACTION_STOP);
            startServiceCompat(context, CaptureProxyService.class, CaptureProxyService.ACTION_START);
        } else {
            stopService(context, BedrockMitmProxyService.class, BedrockMitmProxyService.ACTION_STOP);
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
        stopService(context, BedrockMitmProxyService.class, BedrockMitmProxyService.ACTION_STOP);
    }

    public static boolean isAnyRunning() {
        return BedrockMitmProxyService.isRunning || CaptureProxyService.isRunning || BedrockVpnService.isRunning;
    }

    public static String getCopyableIp() {
        return NetworkUtils.getLocalIpv4Address();
    }

    public static void copyProxyIpToClipboard(Context context) {
        String ip = getCopyableIp();
        int port = BedrockMitmProxyService.isRunning ? BedrockMitmProxyService.boundPort : CaptureProxyService.boundPort;
        ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("LeviBedrock IP", ip));
            Toast.makeText(context, "Đã copy IP: " + ip + " (Cổng: " + port + ")", Toast.LENGTH_LONG).show();
        }
    }

    public static String getProxyAddressDisplay() {
        int port = BedrockMitmProxyService.isRunning ? BedrockMitmProxyService.boundPort : CaptureProxyService.boundPort;
        return NetworkUtils.getLocalIpv4Address() + ":" + port;
    }

    public static String getStatusText() {
        if (BedrockMitmProxyService.isRunning) {
            return "MITM Active | " + getProxyAddressDisplay()
                    + " -> " + BedrockMitmProxyService.activeTargetLabel
                    + " (Pkt: " + BedrockMitmProxyService.packetsRelayed + ") [Chạm để copy]";
        }
        boolean vpn = BedrockVpnService.isRunning;
        boolean cap = CaptureProxyService.isRunning;
        String proxyAddr = getProxyAddressDisplay();
        String pktStats = "TCP:" + CaptureProxyService.tcpPacketsRelayed
                + " UDP:" + CaptureProxyService.udpPacketsRelayed;

        if (vpn && cap) {
            return "VPN+Relay Active | IP: " + proxyAddr + " (" + pktStats + ") [Chạm để copy]";
        }
        if (cap) {
            return "Direct Relay Active | IP: " + proxyAddr + " (" + pktStats + ") [Chạm để copy]";
        }
        if (BedrockMitmProxyService.lastError != null && !BedrockMitmProxyService.lastError.isEmpty()) {
            return "Lỗi MITM: " + BedrockMitmProxyService.lastError;
        }
        if (CaptureProxyService.lastError != null && !CaptureProxyService.lastError.isEmpty()) {
            return "Lỗi Relay: " + CaptureProxyService.lastError;
        }
        if (BedrockVpnService.lastError != null && !BedrockVpnService.lastError.isEmpty()) {
            return "Lỗi VPN: " + BedrockVpnService.lastError;
        }
        return "Chưa bật mạng (IP máy: " + NetworkUtils.getLocalIpv4Address() + ")";
    }
}
