package com.xtoxray.client.gui;

import com.xtoxray.client.ScreenSwitcher;
import com.xtoxray.tools.Tool;
import com.xtoxray.tools.Tool.Setting;
import com.xtoxray.tools.ToolSettings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

/** Settings of one tool. Edits the working copy of {@link XrayConfigScreen}, so nothing is saved here. */
public class ToolSettingsScreen extends CompatScreen {
    private static final int WIDTH = 330;
    private static final int LINE_HEIGHT = 10;
    private static final int ROW = 24;
    private static final int GAP = 4;
    private static final int SCROLLBAR_W = 4;

    /** One or two settings next to each other, or a heading. */
    private record Row(List<Setting> settings, String heading) {
    }

    private final Screen parent;
    private final Tool tool;
    private final ToolSettings settings;
    private List<Row> rows = List.of();
    private int scroll;

    public ToolSettingsScreen(Screen parent, Tool tool, ToolSettings settings) {
        super(Component.translatable("xtoxray.tools.settings_title", Component.translatable(tool.nameKey())));
        this.parent = parent;
        this.tool = tool;
        this.settings = settings;
    }

    private int left() {
        return (this.width - contentWidth()) / 2;
    }

    private int contentWidth() {
        return Math.min(WIDTH, this.width - 28);
    }

    private int half() {
        return (contentWidth() - GAP) / 2;
    }

    private List<FormattedCharSequence> description() {
        return this.font.split(Component.translatable(tool.descriptionKey()), contentWidth());
    }

    private int profileY() {
        return 24 + description().size() * LINE_HEIGHT + 4;
    }

    private int rowsY() {
        return profileY() + ROW + 4;
    }

    private int visibleRows() {
        return Math.max(1, (this.height - 30 - rowsY()) / ROW);
    }

    private List<Row> layoutRows() {
        List<Row> result = new ArrayList<>();
        List<Setting> own = tool.settings.stream().filter(s -> !s.isOre() && !s.isHud()).toList();
        addRows(result, own.stream().filter(s -> !s.isToggle()).toList());
        addRows(result, own.stream().filter(Setting::isToggle).toList());
        List<Setting> ores = tool.settings.stream().filter(Setting::isOre).toList();
        if (!ores.isEmpty()) {
            result.add(new Row(List.of(), "xtoxray.settings.ores"));
            addRows(result, ores);
        }
        if (tool.isHud()) {
            result.add(new Row(List.of(), "xtoxray.settings.hud"));
            addRows(result, tool.settings.stream().filter(s -> s.isHud() && !s.isPosition()).toList());
        }
        return result;
    }

    /** Two in a row where both fit. */
    private void addRows(List<Row> result, List<Setting> list) {
        for (int i = 0; i < list.size(); i++) {
            Setting first = list.get(i);
            Setting second = i + 1 < list.size() ? list.get(i + 1) : null;
            if (second != null && fitsHalf(first) && fitsHalf(second)) {
                result.add(new Row(List.of(first, second), null));
                i++;
            } else {
                result.add(new Row(List.of(first), null));
            }
        }
    }

    private boolean fitsHalf(Setting s) {
        int label = this.font.width(Component.translatable(tool.settingKey(s)));
        return label + (s.isToggle() ? 24 : s.isChoice() ? 50 : 30) <= half();
    }

    @Override
    protected void init() {
        rows = layoutRows();
        int x = left();
        int w = contentWidth();
        addRenderableWidget(Button.builder(profileLabel(settings.activeProfile(tool)),
            btn -> ScreenSwitcher.open(new ProfileScreen(this, Component.translatable(tool.nameKey()), new Profiles())))
            .pos(x, profileY()).width(w).build());

        scroll = Math.max(0, Math.min(scroll, rows.size() - visibleRows()));
        for (int i = scroll; i < Math.min(rows.size(), scroll + visibleRows()); i++) {
            Row row = rows.get(i);
            int y = rowsY() + (i - scroll) * ROW;
            if (row.heading() != null) {
                addHeadingButtons(row.heading(), y);
                continue;
            }
            for (int k = 0; k < row.settings().size(); k++) {
                boolean single = row.settings().size() == 1 && !fitsHalf(row.settings().get(k));
                addRenderableWidget(widget(row.settings().get(k), x + k * (half() + GAP), y, single ? w : half()));
            }
        }
        addRenderableWidget(Button.builder(Component.translatable("xtoxray.settings.reset"), btn -> {
            settings.reset(tool);
            rebuildWidgets();
        }).pos(x, this.height - 26).width(half()).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), btn -> onClose())
            .pos(x + half() + GAP, this.height - 26).width(half()).build());
    }

    static Component profileLabel(String name) {
        return Component.translatable("xtoxray.settings.profile", name);
    }

    private void addHeadingButtons(String heading, int y) {
        int x = left() + half() + GAP;
        if (heading.endsWith("hud")) {
            addRenderableWidget(Button.builder(Component.translatable("xtoxray.tools.edit_hud"),
                btn -> ScreenSwitcher.open(new HudEditorScreen(this, settings, tool))).pos(x, y).width(half()).build());
            return;
        }
        int w = (half() - GAP) / 2;
        for (boolean on : new boolean[] {true, false}) {
            addRenderableWidget(Button.builder(Component.translatable(on ? "xtoxray.settings.all" : "xtoxray.settings.none"), btn -> {
                for (Setting s : tool.settings) {
                    if (s.isOre()) settings.set(tool, s.id(), on ? 1 : 0);
                }
                rebuildWidgets();
            }).pos(on ? x : x + w + GAP, y).width(w).build());
        }
    }

    private AbstractWidget widget(Setting s, int x, int y, int w) {
        Component label = Component.translatable(tool.settingKey(s));
        if (s.isToggle()) {
            return Checkbox.builder(label, this.font).pos(x, y).maxWidth(w).selected(settings.isOn(tool, s.id()))
                .onValueChange((cb, on) -> settings.set(tool, s.id(), on ? 1 : 0)).build();
        }
        if (s.isChoice()) {
            return Button.builder(choiceLabel(s), btn -> {
                settings.set(tool, s.id(), (settings.get(tool, s.id()) + 1) % s.options().size());
                btn.setMessage(choiceLabel(s));
            }).pos(x, y).width(w).build();
        }
        return new XraySlider(x, y, w, 20, label, s.min(), s.max(), settings.get(tool, s.id()), value -> settings.set(tool, s.id(), value));
    }

    private Component choiceLabel(Setting s) {
        String option = settings.option(tool, s.id());
        MutableComponent value = Component.translatable("xtoxray.option." + option);
        int rgb = Setting.rgb(option);
        return Component.translatable(tool.settingKey(s)).append(": ").append(rgb < 0 ? value : value.withColor(rgb));
    }

    private void scrollTo(int row) {
        int before = scroll;
        scroll = Math.max(0, Math.min(row, rows.size() - visibleRows()));
        if (scroll != before) rebuildWidgets();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        scrollTo(scroll - (int) Math.signum(deltaY));
        return true;
    }

    @Override
    public void onClose() {
        ScreenSwitcher.open(parent);
    }

    @Override
    protected void drawContents(GuiGraphics gge) {
        gge.drawCenteredString(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
        int x = left();
        int y = 24;
        for (FormattedCharSequence line : description()) {
            gge.drawString(this.font, line, x, y, 0xFFAAAAAA);
            y += LINE_HEIGHT;
        }
        int visible = visibleRows();
        for (int i = scroll; i < Math.min(rows.size(), scroll + visible); i++) {
            String heading = rows.get(i).heading();
            if (heading != null) gge.drawString(this.font, Component.translatable(heading), x, rowsY() + (i - scroll) * ROW + 6, 0xFFFFFF55);
        }
        if (rows.size() <= visible) return;
        int trackX = x + contentWidth() + 6;
        int trackH = visible * ROW - GAP;
        int thumbH = Math.max(8, trackH * visible / rows.size());
        int thumbY = rowsY() + (trackH - thumbH) * scroll / (rows.size() - visible);
        gge.fill(trackX, rowsY(), trackX + SCROLLBAR_W, rowsY() + trackH, 0xFF2A2A2A);
        gge.fill(trackX, thumbY, trackX + SCROLLBAR_W, thumbY + thumbH, 0xFF8A8A8A);
    }

    private final class Profiles implements ProfileStore {
        @Override
        public String active() {
            return settings.activeProfile(tool);
        }

        @Override
        public List<String> names() {
            return settings.profileNames(tool);
        }

        @Override
        public void select(String name) {
            settings.selectProfile(tool, name);
        }

        @Override
        public void create(String name, boolean copy) {
            settings.createProfile(tool, name, copy);
        }

        @Override
        public void rename(String name) {
            settings.renameProfile(tool, name);
        }

        @Override
        public void delete() {
            settings.deleteProfile(tool);
        }
    }
}
