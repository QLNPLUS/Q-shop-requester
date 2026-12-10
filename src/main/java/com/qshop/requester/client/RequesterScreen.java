package com.qshop.requester.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.qshop.requester.RequesterMenu;
import com.qshop.requester.RequesterMod;
import com.qshop.requester.RequesterNetwork;
import com.qshop.requester.RequesterQShopBridge;
import com.qshop.requester.RequesterClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

public final class RequesterScreen extends AbstractContainerScreen<RequesterMenu> {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int DARK = 0xFF555555;
    private static final int BUTTON_H = 16;
    private static final int MAX_BUTTON_W = 160;
    private static final int ITEMS_PAGE_HEIGHT = 166;
    private static final int SETTINGS_PAGE_HEIGHT = 180;
    private static final int TAB_WIDTH = 82;
    private static final int TAB_HEIGHT = 22;
    private static final int TAB_GAP = 4;
    private record Bounds(int x, int y, int w, int h) {
        boolean contains(double mx, double my) { return inside(mx, my, x, y, w, h); }
    }

    private enum IntervalUnit {
        SECONDS("qshop_requester.unit.seconds", 20L),
        MINUTES("qshop_requester.unit.minutes", 20L * 60L),
        HOURS("qshop_requester.unit.hours", 20L * 60L * 60L),
        GAME_DAYS("qshop_requester.unit.game_days", 24000L);

        private final String key;
        private final long ticks;
        IntervalUnit(String key, long ticks) { this.key = key; this.ticks = ticks; }
        private IntervalUnit next() { return values()[(ordinal() + 1) % values().length]; }
        private long fromTicks(long value) { return Math.max(1L, Math.round((double) value / ticks)); }
        private long toTicks(long value) { return Math.max(1L, value) * ticks; }
    }

    private int tab;
    private final Button[] tabButtons = new Button[2];
    private IntervalUnit intervalUnit = IntervalUnit.SECONDS;
    private LayeredEditBox intervalInput;
    private RequesterNetwork.State state;
    private boolean intervalDirty;
    private boolean syncingInterval;
    private boolean pickerPending;
    private boolean suspendedForPicker;

    private static final class LayeredEditBox extends EditBox {
        private boolean manualRender;
        private LayeredEditBox(Font font, int x, int y, int width, int height, Component message) {
            super(font, x, y, width, height, message);
        }
        private void renderManual(GuiGraphics g, int mx, int my, float partial) {
            manualRender = true; render(g, mx, my, partial); manualRender = false;
        }
        @Override public void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            if (manualRender) super.renderWidget(g, mx, my, partial);
        }
    }

    public RequesterScreen(RequesterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = ITEMS_PAGE_HEIGHT;
        inventoryLabelY = 74;
    }

    @Override protected void init() {
        String interval = intervalInput == null
                ? Long.toString(intervalUnit.fromTicks(menu.intervalTicks())) : intervalInput.getValue();
        imageHeight = pageHeight();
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
        intervalInput = new LayeredEditBox(font, leftPos + 10, topPos + 124, 92, 12,
                Component.translatable("qshop_requester.setting.interval_input"));
        intervalInput.setMaxLength(9);
        intervalInput.setFilter(value -> value.matches("\\d*"));
        intervalInput.setBordered(false);
        intervalInput.setTextColor(WHITE);
        intervalInput.setTextColorUneditable(WHITE);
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
        if (!intervalDirty || !canEdit()) refreshIntervalInput();
        if (intervalInput != null) intervalInput.setEditable(canEdit());
    }

    private void refreshIntervalInput() {
        if (intervalInput == null) return;
        syncingInterval = true;
        intervalInput.setValue(Long.toString(intervalUnit.fromTicks(menu.intervalTicks())));
        syncingInterval = false;
        intervalDirty = false;
    }

    public void setPickerPending(boolean pending) { pickerPending = pending; }
    public void pauseForPicker() { suspendedForPicker = true; }
    public void resumeFromPicker() { suspendedForPicker = false; }

    private boolean canEdit() { return state != null && state.canEdit(); }

    private boolean canPick() {
        return canEdit() && state.owner() != null && state.compatible()
                && RequesterQShopBridge.available() && !pickerPending;
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        // The texture controls the two 4x3 container layout; do not cover its
        // middle area in code. Only draw it on the items tab so it never peeks
        // behind the opaque settings background.
        if (tab == 0) {
            RequesterTextures.background(g, leftPos, topPos);
        }
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        if (tab != 0) return;
        g.drawString(font, Component.translatable("qshop_requester.purchase"),
                layoutX(RequesterLayoutDebug.Widget.ITEM_PURCHASE_TITLE, 8),
                layoutY(RequesterLayoutDebug.Widget.ITEM_PURCHASE_TITLE, 6), DARK, false);
        g.drawString(font, Component.translatable("qshop_requester.supply"),
                layoutX(RequesterLayoutDebug.Widget.ITEM_SUPPLY_TITLE, 98),
                layoutY(RequesterLayoutDebug.Widget.ITEM_SUPPLY_TITLE, 6), DARK, false);
        g.drawString(font, Component.translatable("container.inventory"),
                layoutX(RequesterLayoutDebug.Widget.ITEM_INVENTORY, 8),
                layoutY(RequesterLayoutDebug.Widget.ITEM_INVENTORY, inventoryLabelY - 1), DARK, false);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        syncInputPosition();
        renderBackground(g);
        if (tab == 0) {
            super.render(g, mx, my, partial);
            flushAll(g);
        } else {
            renderBg(g, partial, mx, my);
            g.flush();
        }

        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        if (tab == 1) {
            // The opaque settings page hides the unrendered container grid.
            RequesterTextures.ownerBackground(g, leftPos, topPos, imageHeight);
            flushAll(g);
            renderSettings(g, mx, my);
        }
        renderNavigation(g, mx, my);
        g.pose().popPose();

        if (tab == 1 && intervalInput != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            intervalInput.renderManual(g, mx, my, partial);
            g.flush();
            g.pose().popPose();
        }
        if (tab == 0) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 700);
            super.renderTooltip(g, mx, my);
            g.flush();
            g.pose().popPose();
        }
        renderNavigationTooltip(g, mx, my);
        renderDebugOverlay(g);
    }

    private void renderNavigation(GuiGraphics g, int mx, int my) {
        for (int page = 0; page < tabButtons.length; page++) {
            Bounds area = tabBounds(page);
            Button button = tabButtons[page];
            button.setX(area.x());
            button.setY(area.y());
            boolean selected = page == tab;
            RequesterTextures.navigationTab(g, area.x(), area.y(), area.w(), area.h(), selected, area.contains(mx, my));
            g.renderItem(page == 0 ? RequesterMod.REQUESTER_ITEM.get().getDefaultInstance()
                    : Items.COMPARATOR.getDefaultInstance(), area.x() + 6, area.y() + 3);
            g.drawString(font, clipText(button.getMessage().getString(), area.w() - 29),
                    area.x() + 24, area.y() + 7, 0xFF242424, false);
            if (button.isFocused()) {
                int x = area.x() + 3, y = area.y() + 3;
                int right = area.x() + area.w() - 3, bottom = area.y() + area.h() - 3;
                int color = 0xFFFFE9B0;
                g.fill(x, y, x + 3, y + 1, color);
                g.fill(x, y, x + 1, y + 3, color);
                g.fill(right - 3, bottom - 1, right, bottom, color);
                g.fill(right - 1, bottom - 3, right, bottom, color);
            }
        }
        flushAll(g);
    }

    private Component tabLabel(int page) {
        return Component.translatable(page == 0 ? "qshop_requester.tab.items" : "qshop_requester.tab.settings");
    }

    private Bounds tabBounds(int page) {
        RequesterLayoutDebug.Widget widget = page == 0 ? RequesterLayoutDebug.Widget.TAB_ITEMS
                : RequesterLayoutDebug.Widget.TAB_SETTINGS;
        return new Bounds(screenX(widget, 4 + page * (TAB_WIDTH + TAB_GAP)),
                screenY(widget, -TAB_HEIGHT - 2), TAB_WIDTH, TAB_HEIGHT);
    }

    private void renderSettings(GuiGraphics g, int mx, int my) {
        drawAvatar(g,
                screenX(RequesterLayoutDebug.Widget.OWNER_AVATAR, 32),
                screenY(RequesterLayoutDebug.Widget.OWNER_AVATAR, 4), menu.owner());
        String ownerName = menu.owner() == null || menu.ownerName().isBlank()
                ? Component.translatable("qshop_requester.owner.none").getString() : menu.ownerName();
        int ownerInfoX = layoutX(RequesterLayoutDebug.Widget.OWNER_INFO, 56);
        int ownerInfoY = layoutY(RequesterLayoutDebug.Widget.OWNER_INFO, 7);
        drawText(g, trim(ownerName, 8), ownerInfoX, ownerInfoY, WHITE);
        if (menu.owner() != null) {
            boolean online = Minecraft.getInstance().getConnection() != null
                    && Minecraft.getInstance().getConnection().getPlayerInfo(menu.owner()) != null;
            drawText(g, Component.translatable(online
                            ? "qshop_requester.owner.online" : "qshop_requester.owner.offline"),
                    layoutX(RequesterLayoutDebug.Widget.OWNER_INFO, 56),
                    layoutY(RequesterLayoutDebug.Widget.OWNER_INFO, 18),
                    online ? 0xFF2E8B57 : 0xFFC0392B);
        }
        Component claimLabel = Component.translatable("qshop_requester.owner.claim");
        int claimWidth = buttonWidth(claimLabel, 20, 60);
        int claimX = screenX(RequesterLayoutDebug.Widget.OWNER_BUTTON, 108);
        int claimY = screenY(RequesterLayoutDebug.Widget.OWNER_BUTTON, 4);
        RequesterTextures.button(g, claimX, claimY, claimWidth, BUTTON_H,
                inside(mx, my, claimX, claimY, claimWidth, BUTTON_H), state != null && state.canClaim());
        drawCentered(g, claimLabel.getString(),
                layoutX(RequesterLayoutDebug.Widget.OWNER_BUTTON, 108 + claimWidth / 2),
                layoutY(RequesterLayoutDebug.Widget.OWNER_BUTTON, 8), WHITE, claimWidth - 8);

        int targetX = layoutX(RequesterLayoutDebug.Widget.TARGET_BUTTON, 8);
        int targetY = layoutY(RequesterLayoutDebug.Widget.TARGET_BUTTON, 45);
        boolean pickEnabled = canPick();
        RequesterTextures.button(g, leftPos + targetX, topPos + targetY, MAX_BUTTON_W, BUTTON_H,
                inside(mx, my, leftPos + targetX, topPos + targetY, MAX_BUTTON_W, BUTTON_H), pickEnabled);
        Component pickLabel = Component.translatable(pickerPending
                ? "qshop_requester.target.opening" : "qshop_requester.target.choose_trade");
        drawCentered(g, pickLabel.getString(), targetX + MAX_BUTTON_W / 2, targetY + 4,
                pickEnabled ? WHITE : 0xFFAAAAAA, 148);

        RequesterNetwork.TargetPreview preview = state == null ? null : state.preview();
        int infoX = layoutX(RequesterLayoutDebug.Widget.SELECTED_INFO, 8);
        int infoY = layoutY(RequesterLayoutDebug.Widget.SELECTED_INFO, 63);
        if (preview != null) {
            if (!preview.icon().isEmpty()) g.renderItem(preview.icon(), leftPos + infoX, topPos + infoY + 1);
            drawText(g, clipText(preview.offer(), 138), infoX + 22, infoY + 2, WHITE);
            drawText(g, clipText(preview.shop() + " / " + preview.tab(), 138), infoX + 22, infoY + 14, WHITE);
        } else {
            drawText(g, clipText(Component.translatable(state != null && state.hasSavedTarget()
                    ? "qshop_requester.target.hidden" : "qshop_requester.target.none").getString(), 155),
                    infoX, infoY + 5, WHITE);
        }
        String status = pickerStatusKey();
        if (status != null) {
            drawText(g, clipText(Component.translatable(status).getString(), 155),
                    infoX, infoY + 30, 0xFF503919);
        }

        drawText(g, Component.translatable("qshop_requester.setting.interval"),
                layoutX(RequesterLayoutDebug.Widget.INTERVAL_LABEL, 8),
                layoutY(RequesterLayoutDebug.Widget.INTERVAL_LABEL, 109), WHITE);
        int intervalX = layoutX(RequesterLayoutDebug.Widget.INTERVAL_INPUT, 8);
        int intervalY = layoutY(RequesterLayoutDebug.Widget.INTERVAL_INPUT, 123);
        RequesterTextures.input(g, leftPos + intervalX, topPos + intervalY, 96, 14,
                intervalInput != null && intervalInput.isFocused());
        Component unit = Component.translatable(intervalUnit.key);
        int unitW = buttonWidth(unit, 20, 64);
        int unitX = screenX(RequesterLayoutDebug.Widget.INTERVAL_UNIT, 104);
        int unitY = screenY(RequesterLayoutDebug.Widget.INTERVAL_UNIT, 121);
        RequesterTextures.button(g, unitX, unitY, unitW, BUTTON_H,
                inside(mx, my, unitX, unitY, unitW, BUTTON_H), canEdit());
        drawCentered(g, unit.getString(),
                layoutX(RequesterLayoutDebug.Widget.INTERVAL_UNIT, 104 + unitW / 2),
                layoutY(RequesterLayoutDebug.Widget.INTERVAL_UNIT, 125), WHITE, unitW - 8);

        drawNotification(g, mx, my, RequesterLayoutDebug.Widget.ACTION_BAR_NOTIFICATION, 8, 139,
                Component.translatable("qshop_requester.setting.action_bar"), menu.actionBar());
        drawNotification(g, mx, my, RequesterLayoutDebug.Widget.CHAT_NOTIFICATION, 8, 152,
                Component.translatable("qshop_requester.setting.chat"), menu.chat());
        drawNotification(g, mx, my, RequesterLayoutDebug.Widget.OWNER_ONLY_OPEN, 8, 165,
                Component.translatable("qshop_requester.setting.owner_only_open"), menu.ownerOnlyOpen());
    }

    private void drawAvatar(GuiGraphics g, int x, int y, UUID owner) {
        ResourceLocation skin = ResourceLocation.fromNamespaceAndPath(
                "minecraft", "textures/entity/steve.png");
        if (owner != null && Minecraft.getInstance().getConnection() != null) {
            PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(owner);
            if (info != null) skin = info.getSkinLocation();
        }
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, skin);
        g.blit(skin, x, y, 20, 20, 8, 8, 8, 8, 64, 64);
        g.blit(skin, x, y, 20, 20, 40, 8, 8, 8, 64, 64);
    }

    private String pickerStatusKey() {
        if (state == null) return "qshop_requester.setting.loading";
        if (!canEdit()) return "qshop_requester.setting.read_only";
        if (state.owner() == null) return "qshop_requester.setting.claim_first";
        if (!state.compatible() || !RequesterQShopBridge.available()) return "qshop_requester.message.picker_incompatible";
        return null;
    }

    private void renderNavigationTooltip(GuiGraphics g, int mx, int my) {
        Component tip = null;
        for (int page = 0; page < tabButtons.length; page++) {
            if (tabBounds(page).contains(mx, my)) { tip = tabLabel(page); break; }
        }
        if (tip == null && tab == 1) {
            int x = screenX(RequesterLayoutDebug.Widget.TARGET_BUTTON, 8);
            int y = screenY(RequesterLayoutDebug.Widget.TARGET_BUTTON, 45);
            String status = pickerStatusKey();
            if (status != null && inside(mx, my, x, y, MAX_BUTTON_W, BUTTON_H)) {
                tip = Component.translatable(status);
            } else if (state != null && state.preview() != null && inside(mx, my,
                    screenX(RequesterLayoutDebug.Widget.SELECTED_INFO, 8),
                    screenY(RequesterLayoutDebug.Widget.SELECTED_INFO, 63), 160, 27)) {
                var preview = state.preview();
                tip = Component.literal(preview.shop() + " / " + preview.tab() + " / " + preview.offer());
            }
        }
        if (tip != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 700);
            g.renderTooltip(font, font.split(tip, Math.min(220, Math.max(64, width - 36))), mx, my);
            flushAll(g);
            g.pose().popPose();
        }
    }

    private void drawNotification(GuiGraphics g, int mx, int my,
                                  RequesterLayoutDebug.Widget widget, int x, int y,
                                  Component label, boolean checked) {
        int sx = screenX(widget, x), sy = screenY(widget, y);
        RequesterTextures.checkbox(g, sx, sy, checked, canEdit() && inside(mx, my, sx, sy, 160, 12));
        drawText(g, label, layoutX(widget, x + 16), layoutY(widget, y + 2), canEdit() ? WHITE : 0xFF5E5E5E);
    }

    private void sendSettings(boolean actionBar, boolean chat, boolean ownerOnly) {
        if (!canEdit() || suspendedForPicker) return;
        int interval = menu.intervalTicks();
        if (intervalInput != null && intervalDirty && !intervalInput.getValue().isBlank()) {
            try {
                interval = (int) Math.min(Integer.MAX_VALUE, intervalUnit.toTicks(Long.parseLong(intervalInput.getValue())));
            } catch (NumberFormatException ignored) {}
        }
        intervalDirty = false;
        // Do not optimistically update controls: the normal server state reply acknowledges the write.
        RequesterNetwork.sendControls(menu, interval, actionBar, chat, ownerOnly);
    }

    private void saveDraft() {
        if (intervalDirty) sendSettings(menu.actionBar(), menu.chat(), menu.ownerOnlyOpen());
    }

    private void syncInputPosition() {
        if (intervalInput != null) {
            intervalInput.setVisible(tab == 1);
            intervalInput.setX(screenX(RequesterLayoutDebug.Widget.INTERVAL_INPUT, 10));
            intervalInput.setY(screenY(RequesterLayoutDebug.Widget.INTERVAL_INPUT, 124));
        }
    }

    private void setTab(int next) {
        if (next == tab) return;
        if (tab == 1) saveDraft();
        tab = next;
        imageHeight = pageHeight();
        RequesterEmiCompat.setSettingsScreen(next == 1);
        if (intervalInput != null) {
            intervalInput.setVisible(next == 1);
            if (next == 0) intervalInput.setFocused(false);
        }
        RequesterLayoutDebug.ensureSelected(next);
    }

    private int pageHeight() {
        return tab == 0 ? ITEMS_PAGE_HEIGHT : SETTINGS_PAGE_HEIGHT;
    }

    private void cycleUnit() {
        // Unit changes are display-only; enter a new value to change the interval.
        intervalUnit = intervalUnit.next();
        refreshIntervalInput();
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        syncInputPosition();
        for (int page = 0; page < tabButtons.length; page++) {
            if (tabBounds(page).contains(mx, my)) {
                if (button == 0) {
                    setFocused(tabButtons[page]);
                    setTab(page);
                }
                return true;
            }
        }
        if (button != 0) return tab == 0 ? super.mouseClicked(mx, my, button) : true;
        if (tab == 1) {
            Component claim = Component.translatable("qshop_requester.owner.claim");
            int claimWidth = buttonWidth(claim, 20, 60);
            if (inside(mx, my, screenX(RequesterLayoutDebug.Widget.OWNER_BUTTON, 108),
                    screenY(RequesterLayoutDebug.Widget.OWNER_BUTTON, 4), claimWidth, BUTTON_H)) {
                if (state != null && state.canClaim()) RequesterNetwork.sendClaimOwner(menu);
                return true;
            }
            if (inside(mx, my, screenX(RequesterLayoutDebug.Widget.TARGET_BUTTON, 8),
                    screenY(RequesterLayoutDebug.Widget.TARGET_BUTTON, 45), MAX_BUTTON_W, BUTTON_H)) {
                if (canPick()) { setFocused(null); RequesterClient.beginShopSelection(this); }
                return true;
            }
            if (!canEdit()) return true;
            Component unit = Component.translatable(intervalUnit.key);
            if (inside(mx, my, screenX(RequesterLayoutDebug.Widget.INTERVAL_UNIT, 104),
                    screenY(RequesterLayoutDebug.Widget.INTERVAL_UNIT, 121), buttonWidth(unit, 20, 64), BUTTON_H)) {
                saveDraft();
                cycleUnit();
                return true;
            }
            if (inside(mx, my, screenX(RequesterLayoutDebug.Widget.ACTION_BAR_NOTIFICATION, 8),
                    screenY(RequesterLayoutDebug.Widget.ACTION_BAR_NOTIFICATION, 139), 160, 12)) {
                sendSettings(!menu.actionBar(), menu.chat(), menu.ownerOnlyOpen());
                return true;
            }
            if (inside(mx, my, screenX(RequesterLayoutDebug.Widget.CHAT_NOTIFICATION, 8),
                    screenY(RequesterLayoutDebug.Widget.CHAT_NOTIFICATION, 152), 160, 12)) {
                sendSettings(menu.actionBar(), !menu.chat(), menu.ownerOnlyOpen());
                return true;
            }
            if (inside(mx, my, screenX(RequesterLayoutDebug.Widget.OWNER_ONLY_OPEN, 8),
                    screenY(RequesterLayoutDebug.Widget.OWNER_ONLY_OPEN, 165), 160, 12)) {
                sendSettings(menu.actionBar(), menu.chat(), !menu.ownerOnlyOpen());
                return true;
            }
            if (intervalInput != null && intervalInput.mouseClicked(mx, my, button)) setFocused(intervalInput);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_F8) {
            if (!RequesterLayoutDebug.isConfiguredEnabled()) {
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
            RequesterLayoutDebug.toggle();
            RequesterLayoutDebug.ensureSelected(tab);
            return true;
        }
        if (RequesterLayoutDebug.isEnabled()) {
            if (keyCode == GLFW.GLFW_KEY_TAB) {
                RequesterLayoutDebug.selectNext(tab, hasShiftDown());
                return true;
            }
            int dx = 0, dy = 0;
            if (keyCode == GLFW.GLFW_KEY_LEFT) dx = -1;
            if (keyCode == GLFW.GLFW_KEY_RIGHT) dx = 1;
            if (keyCode == GLFW.GLFW_KEY_UP) dy = -1;
            if (keyCode == GLFW.GLFW_KEY_DOWN) dy = 1;
            if (dx != 0 || dy != 0) {
                int step = hasAltDown() ? 1 : 5;
                RequesterLayoutDebug.moveSelected(tab, dx * step, dy * step);
                syncInputPosition();
                return true;
            }
        }
        if (tab == 1 && canEdit() && intervalInput != null && intervalInput.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                setFocused(null);
                saveDraft();
                return true;
            }
            if (intervalInput.keyPressed(keyCode, scanCode, modifiers)) return true;
        }
        if (tab == 1 && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_SPACE)) {
            for (Button button : tabButtons) {
                if (button.isFocused()) return button.keyPressed(keyCode, scanCode, modifiers);
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean charTyped(char codePoint, int modifiers) {
        if (tab == 1 && canEdit() && intervalInput != null && intervalInput.isFocused()) {
            return intervalInput.charTyped(codePoint, modifiers);
        }
        return super.charTyped(codePoint, modifiers);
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

    @Override protected void renderTooltip(GuiGraphics g, int mx, int my) {
        // Do not allow EMI or vanilla tooltip callbacks to leak into the
        // settings page after its item panel has been hidden.
        if (tab == 1) return;
        super.renderTooltip(g, mx, my);
    }

    @Override public void onClose() {
        if (!suspendedForPicker) saveDraft();
        super.onClose();
    }

    @Override public void removed() {
        RequesterEmiCompat.setSettingsScreen(false);
        super.removed();
    }

    private void drawText(GuiGraphics g, Component text, int x, int y, int color) {
        g.drawString(font, text, leftPos + x, topPos + y, color, true);
    }
    private void drawText(GuiGraphics g, String text, int x, int y, int color) {
        drawText(g, Component.literal(text), x, y, color);
    }

    private String clipText(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) return text;
        String ellipsis = "\u2026";
        int budget = maxWidth - font.width(ellipsis);
        return budget > 0 ? font.plainSubstrByWidth(text, budget) + ellipsis : "";
    }

    private void drawCentered(GuiGraphics g, String text, int x, int y, int color, int maxWidth) {
        String value = clipText(text, Math.max(1, maxWidth));
        g.drawString(font, value, leftPos + x - font.width(value) / 2, topPos + y, color, true);
    }
    private int buttonWidth(Component label, int min, int max) { return Mth.clamp(font.width(label) + 12, min, max); }
    private String trim(String value, int max) { return value.length() <= max ? value : value.substring(0, Math.max(0, max - 3)) + "..."; }
    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
    private static void flushAll(GuiGraphics g) {
        g.flush(); Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
    }

    private void renderDebugOverlay(GuiGraphics g) {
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
            x = screenX(widget, switch (widget) {
                case OWNER_AVATAR -> 32;
                case OWNER_INFO -> 56;
                case OWNER_BUTTON -> 108;
                default -> 8;
            });
            y = screenY(widget, switch (widget) {
                case SETTINGS_TITLE -> 6;
                case OWNER_AVATAR -> 4;
                case OWNER_INFO -> 7;
                case OWNER_BUTTON -> 4;
                case SEARCH_INPUT -> 30;
                case TARGET_BUTTON -> 45;
                case SELECTED_INFO -> 63;
                case INTERVAL_LABEL -> 109;
                case INTERVAL_INPUT -> 123;
                case INTERVAL_UNIT -> 121;
                case ACTION_BAR_NOTIFICATION -> 139;
                case CHAT_NOTIFICATION -> 152;
                case OWNER_ONLY_OPEN -> 165;
                default -> 0;
            });
            width = switch (widget) {
                case SETTINGS_TITLE, INTERVAL_LABEL -> 120;
                case OWNER_AVATAR -> 20;
                case OWNER_INFO -> 120;
                case OWNER_BUTTON -> 60;
                case SEARCH_INPUT, TARGET_BUTTON -> 160;
                case SELECTED_INFO -> 160;
                case INTERVAL_INPUT -> 96;
                case INTERVAL_UNIT -> 64;
                case ACTION_BAR_NOTIFICATION, CHAT_NOTIFICATION, OWNER_ONLY_OPEN -> 160;
                default -> 20;
            };
            height = switch (widget) {
                case SETTINGS_TITLE, INTERVAL_LABEL -> font.lineHeight;
                case OWNER_AVATAR -> 20;
                case OWNER_INFO -> 24;
                case OWNER_BUTTON, INTERVAL_UNIT, TARGET_BUTTON -> 16;
                case SELECTED_INFO -> 42;
                default -> 14;
            };
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 900);
        RequesterLayoutDebug.renderOverlay(g, font, x, y, width, height);
        flushAll(g);
        g.pose().popPose();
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
