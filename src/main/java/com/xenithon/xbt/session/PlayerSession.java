package com.xenithon.xbt.session;

import com.xenithon.xbt.network.JavaUpstreamClient;

import java.io.IOException;
import java.net.InetAddress;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public final class PlayerSession implements AutoCloseable {
    private final InetAddress address;
    private final int port;
    private final Map<Integer, Integer> entityMap = new ConcurrentHashMap<>();
    private final Map<Integer, String> containers = new ConcurrentHashMap<>();
    private final Map<String, Boolean> abilities = new ConcurrentHashMap<>();
    private final Map<String, String> forms = new ConcurrentHashMap<>();
    private final AtomicBoolean open = new AtomicBoolean(true);
    private volatile ControlDevice controlDevice = ControlDevice.TOUCH;
    private volatile JavaUpstreamClient upstream;

    public PlayerSession(InetAddress address, int port) {
        this.address = address;
        this.port = port;
    }

    public void connectToJava(String host, int port) {
        ensureOpen();
        try {
            JavaUpstreamClient client = new JavaUpstreamClient();
            client.connect(host, port);
            upstream = client;
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to connect Java upstream", exception);
        }
    }

    public void mapEntity(int javaId, int bedrockId) {
        ensureOpen();
        entityMap.put(javaId, bedrockId);
    }

    public Integer bedrockEntity(int javaId) {
        return entityMap.get(javaId);
    }

    public void setContainer(int id, String type) {
        ensureOpen();
        containers.put(id, type);
    }

    public void setAbility(String ability, boolean enabled) {
        ensureOpen();
        abilities.put(ability, enabled);
    }

    public void setForm(String id, String json) {
        ensureOpen();
        forms.put(id, json);
    }

    public void setControlDevice(ControlDevice device) {
        ensureOpen();
        controlDevice = device;
    }

    private void ensureOpen() {
        if (!open.get()) {
            throw new IllegalStateException("Player session is closed");
        }
    }

    public boolean isOpen() {
        return open.get();
    }

    public InetAddress address() {
        return address;
    }

    public int port() {
        return port;
    }

    @Override
    public void close() {
        if (!open.compareAndSet(true, false)) {
            return;
        }
        JavaUpstreamClient active = upstream;
        upstream = null;
        if (active != null) {
            active.close();
        }
        entityMap.clear();
        containers.clear();
        abilities.clear();
        forms.clear();
    }

    public enum ControlDevice {
        TOUCH, CONTROLLER, KEYBOARD
    }
}
