package com.qshop.requester.client;

import com.qshop.client.QShopScreen;
import com.qshop.client.QShopScreenInput;
import java.util.ArrayList;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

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
    private RequesterMerchantLayout merchant;
    private int rosterW=-1,rosterH=-1,rosterPad=-1,rosterPeer=-1,rosterControl=-1;
    private boolean rosterEnabled,glassDisabled,usedGlass,rosterReady;
    private double frameScale=1.0;
    // The old required QShop lacks the optional root-glass lifecycle. Resolve
    // the protected base receipt once, not as a hard link on the old runtime.
    private static final MethodHandle ROOT_GLASS=resolveRootGlass();
    private static MethodHandle resolveRootGlass(){
        try{return MethodHandles.lookup().findVirtual(QShopScreen.class,"qshopGlassPainted",MethodType.methodType(boolean.class));}
        catch(ReflectiveOperationException|LinkageError unavailable){return null;}
    }
    private boolean rootGlassPainted(){
        if(ROOT_GLASS==null)return false;
        try{return (boolean)ROOT_GLASS.invoke(this);}
        catch(Throwable failure){if(failure instanceof Error e && !(e instanceof LinkageError))throw e;return false;}
    }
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
    @Override protected int qshopContentHeight() { int h=rosterHeight();return h>0?h:HEIGHT; }

    private int pages() { return Math.max(1, (shops.size() + ROWS - 1) / ROWS); }
    private int left() { return (width - WIDTH) / 2; }
    private int top() { return (height-qshopContentHeight())/2; }

    @Override
    protected void init() {
        addButtons();
    }

    private int rosterControl(){
        if(glassDisabled||ROOT_GLASS==null||!RequesterPresentation.enabled())return 0;
        int pad=Math.max(3,RequesterPresentation.metric("contentPadding",6)),
            peer=Math.max(2,RequesterPresentation.metric("peerGap",3)),
            outer=Math.max(3,RequesterPresentation.metric("outerMargin",10));
        if(width<WIDTH+2*outer)return 0;
        int min=Math.max(font==null?13:font.lineHeight+4,RequesterPresentation.metric("controlMinHeight",28)),
            ideal=Math.max(min,RequesterPresentation.metric("controlHeight",36));
        if(RequesterMerchantLayout.requiredHeight(pad,peer,ideal)+2*outer<=height)return ideal;
        if(RequesterMerchantLayout.requiredHeight(pad,peer,min)+2*outer<=height)return min;
        return 0;
    }
    private int rosterHeight(){
        int control=rosterControl();if(control==0)return 0;
        return RequesterMerchantLayout.requiredHeight(Math.max(3,RequesterPresentation.metric("contentPadding",6)),
                Math.max(2,RequesterPresentation.metric("peerGap",3)),control);
    }
    private RequesterMerchantLayout rosterPlan(){
        int control=rosterControl(),h=rosterHeight();
        if(control==0||h==0)return null;
        return RequesterMerchantLayout.fit(left(),(height-h)/2,WIDTH,h,
                Math.max(3,RequesterPresentation.metric("contentPadding",6)),
                Math.max(2,RequesterPresentation.metric("peerGap",3)),control);
    }
    protected void resolveContentGeometry(double scale){
        if(Double.isFinite(scale)&&scale>0){
            if(Math.abs(frameScale-scale)>0.00001&&merchant!=null)rosterReady=false;
            frameScale=scale;
        }
        syncRoster();
    }
    protected int[] qshopGlassRects(){
        // No optional glass for the native legacy fallback. New QShop paints
        // this one real rectangle at root before any local-content matrix.
        return merchant==null||ROOT_GLASS==null?new int[0]:RequesterWorkspace.tuples(merchant.panel());
    }
    private void syncRoster(){
        boolean active=RequesterPresentation.enabled();
        int pad=active?RequesterPresentation.metric("contentPadding",6):0;
        int peer=active?RequesterPresentation.metric("peerGap",3):0;
        int control=rosterControl();
        if(rosterW!=width||rosterH!=height||rosterEnabled!=active||rosterPad!=pad||rosterPeer!=peer||rosterControl!=control)
            addButtons();
    }
    private void addButtons() {
        rosterReady=false;
        rosterW=width;rosterH=height;rosterEnabled=RequesterPresentation.enabled();
        rosterPad=rosterEnabled?RequesterPresentation.metric("contentPadding",6):0;
        rosterPeer=rosterEnabled?RequesterPresentation.metric("peerGap",3):0;
        rosterControl=rosterControl();
        merchant=rosterPlan();
        clearWidgets();
        controls.clear();
        int x = left();
        int y = top();
        for (int i = 0; i < ROWS && page * ROWS + i < shops.size(); i++) {
            RequesterShop shop = shops.get(page * ROWS + i);
            Component label = Component.literal(merchant!=null?shop.displayName():font.plainSubstrByWidth(shop.displayName(), MAX_LABEL_WIDTH));
            var b=Button.builder(label, button -> select(shop));
            if(merchant!=null){var row=merchant.rows()[i];b.bounds(row.x(),row.y(),row.w(),row.h());}
            else b.bounds(x+10,y+45+i*23,WIDTH-20,20);
            track(b.build());
        }
        Button.Builder prevBuilder=Button.builder(Component.literal("<"),b->turn(-1));
        Button.Builder nextBuilder=Button.builder(Component.literal(">"),b->turn(1));
        Button.Builder cancelBuilder=Button.builder(Component.translatable("gui.cancel"),b->onClose());
        if(merchant!=null){
            var a=merchant.prev();var b=merchant.next();var c=merchant.cancel();
            prevBuilder.bounds(a.x(),a.y(),a.w(),a.h());nextBuilder.bounds(b.x(),b.y(),b.w(),b.h());cancelBuilder.bounds(c.x(),c.y(),c.w(),c.h());
        }else{
            prevBuilder.bounds(x+10,y+HEIGHT-23,22,18);nextBuilder.bounds(x+84,y+HEIGHT-23,22,18);
            cancelBuilder.bounds(x+WIDTH-91,y+HEIGHT-23,81,18);
        }
        Button previous=track(prevBuilder.build()),next=track(nextBuilder.build());
        previous.active=page>0;next.active=page+1<pages();track(cancelBuilder.build());
    }

    private Button track(Button button) {
        controls.add(button);
        return addWidget(button); // register input, keyboard navigation and narration without drawing vanilla chrome
    }

    private void turn(int change) {
        page = Math.max(0, Math.min(pages() - 1, page + change));
        addButtons();
    }

    @Override protected boolean mouseClickedContent(double mx,double my,int button){
        syncRoster();return !rosterReady||super.mouseClickedContent(mx,my,button);
    }
    @Override
    protected boolean mouseScrolledContent(double mx, double my, double dx, double delta) {
        syncRoster();
        if(!rosterReady)return true;
        if (delta != 0 && mx >= left() && mx < left() + WIDTH && my >= top() && my < top() + qshopContentHeight()) {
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
    protected void renderContent(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        syncRoster();
        if(merchant!=null){renderSharedRoster(g,mouseX,mouseY);return;}
        // The original QShop / vanilla Screen path below owns legacy blur.
        super.renderContent(g,mouseX,mouseY,partialTick);
    }
    @Override
    public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        syncRoster();
        // Never ask vanilla to blur/dim the complete framebuffer when our
        // new base has already composited the single true shared glass pane.
        if(merchant!=null)return;
        g.flush();
        super.renderBackground(g,mouseX,mouseY,partialTick);
        g.flush();
        releaseGlass();rosterReady=true;
        int x = left();
        int y = top();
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

    private void releaseGlass(){if(usedGlass){usedGlass=false;RequesterPresentation.closeScreen();}}
    @Override public void removed(){releaseGlass();super.removed();}

    private void renderSharedRoster(GuiGraphics g,int mx,int my){
        if(rootGlassPainted()){
            usedGlass=true;
            if(renderRoster(g,mx,my)){rosterReady=true;return;}
        }
        // No click is accepted after a failed shared frame. The old screen
        // is drawn and its native controls are restored on the next frame.
        glassDisabled=true;releaseGlass();addButtons();
    }
    private RequesterWorkspace.Rect actual(RequesterWorkspace.Rect r){
        return RequesterMerchantLayout.screenRect(r,width,height,frameScale);
    }
    private boolean renderRoster(GuiGraphics g,int mx,int my){
        var m=merchant;
        var band=actual(m.headerBand());var pageBand=actual(m.pageLabel());
        if(band==null||pageBand==null||!Double.isFinite(frameScale)||frameScale<=0)return false;
        int count=Math.min(ROWS,Math.max(0,shops.size()-page*ROWS));
        int text=RequesterPresentation.color("text",0xffffffff),muted=RequesterPresentation.color("muted",0xffbdbdbd);
        // The QShop base already applied its centered local zoom. All shared
        // UI painter rects must be actual unscaled screen rects (their clips
        // are framebuffer clips, not transformed logical widget rectangles).
        g.flush();var pose=g.pose();pose.pushPose();
        try{
            pose.translate(width/2.0,height/2.0,0);
            pose.scale((float)(1/frameScale),(float)(1/frameScale),1);
            pose.translate(-width/2.0,-height/2.0,0);
            if(!RequesterPresentation.panelHeader(g,title,band.x(),band.y(),band.w(),band.h(),1.0,
                    RequesterWorkspace.tuples(pageBand)))return false;
            RequesterPresentation.text(g,Component.literal((page+1)+" / "+pages()),pageBand.x(),pageBand.y(),pageBand.w(),pageBand.h(),"description",true,muted);
            for(int i=0;i<count;i++){
                Button b=controls.get(i);var row=m.rows()[i];var shop=shops.get(page*ROWS+i);
                boolean hot=row.inside(mx,my);int state=RequesterPresentation.state(hot,false,b.active,b.isFocused());
                if(hot||b.isFocused())paint(g,"selection",row,state);
                int inset=16+2*m.peer();
                caption(g,Component.literal(shop.displayName()),new RequesterWorkspace.Rect(row.x()+inset,row.y(),row.w()-inset-17,row.h()),"body",false,text);
                paint(g,"icon:chevron_right",new RequesterWorkspace.Rect(row.right()-14,row.y()+(row.h()-10)/2,10,10),state);
            }
            if(count==0)caption(g,Component.translatable("qshop.requester.picker.empty"),new RequesterWorkspace.Rect(m.panel().x()+m.pad(),m.rows()[1].y(),m.panel().w()-2*m.pad(),m.rows()[2].h()*2),"description",true,muted);
            var footer=new RequesterWorkspace.Rect[]{m.prev(),m.next(),m.cancel()};
            for(int i=0;i<3;i++){
                Button b=controls.get(count+i);var r=footer[i];
                int state=RequesterPresentation.state(r.inside(mx,my),false,b.active,b.isFocused());
                paint(g,"button",r,state);
                if(i<2)paint(g,i==0?"icon:chevron_left":"icon:chevron_right",new RequesterWorkspace.Rect(r.x()+(r.w()-12)/2,r.y()+(r.h()-12)/2,12,12),state);
                else caption(g,b.getMessage(),r.inset(2),"body",true,b.active?text:muted);
            }
        }finally{try{g.flush();}finally{pose.popPose();}}
        // Actual native item stacks still render with the original local zoom.
        // Their identities/order and the native Button hit rectangles are untouched.
        for(int i=0;i<count;i++){
            var row=m.rows()[i];var icon=shops.get(page*ROWS+i).icon();
            if(!icon.isEmpty())g.renderItem(icon,row.x()+m.peer(),row.y()+(row.h()-16)/2);
        }
        return RequesterPresentation.enabled();
    }
    private void paint(GuiGraphics g,String role,RequesterWorkspace.Rect logical,int flags){
        var r=actual(logical);
        if(r!=null)RequesterPresentation.draw(g,role,r.x(),r.y(),r.w(),r.h(),flags);
    }
    private void caption(GuiGraphics g,Component label,RequesterWorkspace.Rect logical,String role,boolean center,int color){
        var r=actual(logical);
        if(r!=null)RequesterPresentation.text(g,label,r.x(),r.y(),r.w(),r.h(),role,center,color);
    }

    @Override
    public void onClose() {
        if (finished) return;
        finished = true;
        onCancel.run();
    }
}
