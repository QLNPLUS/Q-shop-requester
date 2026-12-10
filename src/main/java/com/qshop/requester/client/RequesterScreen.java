package com.qshop.requester.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.qshop.api.CurrencyMath;
import com.qshop.client.ShopTextures;
import com.qshop.requester.RequesterMenu;
import com.qshop.requester.RequesterMod;
import com.qshop.requester.RequesterNetwork;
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
import net.minecraft.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;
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
    private static final int PICKER_WIDTH = 160;
    private static final int PICKER_HEIGHT = 94;
    private static final int PICKER_TEXT_WIDTH = 131;
    private static final int SHOP_ROWS = 4;
    private static final int ROW_OFFSET = 18;
    private static final int ROW_HEIGHT = 18;
    private static final int PAGER_GAP = 2;
    private static final int PAGER_HEIGHT = 18;
    private static final int ARROW_WIDTH = 22;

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
    private boolean dropdown;
    private int targetPage;
    private IntervalUnit intervalUnit = IntervalUnit.SECONDS;
    private List<RequesterNetwork.ShopInfo> shops = List.of();
    private List<RequesterNetwork.TargetInfo> targets = List.of();
    private LayeredEditBox searchInput;
    private LayeredEditBox intervalInput;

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
        String query = searchInput == null ? "" : searchInput.getValue();
        String interval = intervalInput == null
                ? Long.toString(intervalUnit.fromTicks(menu.intervalTicks())) : intervalInput.getValue();
        imageHeight = pageHeight();
        super.init();
        // Keep the page origin and tab strip stable even though the inventory and settings skins differ in height.
        topPos = (height - SETTINGS_PAGE_HEIGHT) / 2;
        RequesterEmiCompat.setSettingsScreen(tab == 1);
        RequesterLayoutDebug.beginScreen();
        shops = RequesterClient.shops();
        targets = RequesterClient.targets();
        for (int page = 0; page < tabButtons.length; page++) {
            int next = page;
            Bounds area = tabBounds(page);
            // Register for vanilla focus/narration; the native QShop artwork is drawn once in renderNavigation.
            tabButtons[page] = addWidget(Button.builder(tabLabel(page), button -> setTab(next))
                    .bounds(area.x(), area.y(), area.w(), area.h()).build());
        }
        searchInput = new LayeredEditBox(font, leftPos + 10, topPos + 21, 156, 12,
                Component.translatable("qshop_requester.target.search"));
        searchInput.setMaxLength(128);
        searchInput.setBordered(false);
        searchInput.setTextColor(WHITE);
        searchInput.setTextColorUneditable(WHITE);
        searchInput.setValue(query);
        searchInput.setResponder(ignored -> refreshSearchDropdown());
        searchInput.setVisible(tab == 1);
        addRenderableWidget(searchInput);
        intervalInput = new LayeredEditBox(font, leftPos + 10, topPos + 124, 92, 12,
                Component.translatable("qshop_requester.setting.interval_input"));
        intervalInput.setMaxLength(9);
        intervalInput.setFilter(value -> value.matches("\\d*"));
        intervalInput.setBordered(false);
        intervalInput.setTextColor(WHITE);
        intervalInput.setTextColorUneditable(WHITE);
        intervalInput.setValue(interval);
        intervalInput.setVisible(tab == 1 && !dropdown);
        addRenderableWidget(intervalInput);
        setTargetPage(targetPage, filteredShops().size());
    }

    public void refreshIntervalInput() {
        if (intervalInput != null) intervalInput.setValue(Long.toString(intervalUnit.fromTicks(menu.intervalTicks())));
    }

    public void refreshTargets(List<RequesterNetwork.ShopInfo> refreshedShops,
                               List<RequesterNetwork.TargetInfo> refreshedTargets) {
        shops = refreshedShops == null ? List.of() : List.copyOf(refreshedShops);
        targets = refreshedTargets == null ? List.of() : List.copyOf(refreshedTargets);
        setTargetPage(targetPage, filteredShops().size());
    }

    public void refreshTargets(List<RequesterNetwork.TargetInfo> refreshed) {
        targets = refreshed == null ? List.of() : List.copyOf(refreshed);
        setTargetPage(targetPage, filteredShops().size());
    }

    private void refreshSearchDropdown() {
        targetPage = 0;
        dropdown = tab == 1 && searchInput != null && !filteredShops().isEmpty();
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        // The texture controls the two 4x3 container layout; do not cover its
        // middle area in code. Only draw it on the items tab so it never peeks
        // behind the opaque settings background.
        if (tab == 0) {
            RequesterTextures.background(g, leftPos, topPos);
        }
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        g.fill(0, 0, this.width, this.height, 0x66000000);
        renderBg(g, partial, mx, my);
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

        if (tab == 1 && searchInput != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            searchInput.renderManual(g, mx, my, partial);
            g.flush();
            g.pose().popPose();
        }
        if (tab == 1 && !dropdown && intervalInput != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            intervalInput.renderManual(g, mx, my, partial);
            g.flush();
            g.pose().popPose();
        }
        if (tab == 1 && dropdown) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 600);
            renderDropdown(g, mx, my);
            flushAll(g);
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
            ShopTextures.editTab(g, area.x(), area.y(), area.w(), area.h(), selected, area.contains(mx, my));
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
                inside(mx, my, claimX, claimY, claimWidth, BUTTON_H), true);
        drawCentered(g, claimLabel.getString(),
                layoutX(RequesterLayoutDebug.Widget.OWNER_BUTTON, 108 + claimWidth / 2),
                layoutY(RequesterLayoutDebug.Widget.OWNER_BUTTON, 8), WHITE, claimWidth - 8);

        int searchX = layoutX(RequesterLayoutDebug.Widget.SEARCH_INPUT, 8);
        int searchY = layoutY(RequesterLayoutDebug.Widget.SEARCH_INPUT, 30);
        RequesterTextures.input(g, leftPos + searchX, topPos + searchY, 160, 14,
                searchInput != null && searchInput.isFocused());
        // The picker takes over this part of the settings panel. Do not draw or focus hidden controls.
        if (dropdown) return;
        int bx = screenX(RequesterLayoutDebug.Widget.TARGET_BUTTON, 8);
        int by = screenY(RequesterLayoutDebug.Widget.TARGET_BUTTON, 45);
        RequesterTextures.button(g, bx, by, MAX_BUTTON_W, BUTTON_H,
                inside(mx, my, bx, by, MAX_BUTTON_W, BUTTON_H), !filteredShops().isEmpty());
        drawCentered(g, selectedLabel(),
                layoutX(RequesterLayoutDebug.Widget.TARGET_BUTTON, 8 + MAX_BUTTON_W / 2),
                layoutY(RequesterLayoutDebug.Widget.TARGET_BUTTON, 49), WHITE, 148);

        RequesterNetwork.TargetInfo selected = selectedTarget();
        if (selected == null) {
            drawText(g, Component.translatable("qshop_requester.target.none"),
                    layoutX(RequesterLayoutDebug.Widget.SELECTED_INFO, 30),
                    layoutY(RequesterLayoutDebug.Widget.SELECTED_INFO, 67), WHITE);
        } else {
            int infoX = screenX(RequesterLayoutDebug.Widget.SELECTED_INFO, 8);
            int infoY = screenY(RequesterLayoutDebug.Widget.SELECTED_INFO, 63);
            g.renderItem(selected.display, infoX, infoY);
            drawScrollingText(g, selected.label, infoX + 22, infoY + 3, 138);
            List<String> details = targetDetails(selected);
            for (int i = 0; i < details.size() && i < 2; i++) {
                drawScrollingText(g, details.get(i), infoX + 22, infoY + 14 + i * 11, 138);
            }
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
                inside(mx, my, unitX, unitY, unitW, BUTTON_H), true);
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
            if (info != null) skin = info.getSkin().texture();
        }
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, skin);
        g.blit(skin, x, y, 20, 20, 8, 8, 8, 8, 64, 64);
        g.blit(skin, x, y, 20, 20, 40, 8, 8, 8, 64, 64);
    }

    private Bounds pickerBounds() {
        return new Bounds(screenX(RequesterLayoutDebug.Widget.TARGET_BUTTON, 8),
                screenY(RequesterLayoutDebug.Widget.TARGET_BUTTON, 46), PICKER_WIDTH, PICKER_HEIGHT);
    }

    private Bounds shopRow(Bounds picker, int row) {
        return new Bounds(picker.x() + 2, picker.y() + ROW_OFFSET + row * ROW_HEIGHT,
                picker.w() - 4, ROW_HEIGHT);
    }

    private Bounds pagerBounds(Bounds picker) {
        return new Bounds(picker.x() + 4, picker.y() + picker.h() + PAGER_GAP, picker.w() - 8, PAGER_HEIGHT);
    }

    private Bounds pageArrow(Bounds pager, boolean next) {
        return new Bounds(next ? pager.x() + pager.w() - ARROW_WIDTH : pager.x(),
                pager.y(), ARROW_WIDTH, pager.h());
    }

    private static int lastTargetPage(int shops) {
        return shops == 0 ? 0 : (shops - 1) / SHOP_ROWS;
    }

    private void setTargetPage(int requested, int shops) {
        targetPage = Mth.clamp(requested, 0, lastTargetPage(shops));
        if (shops == 0) dropdown = false;
    }

    private void openTargetDropdown() {
        int count = filteredShops().size();
        setTargetPage(targetPage, count);
        dropdown = count > 0;
    }

    private void renderDropdown(GuiGraphics g, int mx, int my) {
        Bounds picker = pickerBounds();
        List<RequesterNetwork.ShopInfo> visibleShops = filteredShops();
        if (visibleShops.isEmpty()) return;
        setTargetPage(targetPage, visibleShops.size());
        int last = lastTargetPage(visibleShops.size());
        int panelHeight = picker.h() + (last > 0 ? PAGER_GAP + PAGER_HEIGHT + 4 : 0);
        ShopTextures.menuPanel(g, picker.x(), picker.y(), picker.w(), panelHeight);
        g.drawString(font, Component.translatable("qshop_requester.target.dropdown"),
                picker.x() + 7, picker.y() + 5, 0xFF242424, false);
        ShopTextures.divider(g, picker.x() + 4, picker.y() + ROW_OFFSET - 2, picker.w() - 8);
        int start = targetPage * SHOP_ROWS;
        for (int i = 0; i < Math.min(SHOP_ROWS, visibleShops.size() - start); i++) {
            RequesterNetwork.ShopInfo shop = visibleShops.get(start + i);
            Bounds row = shopRow(picker, i);
            if (row.contains(mx, my)) {
                ShopTextures.editTab(g, row.x() + 2, row.y() + 1, row.w() - 4, row.h() - 2, false, true);
            }
            g.renderItem(shop.icon, picker.x() + 5, row.y() + 1);
            g.drawString(font, clipText(shop.shopName, PICKER_TEXT_WIDTH),
                    picker.x() + 23, row.y() + 5, 0xFF242424, false);
        }
        if (last > 0) {
            Bounds pager = pagerBounds(picker);
            ShopTextures.divider(g, pager.x(), pager.y() - PAGER_GAP, pager.w());
            Component label = Component.translatable("qshop_requester.target.page", targetPage + 1, last + 1);
            g.drawString(font, label, pager.x() + (pager.w() - font.width(label)) / 2,
                    pager.y() + 5, 0xFF242424, false);
            drawPageArrow(g, mx, my, pageArrow(pager, false), false, targetPage > 0);
            drawPageArrow(g, mx, my, pageArrow(pager, true), true, targetPage < last);
        }
    }

    private void drawPageArrow(GuiGraphics g, int mx, int my, Bounds area, boolean next, boolean enabled) {
        ShopTextures.button(g, area.x(), area.y(), area.w(), area.h(), area.contains(mx, my), enabled);
        int cx = area.x() + area.w() / 2;
        int cy = area.y() + area.h() / 2;
        int color = enabled ? 0xFF242424 : 0xFF999999;
        for (int d = -3; d <= 3; d++) {
            int px = cx + (next ? 2 - Math.abs(d) : Math.abs(d) - 2);
            g.fill(px, cy + d, px + 1, cy + d + 1, color);
        }
    }

    private void renderNavigationTooltip(GuiGraphics g, int mx, int my) {
        Component tooltip = null;
        if (tab == 1 && dropdown) {
            Bounds picker = pickerBounds();
            List<RequesterNetwork.ShopInfo> visible = filteredShops();
            int start = targetPage * SHOP_ROWS;
            for (int row = 0; row < Math.min(SHOP_ROWS, visible.size() - start); row++) {
                String name = visible.get(start + row).shopName;
                if (font.width(name) > PICKER_TEXT_WIDTH && shopRow(picker, row).contains(mx, my)) {
                    tooltip = Component.literal(name);
                    break;
                }
            }
            if (tooltip == null && lastTargetPage(visible.size()) > 0) {
                Bounds pager = pagerBounds(picker);
                if (pageArrow(pager, false).contains(mx, my)) {
                    tooltip = Component.translatable("qshop_requester.target.previous_page");
                } else if (pageArrow(pager, true).contains(mx, my)) {
                    tooltip = Component.translatable("qshop_requester.target.next_page");
                }
            }
        }
        if (tooltip == null) {
            for (int page = 0; page < tabButtons.length; page++) {
                if (tabBounds(page).contains(mx, my)) {
                    tooltip = tabLabel(page);
                    break;
                }
            }
        }
        if (tooltip != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 700);
            g.renderTooltip(font, font.split(tooltip, Math.min(220, Math.max(64, width - 36))), mx, my);
            flushAll(g);
            g.pose().popPose();
        }
    }

    private String targetText(RequesterNetwork.TargetInfo target) {
        String prefix = target.shopName + " / " + target.label;
        return prefix + " | " + String.join(" | ", targetDetails(target));
    }

    private List<String> targetDetails(RequesterNetwork.TargetInfo target) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        String payText = joinParts(stacksLabel(target.give), target.payCurrencySummary);
        String rewText = joinParts(stacksLabel(target.receive), target.rewardCurrencySummary);
        if (target.type == com.qshop.shop.ShopEntryType.COMMAND) {
            rewText = joinParts(rewText, Component.translatable("qshop_requester.entry.command").getString());
        }
        if (!payText.isEmpty()) {
            lines.add(Component.translatable("qshop_requester.need").getString() + payText);
        }
        if (!rewText.isEmpty()) {
            lines.add(Component.translatable("qshop_requester.receive").getString() + rewText);
        }
        if (lines.isEmpty()) {
            lines.add(formatPrice(target));
        }
        return lines;
    }

    private static String joinParts(String a, String b) {
        boolean hasA = a != null && !a.isBlank();
        boolean hasB = b != null && !b.isBlank();
        if (hasA && hasB) return a + " + " + b;
        return hasA ? a : (hasB ? b : "");
    }

    private String stacksLabel(List<ItemStack> stacks) {
        StringBuilder result = new StringBuilder();
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) continue;
            if (result.length() > 0) result.append(" + ");
            result.append(stack.getCount()).append("x ").append(stack.getHoverName().getString());
        }
        return result.toString();
    }

    private void drawScrollingText(GuiGraphics g, String text, int x, int y, int width) {
        int textWidth = font.width(text);
        if (textWidth <= width) {
            g.drawString(font, Component.literal(text), x, y, WHITE, true);
            return;
        }
        long cycle = Math.max(2600L, (long) (textWidth - width) * 75L + 1800L);
        long phase = Util.getMillis() % cycle;
        int offset = phase < 700L ? 0 : (int) Math.min(textWidth - width, phase - 700L);
        g.flush();
        g.enableScissor(x, y - 1, x + width, y + font.lineHeight + 1);
        g.drawString(font, Component.literal(text), x - offset, y, WHITE, true);
        if (offset > 0) {
            g.drawString(font, Component.literal(text), x - offset + textWidth + 18,
                    y, WHITE, true);
        }
        g.flush();
        g.disableScissor();
    }

    private void drawNotification(GuiGraphics g, int mx, int my,
                                  RequesterLayoutDebug.Widget widget, int x, int y,
                                  Component label, boolean checked) {
        int sx = screenX(widget, x), sy = screenY(widget, y);
        RequesterTextures.checkbox(g, sx, sy, checked, inside(mx, my, sx, sy, 160, 12));
        drawText(g, label, layoutX(widget, x + 16), layoutY(widget, y + 2), WHITE);
    }

    private RequesterNetwork.TargetInfo selectedTarget() {
        for (RequesterNetwork.TargetInfo target : targets) {
            if (target.shopUuid.equals(menu.shopUuid()) && target.tabUuid.equals(menu.tabUuid())
                    && target.entryUuid.equals(menu.entryUuid())) return target;
        }
        return null;
    }

    private List<RequesterNetwork.TargetInfo> filteredTargets() {
        if (searchInput == null || searchInput.getValue().isBlank()) return targets;
        String query = searchInput.getValue().trim().toLowerCase(Locale.ROOT);
        return targets.stream().filter(target -> {
            String text = target.shopName + " " + target.shopId + " " + target.tabName + " "
                    + target.label + " " + targetText(target) + " "
                    + stacksLabel(target.give) + " " + stacksLabel(target.receive);
            return text.toLowerCase(Locale.ROOT).contains(query);
        }).toList();
    }

    private List<RequesterNetwork.ShopInfo> filteredShops() {
        if (searchInput == null || searchInput.getValue().isBlank()) return shops;
        String query = searchInput.getValue().trim().toLowerCase(Locale.ROOT);
        return shops.stream().filter(shop -> (shop.shopName + " " + shop.shopId)
                .toLowerCase(Locale.ROOT).contains(query)).toList();
    }

    private String selectedLabel() {
        RequesterNetwork.TargetInfo selected = selectedTarget();
        return selected == null ? Component.translatable("qshop_requester.target.choose").getString()
                : selected.shopName + " / " + selected.label;
    }

    private String formatPrice(RequesterNetwork.TargetInfo target) {
        String price = CurrencyMath.formatNumber(target.price);
        return price + (target.currency.isBlank() ? "" : " " + target.currency);
    }

    private void chooseTarget(int index) {
        List<RequesterNetwork.TargetInfo> visibleTargets = filteredTargets();
        if (index < 0 || index >= visibleTargets.size()) return;
        RequesterNetwork.TargetInfo target = visibleTargets.get(index);
        menu.setSettings(menu.intervalTicks(), menu.actionBar(), menu.chat(), menu.enabled(),
                menu.ownerOnlyOpen(), target.shopUuid, target.tabUuid, target.entryUuid);
        sendSettings();
    }

    private void chooseShop(int index) {
        List<RequesterNetwork.ShopInfo> visibleShops = filteredShops();
        if (index < 0 || index >= visibleShops.size()) return;
        RequesterNetwork.ShopInfo shop = visibleShops.get(index);
        RequesterClient.beginShopSelection(this, shop.shopId, shop.shopUuid);
    }

    public void selectTargetFromShop(String shopUuid, String tabUuid, String entryUuid) {
        menu.setSettings(menu.intervalTicks(), menu.actionBar(), menu.chat(), menu.enabled(),
                menu.ownerOnlyOpen(), shopUuid, tabUuid, entryUuid);
        sendSettings();
    }

    private void sendSettings() {
        int interval = menu.intervalTicks();
        if (intervalInput != null && !intervalInput.getValue().isBlank()) {
            try { interval = (int) Math.min(Integer.MAX_VALUE, intervalUnit.toTicks(Long.parseLong(intervalInput.getValue()))); }
            catch (NumberFormatException ignored) { }
        }
        menu.setSettings(interval, menu.actionBar(), menu.chat(), menu.enabled(),
                menu.ownerOnlyOpen(), menu.shopUuid(), menu.tabUuid(), menu.entryUuid());
        RequesterNetwork.sendSettings(menu.pos(), interval, menu.actionBar(), menu.chat(), menu.enabled(),
                menu.ownerOnlyOpen(), menu.shopUuid(), menu.tabUuid(), menu.entryUuid());
    }

    private void syncInputPosition() {
        if (searchInput != null) {
            searchInput.setX(screenX(RequesterLayoutDebug.Widget.SEARCH_INPUT, 10));
            searchInput.setY(screenY(RequesterLayoutDebug.Widget.SEARCH_INPUT, 32));
        }
        if (intervalInput != null) {
            intervalInput.setVisible(tab == 1 && !dropdown);
            intervalInput.setX(screenX(RequesterLayoutDebug.Widget.INTERVAL_INPUT, 10));
            intervalInput.setY(screenY(RequesterLayoutDebug.Widget.INTERVAL_INPUT, 124));
        }
    }

    private void setTab(int next) {
        if (next == tab) return;
        if (tab == 1) sendSettings();
        tab = next;
        imageHeight = pageHeight();
        RequesterEmiCompat.setSettingsScreen(next == 1);
        if (searchInput != null) {
            searchInput.setVisible(next == 1);
            if (next == 0) searchInput.setFocused(false);
        }
        if (intervalInput != null) {
            intervalInput.setVisible(next == 1 && !dropdown);
            if (next == 0) intervalInput.setFocused(false);
        }
        RequesterLayoutDebug.ensureSelected(next);
    }

    private int pageHeight() {
        return tab == 0 ? ITEMS_PAGE_HEIGHT : SETTINGS_PAGE_HEIGHT;
    }

    private void cycleUnit() {
        intervalUnit = intervalUnit.next();
        refreshIntervalInput();
        sendSettings();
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
            if (dropdown) {
                if (handleSearchClick(mx, my, button)) return true;
                Bounds picker = pickerBounds();
                List<RequesterNetwork.ShopInfo> visibleShops = filteredShops();
                setTargetPage(targetPage, visibleShops.size());
                int last = lastTargetPage(visibleShops.size());
                Bounds pager = pagerBounds(picker);
                if (last > 0 && pager.contains(mx, my)) {
                    if (pageArrow(pager, false).contains(mx, my)) setTargetPage(targetPage - 1, visibleShops.size());
                    if (pageArrow(pager, true).contains(mx, my)) setTargetPage(targetPage + 1, visibleShops.size());
                    return true;
                }
                int start = targetPage * SHOP_ROWS;
                for (int i = 0; i < Math.min(SHOP_ROWS, visibleShops.size() - start); i++) {
                    if (shopRow(picker, i).contains(mx, my)) {
                        chooseShop(start + i);
                        dropdown = false;
                        return true;
                    }
                }
                dropdown = false;
                return true;
            }
            Component claimLabel = Component.translatable("qshop_requester.owner.claim");
            int claimWidth = buttonWidth(claimLabel, 20, 60);
            int claimX = screenX(RequesterLayoutDebug.Widget.OWNER_BUTTON, 108);
            int claimY = screenY(RequesterLayoutDebug.Widget.OWNER_BUTTON, 4);
            if (inside(mx, my, claimX, claimY, claimWidth, BUTTON_H)) {
                setFocused(null);
                if (searchInput != null) searchInput.setFocused(false);
                if (intervalInput != null) intervalInput.setFocused(false);
                RequesterNetwork.sendClaimOwner(menu.pos());
                return true;
            }
            int targetX = screenX(RequesterLayoutDebug.Widget.TARGET_BUTTON, 8);
            int targetY = screenY(RequesterLayoutDebug.Widget.TARGET_BUTTON, 45);
            if (inside(mx, my, targetX, targetY, MAX_BUTTON_W, BUTTON_H)) {
                setFocused(null);
                if (searchInput != null) searchInput.setFocused(false);
                if (intervalInput != null) intervalInput.setFocused(false);
                openTargetDropdown();
                return true;
            }
            Component unit = Component.translatable(intervalUnit.key);
            int unitW = buttonWidth(unit, 20, 64);
            int unitX = screenX(RequesterLayoutDebug.Widget.INTERVAL_UNIT, 104);
            int unitY = screenY(RequesterLayoutDebug.Widget.INTERVAL_UNIT, 121);
            if (inside(mx, my, unitX, unitY, unitW, BUTTON_H)) { cycleUnit(); return true; }
            if (inside(mx, my, screenX(RequesterLayoutDebug.Widget.ACTION_BAR_NOTIFICATION, 8),
                    screenY(RequesterLayoutDebug.Widget.ACTION_BAR_NOTIFICATION, 139), 160, 12)) {
                menu.setSettings(menu.intervalTicks(), !menu.actionBar(), menu.chat(), menu.enabled(),
                        menu.ownerOnlyOpen(), menu.shopUuid(), menu.tabUuid(), menu.entryUuid());
                sendSettings(); return true;
            }
            if (inside(mx, my, screenX(RequesterLayoutDebug.Widget.CHAT_NOTIFICATION, 8),
                    screenY(RequesterLayoutDebug.Widget.CHAT_NOTIFICATION, 152), 160, 12)) {
                menu.setSettings(menu.intervalTicks(), menu.actionBar(), !menu.chat(), menu.enabled(),
                        menu.ownerOnlyOpen(), menu.shopUuid(), menu.tabUuid(), menu.entryUuid());
                sendSettings(); return true;
            }
            if (inside(mx, my, screenX(RequesterLayoutDebug.Widget.OWNER_ONLY_OPEN, 8),
                    screenY(RequesterLayoutDebug.Widget.OWNER_ONLY_OPEN, 165), 160, 12)) {
                menu.setSettings(menu.intervalTicks(), menu.actionBar(), menu.chat(), menu.enabled(),
                        !menu.ownerOnlyOpen(), menu.shopUuid(), menu.tabUuid(), menu.entryUuid());
                sendSettings(); return true;
            }
            if (handleSearchClick(mx, my, button)) return true;
            if (intervalInput != null && intervalInput.mouseClicked(mx, my, button)) {
                if (searchInput != null) searchInput.setFocused(false);
                setFocused(intervalInput);
                return true;
            }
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
        if (tab == 1 && dropdown && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            dropdown = false;
            return true;
        }
        if (tab == 1 && dropdown && (keyCode == GLFW.GLFW_KEY_PAGE_UP || keyCode == GLFW.GLFW_KEY_PAGE_DOWN)) {
            setTargetPage(targetPage + (keyCode == GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1), filteredShops().size());
            return true;
        }
        if (tab == 1 && searchInput != null && searchInput.isFocused()
                && searchInput.keyPressed(keyCode, scanCode, modifiers)) return true;
        if (tab == 1 && !dropdown && intervalInput != null && intervalInput.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                setFocused(null);
                intervalInput.setFocused(false);
                sendSettings();
                return true;
            }
            if (intervalInput.keyPressed(keyCode, scanCode, modifiers)) return true;
        }
        if (tab == 1 && dropdown && keyCode != GLFW.GLFW_KEY_TAB) {
            // Only the picker, search and deliberately focused tabs can act while the picker is open.
            for (Button tabButton : tabButtons) {
                if (tabButton.isFocused()) tabButton.keyPressed(keyCode, scanCode, modifiers);
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean charTyped(char codePoint, int modifiers) {
        if (tab == 1 && searchInput != null && searchInput.isFocused()
                && searchInput.charTyped(codePoint, modifiers)) return true;
        if (tab == 1 && !dropdown && intervalInput != null && intervalInput.isFocused()
                && intervalInput.charTyped(codePoint, modifiers)) return true;
        return super.charTyped(codePoint, modifiers);
    }

    @Override public boolean mouseScrolled(double mx, double my, double deltaX, double deltaY) {
        if (tab == 1 && dropdown && deltaY != 0) {
            Bounds picker = pickerBounds();
            if (picker.contains(mx, my) || pagerBounds(picker).contains(mx, my)) {
                setTargetPage(targetPage + (deltaY < 0 ? 1 : -1), filteredShops().size());
                return true;
            }
        }
        if (tab == 1) return true;
        return super.mouseScrolled(mx, my, deltaX, deltaY);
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

    @Override public void removed() {
        RequesterEmiCompat.setSettingsScreen(false);
        sendSettings();
        super.removed();
    }

    private void drawText(GuiGraphics g, Component text, int x, int y, int color) {
        g.drawString(font, text, leftPos + x, topPos + y, color, true);
    }
    private void drawText(GuiGraphics g, String text, int x, int y, int color) {
        drawText(g, Component.literal(text), x, y, color);
    }

    private boolean handleSearchClick(double mx, double my, int button) {
        int searchX = screenX(RequesterLayoutDebug.Widget.SEARCH_INPUT, 8);
        int searchY = screenY(RequesterLayoutDebug.Widget.SEARCH_INPUT, 30);
        if (searchInput != null && inside(mx, my, searchX, searchY, 160, 14)
                && searchInput.mouseClicked(mx, my, button)) {
            if (intervalInput != null) intervalInput.setFocused(false);
            setFocused(searchInput);
            openTargetDropdown();
            return true;
        }
        return false;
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
                case OWNER_INFO -> 48;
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
                case OWNER_INFO -> font.lineHeight * 2;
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
