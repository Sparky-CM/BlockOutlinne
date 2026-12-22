package com.example.blockoutline;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Which blocks are outlined and their colors, saved to config/blockoutline.json. */
final class Config {
    static final int DEFAULT_COLOR = 0xFFD500;
    static final Set<Block> enabled = new HashSet<>();
    private static final Map<Block, Integer> colors = new HashMap<>();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("blockoutline.json");

    private static class Data {
        Set<String> enabled = new HashSet<>();
        Map<String, Integer> colors = new HashMap<>();
    }

    static int color(Block block) {
        return colors.getOrDefault(block, DEFAULT_COLOR);
    }

    static void setColor(Block block, int rgb) {
        colors.put(block, rgb);
    }

    static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    static void load() {
        if (!Files.exists(FILE)) return;
        try {
            Data data = new Gson().fromJson(Files.readString(FILE), Data.class);
            if (data == null) return;
            for (Block block : BuiltInRegistries.BLOCK) {
                String id = id(block);
                if (data.enabled.contains(id)) enabled.add(block);
                Integer color = data.colors.get(id);
                if (color != null) colors.put(block, color);
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[blockoutline] Could not load config: " + e);
        }
    }

    static void save() {
        Data data = new Data();
        enabled.forEach(b -> data.enabled.add(id(b)));
        colors.forEach((b, c) -> data.colors.put(id(b), c));
        try {
            Files.writeString(FILE, new Gson().toJson(data));
        } catch (IOException e) {
            System.err.println("[blockoutline] Could not save config: " + e);
        }
    }
}
