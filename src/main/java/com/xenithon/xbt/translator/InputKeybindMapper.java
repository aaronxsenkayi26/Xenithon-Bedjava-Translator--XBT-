package com.xenithon.xbt.translator;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class InputKeybindMapper {
    private final Map<String, Integer> mappings = new ConcurrentHashMap<>();

    public InputKeybindMapper() {
        mappings.put("key.attack", 1);
        mappings.put("key.use", 2);
        mappings.put("key.forward", 3);
        mappings.put("key.back", 4);
        mappings.put("key.left", 5);
        mappings.put("key.right", 6);
        mappings.put("key.jump", 7);
        mappings.put("key.sneak", 8);
        mappings.put("key.inventory", 9);
    }

    public int map(String keybind) {
        Integer mapped = mappings.get(keybind);
        if (mapped == null) {
            throw new IllegalArgumentException("Unknown keybind " + keybind);
        }
        return mapped;
    }

    public void register(String keybind, int actionId) {
        mappings.put(keybind, actionId);
    }
}
