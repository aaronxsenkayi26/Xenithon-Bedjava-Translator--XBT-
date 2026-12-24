package com.xenithon.xbt.translator;

import com.xenithon.xbt.parsers.DataFormatParser;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;

public final class BedrockToJava {
    public byte[] translateMovement(double x, double y, double z, float yaw, float pitch) {
        ByteBuffer buffer = ByteBuffer.allocate(32).order(ByteOrder.BIG_ENDIAN);
        buffer.putInt(0x11);
        buffer.putDouble(x).putDouble(y).putDouble(z);
        buffer.putFloat(yaw).putFloat(pitch);
        return array(buffer);
    }

    public byte[] translateBlockAction(int action, int x, int y, int z, int blockId) {
        ByteBuffer buffer = ByteBuffer.allocate(24).order(ByteOrder.BIG_ENDIAN);
        buffer.putInt(0x12).putInt(action).putInt(x).putInt(y).putInt(z).putInt(blockId);
        return array(buffer);
    }

    public byte[] translateInventory(int containerId, int slot, int itemId, int count) {
        ByteBuffer buffer = ByteBuffer.allocate(20).order(ByteOrder.BIG_ENDIAN);
        buffer.putInt(0x13).putInt(containerId).putInt(slot).putInt(itemId).putInt(count);
        return array(buffer);
    }

    public byte[] translateForm(String json) {
        Map<String, Object> form = DataFormatParser.parseJsonObject(json);
        if (!form.containsKey("type") || !form.containsKey("content")) {
            throw new IllegalArgumentException("Malformed Bedrock form");
        }
        byte[] content = form.toString().getBytes();
        ByteBuffer buffer = ByteBuffer.allocate(content.length + 8).order(ByteOrder.BIG_ENDIAN);
        buffer.putInt(0x14).putInt(content.length).put(content);
        return array(buffer);
    }

    private static byte[] array(ByteBuffer buffer) {
        buffer.flip();
        byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        return bytes;
    }
}
