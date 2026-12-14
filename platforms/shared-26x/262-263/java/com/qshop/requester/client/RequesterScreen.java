package com.qshop.requester.client;

import com.qshop.requester.RequesterMenu;
import com.qshop.requester.RequesterInterval.Unit;
import com.qshop.requester.RequesterNetwork;
import com.qshop.requester.RequesterQShopBridge;
import com.qshop.requester.RequesterClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.UUID;

public final class RequesterScreen extends AbstractContainerScreen<RequesterMenu> {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int DARK = 0xFF555555;
    private static final int BUTTON_H = 16;
    private static final int CONTENT_INSET = 8;
    private static final int MAX_BUTTON_W = 160;
    private static final int OWNER_LINE_GAP = 11;
    private static final int CHOOSER_Y = 38;
    private static final int PREVIEW_Y = 59;
    private static final int INTERVAL_LABEL_Y = 101;
    private static final int INTERVAL_INPUT_Y = 114;
    private static final int INTERVAL_INPUT_W = 96;
    private static final int INTERVAL_INPUT_H = 14;
    private static final int INTERVAL_INPUT_PAD_X = 2;
    private static final int INTERVAL_UNIT_Y = 113;
    private static final int ACTION_BAR_Y = 136;
    private static final int CHAT_Y = 149;
    private static final int OWNER_ONLY_Y = 162;
    private static final int BODY_TEXT = 0xFF292929;
    private static final int DISABLED_BUTTON_TEXT = 0xFFC9C9C9;
    private static final int ITEMS_PAGE_HEIGHT = 166;
    private static final int SETTINGS_PAGE_HEIGHT = 180;
    private static final int TAB_WIDTH = 82;
    private static final int TAB_HEIGHT = 22;
    private static final int TAB_INSET = 4;
    private static final int TAB_GAP = 4;
    private record Bounds(int x, int y, int w, int h) {
        boolean contains(double mx, double my) { return inside(mx, my, x, y, w, h); }
    }

    private int tab;
    private final Button[] tabButtons = new Button[2];
    private Unit intervalUnit = Unit.SECONDS;
    private Integer submittedInterval;
    private LayeredEditBox intervalInput;
    private RequesterNetwork.State state;
    private boolean intervalDirty;
    private boolean syncingInterval;
    private boolean pickerPending;
    private boolean ignoreTabRelease;
    private boolean suspendedForPicker;

    private static final class LayeredEditBox extends EditBox {
        private boolean manualRender;
        private java.util.function.Predicate<String> filter = value -> true;
        void setFilter(java.util.function.Predicate<String> predicate) { filter = predicate; }

        @Override public void setValue(String value) {
            if (filter == null || filter.test(value)) super.setValue(value);
        }

        @Override public void insertText(String text) {
            int left = Math.min(getCursorPosition(), highlightPos);
            int right = Math.max(getCursorPosition(), highlightPos);
            String value = getValue();
            int room = maxLength - value.length() + right - left;
            if (room <= 0) return;
            String insert = net.minecraft.util.StringUtil.filterText(text);
            if (insert.length() > room) {
                if (Character.isHighSurrogate(insert.charAt(room - 1))) room--;
                insert = insert.substring(0, room);
            }
            if (filter.test(value.substring(0, left) + insert + value.substring(right))) super.insertText(text);
        }

        @Override public void deleteCharsToPos(int position) {
            if (getCursorPosition() != highlightPos) { super.deleteCharsToPos(position); return; }
            int left = Math.max(0, Math.min(getCursorPosition(), position));
            int right = Math.min(getValue().length(), Math.max(getCursorPosition(), position));
            if (filter.test(getValue().substring(0, left) + getValue().substring(right))) {
                super.deleteCharsToPos(position);
            }
        }

        private LayeredEditBox(Font font, int x, int y, int width, int height, Component message) {
            super(font, x, y, width, height, message);
        }
        private void renderManual(GuiGraphicsExtractor g, int mx, int my, float partial) {
            manualRender = true;
            try { extractRenderState(g, mx, my, partial); }
            finally { manualRender = false; }
        }
        @Override public void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
            if (!manualRender) return;
            // Borderless EditBox starts at getY(). Use its native 8 px text row and move
            // the entire text/caret/selection render together, leaving our own frame and hitbox fixed.
            g.pose().pushMatrix();
            try {
                g.pose().translate(0, (getHeight() - 8) / 2);
                super.extractWidgetRenderState(g, mx, my, partial);
            } finally {
                g.pose().popMatrix();
            }
        }
    }

    public RequesterScreen(RequesterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, ITEMS_PAGE_HEIGHT);
        inventoryLabelY = 74;
    }

    @Override protected void init() {
        String interval = intervalInput == null
                ? intervalUnit.format(intervalForControls()) : intervalInput.getValue();
        super.init();
        // Keep the page origin and tab strip stable even though the inventory and settings skins differ in height.
        topPos = (height - SETTINGS_PAGE_HEIGHT) / 2;
        RequesterEmiCompat.setSettingsScreen(tab == 1);
        RequesterLayoutDebug.beginScreen();
        for (int page = 0; page < tabButtons.length; page++) {
            int next = page;
            Bounds area = tabBounds(page);
            // Register for vanilla focus/narration; the native QShop artwork is drawn once in renderNavigation.
            tabButtons[page] = addWidget(Button.builder(tabLabel(page), button -> setTab(next))
                    .bounds(area.x(), area.y(), area.w(), area.h()).build());
        }
        Bounds intervalFrame = intervalFrameBounds();
        intervalInput = new LayeredEditBox(font, intervalFrame.x() + INTERVAL_INPUT_PAD_X, intervalFrame.y(),
                intervalFrame.w() - 2 * INTERVAL_INPUT_PAD_X, intervalFrame.h(),
                Component.translatable("qshop_requester.setting.interval_input"));
        intervalInput.setMaxLength(18);
        intervalInput.setFilter(value -> syncingInterval || intervalUnit.accepts(value));
        intervalInput.setBordered(false);
        intervalInput.setTextColor(WHITE);
        intervalInput.setTextColorUneditable(0xFFB8B8B8);
        intervalInput.setValue(interval);
        intervalInput.setVisible(tab == 1);
        intervalInput.setEditable(canEdit());
        intervalInput.setResponder(ignored -> {
            if (!syncingInterval && canEdit()) intervalDirty = true;
        });
        addRenderableWidget(intervalInput);
    }

    public void applyState(RequesterNetwork.State next) {
        state = next;
        menu.setSettings(next.interval(), next.actionBar(), next.chat(), next.enabled(), next.ownerOnly(), "", 0, 0);
        menu.setOwnerData(next.owner(), next.ownerName());
        if (!canEdit() || (submittedInterval != null && submittedInterval == menu.intervalTicks())) {
            submittedInterval = null;
        }
        if (!canEdit()) intervalDirty = false;
        if (!intervalDirty) showInterval(intervalForControls());
        if (intervalInput != null) intervalInput.setEditable(canEdit());
    }

    private int intervalForControls() {
        return submittedInterval == null ? menu.intervalTicks() : submittedInterval;
    }

    private void showInterval(int ticks) {
        if (intervalInput == null) return;
        syncingInterval = true;
        try { intervalInput.setValue(intervalUnit.format(ticks)); }
        finally { syncingInterval = false; }
    }

    public void setPickerPending(boolean pending) { pickerPending = pending; }
    public void pauseForPicker() { suspendedForPicker = true; }
    public void resumeFromPicker() { suspendedForPicker = false; }

    private boolean canEdit() { return state != null && state.canEdit(); }

    private boolean canPick() {
        return canEdit() && state.owner() != null && state.compatible()
                && RequesterQShopBridge.available() && !pickerPending;
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        if (tab != 0) return;
        g.text(font, Component.translatable("qshop_requester.purchase"),
                layoutX(RequesterLayoutDebug.Widget.ITEM_PURCHASE_TITLE, 8),
                layoutY(RequesterLayoutDebug.Widget.ITEM_PURCHASE_TITLE, 6), DARK, false);
        g.text(font, Component.translatable("qshop_requester.supply"),
                layoutX(RequesterLayoutDebug.Widget.ITEM_SUPPLY_TITLE, 98),
                layoutY(RequesterLayoutDebug.Widget.ITEM_SUPPLY_TITLE, 6), DARK, false);
        g.text(font, Component.translatable("container.inventory"),
                layoutX(RequesterLayoutDebug.Widget.ITEM_INVENTORY, 8),
                layoutY(RequesterLayoutDebug.Widget.ITEM_INVENTORY, inventoryLabelY - 1), DARK, false);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x66000000);
        if (tab == 0) RequesterTextures.background(g, leftPos, topPos);
        else RequesterTextures.ownerBackground(g, leftPos, topPos, SETTINGS_PAGE_HEIGHT);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        syncInputPosition();
        // The screen framework has already extracted the background on a lower stratum.
        // Only the Items page participates in vanilla inventory and item tooltip rendering.
        if (tab == 0) super.extractRenderState(g, mx, my, partial);
        else renderSettings(g, mx, my);
        g.nextStratum();
        renderNavigation(g, mx, my);
        if (tab == 1 && intervalInput != null) {
            g.nextStratum();
            intervalInput.renderManual(g, mx, my, partial);
        }
        renderNavigationTooltip(g, mx, my);
        renderDebugOverlay(g);
    }

    private void renderNavigation(GuiGraphicsExtractor g, int mx, int my) {
        for (int page = 0; page < tabButtons.length; page++) {
            Bounds area = tabBounds(page);
            Button button = tabButtons[page];
            button.setX(area.x());
            button.setY(area.y());
            boolean selected = page == tab;
            RequesterTextures.navigationTab(g, area.x(), area.y(), area.w(), area.h(), selected,
                    area.contains(mx, my) || button.isFocused());
            String label = clipText(button.getMessage().getString(), area.w() - 8);
            g.text(font, label, area.x() + (area.w() - font.width(label)) / 2,
                    area.y() + (area.h() - 8) / 2, WHITE, true);
        }
    }

    private Component tabLabel(int page) {
        return Component.translatable(page == 0 ? "qshop_requester.tab.items" : "qshop_requester.tab.settings");
    }

    private Bounds tabBounds(int page) {
        RequesterLayoutDebug.Widget widget = page == 0 ? RequesterLayoutDebug.Widget.TAB_ITEMS
                : RequesterLayoutDebug.Widget.TAB_SETTINGS;
        return new Bounds(screenX(widget, TAB_INSET + page * (TAB_WIDTH + TAB_GAP)),
                Math.max(0, screenY(widget, -TAB_HEIGHT - 2)), TAB_WIDTH, TAB_HEIGHT);
    }

    private RequesterHeaderLayout header() {
        int w = buttonWidth(Component.translatable("qshop_requester.owner.claim"), 28, 62);
        return RequesterHeaderLayout.place(leftPos, topPos, w, font.lineHeight,
                layoutX(RequesterLayoutDebug.Widget.OWNER_AVATAR, 0),
                layoutY(RequesterLayoutDebug.Widget.OWNER_AVATAR, 0),
                layoutX(RequesterLayoutDebug.Widget.OWNER_INFO, 0),
                layoutY(RequesterLayoutDebug.Widget.OWNER_INFO, 0),
                layoutX(RequesterLayoutDebug.Widget.OWNER_BUTTON, 0),
                layoutY(RequesterLayoutDebug.Widget.OWNER_BUTTON, 0));
    }

    private static Bounds bounds(RequesterHeaderLayout.Box box) {
        return new Bounds(box.x(), box.y(), box.w(), box.h());
    }

    private Bounds targetBounds() {
        return new Bounds(screenX(RequesterLayoutDebug.Widget.TARGET_BUTTON, CONTENT_INSET),
                screenY(RequesterLayoutDebug.Widget.TARGET_BUTTON, CHOOSER_Y), MAX_BUTTON_W, BUTTON_H);
    }

    private Bounds intervalFrameBounds() {
        return new Bounds(screenX(RequesterLayoutDebug.Widget.INTERVAL_INPUT, CONTENT_INSET),
                screenY(RequesterLayoutDebug.Widget.INTERVAL_INPUT, INTERVAL_INPUT_Y), INTERVAL_INPUT_W, INTERVAL_INPUT_H);
    }

    private Bounds unitBounds() {
        int w = buttonWidth(Component.translatable(intervalUnit.labelKey()), 30, 60);
        return new Bounds(screenX(RequesterLayoutDebug.Widget.INTERVAL_UNIT, imageWidth - CONTENT_INSET - w),
                screenY(RequesterLayoutDebug.Widget.INTERVAL_UNIT, INTERVAL_UNIT_Y), w, BUTTON_H);
    }

    private Component ownerLabel() {
        if (menu.owner() == null) return Component.translatable("qshop_requester.owner.none");
        return menu.ownerName().isBlank() ? Component.translatable("qshop_requester.owner.unknown")
                : Component.literal(menu.ownerName());
    }

    private void renderSettings(GuiGraphicsExtractor g, int mx, int my) {
        RequesterHeaderLayout header = header();
        drawAvatar(g, header.avatar().x(), header.avatar().y(), menu.owner());
        Bounds claim = bounds(header.claim());
        Bounds owner = bounds(header.owner());
        g.text(font, clipText(ownerLabel().getString(), owner.w()), owner.x(), owner.y(), BODY_TEXT, false);
        if (menu.owner() != null) {
            boolean online = Minecraft.getInstance().getConnection() != null
                    && Minecraft.getInstance().getConnection().getPlayerInfo(menu.owner()) != null;
            String status = Component.translatable(online ? "qshop_requester.owner.online"
                    : "qshop_requester.owner.offline").getString();
            g.text(font, clipText(status, owner.w()), owner.x(), owner.y() + OWNER_LINE_GAP,
                    online ? 0xFF245C38 : 0xFF7E3232, false);
        }
        drawAction(g, claim, Component.translatable("qshop_requester.owner.claim"), mx, my,
                state != null && state.canClaim());

        drawAction(g, targetBounds(), Component.translatable(pickerPending
                ? "qshop_requester.target.opening" : "qshop_requester.target.choose_trade"),
                mx, my, canPick());

        RequesterNetwork.TargetPreview preview = state == null ? null : state.preview();
        int infoX = layoutX(RequesterLayoutDebug.Widget.SELECTED_INFO, CONTENT_INSET);
        int infoY = layoutY(RequesterLayoutDebug.Widget.SELECTED_INFO, PREVIEW_Y);
        if (preview != null) {
            if (!preview.icon().isEmpty()) g.item(preview.icon(), leftPos + infoX, topPos + infoY + 1);
            drawBody(g, clipText(preview.offer(), 138), infoX + 22, infoY + 1, BODY_TEXT);
            drawBody(g, clipText(preview.shop() + " / " + preview.tab(), 138), infoX + 22, infoY + 13, 0xFF4C4C4C);
        } else {
            drawBody(g, clipText(Component.translatable(state != null && state.hasSavedTarget()
                    ? "qshop_requester.target.hidden" : "qshop_requester.target.none").getString(), MAX_BUTTON_W),
                    infoX, infoY + 2, BODY_TEXT);
        }
        String status = pickerStatusKey();
        if (status != null) {
            drawBody(g, clipText(Component.translatable(status).getString(), MAX_BUTTON_W),
                    infoX, infoY + 24, 0xFF573C19);
        }

        drawBody(g, Component.translatable("qshop_requester.setting.interval").getString(),
                layoutX(RequesterLayoutDebug.Widget.INTERVAL_LABEL, CONTENT_INSET),
                layoutY(RequesterLayoutDebug.Widget.INTERVAL_LABEL, INTERVAL_LABEL_Y), BODY_TEXT);
        Bounds intervalFrame = intervalFrameBounds();
        RequesterTextures.input(g, intervalFrame.x(), intervalFrame.y(), intervalFrame.w(), intervalFrame.h(),
                intervalInput != null && intervalInput.isFocused());
        drawAction(g, unitBounds(), Component.translatable(intervalUnit.labelKey()), mx, my, canEdit());

        drawNotification(g, mx, my, RequesterLayoutDebug.Widget.ACTION_BAR_NOTIFICATION, CONTENT_INSET, ACTION_BAR_Y,
                Component.translatable("qshop_requester.setting.action_bar"), menu.actionBar());
        drawNotification(g, mx, my, RequesterLayoutDebug.Widget.CHAT_NOTIFICATION, CONTENT_INSET, CHAT_Y,
                Component.translatable("qshop_requester.setting.chat"), menu.chat());
        drawNotification(g, mx, my, RequesterLayoutDebug.Widget.OWNER_ONLY_OPEN, CONTENT_INSET, OWNER_ONLY_Y,
                Component.translatable("qshop_requester.setting.owner_only_open"), menu.ownerOnlyOpen());
    }

    private void drawAction(GuiGraphicsExtractor g, Bounds box, Component title, int mx, int my, boolean enabled) {
        RequesterTextures.button(g, box.x(), box.y(), box.w(), box.h(), box.contains(mx, my), enabled);
        String label = clipText(title.getString(), box.w() - 8);
        g.text(font, label, box.x() + (box.w() - font.width(label)) / 2,
                box.y() + (box.h() - font.lineHeight + 1) / 2, enabled ? BODY_TEXT : DISABLED_BUTTON_TEXT, false);
    }

    private void drawBody(GuiGraphicsExtractor g, String text, int x, int y, int color) {
        g.text(font, text, leftPos + x, topPos + y, color, false);
    }

    private void drawAvatar(GuiGraphicsExtractor g, int x, int y, UUID owner) {
        Identifier skin = owner == null ? DefaultPlayerSkin.getDefaultTexture()
                : DefaultPlayerSkin.get(owner).body().texturePath();
        if (owner != null && Minecraft.getInstance().getConnection() != null) {
            PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(owner);
            if (info != null) skin = info.getSkin().body().texturePath();
        }
        g.blit(RenderPipelines.GUI_TEXTURED, skin, x, y, 8, 8, RequesterHeaderLayout.AVATAR_SIZE,
                RequesterHeaderLayout.AVATAR_SIZE, 8, 8, 64, 64);
        g.blit(RenderPipelines.GUI_TEXTURED, skin, x, y, 40, 8, RequesterHeaderLayout.AVATAR_SIZE,
                RequesterHeaderLayout.AVATAR_SIZE, 8, 8, 64, 64);
    }

    private String pickerStatusKey() {
        if (state == null) return "qshop_requester.setting.loading";
        if (!canEdit()) return "qshop_requester.setting.read_only";
        if (state.owner() == null) return "qshop_requester.setting.claim_first";
        if (!state.compatible() || !RequesterQShopBridge.available()) return "qshop_requester.message.picker_incompatible";
        return null;
    }

    private void renderNavigationTooltip(GuiGraphicsExtractor g, int mx, int my) {
        Component tip = null;
        for (int page = 0; page < tabButtons.length; page++) {
            if (tabBounds(page).contains(mx, my)) { tip = tabLabel(page); break; }
        }
        if (tip == null && tab == 1) {
            Bounds owner = bounds(header().owner());
            Component label = ownerLabel();
            String status = pickerStatusKey();
            if (owner.contains(mx, my) && font.width(label) > owner.w()) {
                tip = label;
            } else if (status != null && targetBounds().contains(mx, my)) {
                tip = Component.translatable(status);
            } else if (state != null && state.preview() != null && inside(mx, my,
                    screenX(RequesterLayoutDebug.Widget.SELECTED_INFO, CONTENT_INSET),
                    screenY(RequesterLayoutDebug.Widget.SELECTED_INFO, PREVIEW_Y), MAX_BUTTON_W, 25)) {
                var preview = state.preview();
                tip = Component.literal(preview.shop() + " / " + preview.tab() + " / " + preview.offer());
            }
        }
        if (tip != null) {
            g.setTooltipForNextFrame(font, font.split(tip, Math.min(220, Math.max(64, width - 36))), mx, my);
        }
    }

    private void drawNotification(GuiGraphicsExtractor g, int mx, int my,
                                  RequesterLayoutDebug.Widget widget, int x, int y,
                                  Component label, boolean checked) {
        int sx = screenX(widget, x), sy = screenY(widget, y);
        RequesterTextures.checkbox(g, sx, sy, checked, canEdit() && inside(mx, my, sx, sy, 160, 12));
        drawBody(g, clipText(label.getString(), MAX_BUTTON_W - 16), layoutX(widget, x + 16),
                layoutY(widget, y + 2), canEdit() ? BODY_TEXT : 0xFF686868);
    }

    private void sendSettings(boolean actionBar, boolean chat, boolean ownerOnly) {
        if (!canEdit() || suspendedForPicker) return;
        Integer edited = intervalInput != null && intervalDirty ? intervalUnit.parse(intervalInput.getValue()) : null;
        int interval = edited == null ? intervalForControls() : edited;
        if (interval != menu.intervalTicks() || submittedInterval != null) submittedInterval = interval;
        intervalDirty = false;
        showInterval(interval);
        // Do not optimistically update controls: the normal server state reply acknowledges the write.
        RequesterNetwork.sendControls(menu, interval, actionBar, chat, ownerOnly);
    }

    private void saveDraft() {
        if (intervalDirty) sendSettings(menu.actionBar(), menu.chat(), menu.ownerOnlyOpen());
    }

    private void syncInputPosition() {
        if (intervalInput != null) {
            intervalInput.setVisible(tab == 1);
            Bounds frame = intervalFrameBounds();
            intervalInput.setX(frame.x() + INTERVAL_INPUT_PAD_X);
            intervalInput.setY(frame.y());
        }
    }

    private void setTab(int next) {
        if (next == tab) return;
        if (tab == 1) saveDraft();
        tab = next;
        hoveredSlot = null;
        setDragging(false);
        isQuickCrafting = false;
        quickCraftSlots.clear();
        RequesterEmiCompat.setSettingsScreen(next == 1);
        if (intervalInput != null) {
            intervalInput.setVisible(next == 1);
            if (next == 0) intervalInput.setFocused(false);
        }
        RequesterLayoutDebug.ensureSelected(next);
    }

    private void cycleUnit() {
        // Project the active draft into another unit without sending a packet or using stale server state.
        Integer edited = intervalDirty && intervalInput != null ? intervalUnit.parse(intervalInput.getValue()) : null;
        intervalUnit = intervalUnit.next();
        showInterval(edited == null ? intervalForControls() : edited);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double mx = event.x(), my = event.y();
        int button = event.button();
        ignoreTabRelease = false;
        syncInputPosition();
        for (int page = 0; page < tabButtons.length; page++) {
            if (tabBounds(page).contains(mx, my)) {
                ignoreTabRelease = true;
                if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                    setFocused(tabButtons[page]);
                    setTab(page);
                }
                return true;
            }
        }
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return tab == 0 ? super.mouseClicked(event, doubled) : true;
        if (tab == 1) {
            if (bounds(header().claim()).contains(mx, my)) {
                if (state != null && state.canClaim()) RequesterNetwork.sendClaimOwner(menu);
                return true;
            }
            if (targetBounds().contains(mx, my)) {
                if (canPick()) { setFocused(null); RequesterClient.beginShopSelection(this); }
                return true;
            }
            if (!canEdit()) return true;
            if (unitBounds().contains(mx, my)) {
                cycleUnit();
                return true;
            }
            if (inside(mx, my, screenX(RequesterLayoutDebug.Widget.ACTION_BAR_NOTIFICATION, CONTENT_INSET),
                    screenY(RequesterLayoutDebug.Widget.ACTION_BAR_NOTIFICATION, ACTION_BAR_Y), MAX_BUTTON_W, 12)) {
                sendSettings(!menu.actionBar(), menu.chat(), menu.ownerOnlyOpen());
                return true;
            }
            if (inside(mx, my, screenX(RequesterLayoutDebug.Widget.CHAT_NOTIFICATION, CONTENT_INSET),
                    screenY(RequesterLayoutDebug.Widget.CHAT_NOTIFICATION, CHAT_Y), MAX_BUTTON_W, 12)) {
                sendSettings(menu.actionBar(), !menu.chat(), menu.ownerOnlyOpen());
                return true;
            }
            if (inside(mx, my, screenX(RequesterLayoutDebug.Widget.OWNER_ONLY_OPEN, CONTENT_INSET),
                    screenY(RequesterLayoutDebug.Widget.OWNER_ONLY_OPEN, OWNER_ONLY_Y), MAX_BUTTON_W, 12)) {
                sendSettings(menu.actionBar(), menu.chat(), !menu.ownerOnlyOpen());
                return true;
            }
            if (intervalInput != null && intervalInput.mouseClicked(event, doubled)) setFocused(intervalInput);
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (ignoreTabRelease) {
            ignoreTabRelease = false;
            return true;
        }
        // Do not let the hidden slot grid consume a release on the Settings page.
        return tab == 1 || super.mouseReleased(event);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return tab == 1 || super.mouseDragged(event, dx, dy);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        int keyCode = RequesterKeys.code(event);
        if (keyCode == InputConstants.KEY_F8) {
            if (!RequesterLayoutDebug.isConfiguredEnabled()) {
                return super.keyPressed(event);
            }
            RequesterLayoutDebug.toggle();
            RequesterLayoutDebug.ensureSelected(tab);
            return true;
        }
        if (RequesterLayoutDebug.isEnabled()) {
            if (keyCode == InputConstants.KEY_TAB) {
                RequesterLayoutDebug.selectNext(tab, event.hasShiftDown());
                return true;
            }
            int dx = 0, dy = 0;
            if (keyCode == InputConstants.KEY_LEFT) dx = -1;
            if (keyCode == InputConstants.KEY_RIGHT) dx = 1;
            if (keyCode == InputConstants.KEY_UP) dy = -1;
            if (keyCode == InputConstants.KEY_DOWN) dy = 1;
            if (dx != 0 || dy != 0) {
                int step = event.hasAltDown() ? 1 : 5;
                RequesterLayoutDebug.moveSelected(tab, dx * step, dy * step);
                syncInputPosition();
                return true;
            }
        }
        if (tab == 1 && canEdit() && intervalInput != null && intervalInput.isFocused()) {
            if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
                setFocused(null);
                saveDraft();
                return true;
            }
            if (intervalInput.keyPressed(event)) return true;
        }
        if (tab == 1 && (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_SPACE)) {
            for (Button button : tabButtons) {
                if (button.isFocused()) return button.keyPressed(event);
            }
        }
        return super.keyPressed(event);
    }

    @Override public boolean charTyped(CharacterEvent event) {
        if (tab == 1 && canEdit() && intervalInput != null && intervalInput.isFocused()) {
            return intervalInput.charTyped(event);
        }
        return super.charTyped(event);
    }

    @Override public boolean mouseScrolled(double mx, double my, double deltaX, double deltaY) {
        return tab == 1 || super.mouseScrolled(mx, my, deltaX, deltaY);
    }

    @Override public void mouseMoved(double mx, double my) {
        // EMI can keep updating its hover target through Screen.mouseMoved even
        // when this custom settings page does not render EMI's item panel.
        if (tab == 1) return;
        super.mouseMoved(mx, my);
    }

    @Override protected void extractTooltip(GuiGraphicsExtractor g, int mx, int my) {
        // Do not allow EMI or vanilla tooltip callbacks to leak into the
        // settings page after its item panel has been hidden.
        if (tab == 1) return;
        super.extractTooltip(g, mx, my);
    }

    @Override public void onClose() {
        if (!suspendedForPicker) saveDraft();
        super.onClose();
    }

    @Override public void removed() {
        RequesterEmiCompat.setSettingsScreen(false);
        // Switching to QShop is a temporary view change, not closing this server container.
        if (!suspendedForPicker) super.removed();
    }

    private String clipText(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) return text;
        String ellipsis = "\u2026";
        int budget = maxWidth - font.width(ellipsis);
        return budget > 0 ? font.plainSubstrByWidth(text, budget) + ellipsis : "";
    }

    private int buttonWidth(Component label, int min, int max) { return Mth.clamp(font.width(label) + 12, min, max); }
    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
    private void renderDebugOverlay(GuiGraphicsExtractor g) {
        if (!RequesterLayoutDebug.isEnabled()) return;
        RequesterLayoutDebug.Widget widget = RequesterLayoutDebug.selected();
        int x;
        int y;
        int width;
        int height;
        if (widget == RequesterLayoutDebug.Widget.TAB_ITEMS
                || widget == RequesterLayoutDebug.Widget.TAB_SETTINGS) {
            int page = widget == RequesterLayoutDebug.Widget.TAB_ITEMS ? 0 : 1;
            Bounds area = tabBounds(page);
            x = area.x();
            y = area.y();
            width = area.w();
            height = area.h();
        } else if (widget == RequesterLayoutDebug.Widget.ITEM_PURCHASE_TITLE) {
            x = leftPos + layoutX(widget, 8); y = topPos + layoutY(widget, 6);
            width = font.width(Component.translatable("qshop_requester.purchase")); height = font.lineHeight;
        } else if (widget == RequesterLayoutDebug.Widget.ITEM_SUPPLY_TITLE) {
            x = leftPos + layoutX(widget, 98); y = topPos + layoutY(widget, 6);
            width = font.width(Component.translatable("qshop_requester.supply")); height = font.lineHeight;
        } else {
            Bounds field = switch (widget) {
                case OWNER_AVATAR -> bounds(header().avatar());
                case OWNER_INFO -> bounds(header().owner());
                case OWNER_BUTTON -> bounds(header().claim());
                case TARGET_BUTTON -> targetBounds();
                case INTERVAL_INPUT -> intervalFrameBounds();
                case INTERVAL_UNIT -> unitBounds();
                default -> null;
            };
            x = field != null ? field.x() : screenX(widget, CONTENT_INSET);
            y = field != null ? field.y() : screenY(widget, switch (widget) {
                case SETTINGS_TITLE -> CONTENT_INSET;
                case SEARCH_INPUT -> 30;
                case SELECTED_INFO -> PREVIEW_Y;
                case INTERVAL_LABEL -> INTERVAL_LABEL_Y;
                case ACTION_BAR_NOTIFICATION -> ACTION_BAR_Y;
                case CHAT_NOTIFICATION -> CHAT_Y;
                case OWNER_ONLY_OPEN -> OWNER_ONLY_Y;
                default -> 0;
            });
            width = field != null ? field.w() : switch (widget) {
                case SETTINGS_TITLE, INTERVAL_LABEL -> 120;
                case SEARCH_INPUT, SELECTED_INFO, ACTION_BAR_NOTIFICATION, CHAT_NOTIFICATION, OWNER_ONLY_OPEN -> MAX_BUTTON_W;
                default -> RequesterHeaderLayout.AVATAR_SIZE;
            };
            height = field != null ? field.h() : switch (widget) {
                case SETTINGS_TITLE, INTERVAL_LABEL -> font.lineHeight;
                case SELECTED_INFO -> 34;
                default -> 14;
            };
        }
        g.nextStratum();
        RequesterLayoutDebug.renderOverlay(g, font, x, y, width, height);
    }

    private int layoutX(RequesterLayoutDebug.Widget widget, int normal) {
        return RequesterLayoutDebug.x(widget, normal);
    }

    private int layoutY(RequesterLayoutDebug.Widget widget, int normal) {
        return RequesterLayoutDebug.y(widget, normal);
    }

    private int screenX(RequesterLayoutDebug.Widget widget, int normal) {
        return leftPos + layoutX(widget, normal);
    }

    private int screenY(RequesterLayoutDebug.Widget widget, int normal) {
        return topPos + layoutY(widget, normal);
    }
}
