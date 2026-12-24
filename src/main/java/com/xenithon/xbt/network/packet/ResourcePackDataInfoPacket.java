package com.xenithon.xbt.network.packet;

import com.xenithon.xbt.network.PacketCodec;

import java.nio.ByteBuffer;
import java.util.Arrays;

public final class ResourcePackDataInfoPacket {
    private final String uuidVersion;
    private final int chunkSize;
    private final int chunkCount;
    private final long compressedSize;
    private final byte[] hash;
    private final int packType;

    public ResourcePackDataInfoPacket(String uuidVersion, int chunkSize, int chunkCount,
                                      long compressedSize, byte[] hash, int packType) {
        if (chunkSize <= 0) {
            throw new ArithmeticException("chunkSize must be positive");
        }
        if (hash == null || hash.length != 32) {
            throw new IllegalArgumentException("SHA-256 hash must contain 32 bytes");
        }
        this.uuidVersion = uuidVersion;
        this.chunkSize = chunkSize;
        this.chunkCount = chunkCount;
        this.compressedSize = compressedSize;
        this.hash = Arrays.copyOf(hash, hash.length);
        this.packType = packType;
    }

    public byte[] encode() {
        ByteBuffer buffer = ByteBuffer.allocate(1024);
        PacketCodec.writeUtf(buffer, uuidVersion, 255);
        PacketCodec.writeLittleInt(buffer, chunkSize);
        PacketCodec.writeLittleInt(buffer, chunkCount);
        PacketCodec.writeLittleLong(buffer, compressedSize);
        buffer.put(hash);
        buffer.put((byte) packType);
        buffer.flip();
        byte[] result = new byte[buffer.remaining()];
        buffer.get(result);
        return result;
    }
}
