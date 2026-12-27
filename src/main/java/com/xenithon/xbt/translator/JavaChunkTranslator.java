package com.xenithon.xbt.translator;

import com.xenithon.xbt.registry.BlockMapper;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.cloudburstmc.protocol.bedrock.packet.LevelChunkPacket;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

public final class JavaChunkTranslator {
    private static final int CHUNK_SECTIONS = 24;
    private static final int SECTION_SIZE = 4096;

    private JavaChunkTranslator() {
    }

    public static LevelChunkPacket translate(ClientboundLevelChunkWithLightPacket packet,
                                               BlockMapper blockMapper) {
        FriendlyByteBuf input = packet.getChunkData().getReadBuffer();
        ByteBuf output = Unpooled.buffer();
        for (int section = 0; section < CHUNK_SECTIONS; section++) {
            input.readShort();
            int[] blockStates = readPaletteContainer(input);
            readPaletteContainer(input);
            writeSubChunk(output, blockStates, blockMapper);
        }
        output.writeByte(0);
        output.writeByte(0);

        LevelChunkPacket bedrock = new LevelChunkPacket();
        bedrock.setChunkX(packet.getX());
        bedrock.setChunkZ(packet.getZ());
        bedrock.setSubChunksLength(CHUNK_SECTIONS);
        bedrock.setCachingEnabled(false);
        bedrock.setRequestSubChunks(false);
        bedrock.setSubChunkLimit(CHUNK_SECTIONS);
        bedrock.setDimension(0);
        bedrock.setData(output);
        return bedrock;
    }

    private static int[] readPaletteContainer(FriendlyByteBuf input) {
        int bits = input.readUnsignedByte();
        if (bits == 0) {
            int value = input.readVarInt();
            int[] values = new int[SECTION_SIZE];
            Arrays.fill(values, value);
            return values;
        }

        int[] palette;
        if (bits < 9) {
            int paletteSize = input.readVarInt();
            palette = new int[paletteSize];
            for (int i = 0; i < paletteSize; i++) {
                palette[i] = input.readVarInt();
            }
        } else {
            palette = null;
        }

        long[] data = input.readLongArray();
        int[] values = decode(data, bits, SECTION_SIZE);
        if (palette == null) {
            return values;
        }
        for (int i = 0; i < values.length; i++) {
            if (values[i] < 0 || values[i] >= palette.length) {
                throw new IllegalArgumentException("Invalid Java palette index " + values[i]);
            }
            values[i] = palette[values[i]];
        }
        return values;
    }

    private static int[] decode(long[] data, int bits, int count) {
        int valuesPerLong = 64 / bits;
        int mask = (1 << bits) - 1;
        int[] values = new int[count];
        for (int i = 0; i < count; i++) {
            int word = i / valuesPerLong;
            int shift = (i % valuesPerLong) * bits;
            values[i] = (int) ((data[word] >>> shift) & mask);
        }
        return values;
    }

    private static void writeSubChunk(ByteBuf output, int[] javaStates, BlockMapper mapper) {
        output.writeByte(8);
        output.writeByte(1);
        output.writeByte(1);

        Map<Integer, Integer> palette = new LinkedHashMap<>();
        int[] bedrockIds = new int[SECTION_SIZE];
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int javaIndex = y * 256 + z * 16 + x;
                    int bedrockIndex = x * 256 + z * 16 + y;
                    int runtimeId = runtimeId(javaStates[javaIndex], mapper);
                    bedrockIds[bedrockIndex] = runtimeId;
                    palette.putIfAbsent(runtimeId, palette.size());
                }
            }
        }

        if (palette.size() == 1) {
            output.writeByte(0);
            writeVarInt(output, 1);
            writeVarInt(output, palette.keySet().iterator().next());
            return;
        }

        int bits = Math.max(1, Integer.SIZE - Integer.numberOfLeadingZeros(palette.size() - 1));
        bits = Math.min(bits, 8);
        output.writeByte(bits);
        int wordCount = (SECTION_SIZE * bits + 63) / 64;
        long[] words = new long[wordCount];
        for (int index = 0; index < SECTION_SIZE; index++) {
            int paletteIndex = palette.get(bedrockIds[index]);
            int wordIndex = index * bits / 64;
            int shift = index * bits % 64;
            words[wordIndex] |= (long) paletteIndex << shift;
        }
        for (long word : words) {
            output.writeLongLE(word);
        }
        writeVarInt(output, palette.size());
        for (int runtimeId : palette.keySet()) {
            writeVarInt(output, runtimeId);
        }
    }

    private static int runtimeId(int javaStateId, BlockMapper mapper) {
        BlockState state = Block.BLOCK_STATE_REGISTRY.byId(javaStateId);
        if (state == null) {
            return mapper.resolve("minecraft:stone");
        }
        String javaId = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        return mapper.resolve(javaId);
    }

    private static void writeVarInt(ByteBuf buffer, int value) {
        while ((value & ~0x7f) != 0) {
            buffer.writeByte((value & 0x7f) | 0x80);
            value >>>= 7;
        }
        buffer.writeByte(value);
    }
}
