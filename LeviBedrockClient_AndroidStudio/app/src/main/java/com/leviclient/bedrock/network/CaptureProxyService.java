package com.leviclient.bedrock.network;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import com.leviclient.bedrock.manager.GameAppManager;
import com.leviclient.bedrock.manager.PrefsManager;
import com.leviclient.bedrock.manager.ServerManager;
import com.leviclient.bedrock.model.ServerEntry;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class CaptureProxyService extends Service {
    public static final String ACTION_START = "com.leviclient.bedrock.CAPTURE_START";
    public static final String ACTION_STOP = "com.leviclient.bedrock.CAPTURE_STOP";
    private static final String CHANNEL_ID = "levi_capture_channel";
    private static final int NOTIF_ID = 102;
    private static final long SESSION_TIMEOUT_MS = 60000L;

    public static volatile boolean isRunning = false;
    public static volatile int packetsRelayed = 0;
    public static volatile int udpPacketsRelayed = 0;
    public static volatile int tcpPacketsRelayed = 0;
    public static volatile int boundPort = 19132;
    public static volatile String lastError = "";

    private static final byte[] MAGIC = new byte[]{
            0x00, (byte) 0xff, (byte) 0xff, 0x00,
            (byte) 0xfe, (byte) 0xfe, (byte) 0xfe, (byte) 0xfe,
            (byte) 0xfd, (byte) 0xfd, (byte) 0xfd, (byte) 0xfd,
            0x12, 0x34, 0x56, 0x78
    };

    private Thread udpProxyThread;
    private Thread tcpProxyThread;
    private DatagramSocket localUdpSocket;
    private ServerSocket localTcpSocket;

    private final ConcurrentHashMap<String, UdpSession> udpSessions =
            new ConcurrentHashMap<String, UdpSession>();

    private volatile String cachedHost = "";
    private volatile InetAddress cachedDestAddr = null;

    private static class UdpSession {
        final String key;
        final InetAddress clientAddr;
        final int clientPort;
        final DatagramSocket upstreamSocket;
        volatile long lastActiveMs;
        Thread returnThread;

        UdpSession(String key, InetAddress clientAddr, int clientPort, DatagramSocket upstreamSocket) {
            this.key = key;
            this.clientAddr = clientAddr;
            this.clientPort = clientPort;
            this.upstreamSocket = upstreamSocket;
            this.lastActiveMs = System.currentTimeMillis();
        }

        void close() {
            if (upstreamSocket != null && !upstreamSocket.isClosed()) {
                upstreamSocket.close();
            }
            if (returnThread != null) {
                returnThread.interrupt();
            }
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopProxy();
            return START_NOT_STICKY;
        }
        startForegroundNotif();
        startProxy();
        return START_STICKY;
    }

    private void startForegroundNotif() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "LeviBedrock Capture Relay", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
            String ip = NetworkUtils.getLocalIpv4Address();
            Notification notif = new Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle("LeviBedrock Dual Proxy (TCP+UDP)")
                    .setContentText("IP vào game: " + ip + ":" + boundPort)
                    .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                    .build();
            startForeground(NOTIF_ID, notif);
        }
    }

    private void openAvailableSockets() throws Exception {
        int[] candidates = {19132, 19133, 19134, 19135};
        Exception lastEx = null;
        for (int p : candidates) {
            DatagramSocket udp = null;
            ServerSocket tcp = null;
            try {
                udp = new DatagramSocket(null);
                udp.setReuseAddress(true);
                udp.setBroadcast(true);
                udp.bind(new InetSocketAddress("0.0.0.0", p));

                tcp = new ServerSocket();
                tcp.setReuseAddress(true);
                tcp.bind(new InetSocketAddress("0.0.0.0", p));

                localUdpSocket = udp;
                localTcpSocket = tcp;
                boundPort = p;
                return;
            } catch (Exception e) {
                lastEx = e;
                if (udp != null && !udp.isClosed()) udp.close();
                if (tcp != null && !tcp.isClosed()) {
                    try { tcp.close(); } catch (Exception ignored) {}
                }
            }
        }
        DatagramSocket udp = new DatagramSocket(null);
        udp.setReuseAddress(true);
        udp.setBroadcast(true);
        udp.bind(new InetSocketAddress("0.0.0.0", 0));
        localUdpSocket = udp;
        boundPort = udp.getLocalPort();
        try {
            ServerSocket tcp = new ServerSocket();
            tcp.setReuseAddress(true);
            tcp.bind(new InetSocketAddress("0.0.0.0", boundPort));
            localTcpSocket = tcp;
        } catch (Exception ignored) {
            if (lastEx != null) lastError = lastEx.getMessage();
        }
    }

    private InetAddress resolveDestIpv4(String host) throws Exception {
        if (host.equals(cachedHost) && cachedDestAddr != null) {
            return cachedDestAddr;
        }
        InetAddress[] all = InetAddress.getAllByName(host);
        InetAddress chosen = all[0];
        for (InetAddress a : all) {
            if (a instanceof Inet4Address) {
                chosen = a;
                break;
            }
        }
        cachedHost = host;
        cachedDestAddr = chosen;
        return chosen;
    }

    private boolean isLocalSelfTarget(ServerEntry target) {
        if (target == null) return true;
        String host = target.getHost();
        if (host == null || host.trim().isEmpty()) return true;
        if ("127.0.0.1".equals(host) || "localhost".equalsIgnoreCase(host) || "0.0.0.0".equals(host)) {
            return true;
        }
        String lanIp = NetworkUtils.getLocalIpv4Address();
        return lanIp.equals(host);
    }

    private UdpSession getOrCreateSession(final InetAddress clientAddr, final int clientPort) throws Exception {
        final String key = clientAddr.getHostAddress() + ":" + clientPort;
        UdpSession existing = udpSessions.get(key);
        if (existing != null && !existing.upstreamSocket.isClosed()) {
            existing.lastActiveMs = System.currentTimeMillis();
            return existing;
        }

        if (udpSessions.size() > 32) {
            cleanupStaleSessions();
        }

        final DatagramSocket upstream = new DatagramSocket();
        upstream.setSoTimeout(30000);
        final UdpSession session = new UdpSession(key, clientAddr, clientPort, upstream);
        Thread retThread = new Thread(new Runnable() {
            @Override
            public void run() {
                byte[] downBuf = new byte[8192];
                while (isRunning && !upstream.isClosed()) {
                    try {
                        DatagramPacket resp = new DatagramPacket(downBuf, downBuf.length);
                        upstream.receive(resp);
                        session.lastActiveMs = System.currentTimeMillis();
                        udpPacketsRelayed++;
                        packetsRelayed = udpPacketsRelayed + tcpPacketsRelayed;
                        if (localUdpSocket != null && !localUdpSocket.isClosed()) {
                            localUdpSocket.send(new DatagramPacket(
                                    resp.getData(), resp.getLength(), clientAddr, clientPort));
                        }
                    } catch (java.net.SocketTimeoutException timeoutEx) {
                        if (System.currentTimeMillis() - session.lastActiveMs > SESSION_TIMEOUT_MS) {
                            break;
                        }
                    } catch (Exception e) {
                        break;
                    }
                }
                udpSessions.remove(key);
                session.close();
            }
        }, "LeviUdpSession-" + clientPort);
        retThread.setDaemon(true);
        session.returnThread = retThread;
        udpSessions.put(key, session);
        retThread.start();
        return session;
    }

    private void cleanupStaleSessions() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, UdpSession>> it = udpSessions.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, UdpSession> entry = it.next();
            if (now - entry.getValue().lastActiveMs > SESSION_TIMEOUT_MS) {
                it.remove();
                entry.getValue().close();
            }
        }
    }

    private void startProxy() {
        if (isRunning && localUdpSocket != null && !localUdpSocket.isClosed()) return;
        lastError = "";
        packetsRelayed = 0;
        udpPacketsRelayed = 0;
        tcpPacketsRelayed = 0;

        final PrefsManager prefs = new PrefsManager(this);
        final ServerManager serverManager = new ServerManager(this);

        udpProxyThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    openAvailableSockets();
                    isRunning = true;
                    startTcpRelayLoop(prefs, serverManager);

                    byte[] buffer = new byte[8192];
                    while (isRunning && localUdpSocket != null && !localUdpSocket.isClosed()) {
                        DatagramPacket incoming = new DatagramPacket(buffer, buffer.length);
                        localUdpSocket.receive(incoming);
                        udpPacketsRelayed++;
                        packetsRelayed = udpPacketsRelayed + tcpPacketsRelayed;

                        ServerEntry target = serverManager.findById(prefs.getActiveServerId());
                        boolean isLocalSelf = isLocalSelfTarget(target);

                        if (incoming.getLength() >= 25 && (buffer[0] == 0x01 || buffer[0] == 0x02) && isLocalSelf) {
                            String ver = GameAppManager.getAppVersion(CaptureProxyService.this, prefs.getTargetPackage());
                            sendLocalPong(incoming, ver);
                            continue;
                        }

                        if (!isLocalSelf) {
                            InetAddress destAddr = resolveDestIpv4(target.getHost());
                            UdpSession session = getOrCreateSession(incoming.getAddress(), incoming.getPort());
                            session.upstreamSocket.send(new DatagramPacket(
                                    incoming.getData(), incoming.getLength(), destAddr, target.getPort()));
                        }
                    }
                } catch (Exception e) {
                    if (isRunning) {
                        lastError = e.getMessage();
                    }
                    isRunning = false;
                }
            }
        }, "LeviUdpProxyThread");
        udpProxyThread.start();
    }

    private void startTcpRelayLoop(final PrefsManager prefs, final ServerManager serverManager) {
        if (localTcpSocket == null || localTcpSocket.isClosed()) return;
        tcpProxyThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (isRunning && localTcpSocket != null && !localTcpSocket.isClosed()) {
                    try {
                        final Socket clientSock = localTcpSocket.accept();
                        Thread connThread = new Thread(new Runnable() {
                            @Override
                            public void run() {
                                handleTcpConnection(clientSock, prefs, serverManager);
                            }
                        }, "LeviTcpConn");
                        connThread.setDaemon(true);
                        connThread.start();
                    } catch (Exception e) {
                        if (!isRunning) break;
                    }
                }
            }
        }, "LeviTcpAcceptThread");
        tcpProxyThread.setDaemon(true);
        tcpProxyThread.start();
    }

    private void handleTcpConnection(final Socket clientSock, PrefsManager prefs, ServerManager serverManager) {
        Socket upstream = null;
        try {
            ServerEntry target = serverManager.findById(prefs.getActiveServerId());
            if (isLocalSelfTarget(target)) {
                clientSock.close();
                return;
            }
            InetAddress destAddr = resolveDestIpv4(target.getHost());
            upstream = new Socket();
            upstream.connect(new InetSocketAddress(destAddr, target.getPort()), 8000);
            clientSock.setTcpNoDelay(true);
            upstream.setTcpNoDelay(true);

            final Socket finalUpstream = upstream;
            Thread upToClient = new Thread(new Runnable() {
                @Override
                public void run() {
                    pipeStreams(finalUpstream, clientSock);
                }
            }, "LeviTcpDown");
            upToClient.setDaemon(true);
            upToClient.start();

            pipeClientToUpstream(clientSock, finalUpstream, target.getHost() + ":" + target.getPort());
        } catch (Exception ignored) {
        } finally {
            try { clientSock.close(); } catch (Exception ignored) {}
            if (upstream != null) try { upstream.close(); } catch (Exception ignored) {}
        }
    }

    private void pipeClientToUpstream(Socket src, Socket dst, String targetHostHeader) {
        byte[] buf = new byte[8192];
        boolean firstChunk = true;
        try {
            InputStream in = src.getInputStream();
            OutputStream out = dst.getOutputStream();
            int read;
            while (isRunning && (read = in.read(buf)) != -1) {
                if (firstChunk) {
                    firstChunk = false;
                    String head = new String(buf, 0, Math.min(read, 1024), StandardCharsets.ISO_8859_1);
                    if (head.startsWith("GET ") || head.startsWith("POST ") || head.startsWith("HEAD ")) {
                        String full = new String(buf, 0, read, StandardCharsets.ISO_8859_1);
                        String rewritten = full.replaceAll("(?i)(?m)^Host:.*$", "Host: " + targetHostHeader + "\r");
                        byte[] outBytes = rewritten.getBytes(StandardCharsets.ISO_8859_1);
                        out.write(outBytes, 0, outBytes.length);
                        out.flush();
                        tcpPacketsRelayed++;
                        packetsRelayed = udpPacketsRelayed + tcpPacketsRelayed;
                        continue;
                    }
                }
                out.write(buf, 0, read);
                out.flush();
                tcpPacketsRelayed++;
                packetsRelayed = udpPacketsRelayed + tcpPacketsRelayed;
            }
        } catch (Exception ignored) {
        }
    }

    private void pipeStreams(Socket src, Socket dst) {
        byte[] buf = new byte[8192];
        try {
            InputStream in = src.getInputStream();
            OutputStream out = dst.getOutputStream();
            int read;
            while (isRunning && (read = in.read(buf)) != -1) {
                out.write(buf, 0, read);
                out.flush();
                tcpPacketsRelayed++;
                packetsRelayed = udpPacketsRelayed + tcpPacketsRelayed;
            }
        } catch (Exception ignored) {
        }
    }

    private void sendLocalPong(DatagramPacket pingPacket, String version) {
        try {
            byte[] data = pingPacket.getData();
            long clientTime = ByteBuffer.wrap(data, 1, 8).getLong();
            String motdStr = "MCPE;LeviBedrock Relay;748;" + version + ";1;20;123456789;LeviClient;Survival;1;" + boundPort + ";" + boundPort + ";";
            byte[] motdBytes = motdStr.getBytes(StandardCharsets.UTF_8);

            ByteBuffer pong = ByteBuffer.allocate(35 + motdBytes.length);
            pong.put((byte) 0x1c);
            pong.putLong(clientTime);
            pong.putLong(0x1122334455667788L);
            pong.put(MAGIC);
            pong.putShort((short) motdBytes.length);
            pong.put(motdBytes);

            byte[] outBytes = pong.array();
            localUdpSocket.send(new DatagramPacket(outBytes, outBytes.length, pingPacket.getAddress(), pingPacket.getPort()));
        } catch (Exception ignored) {
        }
    }

    private void closeAllSockets() {
        for (UdpSession s : udpSessions.values()) {
            s.close();
        }
        udpSessions.clear();
        if (localUdpSocket != null && !localUdpSocket.isClosed()) {
            localUdpSocket.close();
        }
        if (localTcpSocket != null && !localTcpSocket.isClosed()) {
            try { localTcpSocket.close(); } catch (Exception ignored) {}
        }
    }

    private void stopProxy() {
        isRunning = false;
        closeAllSockets();
        if (udpProxyThread != null) {
            udpProxyThread.interrupt();
            udpProxyThread = null;
        }
        if (tcpProxyThread != null) {
            tcpProxyThread.interrupt();
            tcpProxyThread = null;
        }
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        isRunning = false;
        closeAllSockets();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
