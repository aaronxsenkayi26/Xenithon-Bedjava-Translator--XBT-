package com.xenithon.xbt.network.packet;

import com.xenithon.xbt.network.PacketCodec;

import java.nio.ByteBuffer;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ResourcePackChunkRequestPacket {
    private final String uuidVersion;
    private final int chunkIndex;

    public ResourcePackChunkRequestPacket(String uuidVersion, int chunkIndex) {
        if (chunkIndex < 0) {
            throw new IllegalArgumentException("chunk index cannot be negative");
        }
        this.uuidVersion = uuidVersion;
        this.chunkIndex = chunkIndex;
    }

    public static ResourcePackChunkRequestPacket decode(ByteBuffer buffer) {
        return new ResourcePackChunkRequestPacket(
            PacketCodec.readUtf(buffer, 255),
            PacketCodec.readLittleInt(buffer)
        );
    }

    public boolean isDuplicate(Map<String, Long> requests, long nowMillis, long cooldownMillis) {
        String key = uuidVersion + ":" + chunkIndex;
        Long previous = requests.get(key);
        if (previous != null && nowMillis - previous < cooldownMillis) {
            return true;
        }
        requests.put(key, nowMillis);
        return false;
    }

    public String uuidVersion() { return uuidVersion; }
    public int chunkIndex() { return chunkIndex; }
}
