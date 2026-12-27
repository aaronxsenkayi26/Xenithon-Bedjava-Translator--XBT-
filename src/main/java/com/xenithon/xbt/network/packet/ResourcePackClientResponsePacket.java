package com.xenithon.xbt.network.packet;

import com.xenithon.xbt.network.PacketCodec;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public final class ResourcePackClientResponsePacket {
    private final int status;
    private final List<String> packIds;

    public ResourcePackClientResponsePacket(int status, List<String> packIds) {
        if (status < 1 || status > 4) {
            throw new IllegalArgumentException("Unknown resource pack response status " + status);
        }
        this.status = status;
        this.packIds = List.copyOf(packIds);
    }

    public static ResourcePackClientResponsePacket decode(ByteBuffer buffer) {
        int status = buffer.get() & 0xff;
        int count = PacketCodec.readLittleShort(buffer) & 0xffff;
        List<String> ids = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            ids.add(PacketCodec.readUtf(buffer, 255));
        }
        return new ResourcePackClientResponsePacket(status, ids);
    }

    public int status() { return status; }
    public List<String> packIds() { return packIds; }
}
