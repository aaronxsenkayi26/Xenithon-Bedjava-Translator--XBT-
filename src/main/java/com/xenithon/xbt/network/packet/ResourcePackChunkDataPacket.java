package com.xenithon.xbt.network.packet;

import com.xenithon.xbt.network.PacketCodec;

import java.nio.ByteBuffer;
import java.util.Arrays;

public final class ResourcePackChunkDataPacket {
    private final String uuidVersion;
    private final int chunkIndex;
    private final long offset;
    private final byte[] payload;

    public ResourcePackChunkDataPacket(String uuidVersion, int chunkIndex, long offset, byte[] payload) {
        if (payload == null) {
            throw new NullPointerException("payload");
        }
        this.uuidVersion = uuidVersion;
        this.chunkIndex = chunkIndex;
        this.offset = offset;
        this.payload = Arrays.copyOf(payload, payload.length);
    }

    public byte[] encode() {
        ByteBuffer buffer = ByteBuffer.allocate(payload.length + 1024);
        PacketCodec.writeUtf(buffer, uuidVersion, 255);
        PacketCodec.writeLittleInt(buffer, chunkIndex);
        PacketCodec.writeLittleLong(buffer, offset);
        PacketCodec.writeLittleInt(buffer, payload.length);
        buffer.put(payload);
        buffer.flip();
        byte[] result = new byte[buffer.remaining()];
        buffer.get(result);
        return result;
    }

    public static ResourcePackChunkDataPacket decode(ByteBuffer buffer) {
        String uuidVersion = PacketCodec.readUtf(buffer, 255);
        int chunkIndex = PacketCodec.readLittleInt(buffer);
        long offset = PacketCodec.readLittleLong(buffer);
        int length = PacketCodec.readLittleInt(buffer);
        byte[] payload = new byte[length];
        buffer.get(payload);
        return new ResourcePackChunkDataPacket(uuidVersion, chunkIndex, offset, payload);
    }

    public String uuidVersion() { return uuidVersion; }
    public int chunkIndex() { return chunkIndex; }
    public long offset() { return offset; }
    public byte[] payload() { return Arrays.copyOf(payload, payload.length); }
}
