package com.xenithon.xbt;

import com.xenithon.xbt.config.XBTConfig;
import com.xenithon.xbt.modsupport.BedrockPackBuilder;
import com.xenithon.xbt.modsupport.ModJarScanner;
import com.xenithon.xbt.network.BedrockListener;
import com.xenithon.xbt.session.PlayerSession;
import net.neoforged.fml.common.Mod;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@Mod("xbt")
public final class XBTMain {
    private static final AtomicReference<XBTMain> INSTANCE = new AtomicReference<>();
    private final AtomicReference<BedrockListener> listener = new AtomicReference<>();
    private volatile XBTConfig config;

    public XBTMain() {
        INSTANCE.compareAndSet(null, this);
    }

    public static void main(String[] args) {
        new XBTMain().start();
    }

    public void start() {
        try {
            config = XBTConfig.load(Path.of("config", "xbt", "config.yml"));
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
        session.connectToJava(config.javaHost(), config.javaPort());
    }

    public void stop() {
        BedrockListener active = listener.getAndSet(null);
        if (active != null) {
            active.stop();
        }
    }

    public static XBTMain instance() {
        return INSTANCE.get();
    }
}