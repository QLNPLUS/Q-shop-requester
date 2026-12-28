package com.qshop.requester.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.qshop.requester.RequesterMenu;
import com.qshop.requester.RequesterInterval.Unit;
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
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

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

    private RequesterFormPlan form;
    private int formW=-1, formH=-1;
    private double formScale=-1;
    private int tab;
    private final Button[] tabButtons = new Button[2];
    private Unit intervalUnit = Unit.SECONDS;
    private Integer submittedInterval;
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
            manualRender = true;
            try { render(g, mx, my, partial); }
            finally { manualRender = false; }
        }
        @Override public void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            if (!manualRender) return;
            // Borderless EditBox starts at getY(). Use its native 8 px text row and move
            // the entire text/caret/selection render together, leaving our own frame and hitbox fixed.
            g.pose().pushPose();
            try {
                g.pose().translate(0, (getHeight() - 8) / 2, 0);
                super.renderWidget(g, mx, my, partial);
            } finally {
                g.pose().popPose();
            }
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
                ? intervalUnit.format(intervalForControls()) : intervalInput.getValue();
        imageHeight = pageHeight();
        super.init();
        // Keep the page origin and tab strip stable even though the inventory and settings skins differ in height.
        topPos = (height - SETTINGS_PAGE_HEIGHT) / 2;
        refreshPresentation();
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
        menu.setSettings(next.interval(), next.actionBar(), next.chat(), next.enabled(), next.ownerOnly(), "", "", "");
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

    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        // The texture controls the two 4x3 container layout; do not cover its
        // middle area in code. Only draw it on the items tab so it never peeks
        // behind the opaque settings background.
        if (tab == 0) {
            if (!RequesterTheme.items(g,leftPos,topPos,menu.slots)) RequesterTextures.background(g, leftPos, topPos);
        }
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        if (tab != 0) return;
        if (form != null) {
            int ink=RequesterPresentation.color("text",WHITE);
            RequesterPresentation.text(g,Component.translatable("qshop_requester.purchase"),layoutX(RequesterLayoutDebug.Widget.ITEM_PURCHASE_TITLE,8),layoutY(RequesterLayoutDebug.Widget.ITEM_PURCHASE_TITLE,3),72,13,"heading",false,ink);
            RequesterPresentation.text(g,Component.translatable("qshop_requester.supply"),layoutX(RequesterLayoutDebug.Widget.ITEM_SUPPLY_TITLE,98),layoutY(RequesterLayoutDebug.Widget.ITEM_SUPPLY_TITLE,3),72,13,"heading",false,ink);
            RequesterPresentation.text(g,Component.translatable("container.inventory"),layoutX(RequesterLayoutDebug.Widget.ITEM_INVENTORY,8),layoutY(RequesterLayoutDebug.Widget.ITEM_INVENTORY,70),160,13,"heading",false,ink);
            return;
        }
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

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        if (!RequesterPresentation.draw(g,"backdrop",0,0,width,height,0)) g.fill(0, 0, width, height, 0x66000000);
        renderBg(g, partial, mx, my);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        syncInputPosition();
        if (tab == 0) {
            super.render(g, mx, my, partial);
            flushAll(g);
        } else {
            renderBackground(g, mx, my, partial);
            g.flush();
        }

        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        if (tab == 1) {
            // The opaque settings page hides the unrendered container grid.
            if (!RequesterTheme.settings(g,leftPos,topPos,form)) RequesterTextures.ownerBackground(g, leftPos, topPos, imageHeight);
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
            if(RequesterPresentation.draw(g,"tab",area.x(),area.y(),area.w(),area.h(),
                    RequesterPresentation.state(area.contains(mx,my),selected,true,button.isFocused()))){
                RequesterPresentation.text(g,button.getMessage(),area.x()+2,area.y(),area.w()-4,area.h(),"body",true,RequesterPresentation.color("text",WHITE));
                continue;
            }
            RequesterTextures.navigationTab(g, area.x(), area.y(), area.w(), area.h(), selected,
                    area.contains(mx, my) || button.isFocused());
            String label = clipText(button.getMessage().getString(), area.w() - 8);
            g.drawString(font, label, area.x() + (area.w() - font.width(label)) / 2,
                    area.y() + (area.h() - 8) / 2, WHITE, true);
        }
        flushAll(g);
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
        return RequesterHeaderLayout.place(leftPos + (form==null?0:form.ownerX()), topPos, w, font.lineHeight,
                RequesterLayoutDebug.x(RequesterLayoutDebug.Widget.OWNER_AVATAR, 0),
                RequesterLayoutDebug.y(RequesterLayoutDebug.Widget.OWNER_AVATAR, 0),
                RequesterLayoutDebug.x(RequesterLayoutDebug.Widget.OWNER_INFO, 0),
                RequesterLayoutDebug.y(RequesterLayoutDebug.Widget.OWNER_INFO, 0),
                RequesterLayoutDebug.x(RequesterLayoutDebug.Widget.OWNER_BUTTON, 0),
                RequesterLayoutDebug.y(RequesterLayoutDebug.Widget.OWNER_BUTTON, 0));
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

    private void renderSettings(GuiGraphics g, int mx, int my) {
        RequesterHeaderLayout header = header();
        drawAvatar(g, header.avatar().x(), header.avatar().y(), menu.owner());
        Bounds claim = bounds(header.claim());
        Bounds owner = bounds(header.owner());
        if(!RequesterPresentation.text(g,ownerLabel(),owner.x(),owner.y(),owner.w(),11,"body",false,RequesterPresentation.color("text",WHITE)))
            g.drawString(font, clipText(ownerLabel().getString(), owner.w()), owner.x(), owner.y(), BODY_TEXT, false);
        if (menu.owner() != null) {
            boolean online = Minecraft.getInstance().getConnection() != null
                    && Minecraft.getInstance().getConnection().getPlayerInfo(menu.owner()) != null;
            String status = Component.translatable(online ? "qshop_requester.owner.online"
                    : "qshop_requester.owner.offline").getString();
            if (!RequesterPresentation.text(g, Component.literal(status), owner.x(), owner.y()+OWNER_LINE_GAP, owner.w(),11,"muted",false,RequesterPresentation.color(online?"accent":"muted",WHITE)))
                g.drawString(font, clipText(status, owner.w()), owner.x(), owner.y() + OWNER_LINE_GAP,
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
            if (!preview.icon().isEmpty()) g.renderItem(preview.icon(), leftPos + infoX, topPos + infoY + 1);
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
        if (!RequesterPresentation.draw(g,"input",intervalFrame.x(),intervalFrame.y(),intervalFrame.w(),intervalFrame.h(),
                RequesterPresentation.state(false,false,canEdit(),intervalInput!=null && intervalInput.isFocused())))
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

    private void drawAction(GuiGraphics g, Bounds box, Component title, int mx, int my, boolean enabled) {
        if(RequesterTheme.button(g,box.x(),box.y(),box.w(),box.h(),title,box.contains(mx,my),enabled))return;
        RequesterTextures.button(g, box.x(), box.y(), box.w(), box.h(), box.contains(mx, my), enabled);
        String label = clipText(title.getString(), box.w() - 8);
        g.drawString(font, label, box.x() + (box.w() - font.width(label)) / 2,
                box.y() + (box.h() - font.lineHeight + 1) / 2, enabled ? BODY_TEXT : DISABLED_BUTTON_TEXT, false);
    }

    private void drawBody(GuiGraphics g, String text, int x, int y, int color) {
        if (form!=null && RequesterPresentation.text(g,Component.literal(text),leftPos+x,topPos+y,form.remainingWidth(x),11,
                color==BODY_TEXT?"body":"description",false,RequesterPresentation.color(color==BODY_TEXT?"text":"muted",WHITE))) return;
        g.drawString(font, text, leftPos + x, topPos + y, color, false);
    }

    private void drawAvatar(GuiGraphics g, int x, int y, UUID owner) {
        ResourceLocation skin = owner == null ? DefaultPlayerSkin.getDefaultTexture()
                : DefaultPlayerSkin.get(owner).texture();
        if (owner != null && Minecraft.getInstance().getConnection() != null) {
            PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(owner);
            if (info != null) skin = info.getSkin().texture();
        }
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, skin);
        g.blit(skin, x, y, RequesterHeaderLayout.AVATAR_SIZE, RequesterHeaderLayout.AVATAR_SIZE, 8, 8, 8, 8, 64, 64);
        g.blit(skin, x, y, RequesterHeaderLayout.AVATAR_SIZE, RequesterHeaderLayout.AVATAR_SIZE, 40, 8, 8, 8, 64, 64);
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
        if(!RequesterPresentation.draw(g,"checkbox",sx,sy,12,12,RequesterPresentation.state(inside(mx,my,sx,sy,160,12),checked,canEdit(),false)))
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
        refreshPresentation();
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
        imageHeight = pageHeight();
        RequesterEmiCompat.setSettingsScreen(next == 1);
        if (intervalInput != null) {
            intervalInput.setVisible(next == 1);
            if (next == 0) intervalInput.setFocused(false);
        }
        RequesterLayoutDebug.ensureSelected(next);
    }

    // Geometry is cached per viewport/mode. A live opt-out must also restore the native origin.
    private void refreshPresentation() {
        boolean active = RequesterPresentation.enabled();
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        if (formW == width && formH == height && formScale == scale && (form != null) == active) {
            topPos = active ? form.top() : (height - SETTINGS_PAGE_HEIGHT) / 2;
            return;
        }
        formW=width; formH=height; formScale=scale;
        form=active?RequesterFormPlan.fit(width,height,RequesterPresentation.metric("paneGap",14),
                RequesterPresentation.metric("outerMargin",10),RequesterPresentation.metric("peerGap",3),
                RequesterPresentation.metric("sectionGap",9),RequesterPresentation.metric("contentPadding",6), TAB_HEIGHT):null;
        imageHeight=pageHeight();
        topPos=active?form.top():(height-SETTINGS_PAGE_HEIGHT)/2;
    }

    private int pageHeight() {
        return tab == 0 ? ITEMS_PAGE_HEIGHT : form != null ? form.pageHeight() : SETTINGS_PAGE_HEIGHT;
    }

    private void cycleUnit() {
        // Project the active draft into another unit without sending a packet or using stale server state.
        Integer edited = intervalDirty && intervalInput != null ? intervalUnit.parse(intervalInput.getValue()) : null;
        intervalUnit = intervalUnit.next();
        showInterval(edited == null ? intervalForControls() : edited);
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

    private String clipText(String text, int maxWidth) {
        if(form!=null)return text; // The optional typography engine measures and fits the full caption.
        if (font.width(text) <= maxWidth) return text;
        String ellipsis = "\u2026";
        int budget = maxWidth - font.width(ellipsis);
        return budget > 0 ? font.plainSubstrByWidth(text, budget) + ellipsis : "";
    }

    private int buttonWidth(Component label, int min, int max) { return Mth.clamp(font.width(label) + 12, min, max); }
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
        g.pose().pushPose();
        g.pose().translate(0, 0, 900);
        RequesterLayoutDebug.renderOverlay(g, font, x, y, width, height);
        flushAll(g);
        g.pose().popPose();
    }

    private int layoutX(RequesterLayoutDebug.Widget widget, int normal) {
        int dx=0;
        if(form!=null && tab==1) dx=switch(widget){
            case TARGET_BUTTON,SELECTED_INFO -> form.ownerX();
            case INTERVAL_LABEL,INTERVAL_INPUT,INTERVAL_UNIT,ACTION_BAR_NOTIFICATION,CHAT_NOTIFICATION,OWNER_ONLY_OPEN -> form.timingX();
            default -> 0;
        };
        return dx+RequesterLayoutDebug.x(widget, normal);
    }

    private int layoutY(RequesterLayoutDebug.Widget widget, int normal) {
        int dy=0;
        if(form!=null && tab==1) dy=switch(widget){
            case SELECTED_INFO -> form.previewY()-PREVIEW_Y;
            case INTERVAL_LABEL -> form.intervalLabelY()-INTERVAL_LABEL_Y;
            case INTERVAL_INPUT -> form.inputY()-INTERVAL_INPUT_Y;
            case INTERVAL_UNIT -> form.inputY()-1-INTERVAL_UNIT_Y;
            case ACTION_BAR_NOTIFICATION -> form.actionY()-ACTION_BAR_Y;
            case CHAT_NOTIFICATION -> form.actionY()+form.checkPitch()-CHAT_Y;
            case OWNER_ONLY_OPEN -> form.actionY()+2*form.checkPitch()-OWNER_ONLY_Y;
            default -> 0;
        };
        return dy+RequesterLayoutDebug.y(widget, normal);
    }

    private int screenX(RequesterLayoutDebug.Widget widget, int normal) {
        return leftPos + layoutX(widget, normal);
    }

    private int screenY(RequesterLayoutDebug.Widget widget, int normal) {
        return topPos + layoutY(widget, normal);
    }
}
