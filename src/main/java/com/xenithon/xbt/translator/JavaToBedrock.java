package com.xenithon.xbt.translator;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class JavaToBedrock {
    public byte[] translateChunk(int x, int z, byte[] chunk) {
        ByteBuffer buffer = ByteBuffer.allocate(chunk.length + 12).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(0x21).putInt(x).putInt(z).put(chunk);
        return array(buffer);
    }

    public byte[] translateEntity(int entityId, int typeId, double x, double y, double z) {
        ByteBuffer buffer = ByteBuffer.allocate(36).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(0x22).putInt(entityId).putInt(typeId);
        buffer.putDouble(x).putDouble(y).putDouble(z);
        return array(buffer);
    }

    public byte[] translateInventory(int containerId, int slot, int itemId, int count) {
        ByteBuffer buffer = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(0x23).putInt(containerId).putInt(slot).putInt(itemId).putInt(count);
        return array(buffer);
    }

    public byte[] translateDataComponent(String itemId, String componentJson) {
        byte[] component = componentJson.getBytes();
        ByteBuffer buffer = ByteBuffer.allocate(component.length + itemId.length() + 12)
            .order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(0x24).putInt(itemId.length()).put(itemId.getBytes());
        buffer.putInt(component.length).put(component);
        return array(buffer);
    }

    public byte[] translateCustomPayload(String channel, byte[] payload) {
        byte[] channelBytes = channel.getBytes();
        ByteBuffer buffer = ByteBuffer.allocate(channelBytes.length + payload.length + 12)
            .order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(0x25).putInt(channelBytes.length).put(channelBytes);
        buffer.putInt(payload.length).put(payload);
        return array(buffer);
    }

    private static byte[] array(ByteBuffer buffer) {
        buffer.flip();
        byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        return bytes;
    }
}
