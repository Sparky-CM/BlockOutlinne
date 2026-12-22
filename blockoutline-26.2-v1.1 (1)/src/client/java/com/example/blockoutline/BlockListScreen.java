package com.example.blockoutline;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

class BlockListScreen extends Screen {
    private static final int ROW = 22;
    private static final int TOP = 52;

    private final List<AbstractWidget> rowWidgets = new ArrayList<>();
    private final List<Block> shown = new ArrayList<>();
    private String query = "";
    private boolean enabledOnly;
    private int scroll;

    BlockListScreen() {
        super(Component.literal("Block Outline"));
    }

    private int left() { return width / 2 - 150; }
    private int visibleRows() { return Math.max(1, (height - TOP - 36) / ROW); }

    @Override
    protected void init() {
        EditBox search = new EditBox(font, left(), 24, 200, 20, Component.literal("Search"));
        search.setHint(Component.literal("Search blocks..."));
        search.setValue(query);
        search.setResponder(text -> {
            query = text;
            scroll = 0;
            refresh();
        });
        addRenderableWidget(search);
        setInitialFocus(search);

        addRenderableWidget(Button.builder(filterLabel(), b -> {
            enabledOnly = !enabledOnly;
            b.setMessage(filterLabel());
            scroll = 0;
            refresh();
        }).bounds(left() + 204, 24, 96, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Disable all"), b -> {
            Config.enabled.clear();
            BlockOutlineClient.clearPositions();
            refresh();
        }).bounds(width / 2 - 102, height - 28, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(width / 2 + 2, height - 28, 100, 20).build());

        rowWidgets.clear();
        refresh();
    }

    private Component filterLabel() {
        return Component.literal(enabledOnly ? "Showing: On" : "Showing: All");
    }

    /** Re-filters the list and rebuilds only the row buttons, so the search box keeps focus. */
    private void refresh() {
        rowWidgets.forEach(this::removeWidget);
        rowWidgets.clear();
        shown.clear();

        String q = query.toLowerCase(Locale.ROOT).trim();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block.defaultBlockState().isAir()) continue;
            if (enabledOnly && !Config.enabled.contains(block)) continue;
            if (!block.getName().getString().toLowerCase(Locale.ROOT).contains(q)
                    && !Config.id(block).contains(q)) continue;
            shown.add(block);
        }
        shown.sort(Comparator.comparing(b -> b.getName().getString()));
        scroll = Math.max(0, Math.min(scroll, shown.size() - visibleRows()));

        for (int i = 0; i < visibleRows() && scroll + i < shown.size(); i++) {
            Block block = shown.get(scroll + i);
            int y = TOP + i * ROW;
            addRow(Button.builder(toggleLabel(block), b -> {
                if (!Config.enabled.remove(block)) Config.enabled.add(block);
                b.setMessage(toggleLabel(block));
            }).bounds(left() + 204, y, 40, 20).build());
            addRow(Button.builder(Component.literal("■ Color").withColor(Config.color(block)),
                    b -> minecraft.gui.setScreen(new ColorScreen(this, block)))
                    .bounds(left() + 248, y, 52, 20).build());
        }
    }

    private void addRow(Button button) {
        rowWidgets.add(addRenderableWidget(button));
    }

    private static Component toggleLabel(Block block) {
        boolean on = Config.enabled.contains(block);
        return Component.literal(on ? "ON" : "OFF").withColor(on ? 0x55FF55 : 0xAAAAAA);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        g.centeredText(font, title.getString() + " (" + shown.size() + " blocks)", width / 2, 10, 0xFFFFFFFF);
        for (int i = 0; i < visibleRows() && scroll + i < shown.size(); i++) {
            Block block = shown.get(scroll + i);
            int y = TOP + i * ROW;
            if (block.asItem() != Items.AIR) g.item(new ItemStack(block.asItem()), left(), y + 2);
            g.text(font, font.plainSubstrByWidth(block.getName().getString(), 178),
                    left() + 22, y + 6, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        scroll -= (int) Math.signum(scrollY) * 3;
        refresh();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        Config.save();
        BlockOutlineClient.requestScan();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
