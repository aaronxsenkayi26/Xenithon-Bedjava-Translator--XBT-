package com.xenithon.xbt.session;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class WorldCache {
    private final int maxChunks;
    private final Map<ChunkKey, byte[]> chunks = new ConcurrentHashMap<>();
    private final Map<String, byte[]> blockEntities = new ConcurrentHashMap<>();
    private final Map<Integer, byte[]> entities = new ConcurrentHashMap<>();

    public WorldCache(int maxChunks) {
        if (maxChunks <= 0) {
            throw new IllegalArgumentException("maxChunks must be positive");
        }
        this.maxChunks = maxChunks;
    }

    public void putChunk(int dimension, int x, int z, byte[] data) {
        if (data == null) {
            throw new NullPointerException("chunk data");
        }
        chunks.put(new ChunkKey(dimension, x, z), Arrays.copyOf(data, data.length));
        evictIfNeeded();
    }

    public byte[] getChunk(int dimension, int x, int z) {
        byte[] data = chunks.get(new ChunkKey(dimension, x, z));
        return data == null ? null : Arrays.copyOf(data, data.length);
    }

    public void evictDimension(int dimension) {
        chunks.keySet().removeIf(key -> key.dimension() == dimension);
    }

    public void putBlockEntity(String key, byte[] data) {
        blockEntities.put(key, Arrays.copyOf(data, data.length));
    }

    public byte[] getBlockEntity(String key) {
        byte[] data = blockEntities.get(key);
        return data == null ? null : Arrays.copyOf(data, data.length);
    }

    public void putEntity(int id, byte[] data) {
        entities.put(id, Arrays.copyOf(data, data.length));
    }

    public byte[] getEntity(int id) {
        byte[] data = entities.get(id);
        return data == null ? null : Arrays.copyOf(data, data.length);
    }

    private void evictIfNeeded() {
        while (chunks.size() > maxChunks) {
            ChunkKey key = chunks.keySet().stream().findFirst().orElse(null);
            if (key == null) {
                return;
            }
            chunks.remove(key);
        }
    }

    public void clear() {
        chunks.clear();
        blockEntities.clear();
        entities.clear();
    }

    private record ChunkKey(int dimension, int x, int z) {
    }
}
