package com.xtoxray.client.gui;

import com.xtoxray.ConfigData;
import com.xtoxray.ConfigManager;
import com.xtoxray.XrayState;
import com.xtoxray.XtoXray;
import com.xtoxray.client.ScreenSwitcher;
import com.xtoxray.client.VersionCompat;
import com.xtoxray.client.ServerRule;
import com.xtoxray.client.XrayController;
import com.xtoxray.tools.Tool;
import com.xtoxray.tools.ToolSettings;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Config screen: a page with Xray, all tools and the bug report, and the settings of Xray. All edits go to a working copy and are applied on "Done"/Esc (or when the screen is replaced,
 * e.g. on a disconnect). "Cancel" throws them away.
 */
public class XrayConfigScreen extends Screen {
    private static final int KEY_TAB = VersionCompat.code("key.keyboard.tab");
    private static final int KEY_PAGEUP = VersionCompat.code("key.keyboard.page.up");
    private static final int KEY_PAGEDOWN = VersionCompat.code("key.keyboard.page.down");
    private static final int KEY_HOME = VersionCompat.code("key.keyboard.home");
    private static final int KEY_END = VersionCompat.code("key.keyboard.end");
    public enum Tab { TOOLS, XRAY, BUG_REPORT }

    private static final int TEXT_WHITE = 0xFFFFFFFF;
    private static final int TEXT_GRAY = 0xFFAAAAAA;
    private static final int COLOR_ERROR = 0xFFFF5555;
    private static final int COLOR_OK = 0xFF55FF55;
    private static final int COLOR_NOTE = 0xFFFFFF55;
    private static final int SEPARATOR = 0x50FFFFFF;
    private static final int SLOT_SIZE = 18;
    private static final int SLOT_GAP = 2;
    private static final int SLOT_STEP = SLOT_SIZE + SLOT_GAP;
    private static final int SLOT_BG = 0xFF2A2A2A;
    private static final int SLOT_HOVER = 0xFF3A3A3A;
    private static final int SLOT_BORDER = 0xFF555555;
    private static final int SCROLLBAR_W = 4;
    private static final int MAX_SUGGESTIONS = 4;
    private static final int MAX_CONTENT_W = 480;
    private static final int PAGE_Y = 32;
    private static final int PAGE_BOTTOM = 30;
    private static final int CARD_GAP = 6;
    private static final int CARD_W = 140;
    private static final int CARD_MIN_W = 120;
    private static final int CARD_MAX_W = 160;
    private static final int CARD_PAD = 4;
    private static final int CARD_HEADER = 15;
    private static final int CARD_BUTTON_H = 20;
    private static final int CARD_HEADER_BG = 0xFF2A2A2A;
    /** Pixels per notch of the mouse wheel. */
    private static final int SCROLL_STEP = 40;
    private static final int CARD_BG = 0xC0101010;
    private static final int CARD_BORDER = 0xFF000000;
    private static final int CARD_EDGE = 0xFF6A6A6A;
    private static final int LOG_START_Y = 100;
    private static final int LOG_LINE_HEIGHT = 12;
    private static final int LOG_MAX_LINES = 1000;
    /** On the first read only the end of latest.log is loaded; only the last 1000 lines are kept anyway. */
    private static final int LOG_TAIL_BYTES = 64 * 1024;

    private static List<String> allBlockIds;
    private static MethodHandle superRender;
    private static MethodHandle superRenderOld;
    private static boolean superRenderFailed;
    private static boolean superRenderOldFailed;

    private Tab selectedTab = Tab.TOOLS;
    private boolean initialized;

    // Working copy, applied in commit()
    private int renderDistance;
    private boolean renderWhileMoving;
    private boolean nightVision;
    private boolean showPromotions;
    private final List<Block> whitelist = new ArrayList<>();
    /** Whitelist IDs of the active profile whose block is not registered; kept so they are not lost. */
    private final List<String> unresolved = new ArrayList<>();
    private String profileName;
    /** Inactive profiles as raw block IDs. */
    private final Map<String, List<String>> otherProfiles = new HashMap<>();
    private ToolSettings tools;
    private final boolean xrayWasOn;
    private boolean xrayOn;
    /** Set once Done/Esc/Cancel handled the working copy. */
    private boolean finished;
    /** Set while our own confirm dialog is shown; this screen comes back afterwards. */
    private boolean openingChild;

    // Xray tab
    private EditBox blockInput;
    private List<ItemStack> iconCache;
    private int whitelistStartY;
    private int whitelistCols;
    private int whitelistGridY;
    private int whitelistVisibleRows;
    private int whitelistScrollRow;
    private Component inputStatus;
    private int inputStatusColor;
    private List<String> suggestions = List.of();
    private String completion;

    // List of the tools
    /** In pixels. */
    private int pageScroll;
    private boolean draggingPage;
    private final List<CardButton> cardButtons = new ArrayList<>();
    private final Map<Tool, Button> toolToggles = new HashMap<>();

    // Bug report tab
    private final ArrayDeque<String> logBuffer = new ArrayDeque<>(); // watcher thread only
    private final ByteArrayOutputStream pendingLine = new ByteArrayOutputStream(); // watcher thread only
    private long logFilePosition = -1; // watcher thread only, -1 = nothing read yet
    private boolean skipPartialLine; // watcher thread only
    private volatile List<String> logSnapshot = List.of();
    private final Object logReadLock = new Object();
    private Path logFile;
    private Thread logWatcherThread;
    private volatile int logWatcherGeneration;
    private int logScrollY;
    private boolean logFollowTail = true;
    private final Map<String, RenderedLine> lineCache = new HashMap<>();
    private int lineCacheWidth = -1;
    private Component bugReportStatus;
    private int bugReportStatusColor = TEXT_GRAY;

    private record RenderedLine(String prefix, int prefixWidth, String message, int color) {
    }

    public XrayConfigScreen() {
        super(Component.translatable("xtoxray.config.title"));
        XrayState state = XrayState.getInstance();
        this.renderDistance = state.getRenderDistance();
        this.renderWhileMoving = state.isRenderWhileMoving();
        this.nightVision = state.isNightVision();
        this.showPromotions = state.isShowPromotions();
        this.whitelist.addAll(state.getWhitelist());
        this.unresolved.addAll(state.getUnresolvedWhitelist());
        this.profileName = state.getActiveProfile();
        this.otherProfiles.putAll(state.getOtherProfiles());
        this.otherProfiles.remove(profileName);
        this.tools = state.getTools().copy();
        this.xrayWasOn = state.isActive();
        this.xrayOn = xrayWasOn;
        sortWhitelist();
    }

    private int contentX() {
        // The log needs all the room it can get.
        return selectedTab == Tab.BUG_REPORT ? 10 : Math.max(10, (this.width - MAX_CONTENT_W) / 2);
    }

    private int contentWidth() {
        return this.width - 2 * contentX();
    }

    private int sliderWidth() {
        return Math.min(200, contentWidth() * 3 / 5);
    }

    @Override
    protected void init() {
        initialized = true;
        openingChild = false;
        if (selectedTab == Tab.BUG_REPORT) startLogWatcher();
        populateWidgets();
    }

    public void openTab(Tab tab) {
        selectedTab = tab;
        if (tab == Tab.BUG_REPORT) {
            startLogWatcher();
        } else {
            stopLogWatcher();
        }
        if (initialized) populateWidgets();
    }

    private void populateWidgets() {
        String previousInput = blockInput != null ? blockInput.getValue() : "";
        boolean inputFocused = blockInput != null && blockInput.isFocused();
        clearWidgets();
        blockInput = null;
        toolToggles.clear();
        cardButtons.clear();
        refreshIcons();

        int cx = contentX();
        int cw = contentWidth();

        if (selectedTab == Tab.XRAY) {
            int y = 30;
            addRenderableWidget(Button.builder(ToolSettingsScreen.profileLabel(profileName), btn -> {
                openingChild = true;
                ScreenSwitcher.open(new ProfileScreen(this, Component.translatable("xtoxray.tool.xray"), new XrayProfiles()));
            }).pos(cx + sliderWidth() + 4, y).width(Math.min(200, cw - sliderWidth() - 4)).build());
            addRenderableWidget(new XraySlider(cx, y, sliderWidth(), 20,
                Component.translatable("xtoxray.config.render_distance"),
                ConfigData.MIN_RENDER_DISTANCE, ConfigData.MAX_RENDER_DISTANCE, renderDistance,
                val -> this.renderDistance = val));
            y += 30;
            addRenderableWidget(Checkbox.builder(Component.translatable("xtoxray.config.render_while_moving"), this.font)
                .pos(cx, y)
                .selected(renderWhileMoving)
                .onValueChange((cb, sel) -> this.renderWhileMoving = sel)
                .build());
            addRenderableWidget(Checkbox.builder(Component.translatable("xtoxray.config.night_vision"), this.font)
                .pos(cx + cw / 2, y)
                .selected(nightVision)
                .onValueChange((cb, sel) -> this.nightVision = sel)
                .build());
            y += 25;
            addRenderableWidget(Checkbox.builder(Component.translatable("xtoxray.config.show_promotions"), this.font)
                .pos(cx, y)
                .selected(showPromotions)
                .onValueChange((cb, sel) -> this.showPromotions = sel)
                .build());
            y += 35;
            whitelistStartY = y;
            whitelistCols = Math.max(1, (cw - SCROLLBAR_W - 2) / SLOT_STEP);
            whitelistGridY = whitelistStartY + 56;
            int gridBottom = this.height - 32;
            whitelistVisibleRows = Math.max(1, (gridBottom - whitelistGridY) / SLOT_STEP);
            clampWhitelistScroll();

            int inputW = Math.max(60, cw - 52 - 85);
            blockInput = new EditBox(this.font, cx, whitelistStartY + 18, inputW, 20, Component.translatable("xtoxray.config.block_id"));
            blockInput.setHint(Component.literal("minecraft:diamond_block"));
            blockInput.setMaxLength(128);
            blockInput.setCanLoseFocus(true);
            blockInput.setValue(previousInput);
            blockInput.setResponder(this::onInputChanged);
            addRenderableWidget(blockInput);
            if (inputFocused) setFocused(blockInput);
            addRenderableWidget(Button.builder(
                Component.translatable("xtoxray.config.add"),
                btn -> addBlockFromInput()
            ).pos(cx + inputW + 5, whitelistStartY + 18).width(47).build());
            addRenderableWidget(Button.builder(
                Component.translatable("xtoxray.config.pick_blocks"),
                btn -> openBlockPicker()
            ).pos(cx + inputW + 57, whitelistStartY + 18).width(80).build());

            addRenderableWidget(Button.builder(
                Component.translatable("xtoxray.config.reset"),
                btn -> confirmReset()
            ).pos(cx, this.height - 26).width(Math.min(200, cw)).build());
        } else if (selectedTab == Tab.TOOLS) {
            addCardWidgets();
        } else {
            addRenderableWidget(Button.builder(
                Component.translatable("xtoxray.config.bug.open_issue"),
                btn -> {
                    openingChild = true;
                    ConfirmLinkScreen.confirmLinkNow(this, java.net.URI.create(XtoXray.ISSUES_URL));
                }
            ).pos(cx, 74).width(Math.min(150, cw / 2 - 2)).build());
            addRenderableWidget(Button.builder(
                Component.translatable("xtoxray.config.bug.copy_log"),
                btn -> copyLogToClipboard()
            ).pos(cx + Math.min(150, cw / 2 - 2) + 4, 74).width(Math.min(150, cw / 2 - 2)).build());
        }

        if (selectedTab != Tab.TOOLS) {
            addRenderableWidget(Button.builder(Component.translatable("gui.back"), btn -> openTab(Tab.TOOLS))
                .pos(this.width - 70, 6).width(60).build());
            return;
        }
        addRenderableWidget(Button.builder(
            Component.translatable("gui.cancel"),
            btn -> cancel()
        ).pos(this.width - 135, 6).width(60).build());
        addRenderableWidget(Button.builder(
            Component.translatable("gui.done"),
            btn -> this.onClose()
        ).pos(this.width - 70, 6).width(60).build());
    }

    // ---- List of the tools ----

    /** A line of the list: Xray, a tool or the bug report. */
    private record Entry(String id, Tool tool) {
        String nameKey() {
            return "xtoxray.tool." + id;
        }
    }

    private static final Entry XRAY_ENTRY = new Entry("xray", null);
    private static final Entry BUG_ENTRY = new Entry("bug_report", null);
    private static final List<Entry> ENTRIES = entries();

    private static List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        entries.add(XRAY_ENTRY);
        for (Tool tool : Tool.values()) entries.add(new Entry(tool.id, tool));
        entries.add(BUG_ENTRY);
        return List.copyOf(entries);
    }

    /** A button of a card. {@code y} is its place on the page, which is moved by the scroll position. */
    private record CardButton(Button button, int y) {
    }

    /** The room for the cards, without the scroll bar. */
    private int pageWidth() {
        return this.width - 20 - SCROLLBAR_W - 6;
    }

    /** As many cards next to each other as fit. In small windows they are a bit smaller, so there are still several. */
    private int columns() {
        int cols = (pageWidth() + CARD_GAP) / (CARD_W + CARD_GAP);
        return cols >= 3 ? cols : Math.max(1, Math.min(3, (pageWidth() + CARD_GAP) / (CARD_MIN_W + CARD_GAP)));
    }

    private int cardWidth() {
        return Math.min(CARD_MAX_W, (pageWidth() - (columns() - 1) * CARD_GAP) / columns());
    }

    private int gridWidth() {
        return columns() * (cardWidth() + CARD_GAP) - CARD_GAP;
    }

    private int cardX(int index) {
        return 10 + (pageWidth() - gridWidth()) / 2 + index % columns() * (cardWidth() + CARD_GAP);
    }

    /** The pictures are 16:9. */
    private int cardImageHeight() {
        return (cardWidth() - 2 * CARD_PAD) * 9 / 16;
    }

    private int cardHeight() {
        return CARD_HEADER + CARD_PAD + cardImageHeight() + CARD_PAD + CARD_BUTTON_H + CARD_PAD;
    }

    /** Where a card is on the whole page. */
    private int cardPageY(int index) {
        return index / columns() * (cardHeight() + CARD_GAP);
    }

    private int pageHeight() {
        return cardPageY(ENTRIES.size() - 1) + cardHeight();
    }

    private int viewHeight() {
        return Math.max(1, this.height - PAGE_BOTTOM - PAGE_Y);
    }

    private int maxPageScroll() {
        return Math.max(0, pageHeight() - viewHeight());
    }

    private void scrollPageTo(int y) {
        pageScroll = Math.max(0, Math.min(maxPageScroll(), y));
        for (CardButton b : cardButtons) {
            int top = PAGE_Y + b.y() - pageScroll;
            b.button().setY(top);
            // The ones just outside stay reachable with the Tab key.
            VersionCompat.setVisible(b.button(), top > PAGE_Y - cardHeight() && top < PAGE_Y + viewHeight() + cardHeight());
        }
    }

    private void addCardWidgets() {
        cardButtons.clear();
        int w = cardWidth() - 2 * CARD_PAD;
        // "Configure" is the longer word, so it gets more room.
        int toggleW = w * 2 / 5;
        for (int i = 0; i < ENTRIES.size(); i++) {
            Entry entry = ENTRIES.get(i);
            int x = cardX(i) + CARD_PAD;
            int y = cardPageY(i) + cardHeight() - CARD_PAD - CARD_BUTTON_H;
            if (entry == BUG_ENTRY) {
                addCardButton(listButton(entry, Component.translatable("xtoxray.tools.open"), x, y, w, btn -> openTab(Tab.BUG_REPORT)), y);
                continue;
            }
            Button toggle = listButton(entry, toggleLabel(isOn(entry)), x, y, toggleW, btn -> {
                if (entry.tool() == null) xrayOn = !xrayOn;
                else tools.setEnabled(entry.tool(), !tools.isEnabled(entry.tool()));
                btn.setMessage(toggleLabel(isOn(entry)));
            });
            if (entry.tool() == null) {
                toggle.active = canToggleXray();
                if (!toggle.active) toggle.setTooltip(Tooltip.create(Component.translatable("xtoxray.tools.xray_unavailable")));
            } else {
                toolToggles.put(entry.tool(), toggle);
            }
            addCardButton(toggle, y);
            addCardButton(listButton(entry, Component.translatable("xtoxray.tools.configure"), x + toggleW + 2, y, w - toggleW - 2, btn -> {
                if (entry.tool() == null) {
                    openTab(Tab.XRAY);
                } else {
                    openingChild = true;
                    ScreenSwitcher.open(new ToolSettingsScreen(this, entry.tool(), tools));
                }
            }), y);
        }
        scrollPageTo(pageScroll);
        addRenderableWidget(Button.builder(Component.translatable("xtoxray.tools.edit_hud"), btn -> {
            openingChild = true;
            ScreenSwitcher.open(new HudEditorScreen(this, tools, null));
        }).pos(this.width / 2 - 100, this.height - 24).width(200).build());
    }

    /** Not a renderable widget: the cards draw their buttons themselves, cut off at the edges of the page. */
    private void addCardButton(Button button, int y) {
        cardButtons.add(new CardButton(addWidget(button), y));
    }

    private static Button listButton(Entry entry, Component label, int x, int y, int w, Button.OnPress action) {
        return Button.builder(label, action).bounds(x, y, w, 20).createNarration(message ->
            Component.translatable(entry.nameKey()).append(": ").append(message.get())).build();
    }

    private boolean isOn(Entry entry) {
        return entry.tool() == null ? xrayOn : tools.isEnabled(entry.tool());
    }

    /** Xray can only be switched in a world, and on servers only if they have the mod, like with the key. */
    private static boolean canToggleXray() {
        Minecraft client = Minecraft.getInstance();
        return client.player != null && ServerRule.isAllowed();
    }

    private static Component toggleLabel(boolean on) {
        return Component.translatable(on ? "options.on" : "options.off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY);
    }

    /** The on/off button of a tool, or null while it is scrolled out of view. */
    public Button toolToggle(Tool tool) {
        Button toggle = toolToggles.get(tool);
        return toggle != null && toggle.getY() >= PAGE_Y && toggle.getY() + CARD_BUTTON_H <= PAGE_Y + viewHeight() ? toggle : null;
    }

    private void drawPage(GuiGraphicsExtractor gge, int mouseX, int mouseY) {
        gge.enableScissor(0, PAGE_Y, this.width, PAGE_Y + viewHeight());
        for (int i = 0; i < ENTRIES.size(); i++) {
            int y = PAGE_Y + cardPageY(i) - pageScroll;
            if (y + cardHeight() > PAGE_Y && y < PAGE_Y + viewHeight()) drawCard(gge, ENTRIES.get(i), cardX(i), y, mouseX, mouseY);
        }
        for (CardButton b : cardButtons) VersionCompat.render(b.button(), gge, mouseX, mouseY);
        gge.disableScissor();
        if (maxPageScroll() == 0) return;
        int trackX = scrollbarX();
        int thumbH = thumbHeight();
        int thumbY = PAGE_Y + (viewHeight() - thumbH) * pageScroll / maxPageScroll();
        gge.fill(trackX, PAGE_Y, trackX + SCROLLBAR_W, PAGE_Y + viewHeight(), SLOT_BG);
        gge.fill(trackX, thumbY, trackX + SCROLLBAR_W, thumbY + thumbH, draggingPage ? TEXT_WHITE : CARD_EDGE);
    }

    private int scrollbarX() {
        return cardX(0) + gridWidth() + 6;
    }

    private int thumbHeight() {
        return Math.min(viewHeight(), Math.max(16, viewHeight() * viewHeight() / pageHeight()));
    }

    private void dragPage(double mouseY) {
        double free = Math.max(1, viewHeight() - thumbHeight());
        scrollPageTo((int) Math.round((mouseY - PAGE_Y - thumbHeight() / 2.0) / free * maxPageScroll()));
    }

    private boolean isInView(double mouseY) {
        return mouseY >= PAGE_Y && mouseY < PAGE_Y + viewHeight();
    }

    /** Frame, name and picture. */
    private void drawCard(GuiGraphicsExtractor gge, Entry entry, int x, int y, int mouseX, int mouseY) {
        int w = cardWidth();
        gge.fill(x, y, x + w, y + cardHeight(), CARD_BG);
        gge.fill(x + 1, y + 1, x + w - 1, y + CARD_HEADER, CARD_HEADER_BG);
        gge.outline(x, y, w, cardHeight(), CARD_EDGE);
        gge.fill(x + 1, y + CARD_HEADER, x + w - 1, y + CARD_HEADER + 1, CARD_EDGE);
        String name = truncate(Component.translatable(entry.nameKey()).getString(), w - 2 * CARD_PAD);
        gge.centeredText(this.font, name, x + w / 2, y + 4, TEXT_WHITE);

        int ix = x + CARD_PAD;
        int iy = y + CARD_HEADER + CARD_PAD;
        int iw = w - 2 * CARD_PAD;
        int ih = cardImageHeight();
        gge.blit(Identifier.fromNamespaceAndPath(XtoXray.MOD_ID, "textures/gui/tools/" + entry.id() + ".png"),
            ix, iy, ix + iw, iy + ih, 0, 1, 0, 1);
        gge.outline(ix - 1, iy - 1, iw + 2, ih + 2, CARD_BORDER);

        if (isInView(mouseY) && !draggingPage && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < iy + ih) {
            List<FormattedCharSequence> lines = new ArrayList<>(this.font.split(Component.translatable(entry.nameKey() + ".desc"), 170));
            if (entry != BUG_ENTRY) {
                lines.addAll(this.font.split(Component.translatable("xtoxray.tools.restricted").withStyle(ChatFormatting.GRAY), 170));
            }
            gge.setTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
    }

    // ---- Profiles ----

    private List<String> profileNames() {
        List<String> names = new ArrayList<>(otherProfiles.keySet());
        names.add(profileName);
        names.sort(ConfigData.PROFILE_ORDER);
        return names;
    }

    /** Puts the active profile's blocks away and loads another profile into the working copy. */
    private void loadProfile(String name, List<String> ids) {
        whitelist.clear();
        unresolved.clear();
        Set<Block> blocks = new LinkedHashSet<>();
        ConfigManager.resolve(ids, blocks, unresolved);
        whitelist.addAll(blocks);
        sortWhitelist();
        profileName = name;
        whitelistScrollRow = 0;
        inputStatus = null;
    }

    private void stashActiveProfile() {
        otherProfiles.put(profileName, ConfigManager.idsOf(whitelist, unresolved));
    }

    /** The whitelist profiles of Xray. */
    private final class XrayProfiles implements ProfileStore {
        @Override
        public String active() {
            return profileName;
        }

        @Override
        public List<String> names() {
            return profileNames();
        }

        @Override
        public void select(String name) {
            if (name.equals(profileName) || !otherProfiles.containsKey(name)) return;
            stashActiveProfile();
            loadProfile(name, otherProfiles.remove(name));
        }

        @Override
        public void create(String name, boolean copy) {
            List<String> ids = copy ? ConfigManager.idsOf(whitelist, unresolved) : List.of();
            stashActiveProfile();
            loadProfile(name, ids);
        }

        @Override
        public void rename(String name) {
            if (!otherProfiles.containsKey(name)) profileName = name;
        }

        @Override
        public void delete() {
            if (otherProfiles.isEmpty()) return;
            List<String> names = profileNames();
            int index = names.indexOf(profileName);
            String next = names.get(index > 0 ? index - 1 : 1);
            loadProfile(next, otherProfiles.remove(next));
        }
    }

    // ---- Whitelist ----

    private static String idOf(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    private void sortWhitelist() {
        whitelist.sort(Comparator.comparing(XrayConfigScreen::idOf));
    }

    private void refreshIcons() {
        if (Minecraft.getInstance().level == null) {
            // Item data is only bound once a world is loaded; creating a stack earlier crashes.
            iconCache = null;
            return;
        }
        List<ItemStack> icons = new ArrayList<>(whitelist.size());
        for (Block block : whitelist) {
            icons.add(iconFor(block));
        }
        iconCache = icons;
    }

    /** Blocks without an item (water, lava, ...) get a stand-in icon instead of an empty slot. */
    static ItemStack iconFor(Block block) {
        if (block.asItem() != Items.AIR) return new ItemStack(block);
        if (block == Blocks.WATER) return new ItemStack(Items.WATER_BUCKET);
        if (block == Blocks.LAVA) return new ItemStack(Items.LAVA_BUCKET);
        return new ItemStack(Items.BARRIER);
    }

    private int whitelistTotalRows() {
        int cols = Math.max(1, whitelistCols);
        return (whitelist.size() + cols - 1) / cols;
    }

    private void clampWhitelistScroll() {
        int maxScroll = Math.max(0, whitelistTotalRows() - whitelistVisibleRows);
        whitelistScrollRow = Math.max(0, Math.min(whitelistScrollRow, maxScroll));
    }

    private static List<String> allBlockIds() {
        if (allBlockIds == null) {
            List<String> ids = new ArrayList<>();
            for (Identifier id : BuiltInRegistries.BLOCK.keySet()) {
                String s = id.toString();
                if (!s.equals("minecraft:air") && !s.equals("minecraft:cave_air") && !s.equals("minecraft:void_air")) {
                    ids.add(s);
                }
            }
            // Vanilla blocks first, then mods.
            ids.sort(Comparator.comparing((String s) -> !s.startsWith("minecraft:")).thenComparing(s -> s));
            allBlockIds = List.copyOf(ids);
        }
        return allBlockIds;
    }

    private static String normalizeInput(String raw) {
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    private void onInputChanged(String raw) {
        inputStatus = null;
        completion = null;
        String text = normalizeInput(raw);
        List<String> found = new ArrayList<>();
        if (!text.isEmpty()) {
            for (String id : allBlockIds()) {
                boolean match = text.contains(":") ? id.startsWith(text) : id.substring(id.indexOf(':') + 1).startsWith(text);
                if (match) {
                    found.add(id);
                    if (found.size() >= MAX_SUGGESTIONS) break;
                }
            }
        }
        suggestions = found;
        if (blockInput == null) return;
        if (!found.isEmpty()) {
            String first = found.get(0);
            String full = !text.contains(":") && first.startsWith("minecraft:") ? first.substring("minecraft:".length()) : first;
            if (full.startsWith(text) && full.length() > text.length() && raw.equals(text)) {
                completion = full;
                blockInput.setSuggestion(full.substring(text.length()));
                return;
            }
        }
        blockInput.setSuggestion(null);
    }

    private void addBlockFromInput() {
        if (blockInput == null) return;
        String text = normalizeInput(blockInput.getValue());
        if (text.isEmpty()) return;
        Identifier id = Identifier.tryParse(text.contains(":") ? text : "minecraft:" + text);
        if (id == null) {
            setInputStatus(Component.translatable("xtoxray.config.status.invalid", text), COLOR_ERROR);
            return;
        }
        Block block = BuiltInRegistries.BLOCK.get(id).map(Holder::value).orElse(Blocks.AIR);
        if (block.defaultBlockState().isAir()) {
            setInputStatus(Component.translatable("xtoxray.config.status.unknown", id.toString()), COLOR_ERROR);
            return;
        }
        if (whitelist.contains(block)) {
            setInputStatus(Component.translatable("xtoxray.config.status.duplicate", block.getName()), COLOR_NOTE);
            return;
        }
        whitelist.add(block);
        sortWhitelist();
        blockInput.setValue("");
        populateWidgets();
        setInputStatus(Component.translatable("xtoxray.config.status.added", block.getName()), COLOR_OK);
    }

    private void openBlockPicker() {
        openingChild = true;
        ScreenSwitcher.open(new BlockPickerScreen(this, profileName, new LinkedHashSet<>(whitelist), picked -> {
            long added = picked.stream().filter(b -> !whitelist.contains(b)).count();
            long removed = whitelist.stream().filter(b -> !picked.contains(b)).count();
            whitelist.clear();
            whitelist.addAll(picked);
            sortWhitelist();
            clampWhitelistScroll();
            setInputStatus(Component.translatable("xtoxray.config.status.picked", added, removed), TEXT_GRAY);
        }));
    }

    private void setInputStatus(Component message, int color) {
        inputStatus = message;
        inputStatusColor = color;
    }

    private void confirmReset() {
        openingChild = true;
        ScreenSwitcher.open(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                renderDistance = ConfigData.DEFAULT_RENDER_DISTANCE;
                renderWhileMoving = ConfigData.DEFAULT_RENDER_WHILE_MOVING;
                nightVision = ConfigData.DEFAULT_NIGHT_VISION;
                showPromotions = ConfigData.DEFAULT_SHOW_PROMOTIONS;
                whitelist.clear();
                whitelist.addAll(XrayState.getDefaultWhitelist());
                sortWhitelist();
                unresolved.clear();
                whitelistScrollRow = 0;
            }
            ScreenSwitcher.open(this);
        }, Component.translatable("xtoxray.config.reset.title"), Component.translatable("xtoxray.config.reset.message", profileName)));
    }

    // ---- Closing ----

    /** Applies the working copy to the live state, saves it and refreshes the world if Xray is on. */
    private void commit() {
        XrayState state = XrayState.getInstance();
        boolean switched = xrayOn != xrayWasOn && xrayOn != state.isActive() && canToggleXray();
        // Off before the settings change, because the old ones say which part of the world has to be rebuilt.
        if (switched && !xrayOn) XrayController.disable(Minecraft.getInstance(), true);
        int previousRenderDistance = state.getRenderDistance();
        state.setRenderDistance(this.renderDistance);
        state.setRenderWhileMoving(this.renderWhileMoving);
        state.setNightVision(this.nightVision);
        state.setShowPromotions(this.showPromotions);
        state.setWhitelist(this.whitelist);
        state.setUnresolvedWhitelist(this.unresolved);
        state.setActiveProfile(this.profileName);
        Map<String, List<String>> others = new LinkedHashMap<>();
        for (String name : profileNames()) {
            if (!name.equals(profileName)) others.put(name, otherProfiles.get(name));
        }
        state.setOtherProfiles(others);
        state.setTools(this.tools);
        XrayController.onSettingsChanged(Minecraft.getInstance(), previousRenderDistance);
        if (switched && xrayOn) XrayController.enable(Minecraft.getInstance());
        ConfigManager.save();
    }

    /** "Done" and Esc: keep the changes. In the settings of Xray and in the bug report, Esc goes back to the list. */
    @Override
    public void onClose() {
        if (selectedTab != Tab.TOOLS) {
            openTab(Tab.TOOLS);
            return;
        }
        if (!finished) {
            finished = true;
            commit();
        }
        super.onClose();
    }

    private void cancel() {
        finished = true;
        super.onClose();
    }

    /** Called on every screen change, also on disconnect/kick where onClose() is skipped. */
    @Override
    public void removed() {
        stopLogWatcher();
        if (!openingChild && !finished) {
            finished = true;
            commit();
        }
        super.removed();
    }

    // ---- Input ----

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (blockInput != null && blockInput.isFocused()) {
            if (event.isConfirmation()) {
                addBlockFromInput();
                return true;
            }
            if (event.key() == KEY_TAB && completion != null) {
                blockInput.setValue(completion);
                blockInput.moveCursorToEnd(false);
                return true;
            }
        }
        if (selectedTab == Tab.TOOLS) {
            int key = event.key();
            int target = key == KEY_PAGEUP ? pageScroll - viewHeight() + SCROLL_STEP
                : key == KEY_PAGEDOWN ? pageScroll + viewHeight() - SCROLL_STEP
                : key == KEY_HOME ? 0
                : key == KEY_END ? maxPageScroll()
                : -1000;
            if (target != -1000) {
                scrollPageTo(target);
                return true;
            }
        }
        boolean handled = super.keyPressed(event);
        // Follow the focus when it moves to a button outside of the view (Tab and arrow keys).
        for (CardButton b : cardButtons) {
            if (selectedTab != Tab.TOOLS || getFocused() != b.button()) continue;
            int cardTop = b.y() + CARD_PAD + CARD_BUTTON_H - cardHeight();
            if (cardTop < pageScroll) scrollPageTo(cardTop);
            else if (cardTop + cardHeight() > pageScroll + viewHeight()) scrollPageTo(cardTop + cardHeight() - viewHeight());
            break;
        }
        return handled;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (selectedTab == Tab.TOOLS) {
            if (VersionCompat.isLeftMouse(event) && isInView(event.y()) && maxPageScroll() > 0
                && event.x() >= scrollbarX() - 2 && event.x() < scrollbarX() + SCROLLBAR_W + 4) {
                draggingPage = true;
                dragPage(event.y());
                return true;
            }
            if (!isInView(event.y())) {
                // The part of a card that is cut off must not react.
                for (CardButton b : cardButtons) VersionCompat.setVisible(b.button(), false);
                boolean handled = super.mouseClicked(event, doubleClick);
                if (selectedTab == Tab.TOOLS) scrollPageTo(pageScroll);
                return handled;
            }
        }
        int index = slotIndexAt(event.x(), event.y());
        if (index >= 0) {
            Block removed = whitelist.remove(index);
            populateWidgets();
            setInputStatus(Component.translatable("xtoxray.config.status.removed", removed.getName()), TEXT_GRAY);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (!draggingPage) return super.mouseDragged(event, deltaX, deltaY);
        dragPage(event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingPage = false;
        return super.mouseReleased(event);
    }

    /** Index into the whitelist of the slot under the mouse, or -1. */
    private int slotIndexAt(double mx, double my) {
        if (selectedTab != Tab.XRAY || whitelist.isEmpty()) return -1;
        int startX = contentX();
        if (mx < startX || my < whitelistGridY) return -1;
        int col = (int) ((mx - startX) / SLOT_STEP);
        int row = (int) ((my - whitelistGridY) / SLOT_STEP);
        if (col >= whitelistCols || row >= whitelistVisibleRows) return -1;
        int slotX = startX + col * SLOT_STEP;
        int slotY = whitelistGridY + row * SLOT_STEP;
        if (mx >= slotX + SLOT_SIZE || my >= slotY + SLOT_SIZE) return -1;
        int index = (row + whitelistScrollRow) * whitelistCols + col;
        return index < whitelist.size() ? index : -1;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        if (selectedTab == Tab.BUG_REPORT) {
            int maxScroll = logMaxScroll(logSnapshot.size());
            logScrollY = (int) Math.max(0, Math.min(logScrollY - deltaY * 10, maxScroll));
            logFollowTail = logScrollY >= maxScroll;
            return true;
        }
        if (selectedTab == Tab.TOOLS) {
            scrollPageTo(pageScroll - (int) Math.round(deltaY * SCROLL_STEP));
            return true;
        }
        if (selectedTab == Tab.XRAY && mouseY >= whitelistGridY) {
            whitelistScrollRow -= (int) Math.signum(deltaY);
            clampWhitelistScroll();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
    }

    // ---- Rendering ----

    /** Render entry point from Minecraft 26.4 on. Overrides at runtime only, so there is no @Override. */
    public void extractRenderState(GuiGraphicsExtractor gge) {
        extractContents(gge, GuiCompat.mouseX(), GuiCompat.mouseY());
        if (superRenderFailed) return;
        try {
            if (superRender == null) superRender = GuiCompat.superRender(MethodHandles.lookup(), XrayConfigScreen.class);
            superRender.invoke(this, gge);
        } catch (Throwable t) {
            if (t instanceof VirtualMachineError fatal) throw fatal;
            superRenderFailed = true;
            XtoXray.LOGGER.warn("Screen render failed, widgets will not be drawn", t);
        }
    }

    /** Render entry point before Minecraft 26.4. */
    public void extractRenderState(GuiGraphicsExtractor gge, int mouseX, int mouseY, float delta) {
        extractContents(gge, mouseX, mouseY);
        if (superRenderOldFailed) return;
        try {
            if (superRenderOld == null) superRenderOld = GuiCompat.superRenderOld(MethodHandles.lookup(), XrayConfigScreen.class);
            superRenderOld.invoke(this, gge, mouseX, mouseY, delta);
        } catch (Throwable t) {
            if (t instanceof VirtualMachineError fatal) throw fatal;
            superRenderOldFailed = true;
            XtoXray.LOGGER.warn("Screen render failed, widgets will not be drawn", t);
        }
    }

    private void extractContents(GuiGraphicsExtractor gge, int mouseX, int mouseY) {
        int cx = contentX();
        gge.centeredText(this.font, this.title, this.width / 2, 4, TEXT_WHITE);
        if (selectedTab == Tab.XRAY) {
            gge.text(this.font, Component.translatable("xtoxray.config.xray_settings"), cx, 30 - 14, TEXT_WHITE);
            drawWhitelist(gge, mouseX, mouseY);
        } else if (selectedTab == Tab.TOOLS) {
            if (this.minecraft.player != null && !ServerRule.isAllowed()) {
                Component blocked = Component.translatable("xtoxray.tools.blocked");
                gge.text(this.font, truncate(blocked.getString(), this.width - 155), 10, 18, COLOR_ERROR);
            }
            drawPage(gge, mouseX, mouseY);
        } else {
            drawBugReport(gge);
        }
    }

    private void drawWhitelist(GuiGraphicsExtractor gge, int mouseX, int mouseY) {
        int cx = contentX();
        int cw = contentWidth();
        int startY = whitelistStartY;
        gge.text(this.font, Component.translatable("xtoxray.config.whitelist_profile", profileName, whitelist.size()), cx, startY - 2, TEXT_GRAY);
        gge.fill(cx, startY + 10, cx + cw, startY + 11, SEPARATOR);

        int infoY = startY + 42;
        if (inputStatus != null) {
            gge.text(this.font, inputStatus, cx, infoY, inputStatusColor);
        } else if (!suggestions.isEmpty()) {
            String line = this.font.plainSubstrByWidth(String.join("  ", suggestions), cw);
            gge.text(this.font, line, cx, infoY, TEXT_GRAY);
        }

        int first = whitelistScrollRow * whitelistCols;
        int last = Math.min(whitelist.size(), first + whitelistVisibleRows * whitelistCols);
        for (int i = first; i < last; i++) {
            int col = (i - first) % whitelistCols;
            int row = (i - first) / whitelistCols;
            int x = cx + col * SLOT_STEP;
            int y = whitelistGridY + row * SLOT_STEP;
            boolean hovered = mouseX >= x && mouseX < x + SLOT_SIZE && mouseY >= y && mouseY < y + SLOT_SIZE;
            gge.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_BG);
            gge.fill(x, y, x + SLOT_SIZE, y + 1, SLOT_BORDER);
            gge.fill(x, y + SLOT_SIZE - 1, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_BORDER);
            gge.fill(x, y, x + 1, y + SLOT_SIZE, SLOT_BORDER);
            gge.fill(x + SLOT_SIZE - 1, y, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_BORDER);
            if (hovered) {
                gge.fill(x + 1, y + 1, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, SLOT_HOVER);
            }
            Block block = whitelist.get(i);
            if (iconCache != null && i < iconCache.size()) {
                gge.item(iconCache.get(i), x + 1, y + 1);
            } else {
                // No world loaded yet: show the first letters of the block ID instead of an icon.
                String path = idOf(block);
                path = path.substring(path.indexOf(':') + 1);
                gge.text(this.font, path.substring(0, Math.min(2, path.length())), x + 3, y + 5, TEXT_WHITE);
            }
            if (hovered) {
                gge.setTooltipForNextFrame(this.font, List.of(block.getName(),
                    Component.translatable("xtoxray.config.click_to_remove").withStyle(ChatFormatting.GRAY)),
                    Optional.empty(), mouseX, mouseY);
            }
        }

        int totalRows = whitelistTotalRows();
        if (totalRows > whitelistVisibleRows) {
            int trackX = cx + whitelistCols * SLOT_STEP + 2;
            int trackH = whitelistVisibleRows * SLOT_STEP - SLOT_GAP;
            int thumbH = Math.max(8, trackH * whitelistVisibleRows / totalRows);
            int maxScroll = totalRows - whitelistVisibleRows;
            int thumbY = whitelistGridY + (trackH - thumbH) * whitelistScrollRow / maxScroll;
            gge.fill(trackX, whitelistGridY, trackX + SCROLLBAR_W, whitelistGridY + trackH, SLOT_BG);
            gge.fill(trackX, thumbY, trackX + SCROLLBAR_W, thumbY + thumbH, SLOT_BORDER);
        }
    }

    private int logHeight() {
        return this.height - LOG_START_Y - 20;
    }

    private int logMaxScroll(int lineCount) {
        return Math.max(0, lineCount * LOG_LINE_HEIGHT - (logHeight() - 14));
    }

    private void drawBugReport(GuiGraphicsExtractor gge) {
        int cx = contentX();
        int cw = contentWidth();
        int wy = 30;
        gge.text(this.font, Component.translatable("xtoxray.config.tab.bug_report"), cx, wy - 14, TEXT_WHITE);
        wy += 6;
        gge.text(this.font, Component.translatable("xtoxray.config.bug.step1"), cx, wy, TEXT_WHITE);
        wy += 12;
        gge.text(this.font, Component.translatable("xtoxray.config.bug.step2"), cx, wy, TEXT_WHITE);
        wy += 12;
        gge.text(this.font, Component.translatable("xtoxray.config.bug.step3"), cx, wy, TEXT_WHITE);

        int logStartY = LOG_START_Y;
        int logHeight = logHeight();
        gge.fill(cx, logStartY, cx + cw, logStartY + logHeight, 0xFF000000);
        gge.fill(cx, logStartY, cx + cw, logStartY + 1, 0xFF444444);
        gge.fill(cx, logStartY + logHeight - 1, cx + cw, logStartY + logHeight, 0xFF444444);
        gge.text(this.font, Component.translatable("xtoxray.config.bug.live_log"), cx + 2, logStartY + 2, TEXT_GRAY);

        List<String> lines = logSnapshot;
        int maxScroll = logMaxScroll(lines.size());
        logScrollY = logFollowTail ? maxScroll : Math.max(0, Math.min(logScrollY, maxScroll));
        int startLine = logScrollY / LOG_LINE_HEIGHT;
        int visibleLines = (logHeight - 14) / LOG_LINE_HEIGHT;
        int end = Math.min(lines.size(), startLine + visibleLines);
        for (int i = startLine; i < end; i++) {
            int y = logStartY + 14 + (i - startLine) * LOG_LINE_HEIGHT;
            renderLogLine(gge, lines.get(i), cx + 2, y, cw - 4);
        }
        if (bugReportStatus != null) {
            gge.text(this.font, bugReportStatus, cx, logStartY + logHeight + 4, bugReportStatusColor);
        }
    }

    private void renderLogLine(GuiGraphicsExtractor gge, String line, int x, int y, int maxWidth) {
        if (lineCacheWidth != maxWidth || lineCache.size() > LOG_MAX_LINES * 2) {
            lineCache.clear();
            lineCacheWidth = maxWidth;
        }
        RenderedLine rendered = lineCache.computeIfAbsent(line, l -> layoutLogLine(l, maxWidth));
        if (!rendered.prefix().isEmpty()) {
            gge.text(this.font, rendered.prefix(), x, y, 0xFF888888);
        }
        gge.text(this.font, rendered.message(), x + rendered.prefixWidth(), y, rendered.color());
    }

    /**
     * Splits the log4j prefix ("[12:34:56] [Render thread/INFO]: " or "[12:34:56] [main/INFO] (Source) ")
     * from the message, colors by level and truncates to the box width. Lines without a prefix
     * (stack traces) are truncated as well.
     */
    private RenderedLine layoutLogLine(String line, int maxWidth) {
        int levelColor = TEXT_WHITE;
        int prefixEnd = 0;
        int timeEnd = line.startsWith("[") ? line.indexOf(']') : -1;
        int threadStart = timeEnd < 0 ? -1 : line.indexOf('[', timeEnd + 1);
        int threadEnd = threadStart < 0 ? -1 : line.indexOf(']', threadStart + 1);
        if (threadStart == timeEnd + 2 && threadEnd > threadStart) {
            String level = line.substring(threadStart + 1, threadEnd);
            level = level.substring(level.lastIndexOf('/') + 1).trim().toUpperCase(Locale.ROOT);
            switch (level) {
                case "ERROR", "FATAL" -> levelColor = COLOR_ERROR;
                case "WARN" -> levelColor = 0xFFFFAA00;
                case "DEBUG", "TRACE" -> levelColor = 0xFF888888;
                default -> levelColor = TEXT_WHITE;
            }
            int pos = threadEnd + 1;
            if (pos < line.length() && line.charAt(pos) == ':') pos++;
            while (pos < line.length() && line.charAt(pos) == ' ') pos++;
            if (pos < line.length() && line.charAt(pos) == '(') {
                int close = line.indexOf(')', pos);
                if (close > 0) {
                    pos = close + 1;
                    while (pos < line.length() && line.charAt(pos) == ' ') pos++;
                }
            }
            prefixEnd = pos;
        }
        String prefix = line.substring(0, prefixEnd);
        String message = line.substring(prefixEnd);
        int prefixWidth = this.font.width(prefix);
        int msgMaxWidth = maxWidth - prefixWidth;
        if (msgMaxWidth <= 0) {
            prefix = truncate(prefix, maxWidth);
            return new RenderedLine(prefix, this.font.width(prefix), "", levelColor);
        }
        return new RenderedLine(prefix, prefixWidth, truncate(message, msgMaxWidth), levelColor);
    }

    private String truncate(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) return text;
        int room = maxWidth - this.font.width("...");
        return room <= 0 ? "" : this.font.plainSubstrByWidth(text, room) + "...";
    }

    // ---- Log watcher ----

    private void startLogWatcher() {
        if (logWatcherThread != null && logWatcherThread.isAlive()) return;
        logFile = Minecraft.getInstance().gameDirectory.toPath().resolve("logs").resolve("latest.log");
        int generation = ++logWatcherGeneration;
        logWatcherThread = new Thread(() -> {
            while (logWatcherGeneration == generation) {
                try {
                    readNewLogData();
                } catch (IOException e) {
                    // File busy or rotated; try again on the next round.
                }
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "XtoXray-LogWatcher");
        logWatcherThread.setDaemon(true);
        logWatcherThread.start();
    }

    private void stopLogWatcher() {
        logWatcherGeneration++;
        if (logWatcherThread != null) {
            logWatcherThread.interrupt();
            logWatcherThread = null;
        }
    }

    /** Reads what was appended to latest.log since the last call. Only complete lines are published. */
    private void readNewLogData() throws IOException {
        synchronized (logReadLock) {
            if (!Files.exists(logFile)) return;
            long size = Files.size(logFile);
            if (logFilePosition < 0 || size < logFilePosition) {
                // First read, or the file was replaced (smaller than before): start near its end.
                logFilePosition = Math.max(0, size - LOG_TAIL_BYTES);
                skipPartialLine = logFilePosition > 0;
                pendingLine.reset();
            }
            if (size == logFilePosition) return;
            boolean changed = false;
            byte[] buffer = new byte[8192];
            try (RandomAccessFile raf = new RandomAccessFile(logFile.toFile(), "r")) {
                raf.seek(logFilePosition);
                int n;
                while ((n = raf.read(buffer)) > 0) {
                    for (int i = 0; i < n; i++) {
                        byte b = buffer[i];
                        if (b == '\n') {
                            if (skipPartialLine) {
                                skipPartialLine = false;
                            } else {
                                // Decoded only at line ends, so multi-byte UTF-8 characters are never cut.
                                logBuffer.addLast(pendingLine.toString(StandardCharsets.UTF_8));
                                if (logBuffer.size() > LOG_MAX_LINES) logBuffer.removeFirst();
                                changed = true;
                            }
                            pendingLine.reset();
                        } else if (b != '\r') {
                            pendingLine.write(b);
                        }
                    }
                }
                logFilePosition = raf.getFilePointer();
            }
            if (changed) logSnapshot = List.copyOf(logBuffer);
        }
    }

    private void copyLogToClipboard() {
        List<String> lines = logSnapshot;
        if (lines.isEmpty()) {
            bugReportStatus = Component.translatable("xtoxray.config.bug.copy_empty");
            bugReportStatusColor = COLOR_ERROR;
            return;
        }
        Minecraft.getInstance().keyboardHandler.setClipboard(String.join("\n", lines));
        bugReportStatus = Component.translatable("xtoxray.config.bug.copied", lines.size());
        bugReportStatusColor = COLOR_OK;
    }
}
