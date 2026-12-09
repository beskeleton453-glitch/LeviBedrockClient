package com.leviclient.bedrock.network;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import com.leviclient.bedrock.manager.GameAppManager;
import com.leviclient.bedrock.manager.ModuleManager;
import com.leviclient.bedrock.manager.PrefsManager;
import com.leviclient.bedrock.manager.ScriptManager;
import com.leviclient.bedrock.manager.ServerManager;
import com.leviclient.bedrock.model.ClientModule;
import com.leviclient.bedrock.model.ServerEntry;
import com.leviclient.bedrock.overlay.EspState;
import com.leviclient.bedrock.script.ScriptRuntimeEngine;
import io.netty.bootstrap.Bootstrap;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioDatagramChannel;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.netty.channel.raknet.RakChannelFactory;
import org.cloudburstmc.netty.channel.raknet.config.RakChannelOption;
import org.cloudburstmc.protocol.bedrock.BedrockClientSession;
import org.cloudburstmc.protocol.bedrock.BedrockPong;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.codec.compat.BedrockCompat;
import org.cloudburstmc.protocol.bedrock.data.Ability;
import org.cloudburstmc.protocol.bedrock.data.AbilityLayer;
import org.cloudburstmc.protocol.bedrock.data.PacketCompressionAlgorithm;
import org.cloudburstmc.protocol.bedrock.data.PlayerActionType;
import org.cloudburstmc.protocol.bedrock.data.PlayerAuthInputData;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityEventType;
import org.cloudburstmc.protocol.bedrock.data.inventory.transaction.InventoryTransactionType;
import org.cloudburstmc.protocol.bedrock.netty.initializer.BedrockClientInitializer;
import org.cloudburstmc.protocol.bedrock.netty.initializer.BedrockServerInitializer;
import org.cloudburstmc.protocol.bedrock.packet.AddPlayerPacket;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacketHandler;
import org.cloudburstmc.protocol.bedrock.packet.EntityEventPacket;
import org.cloudburstmc.protocol.bedrock.packet.InventoryTransactionPacket;
import org.cloudburstmc.protocol.bedrock.packet.MobEffectPacket;
import org.cloudburstmc.protocol.bedrock.packet.MovePlayerPacket;
import org.cloudburstmc.protocol.bedrock.packet.NetworkSettingsPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayStatusPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerActionPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;
import org.cloudburstmc.protocol.bedrock.packet.RemoveEntityPacket;
import org.cloudburstmc.protocol.bedrock.packet.RequestNetworkSettingsPacket;
import org.cloudburstmc.protocol.bedrock.packet.ServerToClientHandshakePacket;
import org.cloudburstmc.protocol.bedrock.packet.SetEntityMotionPacket;
import org.cloudburstmc.protocol.bedrock.packet.SetPlayerGameTypePacket;
import org.cloudburstmc.protocol.bedrock.packet.StartGamePacket;
import org.cloudburstmc.protocol.bedrock.packet.UpdateAbilitiesPacket;
import org.cloudburstmc.protocol.common.PacketSignal;
import java.lang.reflect.Field;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class BedrockMitmProxyService extends Service {
    public static final String ACTION_START = "com.leviclient.bedrock.MITM_START";
    public static final String ACTION_STOP = "com.leviclient.bedrock.MITM_STOP";
    private static final String CHANNEL_ID = "levi_mitm_channel";
    private static final int NOTIF_ID = 103;

    public static volatile boolean isRunning = false;
    public static volatile String lastError = "";
    public static volatile int boundPort = 19132;
    public static volatile long packetsRelayed = 0;
    public static volatile String activeTargetLabel = "Chưa chọn";

    private static final int[] KNOWN_CODEC_PROTOCOLS = {
            944, 924, 898, 844, 827, 819, 818, 800,
            786, 766, 748, 729, 712, 686, 685, 671,
            662, 649, 630, 622, 618, 594, 589, 582,
            575, 568, 567, 560, 557, 554, 544, 534
    };

    private EventLoopGroup bossGroup;
    private EventLoopGroup clientGroup;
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
                .setContentText("CloudburstMC + Modules tại " + ip + ":" + boundPort)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .build();
        startForeground(NOTIF_ID, notif);
    }

    private ServerEntry resolveTargetServer(ServerManager serverManager, PrefsManager prefs) {
        ServerEntry selected = serverManager.findById(prefs.getActiveServerId());
        String localIp = NetworkUtils.getLocalIpv4Address();
        if (selected == null || "srv_lan".equals(selected.getId()) || localIp.equals(selected.getHost())) {
            for (ServerEntry s : serverManager.getServers()) {
                if (!"srv_lan".equals(s.getId()) && !localIp.equals(s.getHost())) {
                    return s;
                }
            }
            return new ServerEntry("srv_hive", "The Hive", "geo.hivebedrock.network", 19132, "1.26.62");
        }
        return selected;
    }

    private BedrockCodec resolveCodec(int protocolVersion) {
        for (int ver : KNOWN_CODEC_PROTOCOLS) {
            if (ver == protocolVersion) {
                BedrockCodec c = loadCodecByVersion(ver);
                if (c != null) return c;
            }
        }
        BedrockCodec latest = loadCodecByVersion(944);
        return latest != null ? latest : BedrockCompat.CODEC;
    }

    private BedrockCodec loadCodecByVersion(int ver) {
        try {
            Class<?> cls = Class.forName("org.cloudburstmc.protocol.bedrock.codec.v" + ver + ".Bedrock_v" + ver);
            Field f = cls.getField("CODEC");
            return (BedrockCodec) f.get(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void startMitm() {
        if (isRunning) return;
        lastError = "";
        packetsRelayed = 0;
        EspState.clear();

        final PrefsManager prefs = new PrefsManager(this);
        final ServerManager serverManager = new ServerManager(this);
        final ScriptManager scriptManager = new ScriptManager(this);
        final ModuleManager moduleManager = new ModuleManager(this);
        final ServerEntry target = resolveTargetServer(serverManager, prefs);
        activeTargetLabel = target.getName() + " (" + target.getHost() + ":" + target.getPort() + ")";

        new Thread(() -> {
            try {
                bossGroup = new NioEventLoopGroup(2);
                clientGroup = new NioEventLoopGroup(2);
                String ver = GameAppManager.getAppVersion(this, prefs.getTargetPackage());
                BedrockCodec defaultCodec = resolveCodec(944);

                int[] candidatePorts = {19132, 19133, 19134, 19135};
                Throwable bindErr = null;
                Channel boundChannel = null;

                for (int port : candidatePorts) {
                    try {
                        BedrockPong pong = new BedrockPong()
                                .edition("MCPE")
                                .motd("LeviClient -> " + target.getName())
                                .subMotd("Modules + ESP + JS")
                                .playerCount(1)
                                .maximumPlayerCount(20)
                                .gameType("Survival")
                                .version(ver)
                                .protocolVersion(defaultCodec.getProtocolVersion())
                                .ipv4Port(port)
                                .ipv6Port(port);

                        ServerBootstrap bootstrap = new ServerBootstrap()
                                .group(bossGroup)
                                .channelFactory(RakChannelFactory.server(NioDatagramChannel.class))
                                .option(RakChannelOption.RAK_ADVERTISEMENT, pong.toByteBuf())
                                .childHandler(new BedrockServerInitializer() {
                                    @Override
                                    protected void initSession(BedrockServerSession clientToProxy) {
                                        clientToProxy.setCodec(BedrockCompat.CODEC);
                                        new MitmRelayBridge(clientToProxy, target, moduleManager).attach();
                                    }
                                });

                        boundChannel = bootstrap.bind(new InetSocketAddress("0.0.0.0", port))
                                .syncUninterruptibly()
                                .channel();
                        boundPort = port;
                        break;
                    } catch (Throwable t) {
                        bindErr = t;
                    }
                }

                if (boundChannel == null) {
                    throw (bindErr != null ? bindErr : new IllegalStateException("Không thể bind cổng 19132-19135"));
                }

                serverChannel = boundChannel;
                isRunning = true;
                scriptEngine.startWithScripts(scriptManager.getScripts());
            } catch (Throwable t) {
                lastError = t.getClass().getSimpleName() + (t.getMessage() != null ? ": " + t.getMessage() : "");
                isRunning = false;
                cleanupMitm();
            }
        }, "LeviMitmThread").start();
    }

    private class MitmRelayBridge {
        private final BedrockServerSession clientSession;
        private final ServerEntry target;
        private final ModuleManager moduleManager;
        private final Object sessionLock = new Object();

        private volatile BedrockClientSession upstreamSession;
        private volatile boolean upstreamConnecting = false;
        private final List<BedrockPacket> pendingToUpstream = new ArrayList<BedrockPacket>();

        private volatile long localRuntimeId = -1;
        private volatile Vector3f localPos = Vector3f.ZERO;
        private final Map<Long, Vector3f> nearbyPlayers = new ConcurrentHashMap<Long, Vector3f>();
        private final Map<Long, Long> uniqueToRuntimeId = new ConcurrentHashMap<Long, Long>();
        private volatile long lastAttackMs = 0;
        private volatile long lastModuleRefreshMs = 0;

        private volatile boolean modSprint = false;
        private volatile boolean modNoFall = false;
        private volatile boolean modFullBright = false;
        private volatile boolean modSpeed = false;
        private volatile boolean modFastBreak = false;
        private volatile boolean modFly = false;
        private volatile boolean modFreeCam = false;
        private volatile boolean modNoHurtCam = false;
        private volatile boolean modVelocity = false;
        private volatile boolean modKillAura = false;

        private volatile boolean fullBrightApplied = false;
        private volatile boolean speedApplied = false;
        private volatile boolean hasteApplied = false;
        private volatile boolean freeCamApplied = false;

        MitmRelayBridge(BedrockServerSession clientSession, ServerEntry target, ModuleManager moduleManager) {
            this.clientSession = clientSession;
            this.target = target;
            this.moduleManager = moduleManager;
            refreshModuleFlags();
        }

        private void refreshModuleFlags() {
            long now = System.currentTimeMillis();
            if (now - lastModuleRefreshMs < 800) return;
            lastModuleRefreshMs = now;
            boolean sprint = false, nofall = false, fb = false, speed = false, haste = false;
            boolean fly = false, freecam = false, nohurt = false, vel = false, ka = false;
            for (ClientModule m : moduleManager.getEnabledModules()) {
                String id = m.getId();
                if ("mod_autosprint".equals(id)) sprint = true;
                else if ("mod_nofall".equals(id)) nofall = true;
                else if ("mod_fullbright".equals(id)) fb = true;
                else if ("mod_speed".equals(id)) speed = true;
                else if ("mod_fastbreak".equals(id)) haste = true;
                else if ("mod_fly".equals(id)) fly = true;
                else if ("mod_freecam".equals(id)) freecam = true;
                else if ("mod_nohurtcam".equals(id)) nohurt = true;
                else if ("mod_velocity".equals(id)) vel = true;
                else if ("mod_killaura".equals(id) || "mod_packetaura".equals(id) || "mod_triggerbot".equals(id)) ka = true;
            }
            modSprint = sprint;
            modNoFall = nofall;
            modFullBright = fb;
            modSpeed = speed;
            modFastBreak = haste;
            modFly = fly;
            modFreeCam = freecam;
            modNoHurtCam = nohurt;
            modVelocity = vel;
            modKillAura = ka;

            if (localRuntimeId > 0 && clientSession.isConnected()) {
                if (modFullBright && !fullBrightApplied) {
                    fullBrightApplied = true;
                    sendEffectToClient(16, 1, 999999);
                }
                if (modSpeed && !speedApplied) {
                    speedApplied = true;
                    sendEffectToClient(1, 1, 999999);
                }
                if (modFastBreak && !hasteApplied) {
                    hasteApplied = true;
                    sendEffectToClient(3, 1, 999999);
                }
                if (modFreeCam != freeCamApplied) {
                    freeCamApplied = modFreeCam;
                    SetPlayerGameTypePacket gm = new SetPlayerGameTypePacket();
                    gm.setGamemode(modFreeCam ? 6 : 0);
                    clientSession.sendPacket(gm);
                }
            }
        }

        void attach() {
            ScriptRuntimeEngine.mineCallback = (x, y, z) -> {
                BedrockClientSession up = upstreamSession;
                if (up != null && up.isConnected() && localRuntimeId > 0) {
                    PlayerActionPacket action = new PlayerActionPacket();
                    action.setRuntimeEntityId(localRuntimeId);
                    action.setAction(PlayerActionType.START_BREAK);
                    action.setBlockPosition(Vector3i.from(x, y, z));
                    action.setFace(0);
                    up.sendPacket(action);
                }
            };

            clientSession.setPacketHandler(new BedrockPacketHandler() {
                @Override
                public PacketSignal handlePacket(BedrockPacket packet) {
                    packetsRelayed++;
                    refreshModuleFlags();

                    if (packet instanceof RequestNetworkSettingsPacket) {
                        int proto = ((RequestNetworkSettingsPacket) packet).getProtocolVersion();
                        BedrockCodec negotiated = resolveCodec(proto);
                        clientSession.setCodec(negotiated);
                        connectUpstream(negotiated, packet);
                        return PacketSignal.HANDLED;
                    }

                    if (packet instanceof PlayerAuthInputPacket) {
                        PlayerAuthInputPacket input = (PlayerAuthInputPacket) packet;
                        if (input.getPosition() != null) {
                            localPos = input.getPosition();
                            EspState.localX = localPos.getX();
                            EspState.localY = localPos.getY();
                            EspState.localZ = localPos.getZ();
                            ScriptRuntimeEngine.playerX = localPos.getX();
                            ScriptRuntimeEngine.playerY = localPos.getY();
                            ScriptRuntimeEngine.playerZ = localPos.getZ();
                        }
                        if (input.getRotation() != null) {
                            EspState.localPitch = input.getRotation().getX();
                            EspState.localYaw = input.getRotation().getY();
                            ScriptRuntimeEngine.playerPitch = input.getRotation().getX();
                            ScriptRuntimeEngine.playerYaw = input.getRotation().getY();
                        }
                        if (modSprint && input.getMotion() != null && input.getMotion().getY() > 0.1f) {
                            input.getInputData().add(PlayerAuthInputData.START_SPRINTING);
                            input.getInputData().add(PlayerAuthInputData.SPRINTING);
                        }
                        if (modKillAura) {
                            tryAttackNearest();
                        }
                        if (modFreeCam) {
                            return PacketSignal.HANDLED;
                        }
                    } else if (packet instanceof MovePlayerPacket) {
                        MovePlayerPacket mp = (MovePlayerPacket) packet;
                        if (mp.getPosition() != null) {
                            localPos = mp.getPosition();
                            EspState.localX = localPos.getX();
                            EspState.localY = localPos.getY();
                            EspState.localZ = localPos.getZ();
                            ScriptRuntimeEngine.playerX = localPos.getX();
                            ScriptRuntimeEngine.playerY = localPos.getY();
                            ScriptRuntimeEngine.playerZ = localPos.getZ();
                        }
                        if (modNoFall) {
                            mp.setOnGround(true);
                        }
                    }

                    forwardToUpstream(packet);
                    return PacketSignal.HANDLED;
                }

                @Override
                public void onDisconnect(CharSequence reason) {
                    EspState.clear();
                    synchronized (sessionLock) {
                        pendingToUpstream.clear();
                        if (upstreamSession != null && upstreamSession.isConnected()) {
                            upstreamSession.disconnect();
                        }
                    }
                }
            });
        }

        private InetAddress resolveIpv4(String host) throws Exception {
            InetAddress[] all = InetAddress.getAllByName(host);
            for (InetAddress a : all) {
                if (a instanceof Inet4Address) return a;
            }
            return all[0];
        }

        private void connectUpstream(final BedrockCodec codec, final BedrockPacket firstPacket) {
            synchronized (sessionLock) {
                if (upstreamConnecting || upstreamSession != null) {
                    forwardToUpstream(firstPacket);
                    return;
                }
                upstreamConnecting = true;
                pendingToUpstream.add(firstPacket);
            }

            new Thread(() -> {
                try {
                    InetAddress addr = resolveIpv4(target.getHost());
                    new Bootstrap()
                            .group(clientGroup)
                            .channelFactory(RakChannelFactory.client(NioDatagramChannel.class))
                            .option(RakChannelOption.RAK_PROTOCOL_VERSION, 11)
                            .option(RakChannelOption.RAK_CONNECT_TIMEOUT, 10000L)
                            .option(RakChannelOption.RAK_GUID, ThreadLocalRandom.current().nextLong())
                            .handler(new BedrockClientInitializer() {
                                @Override
                                protected void initSession(BedrockClientSession session) {
                                    session.setCodec(codec);
                                    session.setPacketHandler(new BedrockPacketHandler() {
                                        @Override
                                        public PacketSignal handlePacket(BedrockPacket serverPkt) {
                                            packetsRelayed++;
                                            refreshModuleFlags();

                                            if (serverPkt instanceof NetworkSettingsPacket) {
                                                NetworkSettingsPacket nsp = (NetworkSettingsPacket) serverPkt;
                                                clientSession.sendPacketImmediately(nsp);
                                                PacketCompressionAlgorithm alg = nsp.getCompressionAlgorithm();
                                                if (alg != null) {
                                                    session.setCompression(alg);
                                                    clientSession.setCompression(alg);
                                                }
                                                return PacketSignal.HANDLED;
                                            }

                                            if (serverPkt instanceof ServerToClientHandshakePacket) {
                                                String encMsg = "Server bật mã hóa Xbox (Online Mode). Hãy chuyển sang Direct Relay để vào server này!";
                                                lastError = encMsg;
                                                if (session.isConnected()) session.disconnect();
                                                if (clientSession.isConnected()) clientSession.disconnect(encMsg);
                                                return PacketSignal.HANDLED;
                                            }

                                            if (serverPkt instanceof StartGamePacket) {
                                                StartGamePacket sg = (StartGamePacket) serverPkt;
                                                localRuntimeId = sg.getRuntimeEntityId();
                                                if (sg.getPlayerPosition() != null) {
                                                    localPos = sg.getPlayerPosition();
                                                    EspState.localX = localPos.getX();
                                                    EspState.localY = localPos.getY();
                                                    EspState.localZ = localPos.getZ();
                                                    ScriptRuntimeEngine.playerX = localPos.getX();
                                                    ScriptRuntimeEngine.playerY = localPos.getY();
                                                    ScriptRuntimeEngine.playerZ = localPos.getZ();
                                                }
                                            } else if (serverPkt instanceof UpdateAbilitiesPacket) {
                                                if (modFly) {
                                                    UpdateAbilitiesPacket uap = (UpdateAbilitiesPacket) serverPkt;
                                                    for (AbilityLayer layer : uap.getAbilityLayers()) {
                                                        layer.getAbilitiesSet().add(Ability.MAY_FLY);
                                                        layer.getAbilitiesSet().add(Ability.FLYING);
                                                        layer.getAbilityValues().add(Ability.MAY_FLY);
                                                    }
                                                }
                                            } else if (serverPkt instanceof PlayStatusPacket) {
                                                PlayStatusPacket ps = (PlayStatusPacket) serverPkt;
                                                if (ps.getStatus() == PlayStatusPacket.Status.PLAYER_SPAWN) {
                                                    if (modFullBright) {
                                                        fullBrightApplied = true;
                                                        sendEffectToClient(16, 1, 999999);
                                                    }
                                                    if (modSpeed) {
                                                        speedApplied = true;
                                                        sendEffectToClient(1, 1, 999999);
                                                    }
                                                    if (modFastBreak) {
                                                        hasteApplied = true;
                                                        sendEffectToClient(3, 1, 999999);
                                                    }
                                                }
                                            } else if (serverPkt instanceof AddPlayerPacket) {
                                                AddPlayerPacket ap = (AddPlayerPacket) serverPkt;
                                                uniqueToRuntimeId.put(ap.getUniqueEntityId(), ap.getRuntimeEntityId());
                                                if (ap.getPosition() != null) {
                                                    nearbyPlayers.put(ap.getRuntimeEntityId(), ap.getPosition());
                                                    EspState.players.put(ap.getRuntimeEntityId(), new EspState.TrackedPlayer(
                                                            ap.getRuntimeEntityId(),
                                                            ap.getUsername(),
                                                            ap.getPosition().getX(),
                                                            ap.getPosition().getY(),
                                                            ap.getPosition().getZ()
                                                    ));
                                                }
                                            } else if (serverPkt instanceof MovePlayerPacket) {
                                                MovePlayerPacket mp = (MovePlayerPacket) serverPkt;
                                                if (mp.getRuntimeEntityId() != localRuntimeId && mp.getPosition() != null) {
                                                    nearbyPlayers.put(mp.getRuntimeEntityId(), mp.getPosition());
                                                    EspState.TrackedPlayer tp = EspState.players.get(mp.getRuntimeEntityId());
                                                    if (tp != null) {
                                                        tp.x = mp.getPosition().getX();
                                                        tp.y = mp.getPosition().getY();
                                                        tp.z = mp.getPosition().getZ();
                                                    }
                                                }
                                            } else if (serverPkt instanceof RemoveEntityPacket) {
                                                long uid = ((RemoveEntityPacket) serverPkt).getUniqueEntityId();
                                                Long rid = uniqueToRuntimeId.remove(uid);
                                                nearbyPlayers.remove(uid);
                                                EspState.players.remove(uid);
                                                if (rid != null) {
                                                    nearbyPlayers.remove(rid);
                                                    EspState.players.remove(rid);
                                                }
                                            } else if (serverPkt instanceof EntityEventPacket) {
                                                EntityEventPacket ee = (EntityEventPacket) serverPkt;
                                                if (modNoHurtCam && ee.getRuntimeEntityId() == localRuntimeId && ee.getType() == EntityEventType.HURT) {
                                                    return PacketSignal.HANDLED;
                                                }
                                            } else if (serverPkt instanceof SetEntityMotionPacket) {
                                                SetEntityMotionPacket sem = (SetEntityMotionPacket) serverPkt;
                                                if (modVelocity && sem.getRuntimeEntityId() == localRuntimeId) {
                                                    return PacketSignal.HANDLED;
                                                }
                                            }

                                            if (clientSession.isConnected()) {
                                                clientSession.sendPacket(serverPkt);
                                            }
                                            return PacketSignal.HANDLED;
                                        }

                                        @Override
                                        public void onDisconnect(CharSequence reason) {
                                            EspState.clear();
                                            if (clientSession.isConnected()) {
                                                clientSession.disconnect(reason);
                                            }
                                        }
                                    });

                                    synchronized (sessionLock) {
                                        upstreamSession = session;
                                        upstreamConnecting = false;
                                        for (BedrockPacket p : pendingToUpstream) {
                                            session.sendPacket(p);
                                        }
                                        pendingToUpstream.clear();
                                    }
                                }
                            })
                            .connect(new InetSocketAddress(addr, target.getPort()))
                            .addListener(future -> {
                                if (!future.isSuccess()) {
                                    synchronized (sessionLock) {
                                        upstreamConnecting = false;
                                        pendingToUpstream.clear();
                                    }
                                    Throwable cause = future.cause();
                                    String msg = (cause != null)
                                            ? (cause.getClass().getSimpleName() + (cause.getMessage() != null ? ": " + cause.getMessage() : ""))
                                            : "Không kết nối được server";
                                    lastError = msg;
                                    if (clientSession.isConnected()) {
                                        clientSession.disconnect("Lỗi kết nối server đích: " + msg);
                                    }
                                }
                            });
                } catch (Throwable t) {
                    synchronized (sessionLock) {
                        upstreamConnecting = false;
                        pendingToUpstream.clear();
                    }
                    lastError = t.getClass().getSimpleName() + (t.getMessage() != null ? ": " + t.getMessage() : "");
                    if (clientSession.isConnected()) {
                        clientSession.disconnect("Lỗi kết nối server đích: " + lastError);
                    }
                }
            }, "LeviMitmConnectThread").start();
        }

        private void forwardToUpstream(BedrockPacket packet) {
            synchronized (sessionLock) {
                BedrockClientSession up = upstreamSession;
                if (up != null && up.isConnected()) {
                    up.sendPacket(packet);
                } else {
                    pendingToUpstream.add(packet);
                }
            }
        }

        private void sendEffectToClient(int effectId, int amplifier, int duration) {
            if (!clientSession.isConnected() || localRuntimeId <= 0) return;
            MobEffectPacket eff = new MobEffectPacket();
            eff.setRuntimeEntityId(localRuntimeId);
            eff.setEvent(MobEffectPacket.Event.ADD);
            eff.setEffectId(effectId);
            eff.setAmplifier(amplifier);
            eff.setDuration(duration);
            eff.setParticles(false);
            clientSession.sendPacket(eff);
        }

        private void tryAttackNearest() {
            long now = System.currentTimeMillis();
            if (now - lastAttackMs < 220) return;
            BedrockClientSession up = upstreamSession;
            if (up == null || !up.isConnected() || localPos == null) return;

            long bestId = -1;
            double bestDistSq = 4.2 * 4.2;
            for (Map.Entry<Long, Vector3f> e : nearbyPlayers.entrySet()) {
                Vector3f pos = e.getValue();
                double dx = pos.getX() - localPos.getX();
                double dy = pos.getY() - localPos.getY();
                double dz = pos.getZ() - localPos.getZ();
                double d2 = dx * dx + dy * dy + dz * dz;
                if (d2 < bestDistSq) {
                    bestDistSq = d2;
                    bestId = e.getKey();
                }
            }
            if (bestId > 0) {
                lastAttackMs = now;
                InventoryTransactionPacket atk = new InventoryTransactionPacket();
                atk.setTransactionType(InventoryTransactionType.ITEM_USE_ON_ENTITY);
                atk.setActionType(1);
                atk.setRuntimeEntityId(bestId);
                atk.setHotbarSlot(0);
                atk.setPlayerPosition(localPos);
                atk.setClickPosition(Vector3f.ZERO);
                up.sendPacket(atk);
            }
        }
    }

    private void cleanupMitm() {
        isRunning = false;
        EspState.clear();
        scriptEngine.stop();
        if (serverChannel != null) {
            serverChannel.close();
            serverChannel = null;
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
            bossGroup = null;
        }
        if (clientGroup != null) {
            clientGroup.shutdownGracefully();
            clientGroup = null;
        }
    }

    private void stopMitm() {
        cleanupMitm();
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        cleanupMitm();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
