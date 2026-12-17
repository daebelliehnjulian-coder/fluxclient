package dev.basescout;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** JSON config at .minecraft/config/basescout.json */
public class BaseScoutConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("basescout.json");

    public static final int[] PALETTE = {
            0xFFFF7EB6, 0xFFE0457B, 0xFF8E6CFF, 0xFF1ED6A0, 0xFFFFC857, 0xFF3FA7FF
    };
    public static final String[] PALETTE_NAMES = {"Donut", "Rose", "Violet", "Mint", "Amber", "Sky"};

    public boolean enabled = true;
    public int alertThreshold = 12;
    public boolean chatAlerts = true;
    public boolean logToFile = true;
    public boolean ignoreSpawn = true;
    public int spawnIgnoreRadiusBlocks = 1000;
    public boolean scanOverworld = true;
    public boolean scanNether = true;
    public boolean scanEnd = false;
    public boolean hud = true;
    /** Scanner only runs on these hosts (and their subdomains), or in singleplayer. */
    public List<String> serverAllowlist = new ArrayList<>(List.of("localhost", "127.0.0.1"));
    public int accentIndex = 0;
    public Map<String, int[]> panelPos = new LinkedHashMap<>();
    public Map<String, Integer> weights = defaultWeights();

    /** True when connected to an allowlisted server (or in singleplayer). */
    public boolean serverAllowed() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ServerInfo si = mc.getCurrentServerEntry();
        if (si == null) return mc.isInSingleplayer();
        String host = si.address.toLowerCase(Locale.ROOT).trim();
        int colon = host.lastIndexOf(':');
        if (colon > 0 && host.indexOf(':') == colon) host = host.substring(0, colon);
        for (String a : serverAllowlist) {
            String allowed = a.toLowerCase(Locale.ROOT).trim();
            if (!allowed.isEmpty() && (host.equals(allowed) || host.endsWith("." + allowed))) return true;
        }
        return false;
    }

    public int accent() { return PALETTE[Math.floorMod(accentIndex, PALETTE.length)]; }

    private static Map<String, Integer> defaultWeights() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("minecraft:chest", 1);
        m.put("minecraft:trapped_chest", 1);
        m.put("minecraft:barrel", 1);
        m.put("minecraft:shulker_box", 3);
        m.put("minecraft:ender_chest", 0);
        m.put("minecraft:furnace", 1);
        m.put("minecraft:blast_furnace", 1);
        m.put("minecraft:smoker", 1);
        m.put("minecraft:hopper", 1);
        m.put("minecraft:dispenser", 1);
        m.put("minecraft:dropper", 1);
        m.put("minecraft:brewing_stand", 1);
        m.put("minecraft:bed", 2);
        m.put("minecraft:enchanting_table", 2);
        m.put("minecraft:beacon", 6);
        m.put("minecraft:sign", 0);
        m.put("minecraft:hanging_sign", 0);
        return m;
    }

    public static BaseScoutConfig load() {
        try {
            if (Files.exists(FILE)) {
                BaseScoutConfig c = GSON.fromJson(Files.readString(FILE), BaseScoutConfig.class);
                if (c != null) {
                    if (c.weights == null) c.weights = defaultWeights();
                    if (c.panelPos == null) c.panelPos = new LinkedHashMap<>();
                    if (c.serverAllowlist == null) c.serverAllowlist = new ArrayList<>(List.of("localhost", "127.0.0.1"));
                    c.save();
                    return c;
                }
            }
        } catch (Exception e) {
            BaseScoutClient.LOGGER.error("Bad config, using defaults", e);
        }
        BaseScoutConfig c = new BaseScoutConfig();
        c.save();
        return c;
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException e) {
            BaseScoutClient.LOGGER.error("Could not save config", e);
        }
    }
}
