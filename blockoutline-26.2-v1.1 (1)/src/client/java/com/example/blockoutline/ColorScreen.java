package com.example.blockoutline;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;

class ColorScreen extends Screen {
    private final Screen parent;
    private final Block block;

    ColorScreen(Screen parent, Block block) {
        super(block.getName());
        this.parent = parent;
        this.block = block;
    }

    @Override
    protected void init() {
        addChannel("Red", 16, height / 2 - 36);
        addChannel("Green", 8, height / 2 - 12);
        addChannel("Blue", 0, height / 2 + 12);
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(width / 2 - 100, height / 2 + 44, 200, 20).build());
    }

    private void addChannel(String name, int shift, int y) {
        double start = ((Config.color(block) >> shift) & 0xFF) / 255.0;
        addRenderableWidget(new AbstractSliderButton(width / 2 - 100, y, 200, 20, Component.empty(), start) {
            {
                updateMessage();
            }

            @Override
            protected void updateMessage() {
                setMessage(Component.literal(name + ": " + Math.round(value * 255)));
            }

            @Override
            protected void applyValue() {
                int channel = (int) Math.round(value * 255);
                Config.setColor(block, (Config.color(block) & ~(0xFF << shift)) | (channel << shift));
            }
        });
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        g.centeredText(font, title, width / 2, height / 2 - 82, 0xFFFFFFFF);
        g.fill(width / 2 - 30, height / 2 - 68, width / 2 + 30, height / 2 - 44, 0xFF000000 | Config.color(block));
    }

    @Override
    public void onClose() {
        Config.save();
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
