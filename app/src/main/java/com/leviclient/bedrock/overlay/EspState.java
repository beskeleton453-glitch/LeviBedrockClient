package com.leviclient.bedrock.overlay;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class EspState {
    public static class TrackedPlayer {
        public final long entityId;
        public volatile String name;
        public volatile float x;
        public volatile float y;
        public volatile float z;

        public TrackedPlayer(long entityId, String name, float x, float y, float z) {
            this.entityId = entityId;
            this.name = name != null ? name : "Player";
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    public static volatile float localX = 0f;
    public static volatile float localY = 64f;
    public static volatile float localZ = 0f;
    public static volatile float localYaw = 0f;
    public static volatile float localPitch = 0f;

    public static final Map<Long, TrackedPlayer> players = new ConcurrentHashMap<Long, TrackedPlayer>();

    public static void clear() {
        players.clear();
    }
}
