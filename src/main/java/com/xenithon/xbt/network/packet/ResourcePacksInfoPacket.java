package com.xenithon.xbt.network.packet;

import com.xenithon.xbt.network.PacketCodec;

import java.nio.ByteBuffer;
import java.util.List;

public final class ResourcePacksInfoPacket {
    private final boolean mustAccept;
    private final boolean scripting;
    private final boolean addons;
    private final List<PackInfo> packs;

    public ResourcePacksInfoPacket(boolean mustAccept, boolean scripting, boolean addons,
                                   List<PackInfo> packs) {
        if (packs == null) {
            throw new NullPointerException("packs");
        }
        this.mustAccept = mustAccept;
        this.scripting = scripting;
        this.addons = addons;
        this.packs = List.copyOf(packs);
    }

    public byte[] encode() {
        ByteBuffer buffer = ByteBuffer.allocate(packs.size() * 512 + 64);
        buffer.put((byte) (mustAccept ? 1 : 0));
        buffer.put((byte) (scripting ? 1 : 0));
        buffer.put((byte) (addons ? 1 : 0));
        PacketCodec.writeLittleShort(buffer, (short) packs.size());
        for (PackInfo pack : packs) {
            PacketCodec.writeUtf(buffer, pack.uuidVersion(), 255);
            PacketCodec.writeUtf(buffer, pack.version(), 255);
            PacketCodec.writeLittleLong(buffer, pack.sizeBytes());
            PacketCodec.writeUtf(buffer, pack.contentKey(), 255);
            PacketCodec.writeUtf(buffer, pack.subpackName(), 255);
        }
        buffer.flip();
        byte[] result = new byte[buffer.remaining()];
        buffer.get(result);
        return result;
    }

    public record PackInfo(String uuidVersion, String version, long sizeBytes,
                           String contentKey, String subpackName) {
    }
}
