package com.xenithon.xbt;

import com.xenithon.xbt.config.XBTConfig;
import com.xenithon.xbt.modsupport.BedrockPackBuilder;
import com.xenithon.xbt.modsupport.ModJarScanner;
import com.xenithon.xbt.network.BedrockListener;
import com.xenithon.xbt.registry.BlockMapper;
import com.xenithon.xbt.registry.EntityMapper;
import com.xenithon.xbt.registry.ItemMapper;
import com.xenithon.xbt.session.PlayerSession;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.minecraft.server.MinecraftServer;

import java.net.SocketAddress;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@Mod("xbt")
public final class XBTMain {
    private static final AtomicReference<XBTMain> INSTANCE = new AtomicReference<>();
    private final AtomicReference<BedrockListener> listener = new AtomicReference<>();
    private volatile XBTConfig config;
    private volatile MinecraftServer server;
    private volatile SocketAddress javaServerAddress;
    private final BlockMapper blockMapper = new BlockMapper();
    private final EntityMapper entityMapper = new EntityMapper();
    private final ItemMapper itemMapper = new ItemMapper();

    public XBTMain(IEventBus modEventBus) {
        INSTANCE.compareAndSet(null, this);
        if (modEventBus != null) {
            NeoForge.EVENT_BUS.register(this);
        }
    }

    public static void main(String[] args) {
        new XBTMain(null).start();
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        start(event.getServer());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        stop();
    }

    public void start() {
        start(null);
    }

    public void start(MinecraftServer javaServer) {
        try {
            config = XBTConfig.load(Path.of("config", "xbt", "config.yml"));
            blockMapper.loadResource("/mappings/blocks.json");
            entityMapper.loadResource("/mappings/entities.json");
            itemMapper.loadResource("/mappings/items.json");
            server = javaServer;
            javaServerAddress = javaServer == null
                ? null : javaServer.getConnection().startMemoryChannel();
            Path mods = Path.of("mods");
            Path output = Path.of("xbt-output");
            ModJarScanner scanner = new ModJarScanner(mods, Path.of("resourcepacks"));
            List<Path> assets = scanner.scan();
            BedrockPackBuilder.builder()
                .outputDirectory(output)
                .packName("xbt-connector")
                .addAssets(assets)
                .build();

            BedrockListener newListener = new BedrockListener(config, this::connectSession);
            listener.set(newListener);
            newListener.start();
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to start Xenithon Bedjava Translator", exception);
        }
    }

    private void connectSession(PlayerSession session) {
        if (server != null && javaServerAddress != null) {
            session.connectToJava(javaServerAddress, server, session.authProfile(),
                blockMapper, entityMapper, itemMapper);
        } else {
            session.connectToJava(config.javaHost(), config.javaPort(), session.authProfile(),
                blockMapper, entityMapper, itemMapper);
        }
    }

    public void stop() {
        BedrockListener active = listener.getAndSet(null);
        if (active != null) {
            active.stop();
        }
        server = null;
        javaServerAddress = null;
    }

    public static XBTMain instance() {
        return INSTANCE.get();
    }
}