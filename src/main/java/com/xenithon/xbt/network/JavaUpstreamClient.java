package com.xenithon.xbt.network;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.util.concurrent.atomic.AtomicBoolean;

public final class JavaUpstreamClient implements AutoCloseable {
    private final AtomicBoolean connected = new AtomicBoolean();
    private volatile SocketChannel channel;

    public void connect(String host, int port) throws IOException {
        if (!connected.compareAndSet(false, true)) {
            return;
        }
        SocketChannel newChannel = SocketChannel.open();
        newChannel.configureBlocking(false);
        newChannel.connect(new InetSocketAddress(host, port));
        while (!newChannel.finishConnect()) {
            Thread.yield();
        }
        channel = newChannel;
        sendHandshake(host, port);
    }

    private void sendHandshake(String host, int port) throws IOException {
        ByteBuffer payload = ByteBuffer.allocate(512);
        PacketCodec.writeVarInt(payload, 769);
        PacketCodec.writeUtf(payload, host, 255);
        payload.putShort((short) port);
        PacketCodec.writeVarInt(payload, 2);
        PacketCodec.writeVarInt(payload, 0);
        PacketCodec.writeUtf(payload, "xbt", 20);
        payload.flip();
        ByteBuffer packet = ByteBuffer.allocate(payload.remaining() + 5);
        PacketCodec.writeVarInt(packet, payload.remaining());
        packet.put(payload);
        packet.flip();
        channel.write(packet);
    }

    public boolean isConnected() {
        return connected.get() && channel != null && channel.isOpen();
    }

    @Override
    public void close() {
        connected.set(false);
        SocketChannel active = channel;
        channel = null;
        if (active != null) {
            try {
                active.close();
            } catch (IOException exception) {
                System.err.println("Unable to close Java upstream: " + exception.getMessage());
            }
        }
    }
}
