package com.xenithon.xbt.network;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

public final class PacketCodec {
    private PacketCodec() {
    }

    public static int readVarInt(ByteBuffer buffer) {
        int value = 0;
        for (int index = 0; index < 5; index++) {
            if (!buffer.hasRemaining()) {
                throw new IndexOutOfBoundsException("Truncated VarInt");
            }
            int byteValue = buffer.get() & 0xff;
            value |= (byteValue & 0x7f) << (index * 7);
            if ((byteValue & 0x80) == 0) {
                return value;
            }
        }
        throw new IllegalArgumentException("VarInt exceeds 5 bytes");
    }

    public static void writeVarInt(ByteBuffer buffer, int value) {
        while ((value & ~0x7f) != 0) {
            buffer.put((byte) ((value & 0x7f) | 0x80));
            value >>>= 7;
        }
        buffer.put((byte) value);
    }

    public static long readVarLong(ByteBuffer buffer) {
        long value = 0;
        for (int index = 0; index < 10; index++) {
            if (!buffer.hasRemaining()) {
                throw new IndexOutOfBoundsException("Truncated VarLong");
            }
            int byteValue = buffer.get() & 0xff;
            value |= (long) (byteValue & 0x7f) << (index * 7);
            if ((byteValue & 0x80) == 0) {
                return value;
            }
        }
        throw new IllegalArgumentException("VarLong exceeds 10 bytes");
    }

    public static void writeVarLong(ByteBuffer buffer, long value) {
        while ((value & ~0x7fL) != 0) {
            buffer.put((byte) ((value & 0x7f) | 0x80));
            value >>>= 7;
        }
        buffer.put((byte) value);
    }

    public static String readUtf(ByteBuffer buffer, int maxLength) {
        int length = readVarInt(buffer);
        if (length < 0 || length > maxLength) {
            throw new IllegalArgumentException("UTF length is outside 0-" + maxLength);
        }
        if (buffer.remaining() < length) {
            throw new IndexOutOfBoundsException("Truncated UTF string");
        }
        byte[] bytes = new byte[length];
        buffer.get(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    public static void writeUtf(ByteBuffer buffer, String value, int maxLength) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > maxLength) {
            throw new IllegalArgumentException("UTF string exceeds " + maxLength + " bytes");
        }
        writeVarInt(buffer, bytes.length);
        buffer.put(bytes);
    }

    public static short readLittleShort(ByteBuffer buffer) {
        return buffer.order(ByteOrder.LITTLE_ENDIAN).getShort();
    }

    public static void writeLittleShort(ByteBuffer buffer, short value) {
        buffer.order(ByteOrder.LITTLE_ENDIAN).putShort(value);
    }

    public static int readLittleInt(ByteBuffer buffer) {
        return buffer.order(ByteOrder.LITTLE_ENDIAN).getInt();
    }

    public static void writeLittleInt(ByteBuffer buffer, int value) {
        buffer.order(ByteOrder.LITTLE_ENDIAN).putInt(value);
    }

    public static long readLittleLong(ByteBuffer buffer) {
        return buffer.order(ByteOrder.LITTLE_ENDIAN).getLong();
    }

    public static void writeLittleLong(ByteBuffer buffer, long value) {
        buffer.order(ByteOrder.LITTLE_ENDIAN).putLong(value);
    }

    public static ByteBuffer slice(ByteBuffer buffer, int length) {
        if (length < 0 || buffer.remaining() < length) {
            throw new IndexOutOfBoundsException("Requested slice exceeds buffer");
        }
        ByteBuffer result = buffer.slice();
        result.limit(length);
        buffer.position(buffer.position() + length);
        return result.order(ByteOrder.BIG_ENDIAN);
    }
}
