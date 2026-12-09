package com.leviclient.bedrock.network;

import android.os.Handler;
import android.os.Looper;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public class ServerPinger {

    public interface PingCallback {
        void onResult(boolean online, int latencyMs, String motd);
    }

    private static final byte[] OFFLINE_MESSAGE_DATA_ID = new byte[]{
            0x00, (byte) 0xff, (byte) 0xff, 0x00,
            (byte) 0xfe, (byte) 0xfe, (byte) 0xfe, (byte) 0xfe,
            (byte) 0xfd, (byte) 0xfd, (byte) 0xfd, (byte) 0xfd,
            0x12, 0x34, 0x56, 0x78
    };

    public static void pingAsync(final String host, final int port, final PingCallback callback) {
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                DatagramSocket socket = null;
                try {
                    long start = System.currentTimeMillis();
                    InetAddress addr = resolveIpv4First(host);
                    socket = new DatagramSocket();
                    socket.setSoTimeout(4000);

                    ByteBuffer buf = ByteBuffer.allocate(33);
                    buf.put((byte) 0x01);
                    buf.putLong(start);
                    buf.put(OFFLINE_MESSAGE_DATA_ID);
                    buf.putLong(0x0000000012345678L);

                    byte[] req = buf.array();
                    socket.send(new DatagramPacket(req, req.length, addr, port));

                    byte[] respBuf = new byte[2048];
                    DatagramPacket resp = new DatagramPacket(respBuf, respBuf.length);
                    socket.receive(resp);
                    int latency = (int) (System.currentTimeMillis() - start);

                    String motd = "Online";
                    if (resp.getLength() > 35) {
                        int strLen = ((respBuf[33] & 0xFF) << 8) | (respBuf[34] & 0xFF);
                        int avail = Math.min(strLen, resp.getLength() - 35);
                        if (avail > 0) {
                            String raw = new String(respBuf, 35, avail, StandardCharsets.UTF_8);
                            String[] parts = raw.split(";");
                            if (parts.length >= 6) {
                                String cleanMotd = parts[1].replaceAll("\\u00A7.", "").replaceAll("§.", "");
                                motd = cleanMotd + " | v" + parts[3] + " (" + parts[4] + "/" + parts[5] + ")";
                            } else {
                                motd = raw;
                            }
                        }
                    }

                    final int finalLatency = latency;
                    final String finalMotd = motd;
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onResult(true, finalLatency, finalMotd);
                        }
                    });
                } catch (UnknownHostException e) {
                    postFail(mainHandler, callback, "Lỗi DNS");
                } catch (SocketTimeoutException e) {
                    postFail(mainHandler, callback, "Timeout (Offline / Chặn UDP)");
                } catch (Exception e) {
                    postFail(mainHandler, callback, "Lỗi: " + e.getClass().getSimpleName());
                } finally {
                    if (socket != null) socket.close();
                }
            }
        }).start();
    }

    private static InetAddress resolveIpv4First(String host) throws UnknownHostException {
        InetAddress[] all = InetAddress.getAllByName(host);
        for (InetAddress addr : all) {
            if (addr instanceof Inet4Address) return addr;
        }
        return all[0];
    }

    private static void postFail(Handler h, final PingCallback cb, final String msg) {
        h.post(new Runnable() {
            @Override
            public void run() {
                cb.onResult(false, -1, msg);
            }
        });
    }
}
