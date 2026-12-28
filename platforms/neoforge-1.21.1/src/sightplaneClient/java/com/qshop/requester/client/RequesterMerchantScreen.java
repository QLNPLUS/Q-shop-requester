package com.qshop.requester.client;

import com.qshop.client.QShopScreen;
import java.util.ArrayList;

import com.qshop.api.QShopAddonApi.RequesterShop;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Textured merchant picker; widget input and narration remain native. */
public final class RequesterMerchantScreen extends QShopScreen {
    private static final int WIDTH = 250;
    private static final int HEIGHT = 214;
    private static final int ROWS = 6;
    // Keep the whole row as one hit area, but never draw the icon slot on top of its button.
    private static final int ROW_INSET = 4;
    private static final int ICON_BOX = 20;
    private static final int ICON_GAP = 5;
    private static final int LABEL_INSET = ROW_INSET + ICON_BOX + ICON_GAP;
    private static final int MAX_LABEL_WIDTH = WIDTH - 20 - LABEL_INSET - ROW_INSET - 12;
    private final List<RequesterShop> shops;
    private final Consumer<RequesterShop> onSelected;
    private final Runnable onCancel;
    private final List<Button> controls = new ArrayList<>();
    private int page;
    private boolean finished;

    private RequesterMerchantScreen(List<RequesterShop> shops, Consumer<RequesterShop> onSelected, Runnable onCancel) {
        super(Component.translatable("qshop.requester.picker.shops"));
        this.shops = List.copyOf(shops);
        this.onSelected = Objects.requireNonNull(onSelected);
        this.onCancel = Objects.requireNonNull(onCancel);
    }

    public static Screen create(List<RequesterShop> shops, Consumer<RequesterShop> onSelected, Runnable onCancel) {
        return new RequesterMerchantScreen(shops, onSelected, onCancel);
    }

    @Override protected int qshopContentWidth() { return WIDTH; }
    @Override protected int qshopContentHeight() { return HEIGHT; }

    private int pages() { return Math.max(1, (shops.size() + ROWS - 1) / ROWS); }
    private int left() { return (width - WIDTH) / 2; }
    private int top() { return (height - HEIGHT) / 2; }

    @Override
    protected void init() {
        addButtons();
    }

    private void addButtons() {
        clearWidgets();
        controls.clear();
        int x = left();
        int y = top();
        for (int i = 0; i < ROWS && page * ROWS + i < shops.size(); i++) {
            RequesterShop shop = shops.get(page * ROWS + i);
            Component label = Component.literal(font.plainSubstrByWidth(shop.displayName(), MAX_LABEL_WIDTH));
            track(Button.builder(label, b -> select(shop))
                    .bounds(x + 10, y + 45 + i * 23, WIDTH - 20, 20).build());
        }
        Button previous = track(Button.builder(Component.literal("<"), b -> turn(-1))
                .bounds(x + 10, y + HEIGHT - 23, 22, 18).build());
        Button next = track(Button.builder(Component.literal(">"), b -> turn(1))
                .bounds(x + 84, y + HEIGHT - 23, 22, 18).build());
        previous.active = page > 0;
        next.active = page + 1 < pages();
        track(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(x + WIDTH - 91, y + HEIGHT - 23, 81, 18).build());
    }

    private Button track(Button button) {
        controls.add(button);
        return addWidget(button); // register input, keyboard navigation and narration without drawing vanilla chrome
    }

    private void turn(int change) {
        page = Math.max(0, Math.min(pages() - 1, page + change));
        addButtons();
    }

    @Override
    protected boolean mouseScrolledContent(double mx, double my, double dx, double delta) {
        if (delta != 0 && mx >= left() && mx < left() + WIDTH && my >= top() && my < top() + HEIGHT) {
            int step = delta > 0 ? -1 : 1;
            if (page + step >= 0 && page + step < pages()) turn(step);
            return true;
        }
        return super.mouseScrolledContent(mx, my, dx, delta);
    }

    private void select(RequesterShop shop) {
        if (finished) return;
        // Selection starts an async request. Back must be able to reuse this
        // exact screen with its current page; only Cancel closes it for good.
        onSelected.accept(shop);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Minecraft 1.21 blurs the existing framebuffer in Screen.renderBackground.
        // Flush the scene first, then draw roster content after blur and before the widgets.
        g.flush();
        super.renderBackground(g, mouseX, mouseY, partialTick);
        g.flush();

        int x = left();
        int y = top();
        if(renderMerchantPresentation(g,mouseX,mouseY,x,y))return;
        RequesterTextures.merchantPanel(g, x, y, WIDTH, HEIGHT);
        int rows = Math.min(ROWS, Math.max(0, shops.size() - page * ROWS));
        for (int j = 0; j < controls.size(); j++) {
            Button b = controls.get(j);
            int bx = b.getX(), by = b.getY(), w = b.getWidth(), h = b.getHeight();
            boolean hot = b.isFocused() || (mouseX >= bx && mouseY >= by && mouseX < bx + w && mouseY < by + h);
            int labelX = bx;
            int labelWidth = w;
            if (j < rows) {
                RequesterTextures.merchantSlot(g, bx + ROW_INSET, by);
                labelX += LABEL_INSET;
                labelWidth -= LABEL_INSET + ROW_INSET;
            }
            RequesterTextures.merchantButton(g, labelX, by, labelWidth, h, hot, b.active);
            g.drawCenteredString(font, b.getMessage(), labelX + labelWidth / 2,
                    by + (h - font.lineHeight) / 2 + 1, b.active ? 0xFFFFFFFF : 0xFF999999);
        }
        g.drawCenteredString(font, title, width / 2, y + 15, 0xffffff);
        if (shops.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("qshop.requester.picker.empty"),
                    width / 2, y + 111, 0xdedede);
        }
        for (int i = 0; i < ROWS && page * ROWS + i < shops.size(); i++) {
            var icon = shops.get(page * ROWS + i).icon();
            if (!icon.isEmpty()) g.renderItem(icon, x + 10 + ROW_INSET + (ICON_BOX - 16) / 2, y + 47 + i * 23);
        }
        g.drawCenteredString(font, (page + 1) + "/" + pages(), x + 58, y + HEIGHT - 18, 0xffffff);
    }

    /** One real button per shop: its full focus/hit rectangle owns its entire row.
     * Item icons are the real server-supplied stacks, not simulated inventory slots. */
    private boolean renderMerchantPresentation(GuiGraphics g,int mx,int my,int x,int y) {
        if(!RequesterPresentation.draw(g,"modal",x,y,WIDTH,HEIGHT,0))return false;
        int text=RequesterPresentation.color("text",0xffffffff);
        int muted=RequesterPresentation.color("muted",0xffbdbdbd);
        RequesterPresentation.text(g,title,x+10,y+8,WIDTH-20,22,"heading",false,text);
        int rows=Math.min(ROWS,Math.max(0,shops.size()-page*ROWS));
        for(int j=0;j<controls.size();j++) {
            Button b=controls.get(j);
            int bx=b.getX(),by=b.getY(),w=b.getWidth(),h=b.getHeight();
            boolean over=mx>=bx&&my>=by&&mx<bx+w&&my<by+h;
            int state=RequesterPresentation.state(over,false,b.active,b.isFocused());
            if(j<rows) {
                // Only hover/focus has a box; the resting catalog row belongs to the modal.
                if(over||b.isFocused()) RequesterPresentation.draw(g,"selection",bx,by,w,h,state);
                var shop=shops.get(page*ROWS+j);
                if(!shop.icon().isEmpty())g.renderItem(shop.icon(),bx+ROW_INSET+2,by+(h-16)/2);
                RequesterPresentation.text(g,Component.literal(shop.displayName()),bx+LABEL_INSET,by,w-LABEL_INSET-18,h,
                        "body",false,text);
                RequesterPresentation.text(g,Component.literal("›"),bx+w-16,by,12,h,"body",true,muted);
            } else {
                RequesterPresentation.draw(g,"button",bx,by,w,h,state);
                RequesterPresentation.text(g,b.getMessage(),bx+2,by,w-4,h,"body",true,b.active?text:muted);
            }
        }
        if(rows==0) RequesterPresentation.text(g,Component.translatable("qshop.requester.picker.empty"),
                x+12,y+94,WIDTH-24,28,"description",true,muted);
        RequesterPresentation.text(g,Component.literal((page+1)+"/"+pages()),x+32,y+HEIGHT-23,52,18,"body",true,muted);
        return true;
    }

    @Override
    public void onClose() {
        if (finished) return;
        finished = true;
        onCancel.run();
    }
}
