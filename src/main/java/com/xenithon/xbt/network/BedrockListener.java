package com.xenithon.xbt.network;

import com.xenithon.xbt.config.XBTConfig;
import com.xenithon.xbt.session.PlayerSession;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class BedrockListener implements AutoCloseable {
    private static final byte[] RAKNET_MAGIC = {
        0x00, (byte) 0xff, (byte) 0xff, 0x00,
        (byte) 0xfe, (byte) 0xfe, (byte) 0xfe, (byte) 0xfe,
        (byte) 0xfd, (byte) 0xfd, (byte) 0xfd, (byte) 0xfd,
        0x12, 0x34, 0x56, 0x78
    };
    private static final long SERVER_GUID = 0x584254434f4e4e45L;
    private final XBTConfig config;
    private final Consumer<PlayerSession> clientHandler;
    private final Map<String, PlayerSession> sessions = new ConcurrentHashMap<>();
    private final AtomicBoolean running = new AtomicBoolean();
    private volatile DatagramSocket socket;

    public BedrockListener(XBTConfig config, Consumer<PlayerSession> clientHandler) {
        this.config = config;
        this.clientHandler = clientHandler;
    }

    public void start() throws IOException {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        socket = new DatagramSocket(config.bedrockPort());
        Thread thread = new Thread(this::listen, "xbt-bedrock-listener");
        thread.setDaemon(true);
        thread.start();
    }

    private void listen() {
        byte[] buffer = new byte[2048];
        while (running.get()) {
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            try {
                socket.receive(packet);
                handle(packet);
            } catch (SocketException exception) {
                if (running.get()) {
                    System.err.println("XBT UDP socket error: " + exception.getMessage());
                }
            } catch (IOException exception) {
                System.err.println("XBT UDP datagram error: " + exception.getMessage());
            }
        }
    }

    private void handle(DatagramPacket packet) throws IOException {
        byte[] data = new byte[packet.getLength()];
        System.arraycopy(packet.getData(), packet.getOffset(), data, 0, data.length);
        if (data.length == 0) {
            return;
        }
        switch (data[0] & 0xff) {
            case 0x01 -> sendUnconnectedPong(packet, data);
            case 0x05 -> sendOpenConnectionReply1(packet, data);
            case 0x07 -> sendOpenConnectionReply2(packet, data);
            case 0x00 -> sendMotd(packet);
            default -> handleConnectionPacket(packet, data);
        }
    }

    private void handleConnectionPacket(DatagramPacket packet, byte[] data) throws IOException {
        if (new String(data, StandardCharsets.UTF_8).startsWith("MCPE;")) {
            sendMotd(packet);
            return;
        }
        String key = packet.getAddress().getHostAddress() + ":" + packet.getPort();
        PlayerSession session = sessions.computeIfAbsent(key,
            ignored -> new PlayerSession(packet.getAddress(), packet.getPort()));
        clientHandler.accept(session);
    }

    private void sendUnconnectedPong(DatagramPacket request, byte[] data) throws IOException {
        if (data.length < 25 || !hasRakNetMagic(data, 9)) {
            return;
        }
        ByteBuffer pong = ByteBuffer.allocate(1024).order(ByteOrder.BIG_ENDIAN);
        pong.put((byte) 0x1c);
        pong.put(data, 1, 8);
        pong.putLong(SERVER_GUID);
        pong.put(RAKNET_MAGIC);
        pong.put(motd().getBytes(StandardCharsets.UTF_8));
        send(request, pong);
    }

    private void sendOpenConnectionReply1(DatagramPacket request, byte[] data) throws IOException {
        if (data.length < 18 || !hasRakNetMagic(data, 1)) {
            return;
        }
        ByteBuffer reply = ByteBuffer.allocate(28).order(ByteOrder.BIG_ENDIAN);
        reply.put((byte) 0x06);
        reply.put(RAKNET_MAGIC);
        reply.putLong(SERVER_GUID);
        reply.put((byte) 0);
        reply.putShort((short) Math.min(data.length, 65535));
        send(request, reply);
    }

    private void sendOpenConnectionReply2(DatagramPacket request, byte[] data) throws IOException {
        int addressOffset = 17;
        int addressLength = rakNetAddressLength(data, addressOffset);
        int mtuOffset = addressOffset + addressLength;
        if (addressLength == 0 || data.length < mtuOffset + 2 + 8
            || !hasRakNetMagic(data, 1)) {
            return;
        }
        ByteBuffer reply = ByteBuffer.allocate(64).order(ByteOrder.BIG_ENDIAN);
        reply.put((byte) 0x08);
        reply.put(RAKNET_MAGIC);
        reply.putLong(SERVER_GUID);
        reply.put(data, addressOffset, addressLength);
        reply.putShort(ByteBuffer.wrap(data, mtuOffset, 2).order(ByteOrder.BIG_ENDIAN).getShort());
        reply.put((byte) 0);
        send(request, reply);
    }

    private int rakNetAddressLength(byte[] data, int offset) {
        if (offset >= data.length) {
            return 0;
        }
        int addressType = data[offset] & 0xff;
        if (addressType == 4) {
            return 7;
        }
        if (addressType == 6) {
            return 29;
        }
        return 0;
    }

    private boolean hasRakNetMagic(byte[] data, int offset) {
        if (data.length < offset + RAKNET_MAGIC.length) {
            return false;
        }
        for (int i = 0; i < RAKNET_MAGIC.length; i++) {
            if (data[offset + i] != RAKNET_MAGIC[i]) {
                return false;
            }
        }
        return true;
    }

    private void send(DatagramPacket request, ByteBuffer buffer) throws IOException {
        buffer.flip();
        byte[] response = new byte[buffer.remaining()];
        buffer.get(response);
        socket.send(new DatagramPacket(response, response.length,
            request.getAddress(), request.getPort()));
    }

    private void sendMotd(DatagramPacket request) throws IOException {
        byte[] response = motd().getBytes(StandardCharsets.UTF_8);
        socket.send(new DatagramPacket(response, response.length,
            request.getAddress(), request.getPort()));
    }

    private String motd() {
        return "MCPE;" + config.motd() + ";769;1.21.1;"
            + sessions.size() + ";" + config.maxPlayers() + ";0;XBT;Survival;1;"
            + config.bedrockPort() + ";" + config.bedrockPort() + ";";
    }

    public void stop() {
        running.set(false);
        DatagramSocket active = socket;
        socket = null;
        if (active != null) {
            active.close();
        }
        sessions.values().forEach(PlayerSession::close);
        sessions.clear();
    }

    public int sessionCount() {
        return sessions.size();
    }

    @Override
    public void close() {
        stop();
    }
}