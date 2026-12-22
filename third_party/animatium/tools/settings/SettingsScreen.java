/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.visuals.legacy.animatium.Animatium;
import org.visuals.legacy.animatium.handler.screen.PresetsScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Animatium's settings: tabs on the left, a search box on top, and one row for each option. */
public final class SettingsScreen extends Screen {
    private static final int PANEL = 0xF0101218;
    private static final int SIDE = 0xFF0B0D12;
    private static final int LINE = 0xFF232733;
    private static final int HOVER = 0x14FFFFFF;
    private static final int TEXT = 0xFFE8EBF2;
    private static final int DIM = 0xFF8A90A0;
    private static final int ACCENT = 0xFF4C8DFF;
    private static final int OFF = 0xFF3A3F4D;
    private static final int ROW = 18;
    private static final int TOP = 28;
    private static final int BOTTOM = 24;
    private static final int TABS = 100;
    private static final int CONTROL = 96;

    private final Screen parent;
    private final List<ConfigCategory> categories;
    private final Runnable save;
    private final List<Row> rows = new ArrayList<>();
    private EditBox search;
    private String query = "";
    private int tab;
    private double scroll;
    private Row dragged;

    /** A group's name (no option), an option, or one slider of an option. */
    private record Row(Component label, Option<?> option, int slider) {
    }

    public SettingsScreen(Screen parent, Component title, List<ConfigCategory> categories, Runnable save) {
        super(title);
        this.parent = parent;
        this.categories = categories;
        this.save = save;
    }

    private int panelWidth() {
        return Math.min(this.width - 16, 470);
    }

    private int panelHeight() {
        return Math.min(this.height - 16, 330);
    }

    private int left() {
        return (this.width - this.panelWidth()) / 2;
    }

    private int top() {
        return (this.height - this.panelHeight()) / 2;
    }

    private int listLeft() {
        return this.left() + TABS + 8;
    }

    private int listRight() {
        return this.left() + this.panelWidth() - 10;
    }

    private int listTop() {
        return this.top() + TOP + 4;
    }

    private int listBottom() {
        return this.top() + this.panelHeight() - BOTTOM;
    }

    @Override
    protected void init() {
        this.search = new EditBox(this.font, this.listRight() - 120, this.top() + 7, 120, 14, Component.literal("Search"));
        this.search.setHint(Component.literal("Search"));
        this.search.setValue(this.query);
        this.search.setResponder(text -> {
            this.query = text;
            this.scroll = 0;
            this.fillRows();
        });
        this.addRenderableWidget(this.search);
        this.fillRows();
    }

    private void fillRows() {
        this.rows.clear();
        final String wanted = this.query.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < this.categories.size(); i++) {
            if (wanted.isEmpty() && i != this.tab) continue;
            final ConfigCategory category = this.categories.get(i);
            this.addRows(wanted.isEmpty() ? null : category.name(), category.options(), wanted);
            for (final OptionGroup group : category.groups()) this.addRows(group.name(), group.options(), wanted);
        }
    }

    private void addRows(Component header, List<Option<?>> options, String wanted) {
        boolean named = header == null;
        for (final Option<?> option : options) {
            if (!option.name().getString().toLowerCase(Locale.ROOT).contains(wanted)) continue;
            if (!named) this.rows.add(new Row(header, null, -1));
            named = true;
            final int sliders = option.controller().sliders();
            this.rows.add(new Row(option.name(), option, sliders == 1 ? 0 : -1));
            for (int i = 0; sliders > 1 && i < sliders; i++) this.rows.add(new Row(Component.empty(), option, i));
        }
    }

    private int maxScroll() {
        return Math.max(0, this.rows.size() * ROW - (this.listBottom() - this.listTop()));
    }

    private Row rowAt(double x, double y) {
        if (x < this.listLeft() || x > this.listRight() || y < this.listTop() || y >= this.listBottom()) return null;
        final int index = (int) ((y - this.listTop() + this.scroll) / ROW);
        return index >= 0 && index < this.rows.size() ? this.rows.get(index) : null;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        final int left = this.left();
        final int top = this.top();
        final int right = left + this.panelWidth();
        final int bottom = top + this.panelHeight();
        graphics.fill(left, top, right, bottom, PANEL);
        graphics.fill(left, top, left + TABS, bottom, SIDE);
        graphics.fill(left + TABS, top + TOP - 1, right, top + TOP, LINE);
        graphics.text(this.font, this.title, left + 8, top + 10, TEXT, false);

        for (int i = 0; i < this.categories.size(); i++) {
            final int y = this.listTop() + i * ROW;
            final boolean chosen = this.query.isBlank() && i == this.tab;
            final boolean hovered = mouseX >= left && mouseX < left + TABS && mouseY >= y && mouseY < y + ROW;
            if (chosen) graphics.fill(left, y, left + 2, y + ROW, ACCENT);
            if (chosen || hovered) graphics.fill(left, y, left + TABS, y + ROW, HOVER);
            graphics.text(this.font, this.categories.get(i).name(), left + 8, y + 5, chosen ? TEXT : DIM, false);
        }

        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
        graphics.enableScissor(left + TABS, this.listTop(), right, this.listBottom());
        final Row under = this.rowAt(mouseX, mouseY);
        for (int i = 0; i < this.rows.size(); i++) {
            final int y = (int) (this.listTop() + i * ROW - this.scroll);
            if (y + ROW > this.listTop() && y < this.listBottom()) this.row(graphics, this.rows.get(i), y, this.rows.get(i) == under);
        }
        graphics.disableScissor();
        if (this.maxScroll() > 0) {
            final int height = this.listBottom() - this.listTop();
            final int size = Math.max(16, height * height / (this.rows.size() * ROW));
            final int y = this.listTop() + (int) ((height - size) * this.scroll / this.maxScroll());
            graphics.fill(right - 5, y, right - 3, y + size, OFF);
        }

        final Component[] names = this.buttons();
        for (int i = 0; i < names.length; i++) {
            final int x = this.buttonLeft(i);
            final boolean hovered = this.overButton(i, mouseX, mouseY);
            graphics.fill(x, bottom - 19, x + 72, bottom - 5, hovered ? 0xFF2C3140 : LINE);
            graphics.centeredText(this.font, names[i], x + 36, bottom - 16, TEXT);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private void row(GuiGraphicsExtractor graphics, Row row, int y, boolean hovered) {
        final int left = this.listLeft();
        final int right = this.listRight();
        if (row.option == null) {
            graphics.text(this.font, row.label, left, y + 6, ACCENT, false);
            return;
        }
        if (hovered) graphics.fill(left - 4, y, right, y + ROW, HOVER);
        final ControllerBuilder<?> controller = row.option.controller();
        final int width = right - CONTROL - left - 6;
        String name = row.label.getString();
        if (this.font.width(name) > width) name = this.font.plainSubstrByWidth(name, width - 6) + "..";
        graphics.text(this.font, name, left, y + 5, row.option.changed() ? TEXT : 0xFFB9BECB, false);
        if (row.slider >= 0) {
            final int from = right - CONTROL;
            final Component value = controller.sliderLabel(row.slider);
            final int track = CONTROL - 58;
            final int at = from + (int) (track * controller.slider(row.slider));
            graphics.fill(from, y + 8, from + track, y + 10, OFF);
            graphics.fill(from, y + 8, at, y + 10, ACCENT);
            graphics.fill(at - 1, y + 5, at + 2, y + 13, TEXT);
            graphics.text(this.font, value, right - 2 - this.font.width(value), y + 5, DIM, false);
        } else if (row.option.get() instanceof Boolean on) {
            graphics.fill(right - 22, y + 4, right - 2, y + 14, on ? ACCENT : OFF);
            graphics.fill(on ? right - 11 : right - 21, y + 5, on ? right - 3 : right - 13, y + 13, TEXT);
        } else {
            final Component value = controller.value();
            if (row.option.get() instanceof java.awt.Color color) {
                graphics.fill(right - 14, y + 3, right - 2, y + 15, color.getRGB() | 0xFF000000);
                graphics.text(this.font, value, right - 18 - this.font.width(value), y + 5, DIM, false);
            } else {
                final int box = this.font.width(value) + 10;
                graphics.fill(right - 2 - box, y + 2, right - 2, y + 16, LINE);
                graphics.text(this.font, value, right + 3 - box, y + 5, TEXT, false);
            }
        }
    }

    private Component[] buttons() {
        return new Component[]{Component.literal(Animatium.isEnabled() ? "Mod: On" : "Mod: Off"),
                Component.literal("Presets"), Component.literal("Reset tab"), Component.literal("Done")};
    }

    private int buttonLeft(int index) {
        return this.listRight() - (4 - index) * 76 + 4;
    }

    private boolean overButton(int index, double x, double y) {
        final int left = this.buttonLeft(index);
        final int bottom = this.top() + this.panelHeight();
        return x >= left && x < left + 72 && y >= bottom - 19 && y < bottom - 5;
    }

    private void press(int button) {
        switch (button) {
            case 0 -> {
                Animatium.setEnabled(!Animatium.isEnabled());
                if (this.minecraft.level != null) Animatium.reload();
            }
            case 1 -> {
                this.save.run();
                this.minecraft.gui.setScreen(new PresetsScreen(this));
            }
            case 2 -> {
                final ConfigCategory category = this.categories.get(this.tab);
                category.options().forEach(Option::reset);
                category.groups().forEach(group -> group.options().forEach(Option::reset));
            }
            default -> this.onClose();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (super.mouseClicked(event, doubled)) return true;
        this.setFocused(null);
        final double x = event.x();
        final double y = event.y();
        for (int i = 0; i < 4; i++) {
            if (this.overButton(i, x, y)) {
                this.press(i);
                return true;
            }
        }
        final int chosen = (int) Math.floor((y - this.listTop()) / ROW);
        if (x >= this.left() && x < this.left() + TABS && chosen >= 0 && chosen < this.categories.size()) {
            this.tab = chosen;
            this.scroll = 0;
            this.query = "";
            this.search.setValue("");
            this.fillRows();
            return true;
        }
        final Row row = this.rowAt(x, y);
        if (row == null || row.option == null) return false;
        if (event.button() == 1 && row.option.controller().sliders() > 0) {
            row.option.reset();
        } else if (row.slider >= 0) {
            this.dragged = row;
            this.slide(x);
        } else {
            row.option.controller().click(event.button() == 1 ? -1 : 1);
        }
        return true;
    }

    private void slide(double x) {
        this.dragged.option.controller().slide(this.dragged.slider, (x - (this.listRight() - CONTROL)) / (CONTROL - 58));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.dragged == null) return super.mouseDragged(event, dx, dy);
        this.slide(event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.dragged = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        this.scroll -= vertical * ROW * 2;
        return true;
    }

    @Override
    public void onClose() {
        this.save.run();
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
