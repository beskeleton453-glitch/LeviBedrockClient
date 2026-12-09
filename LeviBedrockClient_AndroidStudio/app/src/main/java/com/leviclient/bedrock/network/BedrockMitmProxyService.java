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
import com.leviclient.bedrock.manager.ScriptManager;
import com.leviclient.bedrock.manager.ServerManager;
import com.leviclient.bedrock.model.ServerEntry;
import com.leviclient.bedrock.script.ScriptRuntimeEngine;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioDatagramChannel;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.netty.channel.raknet.RakChannelFactory;
import org.cloudburstmc.netty.channel.raknet.config.RakChannelOption;
import org.cloudburstmc.protocol.bedrock.BedrockPong;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.codec.compat.BedrockCompat;
import org.cloudburstmc.protocol.bedrock.data.PlayerActionType;
import org.cloudburstmc.protocol.bedrock.netty.initializer.BedrockServerInitializer;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacketHandler;
import org.cloudburstmc.protocol.bedrock.packet.MovePlayerPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerActionPacket;
import org.cloudburstmc.protocol.bedrock.packet.StartGamePacket;
import org.cloudburstmc.protocol.common.PacketSignal;
import java.net.InetSocketAddress;

public class BedrockMitmProxyService extends Service {
    public static final String ACTION_START = "com.leviclient.bedrock.MITM_START";
    public static final String ACTION_STOP = "com.leviclient.bedrock.MITM_STOP";
    private static final String CHANNEL_ID = "levi_mitm_channel";
    private static final int NOTIF_ID = 103;

    public static volatile boolean isRunning = false;
    public static volatile String lastError = "";
    public static volatile int boundPort = 19132;

    private EventLoopGroup bossGroup;
    private Channel serverChannel;
    private final ScriptRuntimeEngine scriptEngine = new ScriptRuntimeEngine();

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopMitm();
            return START_NOT_STICKY;
        }
        startForegroundNotif();
        startMitm();
        return START_STICKY;
    }

    private void startForegroundNotif() {
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, "LeviBedrock Cloudburst MITM", NotificationManager.IMPORTANCE_LOW);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.createNotificationChannel(ch);
        String ip = NetworkUtils.getLocalIpv4Address();
        Notification notif = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("LeviBedrock MITM Proxy")
                .setContentText("CloudburstMC + Rhino JS tại " + ip + ":" + boundPort)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .build();
        startForeground(NOTIF_ID, notif);
    }

    private void startMitm() {
        if (isRunning) return;
        lastError = "";
        final PrefsManager prefs = new PrefsManager(this);
        final ServerManager serverManager = new ServerManager(this);
        final ScriptManager scriptManager = new ScriptManager(this);

        new Thread(() -> {
            try {
                bossGroup = new NioEventLoopGroup(2);
                String ver = GameAppManager.getAppVersion(this, prefs.getTargetPackage());
                BedrockPong pong = new BedrockPong()
                        .edition("MCPE")
                        .motd("LeviBedrock MITM Proxy")
                        .subMotd("CloudburstMC + JS")
                        .playerCount(1)
                        .maximumPlayerCount(20)
                        .gameType("Survival")
                        .version(ver)
                        .protocolVersion(BedrockCompat.CODEC.getProtocolVersion())
                        .ipv4Port(boundPort)
                        .ipv6Port(boundPort);

                ServerBootstrap bootstrap = new ServerBootstrap()
                        .group(bossGroup)
                        .channelFactory(RakChannelFactory.server(NioDatagramChannel.class))
                        .option(RakChannelOption.RAK_ADVERTISEMENT, pong.toByteBuf())
                        .childHandler(new BedrockServerInitializer() {
                            @Override
                            protected void initSession(BedrockServerSession session) {
                                session.setCodec(BedrockCompat.CODEC);
                                ScriptRuntimeEngine.mineCallback = (x, y, z) -> {
                                    PlayerActionPacket action = new PlayerActionPacket();
                                    action.setAction(PlayerActionType.START_BREAK);
                                    action.setBlockPosition(Vector3i.from(x, y, z));
                                    action.setFace(0);
                                    session.sendPacket(action);
                                };
                                session.setPacketHandler(new BedrockPacketHandler() {
                                    @Override
                                    public PacketSignal handle(StartGamePacket packet) {
                                        if (packet.getPlayerPosition() != null) {
                                            ScriptRuntimeEngine.playerX = packet.getPlayerPosition().getX();
                                            ScriptRuntimeEngine.playerY = packet.getPlayerPosition().getY();
                                            ScriptRuntimeEngine.playerZ = packet.getPlayerPosition().getZ();
                                        }
                                        return PacketSignal.HANDLED;
                                    }

                                    @Override
                                    public PacketSignal handle(MovePlayerPacket packet) {
                                        if (packet.getPosition() != null) {
                                            ScriptRuntimeEngine.playerX = packet.getPosition().getX();
                                            ScriptRuntimeEngine.playerY = packet.getPosition().getY();
                                            ScriptRuntimeEngine.playerZ = packet.getPosition().getZ();
                                        }
                                        if (packet.getRotation() != null) {
                                            ScriptRuntimeEngine.playerPitch = packet.getRotation().getX();
                                            ScriptRuntimeEngine.playerYaw = packet.getRotation().getY();
                                        }
                                        return PacketSignal.HANDLED;
                                    }
                                });
                            }
                        });

                serverChannel = bootstrap.bind(new InetSocketAddress("0.0.0.0", boundPort))
                        .syncUninterruptibly()
                        .channel();
                isRunning = true;
                scriptEngine.startWithScripts(scriptManager.getScripts());
            } catch (Throwable t) {
                lastError = t.getMessage();
                isRunning = false;
            }
        }, "LeviMitmThread").start();
    }

    private void stopMitm() {
        isRunning = false;
        scriptEngine.stop();
        if (serverChannel != null) {
            serverChannel.close();
            serverChannel = null;
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
            bossGroup = null;
        }
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        stopMitm();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
