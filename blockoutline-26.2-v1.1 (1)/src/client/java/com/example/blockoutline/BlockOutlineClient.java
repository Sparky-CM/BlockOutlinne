package com.example.blockoutline;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BlockOutlineClient implements ClientModInitializer {
    private static final int CHUNK_RADIUS = 16;
    private static final int MAX_MATCHES = 2000;
    private static final int RESCAN_TICKS = 20;
    private static final int POSITION_COLOR = 0xFF00FFFF; // ARGB cyan

    private static final Set<BlockPos> positions = new HashSet<>();
    private static int ticks;
    private final List<Match> matches = new ArrayList<>();
    private ClientLevel lastLevel;

    private record Match(BlockPos pos, Block block) {}

    static void clearPositions() { positions.clear(); }
    static void requestScan() { ticks = RESCAN_TICKS; }

    @Override
    public void onInitializeClient() {
        Config.load();
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("blockoutline", "main"));
        KeyMapping menuKey = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category);
        KeyMapping positionKey = key("position", GLFW.GLFW_KEY_B, category);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level != lastLevel) { // new world, server or dimension
                lastLevel = client.level;
                positions.clear();
                matches.clear();
            }
            if (client.level == null || client.player == null) return;

            while (positionKey.consumeClick()) togglePosition(client);
            while (menuKey.consumeClick()) client.gui.setScreen(new BlockListScreen());
            if (++ticks >= RESCAN_TICKS) scan(client);
        });

        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            for (BlockPos pos : positions) draw(pos, POSITION_COLOR);
            for (Match m : matches) {
                if (Config.enabled.contains(m.block())) draw(m.pos(), 0xFF000000 | Config.color(m.block()));
            }
        });
    }

    private static KeyMapping key(String name, int code, KeyMapping.Category category) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.blockoutline." + name, InputConstants.Type.KEYSYM, code, category));
    }

    private static void draw(BlockPos pos, int color) {
        Gizmos.cuboid(pos, GizmoStyle.stroke(color, 2.0f)).setAlwaysOnTop();
    }

    private static BlockPos target(Minecraft client) {
        return client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                ? hit.getBlockPos().immutable() : null;
    }

    private void togglePosition(Minecraft client) {
        BlockPos pos = target(client);
        if (pos == null) return;
        boolean added = positions.add(pos);
        if (!added) positions.remove(pos);
        message(client, (added ? "Outlined " : "Removed ") + pos.toShortString());
    }

    private void scan(Minecraft client) {
        ticks = 0;
        matches.clear();
        if (Config.enabled.isEmpty()) return;

        ClientLevel level = client.level;
        int centerX = SectionPos.blockToSectionCoord(client.player.getBlockX());
        int centerZ = SectionPos.blockToSectionCoord(client.player.getBlockZ());

        // Search outward so the nearest chunks win if the cap is reached.
        for (int r = 0; r <= CHUNK_RADIUS; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    LevelChunk chunk = level.getChunkSource().getChunkNow(centerX + dx, centerZ + dz);
                    if (chunk != null && !scanChunk(level, chunk, centerX + dx, centerZ + dz)) return;
                }
            }
        }
    }

    /** Returns false once the match limit is reached. */
    private boolean scanChunk(ClientLevel level, LevelChunk chunk, int chunkX, int chunkZ) {
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(s -> Config.enabled.contains(s.getBlock()))) continue;
            int baseY = SectionPos.sectionToBlockCoord(level.getSectionYFromSectionIndex(i));
            for (int x = 0; x < 16; x++) {
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        if (!Config.enabled.contains(section.getBlockState(x, y, z).getBlock())) continue;
                        BlockPos pos = new BlockPos(SectionPos.sectionToBlockCoord(chunkX) + x, baseY + y,
                                SectionPos.sectionToBlockCoord(chunkZ) + z);
                        matches.add(new Match(pos, section.getBlockState(x, y, z).getBlock()));
                        if (matches.size() >= MAX_MATCHES) return false;
                    }
                }
            }
        }
        return true;
    }

    private static void message(Minecraft client, String text) {
        client.player.sendOverlayMessage(Component.literal(text));
    }
}
