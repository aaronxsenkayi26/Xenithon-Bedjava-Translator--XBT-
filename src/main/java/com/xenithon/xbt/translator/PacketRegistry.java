package com.xenithon.xbt.translator;

import java.nio.ByteBuffer;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class PacketRegistry {
    private final Map<Integer, Consumer<ByteBuffer>> handlers = new ConcurrentHashMap<>();

    public void register(int packetId, Consumer<ByteBuffer> handler) {
        if (handler == null) {
            throw new NullPointerException("handler");
        }
        if (handlers.putIfAbsent(packetId, handler) != null) {
            throw new IllegalStateException("Duplicate packet ID " + packetId);
        }
    }

    public boolean dispatch(int packetId, ByteBuffer packet) {
        Consumer<ByteBuffer> handler = handlers.get(packetId);
        if (handler == null) {
            return false;
        }
        handler.accept(packet);
        return true;
    }

    public void unregister(int packetId) {
        handlers.remove(packetId);
    }

    public int size() {
        return handlers.size();
    }
}
