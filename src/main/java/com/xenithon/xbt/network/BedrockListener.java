package com.xenithon.xbt.network;

import com.xenithon.xbt.config.XBTConfig;
import com.xenithon.xbt.session.PlayerSession;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class BedrockListener implements AutoCloseable {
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
        if (isPing(data)) {
            sendMotd(packet);
            return;
        }
        String key = packet.getAddress().getHostAddress() + ":" + packet.getPort();
        PlayerSession session = sessions.computeIfAbsent(key,
            ignored -> new PlayerSession(packet.getAddress(), packet.getPort()));
        clientHandler.accept(session);
    }

    private boolean isPing(byte[] data) {
        return data.length >= 1 && (data[0] == 0x01 || data[0] == 0x00)
            || new String(data, StandardCharsets.UTF_8).startsWith("MCPE;");
    }

    private void sendMotd(DatagramPacket request) throws IOException {
        byte[] response = ("MCPE;" + config.motd() + ";769;1.21.1;"
            + sessions.size() + ";" + config.maxPlayers() + ";0;XBT;Survival;1;"
            + config.bedrockPort() + ";" + config.bedrockPort() + ";")
            .getBytes(StandardCharsets.UTF_8);
        socket.send(new DatagramPacket(response, response.length,
            request.getAddress(), request.getPort()));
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