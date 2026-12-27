package com.xenithon.xbt.session;

import com.xenithon.xbt.network.JavaUpstreamClient;
import com.xenithon.xbt.network.AuthHandler;
import com.xenithon.xbt.registry.BlockMapper;
import com.xenithon.xbt.registry.EntityMapper;
import com.xenithon.xbt.registry.ItemMapper;
import net.minecraft.server.MinecraftServer;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;

import java.io.IOException;
import java.net.InetAddress;
import java.net.SocketAddress;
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
    private volatile BedrockServerSession bedrockSession;
    private volatile AuthHandler.LoginProfile authProfile;
    private final WorldCache worldCache = new WorldCache(512);

    public PlayerSession(InetAddress address, int port) {
        this.address = address;
        this.port = port;
    }

    public void connectToJava(String host, int port, AuthHandler.LoginProfile profile,
                              BlockMapper blockMapper, EntityMapper entityMapper,
                              ItemMapper itemMapper) {
        ensureOpen();
        try {
            JavaUpstreamClient client = new JavaUpstreamClient(this);
            client.connect(new java.net.InetSocketAddress(host, port), profile,
                null, blockMapper, entityMapper, itemMapper);
            upstream = client;
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to connect Java upstream", exception);
        }
    }

    public void connectToJava(SocketAddress localAddress, MinecraftServer server,
                              AuthHandler.LoginProfile profile, BlockMapper blockMapper,
                              EntityMapper entityMapper, ItemMapper itemMapper) {
        ensureOpen();
        try {
            JavaUpstreamClient client = new JavaUpstreamClient(this);
            client.connect(localAddress, profile, server, blockMapper, entityMapper, itemMapper);
            upstream = client;
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to connect Java upstream", exception);
        }
    }

    public boolean attachBedrock(BedrockServerSession session) {
        ensureOpen();
        if (bedrockSession == session) {
            return false;
        }
        if (bedrockSession != null && bedrockSession != session) {
            throw new IllegalStateException("Player session already has a Bedrock connection");
        }
        bedrockSession = session;
        return true;
    }

    public void setAuthProfile(AuthHandler.LoginProfile profile) {
        ensureOpen();
        authProfile = profile;
    }

    public AuthHandler.LoginProfile authProfile() {
        return authProfile;
    }

    public BedrockServerSession bedrockSession() {
        return bedrockSession;
    }

    public WorldCache worldCache() {
        return worldCache;
    }

    public void handleMovement(double x, double y, double z, float yaw, float pitch,
                               boolean onGround) {
        ensureOpen();
        JavaUpstreamClient active = upstream;
        if (active != null) {
            active.sendMovement(x, y, z, yaw, pitch, onGround);
        }
    }

    public void handleBlockAction(int action, int x, int y, int z, int face) {
        ensureOpen();
        JavaUpstreamClient active = upstream;
        if (active != null) {
            active.sendBlockAction(action, x, y, z, face);
        }
    }

    public void handleInventory(int containerId, int slot, int button, int stateId) {
        ensureOpen();
        JavaUpstreamClient active = upstream;
        if (active != null) {
            active.sendInventory(containerId, slot, button, stateId);
        }
    }

    public void handleChat(String message) {
        ensureOpen();
        JavaUpstreamClient active = upstream;
        if (active != null) {
            active.sendChat(message);
        }
    }

    public void handleCommand(String command) {
        ensureOpen();
        JavaUpstreamClient active = upstream;
        if (active != null) {
            active.sendCommand(command);
        }
    }

    public void handleForm(String formId, String response) {
        ensureOpen();
        JavaUpstreamClient active = upstream;
        if (active != null) {
            active.sendForm(formId, response);
        }
    }

    public void handleChunkRadius(int radius) {
        ensureOpen();
        JavaUpstreamClient active = upstream;
        if (active != null) {
            active.sendChunkRadius(radius);
        }
    }

    public void handleInteract(int entityId, boolean attack) {
        ensureOpen();
        JavaUpstreamClient active = upstream;
        if (active != null) {
            active.sendInteract(entityId, attack);
        }
    }

    public void handleAnimate() {
        ensureOpen();
        JavaUpstreamClient active = upstream;
        if (active != null) {
            active.sendAnimate();
        }
    }

    public void handleHotbar(int slot) {
        ensureOpen();
        JavaUpstreamClient active = upstream;
        if (active != null) {
            active.sendHotbar(slot);
        }
    }

    public void handleAbility(boolean flying) {
        ensureOpen();
        JavaUpstreamClient active = upstream;
        if (active != null) {
            active.sendAbility(flying);
        }
    }

    public void handleLatency(long timestamp) {
        ensureOpen();
        JavaUpstreamClient active = upstream;
        if (active != null) {
            active.sendLatency(timestamp);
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

    public ControlDevice controlDevice() {
        return controlDevice;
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
        BedrockServerSession bedrock = bedrockSession;
        upstream = null;
        bedrockSession = null;
        authProfile = null;
        if (active != null) {
            active.close();
        }
        if (bedrock != null && bedrock.isConnected()) {
            bedrock.close("XBT session closed");
        }
        entityMap.clear();
        containers.clear();
        abilities.clear();
        forms.clear();
        worldCache.clear();
    }

    public enum ControlDevice {
        TOUCH, CONTROLLER, KEYBOARD
    }
}
