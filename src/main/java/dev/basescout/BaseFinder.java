package dev.basescout;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.*;

/**
 * Scores each chunk as it loads, by summing configurable weights of the block
 * entities (chests, shulkers, furnaces, beds...) the server sent us.
 * Chunks scoring >= alertThreshold are recorded as possible bases.
 */
public class BaseFinder {
    public record Hit(String dimension, ChunkPos chunk, int score, BlockPos sample, Map<String, Integer> counts) {
        public String describe() {
            return "%s  x=%d z=%d  score=%d  %s".formatted(
                    dimension, sample.getX(), sample.getZ(), score, counts);
        }
    }

    private final BaseScoutConfig config;
    private final Map<String, Hit> hits = new LinkedHashMap<>();
    private final Path logFile = FabricLoader.getInstance().getGameDir().resolve("basescout/hits.csv");

    public BaseFinder(BaseScoutConfig config) { this.config = config; }

    public Collection<Hit> hits() { return hits.values(); }
    public void clear() { hits.clear(); }

    public void onChunkLoad(ClientWorld world, WorldChunk chunk) {
        if (!config.enabled || !config.serverAllowed()) return;

        String dim = world.getRegistryKey().getValue().toString();
        if (!dimensionAllowed(dim)) return;

        ChunkPos cp = chunk.getPos();
        if (config.ignoreSpawn) {
            int r = config.spawnIgnoreRadiusBlocks >> 4;
            if (Math.abs(cp.x) <= r && Math.abs(cp.z) <= r) return;
        }

        int score = 0;
        BlockPos sample = null;
        Map<String, Integer> counts = new TreeMap<>();

        for (BlockPos pos : chunk.getBlockEntityPositions()) {
            BlockEntity be = chunk.getBlockEntity(pos);
            if (be == null) continue;
            String id = Registries.BLOCK_ENTITY_TYPE.getId(be.getType()).toString();
            int w = config.weights.getOrDefault(id, 0);
            if (w <= 0) continue;
            score += w;
            counts.merge(id.replace("minecraft:", ""), 1, Integer::sum);
            if (sample == null) sample = pos;
        }

        String key = dim + "|" + cp.x + "|" + cp.z;
        if (score < config.alertThreshold || sample == null) { hits.remove(key); return; }

        boolean isNew = !hits.containsKey(key);
        Hit hit = new Hit(dim, cp, score, sample, counts);
        hits.put(key, hit);
        if (!isNew) return;

        if (config.chatAlerts) alert(hit);
        if (config.logToFile) log(hit);
    }

    private boolean dimensionAllowed(String dim) {
        return switch (dim) {
            case "minecraft:overworld" -> config.scanOverworld;
            case "minecraft:the_nether" -> config.scanNether;
            case "minecraft:the_end" -> config.scanEnd;
            default -> true;
        };
    }

    private void alert(Hit h) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        mc.player.sendMessage(Text.literal("[BaseScout] ").formatted(Formatting.GOLD)
                .append(Text.literal(h.describe()).formatted(Formatting.WHITE)), false);
    }

    private void log(Hit h) {
        try {
            Files.createDirectories(logFile.getParent());
            if (!Files.exists(logFile)) {
                Files.writeString(logFile, "time,dimension,x,z,score,counts\n");
            }
            String line = "%s,%s,%d,%d,%d,\"%s\"\n".formatted(Instant.now(), h.dimension(),
                    h.sample().getX(), h.sample().getZ(), h.score(), h.counts());
            Files.writeString(logFile, line, StandardOpenOption.APPEND);
        } catch (IOException e) {
            BaseScoutClient.LOGGER.warn("Could not write hits log", e);
        }
    }
}
