package com.leviclient.bedrock.network;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import com.leviclient.bedrock.manager.PrefsManager;
import java.io.FileInputStream;
import java.nio.ByteBuffer;

public class BedrockVpnService extends VpnService {
    public static final String ACTION_START = "com.leviclient.bedrock.VPN_START";
    public static final String ACTION_STOP = "com.leviclient.bedrock.VPN_STOP";
    private static final String CHANNEL_ID = "levi_vpn_channel";
    private static final int NOTIF_ID = 101;

    public static volatile boolean isRunning = false;
    public static volatile String lastError = "";

    private ParcelFileDescriptor vpnInterface;
    private Thread vpnThread;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopVpn();
            return START_NOT_STICKY;
        }
        startForegroundNotif();
        startVpn();
        return START_STICKY;
    }

    private void startForegroundNotif() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "LeviBedrock VPN", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
            Notification notif = new Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle("LeviBedrock VPN")
                    .setContentText("Đang duy trì kết nối mạng client (10.8.0.2)")
                    .setSmallIcon(android.R.drawable.stat_sys_vp_phone_call)
                    .build();
            startForeground(NOTIF_ID, notif);
        }
    }

    private void startVpn() {
        if (isRunning && vpnInterface != null) return;
        lastError = "";
        try {
            if (VpnService.prepare(this) != null) {
                lastError = "Chưa cấp quyền VPN";
                isRunning = false;
                stopSelf();
                return;
            }
            Builder builder = new Builder();
            builder.setSession("LeviBedrock VPN")
                    .addAddress("10.8.0.2", 32)
                    .addRoute("10.8.0.0", 24)
                    .setMtu(1500);
            try {
                builder.addDisallowedApplication(getPackageName());
                String targetPkg = new PrefsManager(this).getTargetPackage();
                if (targetPkg != null && !targetPkg.isEmpty()) {
                    builder.addDisallowedApplication(targetPkg);
                }
            } catch (Exception ignored) {
            }

            vpnInterface = builder.establish();
            if (vpnInterface == null) {
                lastError = "Không thể khởi tạo TUN";
                isRunning = false;
                return;
            }
            isRunning = true;

            vpnThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    FileInputStream in = null;
                    try {
                        in = new FileInputStream(vpnInterface.getFileDescriptor());
                        ByteBuffer packet = ByteBuffer.allocate(32767);
                        while (isRunning && !Thread.currentThread().isInterrupted()) {
                            int len = in.read(packet.array());
                            if (len > 0) {
                                packet.clear();
                            } else {
                                Thread.sleep(25);
                            }
                        }
                    } catch (Exception ignored) {
                    } finally {
                        if (in != null) try { in.close(); } catch (Exception ignored) {}
                    }
                }
            }, "LeviBedrockVpnThread");
            vpnThread.start();
        } catch (Exception e) {
            isRunning = false;
            lastError = e.getMessage();
        }
    }

    private void stopVpn() {
        isRunning = false;
        if (vpnThread != null) {
            vpnThread.interrupt();
            vpnThread = null;
        }
        if (vpnInterface != null) {
            try { vpnInterface.close(); } catch (Exception ignored) {}
            vpnInterface = null;
        }
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        isRunning = false;
        if (vpnThread != null) {
            vpnThread.interrupt();
            vpnThread = null;
        }
        if (vpnInterface != null) {
            try { vpnInterface.close(); } catch (Exception ignored) {}
            vpnInterface = null;
        }
        super.onDestroy();
    }
}
