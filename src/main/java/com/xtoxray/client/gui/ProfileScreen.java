package com.xtoxray.client.gui;

import com.xtoxray.ConfigData;
import com.xtoxray.client.ScreenSwitcher;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** Chooses, creates, renames and deletes the profiles of one tool. Edits a working copy, so nothing is saved here. */
public class ProfileScreen extends CompatScreen {
    private static final int WIDTH = 240;
    private static final int LIST_Y = 100;
    private static final int STEP = 22;
    private static final int COLOR_ERROR = 0xFFFF5555;
    private static final int COLOR_OK = 0xFF55FF55;

    private final Screen parent;
    private final ProfileStore store;
    private EditBox nameBox;
    private Button activeButton;
    private int scroll;
    private boolean focusName;
    private Component status;
    private int statusColor;

    ProfileScreen(Screen parent, Component toolName, ProfileStore store) {
        super(Component.translatable("xtoxray.profiles.title", toolName));
        this.parent = parent;
        this.store = store;
    }

    private int left() {
        return (this.width - listWidth()) / 2;
    }

    private int listWidth() {
        return Math.min(WIDTH, this.width - 20);
    }

    private int visibleRows() {
        return Math.max(1, (this.height - 32 - LIST_Y) / STEP);
    }

    @Override
    protected void init() {
        int x = left();
        int w = listWidth();
        nameBox = new EditBox(this.font, x, 38, w, 20, Component.translatable("xtoxray.config.profile.name"));
        nameBox.setMaxLength(ConfigData.MAX_PROFILE_NAME_LENGTH);
        nameBox.setValue(store.active());
        nameBox.setResponder(this::onNameChanged);
        addRenderableWidget(nameBox);
        if (focusName) setFocused(nameBox);
        focusName = false;

        int third = (w - 8) / 3;
        addRenderableWidget(Button.builder(Component.translatable("xtoxray.config.profile.new"), btn -> create(false))
            .pos(x, 62).width(third).build());
        addRenderableWidget(Button.builder(Component.translatable("xtoxray.config.profile.copy"), btn -> create(true))
            .pos(x + third + 4, 62).width(third).build());
        Button delete = Button.builder(Component.translatable("xtoxray.config.profile.delete"), btn -> confirmDelete())
            .pos(x + 2 * (third + 4), 62).width(w - 2 * (third + 4)).build();
        List<String> names = store.names();
        delete.active = names.size() > 1;
        addRenderableWidget(delete);

        activeButton = null;
        int rows = visibleRows();
        scroll = Math.max(0, Math.min(scroll, names.size() - rows));
        for (int i = scroll; i < Math.min(names.size(), scroll + rows); i++) {
            String name = names.get(i);
            boolean current = name.equals(store.active());
            Button button = Button.builder(label(name, current), btn -> {
                store.select(name);
                setStatus(Component.translatable("xtoxray.config.profile.switched", name), COLOR_OK);
                rebuildWidgets();
            }).pos(x, LIST_Y + (i - scroll) * STEP).width(w).build();
            if (current) {
                button.active = false;
                activeButton = button;
            }
            addRenderableWidget(button);
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), btn -> onClose())
            .pos(this.width / 2 - 50, this.height - 26).width(100).build());
    }

    private static Component label(String name, boolean current) {
        return current ? Component.literal("> " + name + " <").withStyle(ChatFormatting.YELLOW) : Component.literal(name);
    }

    private void setStatus(Component message, int color) {
        status = message;
        statusColor = color;
    }

    private void onNameChanged(String raw) {
        String name = ConfigData.cleanProfileName(raw);
        if (name == null) {
            setStatus(Component.translatable("xtoxray.config.profile.name_empty"), COLOR_ERROR);
        } else if (!name.equals(store.active()) && store.names().contains(name)) {
            setStatus(Component.translatable("xtoxray.config.profile.name_taken", name), COLOR_ERROR);
        } else {
            status = null;
            store.rename(name);
            if (activeButton != null) activeButton.setMessage(label(name, true));
        }
    }

    private String uniqueName(String base) {
        int max = ConfigData.MAX_PROFILE_NAME_LENGTH;
        List<String> names = store.names();
        for (int n = 1; ; n++) {
            String suffix = n == 1 ? "" : " " + n;
            String name = (base.length() + suffix.length() > max ? base.substring(0, max - suffix.length()).strip() : base) + suffix;
            if (!names.contains(name)) return name;
        }
    }

    private void create(boolean copy) {
        String name = uniqueName((copy ? Component.translatable("xtoxray.config.profile.copy_of", store.active())
            : Component.translatable("xtoxray.config.profile.default_name")).getString());
        store.create(name, copy);
        scroll = Math.max(0, store.names().indexOf(name) - visibleRows() + 1);
        setStatus(Component.translatable(copy ? "xtoxray.config.profile.copied" : "xtoxray.config.profile.created", name), COLOR_OK);
        focusName = true;
        rebuildWidgets();
    }

    private void confirmDelete() {
        String doomed = store.active();
        ScreenSwitcher.open(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                store.delete();
                setStatus(Component.translatable("xtoxray.config.profile.deleted", doomed), 0xFFAAAAAA);
            }
            ScreenSwitcher.open(this);
        }, Component.translatable("xtoxray.config.profile.delete.title", doomed),
            Component.translatable("xtoxray.config.profile.delete.message")));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (nameBox != null && nameBox.isFocused() && event.isConfirmation()) {
            rebuildWidgets(); // sorts the list after a rename
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        int before = scroll;
        scroll = Math.max(0, Math.min(store.names().size() - visibleRows(), scroll - (int) Math.signum(deltaY)));
        if (scroll != before) rebuildWidgets();
        return true;
    }

    @Override
    public void onClose() {
        ScreenSwitcher.open(parent);
    }

    @Override
    protected void drawContents(GuiGraphicsExtractor gge) {
        gge.centeredText(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
        gge.text(this.font, Component.translatable("xtoxray.config.profile.name"), left(), 27, 0xFFAAAAAA);
        if (status != null) gge.centeredText(this.font, status, this.width / 2, 87, statusColor);
    }
}
