package com.xenithon.xbt.network.packet;

import com.xenithon.xbt.network.PacketCodec;

import java.nio.ByteBuffer;
import java.util.List;

public final class ResourcePackStackPacket {
    private final boolean forced;
    private final List<String> packIds;
    private final String gameVersion;

    public ResourcePackStackPacket(boolean forced, List<String> packIds, String gameVersion) {
        if (packIds == null) {
            throw new NullPointerException("packIds");
        }
        this.forced = forced;
        this.packIds = List.copyOf(packIds);
        this.gameVersion = gameVersion;
    }

    public byte[] encode() {
        ByteBuffer buffer = ByteBuffer.allocate(packIds.size() * 128 + 512);
        buffer.put((byte) (forced ? 1 : 0));
        PacketCodec.writeLittleShort(buffer, (short) packIds.size());
        for (String packId : packIds) {
            PacketCodec.writeUtf(buffer, packId, 255);
        }
        PacketCodec.writeUtf(buffer, gameVersion, 255);
        buffer.flip();
        byte[] result = new byte[buffer.remaining()];
        buffer.get(result);
        return result;
    }
}
