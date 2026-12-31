package com.xtoxray.client.gui;

import com.xtoxray.XtoXray;
import com.xtoxray.client.ScreenSwitcher;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * Grid of all registered blocks with a search box. Clicking a block adds it to or removes it from the selection;
 * "Done" hands the selection back, "Cancel" drops it. Opened from {@link XrayConfigScreen}, which keeps its own
 * working copy, so nothing is saved here.
 */
public class BlockPickerScreen extends Screen {
    private static final int SLOT_SIZE = 20;
    private static final int SLOT_STEP = 22;
    private static final int GRID_Y = 54;
    private static final int SCROLLBAR_W = 4;
    private static final int SLOT_BG = 0xFF2A2A2A;
    private static final int SLOT_HOVER = 0xFF3A3A3A;
    private static final int SLOT_BORDER = 0xFF555555;
    private static final int SLOT_SELECTED_BG = 0xFF1E3A1E;
    private static final int SLOT_SELECTED_BORDER = 0xFF55FF55;
    private static final int TEXT_WHITE = 0xFFFFFFFF;
    private static final int TEXT_GRAY = 0xFFAAAAAA;

    private static List<Block> allBlocks;
    private static MethodHandle superRender;
    private static MethodHandle superRenderOld;
    private static boolean superRenderFailed;
    private static boolean superRenderOldFailed;

    private final Screen parent;
    private final Consumer<Set<Block>> onDone;
    private final Set<Block> selected;
    private final Map<Block, ItemStack> icons = new HashMap<>();
    private List<Block> filtered = List.of();
    private EditBox searchBox;
    private String query = "";
    private int cols;
    private int gridX;
    private int visibleRows;
    private int scrollRow;
    private boolean onlySelected;

    public BlockPickerScreen(Screen parent, String profileName, Set<Block> current, Consumer<Set<Block>> onDone) {
        super(Component.translatable("xtoxray.picker.title", profileName));
        this.parent = parent;
        this.onDone = onDone;
        this.selected = new LinkedHashSet<>(current);
    }

    static List<Block> allBlocks() {
        if (allBlocks == null) {
            List<Block> blocks = new ArrayList<>();
            for (Block block : BuiltInRegistries.BLOCK) {
                if (!block.defaultBlockState().isAir()) blocks.add(block);
            }
            // Vanilla blocks first, then mods, each by ID.
            blocks.sort(Comparator.comparing((Block b) -> !idOf(b).startsWith("minecraft:")).thenComparing(BlockPickerScreen::idOf));
            allBlocks = List.copyOf(blocks);
        }
        return allBlocks;
    }

    private static String idOf(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    @Override
    protected void init() {
        int gridW = Math.min(this.width - 20, 24 * SLOT_STEP);
        cols = Math.max(1, (gridW - SCROLLBAR_W - 2) / SLOT_STEP);
        gridX = (this.width - cols * SLOT_STEP) / 2;
        visibleRows = Math.max(1, (this.height - 34 - GRID_Y) / SLOT_STEP);

        int searchW = Math.min(240, this.width - 140);
        searchBox = new EditBox(this.font, (this.width - searchW) / 2, 24, searchW, 20, Component.translatable("xtoxray.picker.search"));
        searchBox.setHint(Component.translatable("xtoxray.picker.search_hint"));
        searchBox.setMaxLength(64);
        searchBox.setValue(query);
        searchBox.setResponder(text -> {
            query = text;
            scrollRow = 0;
            refilter();
        });
        addRenderableWidget(searchBox);
        setInitialFocus(searchBox);

        addRenderableWidget(Button.builder(filterLabel(), btn -> {
            onlySelected = !onlySelected;
            btn.setMessage(filterLabel());
            scrollRow = 0;
            refilter();
        }).pos((this.width + searchW) / 2 + 4, 24).width(Math.max(40, Math.min(100, this.width - (this.width + searchW) / 2 - 10))).build());

        int bw = 100;
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), btn -> back())
            .pos(this.width / 2 - bw - 4, this.height - 26).width(bw).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), btn -> {
            onDone.accept(selected);
            back();
        }).pos(this.width / 2 + 4, this.height - 26).width(bw).build());
        refilter();
    }

    private Component filterLabel() {
        return Component.translatable(onlySelected ? "xtoxray.picker.show_all" : "xtoxray.picker.show_selected");
    }

    private void refilter() {
        String q = query.trim().toLowerCase(Locale.ROOT);
        String qSpaced = q.replace('_', ' ');
        List<Block> out = new ArrayList<>();
        for (Block block : allBlocks()) {
            if (onlySelected && !selected.contains(block)) continue;
            if (!q.isEmpty()) {
                String id = idOf(block);
                String name = block.getName().getString().toLowerCase(Locale.ROOT);
                if (!id.contains(q) && !id.replace('_', ' ').contains(qSpaced) && !name.contains(qSpaced)) continue;
            }
            out.add(block);
        }
        filtered = out;
        clampScroll();
    }

    private int totalRows() {
        return (filtered.size() + cols - 1) / cols;
    }

    private void clampScroll() {
        scrollRow = Math.max(0, Math.min(scrollRow, totalRows() - visibleRows));
    }

    private void back() {
        ScreenSwitcher.open(parent);
    }

    @Override
    public void onClose() {
        // Esc behaves like Cancel.
        back();
    }

    // ---- Input ----

    private int indexAt(double mx, double my) {
        if (mx < gridX || my < GRID_Y) return -1;
        int col = (int) ((mx - gridX) / SLOT_STEP);
        int row = (int) ((my - GRID_Y) / SLOT_STEP);
        if (col >= cols || row >= visibleRows) return -1;
        if (mx >= gridX + col * SLOT_STEP + SLOT_SIZE || my >= GRID_Y + row * SLOT_STEP + SLOT_SIZE) return -1;
        int index = (row + scrollRow) * cols + col;
        return index < filtered.size() ? index : -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int index = indexAt(event.x(), event.y());
        if (index >= 0) {
            Block block = filtered.get(index);
            if (!selected.remove(block)) selected.add(block);
            if (onlySelected) refilter();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        scrollRow -= (int) Math.signum(deltaY) * 2;
        clampScroll();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (searchBox != null && searchBox.isFocused() && event.isConfirmation() && filtered.size() == 1) {
            // Enter with exactly one match toggles it, so typing a name and pressing Enter is enough.
            Block block = filtered.get(0);
            if (!selected.remove(block)) selected.add(block);
            return true;
        }
        return super.keyPressed(event);
    }

    // ---- Rendering ----

    /** Render entry point from Minecraft 26.4 on. Overrides at runtime only, so there is no @Override. */
    public void extractRenderState(GuiGraphicsExtractor gge) {
        extractContents(gge, GuiCompat.mouseX(), GuiCompat.mouseY());
        if (superRenderFailed) return;
        try {
            if (superRender == null) superRender = GuiCompat.superRender(MethodHandles.lookup(), BlockPickerScreen.class);
            superRender.invoke(this, gge);
        } catch (Throwable t) {
            if (t instanceof VirtualMachineError fatal) throw fatal;
            superRenderFailed = true;
            XtoXray.LOGGER.warn("Screen render failed, widgets will not be drawn", t);
        }
        drawTooltip(gge, GuiCompat.mouseX(), GuiCompat.mouseY());
    }

    /** Render entry point before Minecraft 26.4. */
    public void extractRenderState(GuiGraphicsExtractor gge, int mouseX, int mouseY, float delta) {
        extractContents(gge, mouseX, mouseY);
        if (superRenderOldFailed) return;
        try {
            if (superRenderOld == null) superRenderOld = GuiCompat.superRenderOld(MethodHandles.lookup(), BlockPickerScreen.class);
            superRenderOld.invoke(this, gge, mouseX, mouseY, delta);
        } catch (Throwable t) {
            if (t instanceof VirtualMachineError fatal) throw fatal;
            superRenderOldFailed = true;
            XtoXray.LOGGER.warn("Screen render failed, widgets will not be drawn", t);
        }
        drawTooltip(gge, mouseX, mouseY);
    }

    private void extractContents(GuiGraphicsExtractor gge, int mouseX, int mouseY) {
        gge.centeredText(this.font, this.title, this.width / 2, 8, TEXT_WHITE);
        boolean icons = Minecraft.getInstance().level != null;
        int first = scrollRow * cols;
        int last = Math.min(filtered.size(), first + visibleRows * cols);
        for (int i = first; i < last; i++) {
            int x = gridX + ((i - first) % cols) * SLOT_STEP;
            int y = GRID_Y + ((i - first) / cols) * SLOT_STEP;
            Block block = filtered.get(i);
            boolean sel = selected.contains(block);
            boolean hovered = mouseX >= x && mouseX < x + SLOT_SIZE && mouseY >= y && mouseY < y + SLOT_SIZE;
            int border = sel ? SLOT_SELECTED_BORDER : SLOT_BORDER;
            gge.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, border);
            gge.fill(x + 1, y + 1, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, hovered ? SLOT_HOVER : sel ? SLOT_SELECTED_BG : SLOT_BG);
            if (icons) {
                // Item data is only bound once a world is loaded; creating a stack earlier crashes.
                gge.item(this.icons.computeIfAbsent(block, XrayConfigScreen::iconFor), x + 2, y + 2);
            } else {
                String path = idOf(block);
                path = path.substring(path.indexOf(':') + 1);
                gge.text(this.font, path.substring(0, Math.min(2, path.length())), x + 4, y + 6, TEXT_WHITE);
            }
        }

        int totalRows = totalRows();
        if (totalRows > visibleRows) {
            int trackX = gridX + cols * SLOT_STEP + 2;
            int trackH = visibleRows * SLOT_STEP - 2;
            int thumbH = Math.max(8, trackH * visibleRows / totalRows);
            int thumbY = GRID_Y + (trackH - thumbH) * scrollRow / (totalRows - visibleRows);
            gge.fill(trackX, GRID_Y, trackX + SCROLLBAR_W, GRID_Y + trackH, SLOT_BG);
            gge.fill(trackX, thumbY, trackX + SCROLLBAR_W, thumbY + thumbH, SLOT_BORDER);
        }

        Component info = filtered.isEmpty()
            ? Component.translatable("xtoxray.picker.no_match")
            : Component.translatable("xtoxray.picker.count", filtered.size(), selected.size());
        gge.text(this.font, info, 10, this.height - 20, TEXT_GRAY);
    }

    private void drawTooltip(GuiGraphicsExtractor gge, int mouseX, int mouseY) {
        int index = indexAt(mouseX, mouseY);
        if (index < 0) return;
        Block block = filtered.get(index);
        gge.setTooltipForNextFrame(this.font, List.of(
            block.getName(),
            Component.literal(idOf(block)).withStyle(ChatFormatting.DARK_GRAY),
            Component.translatable(selected.contains(block) ? "xtoxray.picker.click_remove" : "xtoxray.picker.click_add")
                .withStyle(ChatFormatting.GRAY)),
            Optional.empty(), mouseX, mouseY);
    }
}
