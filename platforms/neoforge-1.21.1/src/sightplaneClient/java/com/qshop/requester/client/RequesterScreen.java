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
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.items.SlotItemHandler;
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

    // Optional UI2 wraps the untouched native interaction methods. All slot
    // positions are installed transactionally before vanilla painting or input.
    private RequesterWorkspace workspace;
    private Object slotBinding;
    private int measuredW=-1,measuredH=-1;
    private double measuredScale=-1;
    private boolean measuredEnabled;
    private int measuredDensity;
    private boolean settingsScrollDrag;
    private double settingsScrollGrab;
    private boolean unsafeSlots, bindingDisabled, usedGlass;
    private boolean themedInterval;
    private boolean hostedModal,modalOpening;
    private int intervalCap=-1;

    /** Admission is read-only. Sparse 9×3 footprint: middle column is
     * intentionally absent, not an actual Slot, and the two handler roles
     * retain separate native menu indices and item-placement authority. */
    int[] hostItemsDescriptor(){
        Minecraft mc=Minecraft.getInstance();
        if(!RequesterExternalUi.available()||!RequesterPresentation.enabled()||hostedModal||tab!=0||
                unsafeSlots||bindingDisabled||workspace!=null||slotBinding!=null||suspendedForPicker||pickerPending||
                isQuickCrafting||!menu.getCarried().isEmpty()||mc.player==null||mc.player.containerMenu!=menu)return null;
        return hostRoles(mc,true)?RequesterHostTopology.small():null;
    }

    /** Retention is checked only for a real Host which already owns the
     * original admission and position lease. Recheck identities/roles and
     * dynamic owner eligibility, never require its moved positions to look
     * like the stock template. Host independently proves actual live geometry. */
    boolean hostRetainsItems(){
        Minecraft mc=Minecraft.getInstance();
        if(!RequesterExternalUi.available()||!RequesterPresentation.enabled()||mc.player==null||
                mc.player.containerMenu!=menu||RequesterExternalUi.originalFor(mc.screen)!=this||
                unsafeSlots||bindingDisabled||slotBinding!=null)return false;
        boolean modal=RequesterExternalUi.settingsOpen(this);
        if(modal){
            if(!hostedModal||tab!=1||workspace==null||!workspace.modal||workspace.coordinates().length!=0)return false;
        }else if(hostedModal||tab!=0||workspace!=null||suspendedForPicker||pickerPending)return false;
        return hostRoles(mc,false);
    }
    private boolean hostRoles(Minecraft mc,boolean stock){
        if(menu.slots.size()!=60)return false;
        for(int i=0;i<60;i++){
            Slot slot=menu.slots.get(i);
            if(slot.index!=i)return false;
            if(i<24){
                int n=i%12,baseX=i<12?8:98;
                if(!(slot instanceof SlotItemHandler handler)||slot.getContainerSlot()!=n||
                        stock&&(slot.x!=baseX+(n%4)*18||slot.y!=18+(n/4)*18))return false;
                if(i<12){
                    if(!slot.getClass().getName().equals("com.qshop.requester.RequesterMenu$OutputSlot")||handler.getItemHandler()!=menu.box().purchased())return false;
                }else if(slot.getClass()!=SlotItemHandler.class||handler.getItemHandler()!=menu.box().supplied())return false;
            }else{
                int n=i-24,local=n<27?n+9:n-27,x=8+(n%9)*18,y=n<27?84+(n/9)*18:142;
                if(slot.getClass()!=Slot.class||slot.container!=mc.player.getInventory()||slot.getContainerSlot()!=local||
                        stock&&(slot.x!=x||slot.y!=y))return false;
            }
        }
        return true;
    }
    boolean beginHostModal(){
        Minecraft mc=Minecraft.getInstance();
        if(!RequesterPresentation.enabled()||mc.player==null||mc.player.containerMenu!=menu||
                RequesterExternalUi.originalFor(mc.screen)!=this||!menu.getCarried().isEmpty()||slotBinding!=null)return false;
        int oldScroll=hostedModal&&workspace!=null?workspace.settings.offset():0;
        hostedModal=true;modalOpening=true;tab=1;workspace=null;measuredW=-1;
        try{
            init(mc,mc.getWindow().getGuiScaledWidth(),mc.getWindow().getGuiScaledHeight());
            if(workspace!=null&&workspace.modal&&themedInterval&&intervalInput!=null){workspace.settingsScroll(oldScroll);syncInputPosition();return true;}
            hostedModal=false;tab=0;workspace=null;measuredW=-1;releaseGlass();return false;
        }finally{modalOpening=false;}
    }
    void endHostModal(){
        if(!hostedModal)return;
        if(!unsafeSlots&&!suspendedForPicker)saveDraft();
        // True modal exit (including opted-out Host fallback) cancels a live
        // picker token immediately without closing the real container menu.
        if(suspendedForPicker||pickerPending)RequesterClient.cancelForRealClose(this);
        hostedModal=false;tab=0;settingsScrollDrag=false;workspace=null;measuredW=-1;
        if(intervalInput!=null){intervalInput.setVisible(false);intervalInput.setFocused(false);}
        setFocused(null);releaseGlass();
    }
    void beforeHostRealClose(){
        if(!unsafeSlots&&!suspendedForPicker)saveDraft();
        RequesterClient.cancelForRealClose(this);
        if(hostedModal){hostedModal=false;tab=0;workspace=null;measuredW=-1;}
        releaseGlass();
    }
    private boolean abortHostedModal(){
        workspace=null;measuredW=-1;
        if(!modalOpening)RequesterExternalUi.requestItems(this);
        return false;
    }
    private boolean requestHostItemPage(){
        if(!RequesterExternalUi.available()||isQuickCrafting||!menu.getCarried().isEmpty()||unsafeSlots)return false;
        if(!restoreSlots()){closeUnsafeWorkspace();return true;}
        workspace=null;measuredW=-1;releaseGlass();
        RequesterEmiCompat.setSettingsScreen(false);
        return RequesterExternalUi.requestItems(this);
    }
    private boolean refreshWorkspace(){
        if(unsafeSlots)return false;
        boolean enabled=!bindingDisabled && RequesterPresentation.enabled();
        double scale=Minecraft.getInstance().getWindow().getGuiScale();
        int[][] profiles=enabled?RequesterPresentation.formalDensities():new int[0][];
        if(enabled&&profiles.length==0)profiles=RequesterPresentation.densities(1,true);
        int[] physicalFont=enabled?RequesterPresentation.physicalFont():new int[0];
        int[] roles=enabled?RequesterPresentation.fontRoles(1):new int[0];
        int signature=31*(31*java.util.Arrays.deepHashCode(profiles)+java.util.Arrays.hashCode(physicalFont))+java.util.Arrays.hashCode(roles);
        boolean same=measuredW==width && measuredH==height && measuredScale==scale && measuredEnabled==enabled&&measuredDensity==signature;
        if(same && workspace!=null){
            if(hostedModal){useWorkspaceBounds();return true;}
            if(RequesterPresentation.matches(slotBinding,menu.slots)){
                useWorkspaceBounds();
                return true;
            }
            bindingDisabled=true;
            return returnToNative();
        }
        if(same && workspace==null)return !hostedModal;
        if(isQuickCrafting && (slotBinding!=null || enabled)){
            // Never re-map the hit region of an in-flight vanilla drag.
            closeUnsafeWorkspace();
            return false;
        }
        measuredW=width; measuredH=height; measuredScale=scale; measuredEnabled=enabled;measuredDensity=signature;settingsScrollDrag=false;
        if(!enabled||physicalFont.length!=9||roles.length!=9)return hostedModal?abortHostedModal():returnToNative();
        int claimText=RequesterPresentation.textWidth(t("qshop_requester.owner.claim"),"body",1),
            unitText=0,tabText=Math.max(RequesterPresentation.textWidth(tabLabel(0),"body",1),RequesterPresentation.textWidth(tabLabel(1),"body",1));
        for(Unit unit:Unit.values())unitText=Math.max(unitText,RequesterPresentation.textWidth(t(unit.labelKey()),"body",1));
        int chooseText=0,toggleText=0,headingText=0;
        for(String key:new String[]{"qshop_requester.target.choose_trade","qshop_requester.target.opening"})
            chooseText=Math.max(chooseText,RequesterPresentation.textWidth(t(key),"body",1));
        for(String key:new String[]{"qshop_requester.setting.action_bar","qshop_requester.setting.chat","qshop_requester.setting.owner_only_open"})
            toggleText=Math.max(toggleText,RequesterPresentation.textWidth(t(key),"body",1));
        for(String key:new String[]{"qshop_requester.workspace.ownership","qshop_requester.target","qshop_requester.workspace.automation","qshop_requester.workspace.notifications"})
            headingText=Math.max(headingText,RequesterPresentation.textWidth(t(key),"heading",1));
        RequesterWorkspace next=null;
        for(int[] profile:profiles){
            if(profile==null||(profile.length!=8&&profile.length!=9))continue;
            int densityPx=profile.length==9?profile[8]:0;
            int pad=profile[0],gutter=profile[1],section=profile[2],peer=profile[3],rail=profile[4],outer=profile[5];
            if(profile[6]!=roles[1]||profile[7]!=roles[3])continue; // density never changes typography
            int caption=roles[6],control=Math.max(font.lineHeight+4,roles[7]),hairline=1,
                headingH=RequesterPresentation.formalHeaderHeight(1,0);
            if(caption<=0||control<=0||headingH<=0)continue;
            int stockReserve=headingH+peer,
                titleH=Math.max(RequesterPresentation.formalHeaderHeight(1,control),control+peer+hairline)+2*pad;
            next=hostedModal?RequesterWorkspace.modal(width,height,pad,peer,caption,titleH,hairline,outer,section,gutter,control,rail,headingH,
                    roles[1],claimText,unitText,tabText,chooseText,toggleText,headingText,roles[0],densityPx,RequesterPresentation.GEOMETRY):
                RequesterWorkspace.from(RequesterPresentation.workspace(width,height,titleH,stockReserve,pad,gutter,peer,outer),
                width,height,pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,rail,headingH,roles[1],claimText,unitText,tabText,chooseText,toggleText,headingText,roles[0],densityPx,RequesterPresentation.GEOMETRY);
            if(next!=null&&next.formalPage!=null&&!formalFits(next)){next=null;continue;}
            if(next!=null)break;
        }
        if(next==null)return hostedModal?abortHostedModal():returnToNative();
        if(workspace!=null)next.settingsScroll(workspace.settings.offset());
        if(hostedModal){workspace=next;useWorkspaceBounds();return true;}
        if(slotBinding==null)slotBinding=RequesterPresentation.capture(menu.slots);
        if(slotBinding==null){
            bindingDisabled=true;
            return returnToNative();
        }
        if(!RequesterPresentation.apply(slotBinding,menu.slots,next.coordinates())){
            bindingDisabled=true;
            return returnToNative();
        }
        workspace=next;
        useWorkspaceBounds();
        return true;
    }

    private boolean formalFits(RequesterWorkspace w){
        var f=w.formalPage;var s=w.settings;int density=f.densityPx();
        return RequesterPresentation.formalHeaderFits(title,f.band(),f.rowH(),density,RequesterWorkspace.tuples(f.firstTab(),f.secondTab()))
            &&RequesterPresentation.formalHeaderFits(t("qshop_requester.workspace.ownership"),s.ownership(),f.nestedRowH(),density,new int[0])
            &&RequesterPresentation.formalHeaderFits(t("qshop_requester.target"),s.targetTitle(),f.nestedRowH(),density,new int[0])
            &&RequesterPresentation.formalHeaderFits(t("qshop_requester.workspace.automation"),s.automation(),f.nestedRowH(),density,new int[0])
            &&RequesterPresentation.formalHeaderFits(t("qshop_requester.workspace.notifications"),s.notifications(),f.nestedRowH(),density,new int[0]);
    }
    private void useWorkspaceBounds(){
        var b=workspace.contentBounds(tab);
        leftPos=b.x();topPos=b.y();imageWidth=b.w();imageHeight=b.h();
    }

    private boolean restoreSlots(){
        if(slotBinding==null)return true;
        Object old=slotBinding;
        slotBinding=null;
        return RequesterPresentation.restore(old,menu.slots);
    }

    private boolean returnToNative(){
        workspace=null;settingsScrollDrag=false;
        releaseGlass();
        if(!restoreSlots()){closeUnsafeWorkspace();return false;}
        leftPos=(width-176)/2;topPos=(height-SETTINGS_PAGE_HEIGHT)/2;
        imageWidth=176;imageHeight=tab==0?ITEMS_PAGE_HEIGHT:SETTINGS_PAGE_HEIGHT;
        return true;
    }

    private void closeUnsafeWorkspace(){
        if(unsafeSlots)return;
        unsafeSlots=true;
        restoreSlots(); workspace=null;releaseGlass();
        // A partially restored or transitioning slot map is not interactive.
        // Native closure returns any carried stack through normal menu handling.
        super.onClose();
    }

    private Bounds box(RequesterWorkspace.Rect r){return new Bounds(r.x(),r.y(),r.w(),r.h());}
    private Bounds visibleBox(RequesterWorkspace.Rect r){return workspace.settings.visible(r)?box(r):new Bounds(0,0,0,0);}
    private Bounds claimBounds(){return workspace!=null?visibleBox(workspace.settings.claim()):bounds(header().claim());}
    private Bounds ownerBounds(){return workspace!=null?visibleBox(workspace.settings.ownerName()):bounds(header().owner());}
    private Bounds notificationBounds(RequesterLayoutDebug.Widget widget,int y){
        if(workspace!=null){
            int i=switch(widget){case ACTION_BAR_NOTIFICATION -> 0;case CHAT_NOTIFICATION -> 1;default -> 2;};
            return visibleBox(workspace.settings.toggles()[i]);
        }
        return new Bounds(screenX(widget,CONTENT_INSET),screenY(widget,y),MAX_BUTTON_W,12);
    }
    private void surface(GuiGraphics g,String role,RequesterWorkspace.Rect r,int flags){
        RequesterPresentation.draw(g,role,r.x(),r.y(),r.w(),r.h(),flags);
    }
    private void label(GuiGraphics g,Component text,RequesterWorkspace.Rect r,String role,boolean center,int ink){
        RequesterPresentation.text(g,text,r.x(),r.y(),r.w(),r.h(),role,center,ink);
    }
    private Component t(String key){return Component.translatable(key);}
    private int ink(String key){return RequesterPresentation.color(key,WHITE);}
    private void releaseGlass(){
        if(usedGlass){usedGlass=false;RequesterPresentation.closeScreen();}
    }
    /** Root/unscaled background stage. This shared batch composites each
     * formal pane once, including the one physical-pixel library frame. */
    private void rootBackground(GuiGraphics g,Runnable legacy){
        if(workspace==null){if(!hostedModal)legacy.run();return;}
        boolean dimmed=RequesterPresentation.draw(g,"backdrop",0,0,width,height,0);
        if(dimmed){
            usedGlass=true;
            if(RequesterPresentation.panelGlass(g,width,height,workspace.glassRects(tab)))return;
        }
        // An unavailable/incompatible shared backdrop must not leave themed
        // native slot positions under legacy artwork, even for a single click.
        if(hostedModal){abortHostedModal();return;}
        bindingDisabled=true;
        if(returnToNative())syncInputPosition();
        if(!dimmed)legacy.run();
    }
    private void section(GuiGraphics g,Component title,RequesterWorkspace.Rect r,int[] trailing){
        boolean formal=tab==1&&workspace!=null&&workspace.formalPage!=null;
        boolean painted=formal?RequesterPresentation.formalHeaderV2(g,title,r,workspace.formalPage.nestedRowH(),workspace.formalPage.densityPx(),trailing):
                RequesterPresentation.panelHeader(g,title,r.x(),r.y(),r.w(),r.h(),1.0,trailing);
        if(!painted)label(g,title,r,"heading",false,ink("text"));
    }
    private void section(GuiGraphics g,String key,RequesterWorkspace.Rect r){
        section(g,t(key),r,new int[0]);
    }
    private void workspaceItems(GuiGraphics g){
        var w=workspace;
        section(g,"qshop_requester.workspace.purchased",w.purchasedTitle);
        section(g,"qshop_requester.workspace.supplies",w.suppliedTitle);
        section(g,"container.inventory",w.playerTitle);
        // The geometry below is not a simulated inventory: vanilla menu
        // rendering and hit testing consume the very same mapped Slot.x/y.
        for(var slot:menu.slots)if(slot.isActive())
            RequesterPresentation.draw(g,"slot",leftPos+slot.x-1,topPos+slot.y-1,18,18,0);
    }
    private void workspaceHeader(GuiGraphics g,int mx,int my){
        var w=workspace;
        // The root backdrop already painted the header. Use the once-inset
        // content band, with the full below-title rule and actual trailing tabs.
        var band=w.navBand(tab);var first=w.navTab(tab,0);var second=w.navTab(tab,1);
        boolean painted=tab==1&&w.formalPage!=null?RequesterPresentation.formalHeaderV2(g,title,band,w.formalPage.rowH(),w.formalPage.densityPx(),RequesterWorkspace.tuples(first,second)):
                RequesterPresentation.panelHeader(g,title,band.x(),band.y(),band.w(),band.h(),1.0,RequesterWorkspace.tuples(first,second));
        if(!painted)label(g,title,w.navFallbackHeading(tab),"heading",false,ink("text"));
        for(int page=0;page<tabButtons.length;page++){
            var r=w.navTab(tab,page);
            Button b=tabButtons[page];
            if(b==null)continue;
            b.setX(r.x());b.setY(r.y());b.setWidth(r.w());b.setHeight(r.h());
            surface(g,"tab",r,RequesterPresentation.state(r.inside(mx,my),page==tab,true,b.isFocused()));
            label(g,b.getMessage(),r,"body",true,ink("text"));
        }
    }
    private void workspaceButton(GuiGraphics g,RequesterWorkspace.Rect r,Component text,int mx,int my,boolean enabled){
        surface(g,"button",r,RequesterPresentation.state(r.inside(mx,my),false,enabled,false));
        label(g,text,r,"body",true,ink(enabled?"text":"muted"));
    }
    private void workspaceSettings(GuiGraphics g,int mx,int my){
        var s=workspace.settings;int peer=workspace.peer;
        var v=s.viewport();
        g.enableScissor(v.x(),v.y(),v.right(),v.bottom());
        try {
        int primary=ink("text"),muted=ink("muted");
        section(g,"qshop_requester.workspace.ownership",s.ownership());
        drawAvatar(g,s.avatar().x(),s.avatar().y(),menu.owner());
        label(g,ownerLabel(),s.ownerName(),"body",false,primary);
        if(menu.owner()!=null){
            boolean online=Minecraft.getInstance().getConnection()!=null&&Minecraft.getInstance().getConnection().getPlayerInfo(menu.owner())!=null;
            label(g,t(online?"qshop_requester.owner.online":"qshop_requester.owner.offline"),s.ownerStatus(),"description",false,online?ink("accent"):muted);
        }
        workspaceButton(g,s.claim(),t("qshop_requester.owner.claim"),mx,my,state!=null&&state.canClaim());
        section(g,"qshop_requester.target",s.targetTitle());
        var preview=state==null?null:state.preview();
        if(preview!=null){
            if(!preview.icon().isEmpty())g.renderItem(preview.icon(),s.previewIcon().x(),s.previewIcon().y());
            label(g,Component.literal(preview.offer()),s.previewText()[0],"body",false,primary);
            label(g,Component.literal(preview.shop()+" / "+preview.tab()),s.previewText()[1],"description",false,muted);
        }else label(g,t(state!=null&&state.hasSavedTarget()?"qshop_requester.target.hidden":"qshop_requester.target.none"),
                s.previewPlain()[0],"body",false,muted);
        String status=pickerStatusKey();
        if(status!=null)label(g,t(status),preview==null?s.previewPlain()[2]:s.previewText()[2],"description",false,muted);
        workspaceButton(g,s.choose(),t(pickerPending?"qshop_requester.target.opening":"qshop_requester.target.choose_trade"),mx,my,canPick());
        if(workspace.formalPage==null)surface(g,s.vertical()?"divider_v":"divider_h",s.divider(),0);
        section(g,"qshop_requester.workspace.automation",s.automation());
        label(g,t("qshop_requester.setting.interval"),s.intervalLabel(),"body",false,muted);
        if(!themedInterval)surface(g,"input",s.input(),RequesterPresentation.state(s.input().inside(mx,my),false,canEdit(),intervalInput!=null&&intervalInput.isFocused()));
        workspaceButton(g,s.unit(),t(intervalUnit.labelKey()),mx,my,canEdit());
        section(g,"qshop_requester.workspace.notifications",s.notifications());
        boolean[] checks={menu.actionBar(),menu.chat(),menu.ownerOnlyOpen()};
        String[] captions={"qshop_requester.setting.action_bar","qshop_requester.setting.chat","qshop_requester.setting.owner_only_open"};
        for(int i=0;i<3;i++){
            var r=s.toggles()[i];
            surface(g,"checkbox",s.toggleChecks()[i],RequesterPresentation.state(r.inside(mx,my),checks[i],canEdit(),false));
            label(g,t(captions[i]),s.toggleLabels()[i],"body",false,canEdit()?primary:muted);
        }
        g.flush();
        }finally{g.disableScissor();}
        if(s.maximum()>0){
            var rail=s.rail();var thumb=workspace.thumb();
            surface(g,"track",rail,0);
            if(thumb.w()>0&&thumb.h()>0)surface(g,"thumb",thumb,settingsScrollDrag?RequesterPresentation.HOVER:0);
        }
    }
    private boolean intervalVisible(){
        return tab==1&&(workspace==null||workspace.settings.visible(workspace.settings.input()));
    }
    private void setSettingsScroll(int offset){
        if(workspace==null)return;
        workspace.settingsScroll(offset);
        syncIntervalField();
    }
    private boolean scrollClick(double mx,double my){
        if(workspace==null||tab!=1||workspace.settings.maximum()==0||!workspace.settings.rail().inside(mx,my))return false;
        var thumb=workspace.thumb();
        if(thumb.w()<=0||thumb.h()<=0)return false;
        settingsScrollDrag=true;
        settingsScrollGrab=thumb.inside(mx,my)?my-thumb.y():thumb.h()/2.0;
        setSettingsScroll(workspace.scrollFromThumb(my,settingsScrollGrab));
        return true;
    }


    private int tab;
    private final Button[] tabButtons = new Button[2];
    private Unit intervalUnit = Unit.SECONDS;
    private Integer submittedInterval;
    private EditBox intervalInput;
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
        measuredW=-1;
        if(!refreshWorkspace())return;
        if(!hostedModal)RequesterEmiCompat.setSettingsScreen(tab == 1);
        RequesterLayoutDebug.beginScreen();
        for (int page = 0; page < tabButtons.length; page++) {
            int next = page;
            Bounds area = tabBounds(page);
            // Register for vanilla focus/narration; the native QShop artwork is drawn once in renderNavigation.
            tabButtons[page] = addWidget(Button.builder(tabLabel(page), button -> setTab(next))
                    .bounds(area.x(), area.y(), area.w(), area.h()).build());
        }
        createIntervalField(interval,false,-1,-1);
    }

    private void createIntervalField(String value,boolean focused,int caret,int anchor){
        Bounds frame=intervalFrameBounds();
        boolean wantTheme=workspace!=null;
        int cap=wantTheme?workspace.bodyCap:-1;
        EditBox next=wantTheme?RequesterPresentation.inputField(font,frame.x(),frame.y(),frame.w(),frame.h(),
                t("qshop_requester.setting.interval_input"),cap):null;
        if(wantTheme && next==null){
            if(hostedModal){abortHostedModal();return;}
            bindingDisabled=true;
            if(!returnToNative())return;
            frame=intervalFrameBounds();
            wantTheme=false;cap=-1;
        }
        if(next==null){
            next=new LayeredEditBox(font,frame.x()+INTERVAL_INPUT_PAD_X,frame.y(),
                    frame.w()-2*INTERVAL_INPUT_PAD_X,frame.h(),t("qshop_requester.setting.interval_input"));
            next.setBordered(false);
            next.setTextColor(WHITE);next.setTextColorUneditable(0xFFB8B8B8);
        }
        themedInterval=wantTheme;intervalCap=cap;
        intervalInput=next;
        next.setMaxLength(18);
        next.setFilter(v->syncingInterval||intervalUnit.accepts(v));
        syncingInterval=true;
        try{next.setValue(value);}finally{syncingInterval=false;}
        next.setVisible(intervalVisible());
        next.setEditable(canEdit());
        next.setResponder(ignored->{if(!syncingInterval&&canEdit())intervalDirty=true;});
        addWidget(next); // true EditBox hit/caret/narration, no duplicate automatic render
        if(caret>=0){
            next.setCursorPosition(Math.min(caret,next.getValue().length()));
            if(anchor>=0)next.setHighlightPos(Math.min(anchor,next.getValue().length()));
        }
        if(focused&&intervalVisible()){setFocused(next);next.setFocused(true);}
    }

    private void syncIntervalField(){
        if(intervalInput==null)return;
        Bounds frame=intervalFrameBounds();
        boolean theme=workspace!=null;
        int cap=theme?workspace.bodyCap:-1;
        if(theme!=themedInterval || (theme&&(cap!=intervalCap || frame.h()!=intervalInput.getHeight()))){
            String value=intervalInput.getValue(),selected=intervalInput.getHighlighted();
            int caret=intervalInput.getCursorPosition(),anchor=caret;
            if(!selected.isEmpty()){
                if(caret>=selected.length()&&value.regionMatches(caret-selected.length(),selected,0,selected.length()))anchor=caret-selected.length();
                else if(caret+selected.length()<=value.length()&&value.regionMatches(caret,selected,0,selected.length()))anchor=caret+selected.length();
            }
            boolean focus=intervalInput.isFocused();
            removeWidget(intervalInput);
            createIntervalField(value,focus,caret,anchor);
            if(unsafeSlots||hostedModal&&workspace==null)return;
            frame=intervalFrameBounds();
        }
        intervalInput.setVisible(intervalVisible());
        if(!intervalVisible()&&intervalInput.isFocused()){intervalInput.setFocused(false);setFocused(null);}
        int pad=themedInterval?0:INTERVAL_INPUT_PAD_X;
        intervalInput.setX(frame.x()+pad);intervalInput.setY(frame.y());
        int w=frame.w()-2*pad;
        if(intervalInput.getWidth()!=w)intervalInput.setWidth(w);
        if(intervalInput.getHeight()!=frame.h())intervalInput.setHeight(frame.h());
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
            if(workspace!=null)workspaceItems(g);
            else RequesterTextures.background(g, leftPos, topPos);
        }
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        if (tab != 0 || workspace!=null) return;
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
        boolean wasHosted=hostedModal;rootBackground(g,()->g.fill(0,0,width,height,0x66000000));
        if(!unsafeSlots&&(!wasHosted||hostedModal&&workspace!=null))renderBg(g,partial,mx,my);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        boolean wasHosted=hostedModal;syncInputPosition();
        if(unsafeSlots||wasHosted&&(!hostedModal||workspace==null))return;
        if (tab == 0) {
            super.render(g, mx, my, partial);
            flushAll(g);
        } else {
            renderBackground(g, mx, my, partial);
            g.flush();
        }

        if(wasHosted&&(!hostedModal||workspace==null))return;
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        if (tab == 1) {
            // The opaque settings page hides the unrendered container grid.
            if(workspace!=null){workspaceSettings(g,mx,my);flushAll(g);}
            else{
                RequesterTextures.ownerBackground(g, leftPos, topPos, imageHeight);
                flushAll(g);
                renderSettings(g, mx, my);
            }
        }
        renderNavigation(g, mx, my);
        g.pose().popPose();

        if (intervalVisible() && intervalInput != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            if(intervalInput instanceof LayeredEditBox legacy)legacy.renderManual(g,mx,my,partial);
            else intervalInput.render(g,mx,my,partial);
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
        if(workspace==null)renderDebugOverlay(g);
        else if(!RequesterPresentation.enabled())refreshWorkspace();
    }

    private void renderNavigation(GuiGraphics g, int mx, int my) {
        if(workspace!=null){workspaceHeader(g,mx,my);flushAll(g);return;}
        for (int page = 0; page < tabButtons.length; page++) {
            Bounds area = tabBounds(page);
            Button button = tabButtons[page];
            button.setX(area.x());
            button.setY(area.y());
            boolean selected = page == tab;
            RequesterTextures.navigationTab(g, area.x(), area.y(), area.w(), area.h(), selected,
                    area.contains(mx, my) || button.isFocused());
            String label = clipText(button.getMessage().getString(), area.w() - 8);
            g.drawString(font, label, area.x() + (area.w() - font.width(label)) / 2,
                    area.y() + (area.h() - 8) / 2, WHITE, true);
        }
        flushAll(g);
    }

    private Component tabLabel(int page) {
        return Component.translatable(page == 0 ? hostedModal?"gui.back":"qshop_requester.tab.items" : "qshop_requester.tab.settings");
    }

    private Bounds tabBounds(int page) {
        if(workspace!=null)return box(workspace.navTab(tab,page));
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
        if(workspace!=null)return visibleBox(workspace.settings.choose());
        return new Bounds(screenX(RequesterLayoutDebug.Widget.TARGET_BUTTON, CONTENT_INSET),
                screenY(RequesterLayoutDebug.Widget.TARGET_BUTTON, CHOOSER_Y), MAX_BUTTON_W, BUTTON_H);
    }

    private Bounds intervalFrameBounds() {
        if(workspace!=null)return box(workspace.settings.input());
        return new Bounds(screenX(RequesterLayoutDebug.Widget.INTERVAL_INPUT, CONTENT_INSET),
                screenY(RequesterLayoutDebug.Widget.INTERVAL_INPUT, INTERVAL_INPUT_Y), INTERVAL_INPUT_W, INTERVAL_INPUT_H);
    }

    private Bounds unitBounds() {
        if(workspace!=null)return visibleBox(workspace.settings.unit());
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
        g.drawString(font, clipText(ownerLabel().getString(), owner.w()), owner.x(), owner.y(), BODY_TEXT, false);
        if (menu.owner() != null) {
            boolean online = Minecraft.getInstance().getConnection() != null
                    && Minecraft.getInstance().getConnection().getPlayerInfo(menu.owner()) != null;
            String status = Component.translatable(online ? "qshop_requester.owner.online"
                    : "qshop_requester.owner.offline").getString();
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
        RequesterTextures.button(g, box.x(), box.y(), box.w(), box.h(), box.contains(mx, my), enabled);
        String label = clipText(title.getString(), box.w() - 8);
        g.drawString(font, label, box.x() + (box.w() - font.width(label)) / 2,
                box.y() + (box.h() - font.lineHeight + 1) / 2, enabled ? BODY_TEXT : DISABLED_BUTTON_TEXT, false);
    }

    private void drawBody(GuiGraphics g, String text, int x, int y, int color) {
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
        if(tip==null&&tab==0&&workspace!=null){
            if(workspace.purchasedTitle.inside(mx,my))tip=t("qshop_requester.purchase");
            else if(workspace.suppliedTitle.inside(mx,my))tip=t("qshop_requester.supply");
            else if(workspace.playerTitle.inside(mx,my))tip=t("container.inventory");
        }
        if (tip == null && tab == 1) {
            Bounds owner = ownerBounds();
            Component label = ownerLabel();
            String status = pickerStatusKey();
            if (owner.contains(mx, my) && font.width(label) > owner.w()) {
                tip = label;
            } else if (status != null && targetBounds().contains(mx, my)) {
                tip = Component.translatable(status);
            } else if(status!=null && workspace!=null && workspace.settings.preview().inside(mx,my)){
                tip=Component.translatable(status);
            } else if (state != null && state.preview() != null && (workspace!=null?workspace.settings.preview().inside(mx,my):inside(mx, my,
                    screenX(RequesterLayoutDebug.Widget.SELECTED_INFO, CONTENT_INSET),
                    screenY(RequesterLayoutDebug.Widget.SELECTED_INFO, PREVIEW_Y), MAX_BUTTON_W, 25))) {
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
        if(!refreshWorkspace())return;
        syncIntervalField();
        if(unsafeSlots)return;
        for(int page=0;page<tabButtons.length;page++){
            Button button=tabButtons[page];if(button==null)continue;
            Bounds area=tabBounds(page);
            button.setX(area.x());button.setY(area.y());button.setWidth(area.w());button.setHeight(area.h());
        }
    }

    private void setTab(int next) {
        if(hostedModal){if(next==0)RequesterExternalUi.requestItems(this);return;}
        if (next == tab || (workspace!=null && isQuickCrafting)) return;
        if (tab == 1) saveDraft();
        tab = next;settingsScrollDrag=false;
        if(next==0&&requestHostItemPage())return;
        if(workspace!=null)hoveredSlot=null;
        imageHeight = pageHeight();
        syncInputPosition();
        RequesterEmiCompat.setSettingsScreen(next == 1);
        if (intervalInput != null) {
            intervalInput.setVisible(intervalVisible());
            if (next == 0) intervalInput.setFocused(false);
        }
        RequesterLayoutDebug.ensureSelected(next);
    }

    private int pageHeight() {
        return workspace!=null?workspace.contentBounds(tab).h():tab == 0 ? ITEMS_PAGE_HEIGHT : SETTINGS_PAGE_HEIGHT;
    }

    private void cycleUnit() {
        // Project the active draft into another unit without sending a packet or using stale server state.
        Integer edited = intervalDirty && intervalInput != null ? intervalUnit.parse(intervalInput.getValue()) : null;
        intervalUnit = intervalUnit.next();
        showInterval(edited == null ? intervalForControls() : edited);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        boolean wasHosted=hostedModal;syncInputPosition();
        if(unsafeSlots||wasHosted&&(!hostedModal||workspace==null))return true;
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
            if(scrollClick(mx,my))return true;
            if(workspace!=null&&!workspace.settings.viewport().inside(mx,my))return true;
            if (claimBounds().contains(mx, my)) {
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
            if (notificationBounds(RequesterLayoutDebug.Widget.ACTION_BAR_NOTIFICATION, ACTION_BAR_Y).contains(mx,my)) {
                sendSettings(!menu.actionBar(), menu.chat(), menu.ownerOnlyOpen());
                return true;
            }
            if (notificationBounds(RequesterLayoutDebug.Widget.CHAT_NOTIFICATION, CHAT_Y).contains(mx,my)) {
                sendSettings(menu.actionBar(), !menu.chat(), menu.ownerOnlyOpen());
                return true;
            }
            if (notificationBounds(RequesterLayoutDebug.Widget.OWNER_ONLY_OPEN, OWNER_ONLY_Y).contains(mx,my)) {
                sendSettings(menu.actionBar(), menu.chat(), !menu.ownerOnlyOpen());
                return true;
            }
            if (intervalVisible() && intervalInput != null && intervalInput.mouseClicked(mx, my, button)) setFocused(intervalInput);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if(hostedModal&&keyCode==GLFW.GLFW_KEY_ESCAPE){RequesterExternalUi.requestItems(this);return true;}
        boolean wasHosted=hostedModal;syncInputPosition();
        if(unsafeSlots||wasHosted&&(!hostedModal||workspace==null))return true;
        if (workspace==null && keyCode == GLFW.GLFW_KEY_F8) {
            if (!RequesterLayoutDebug.isConfiguredEnabled()) {
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
            RequesterLayoutDebug.toggle();
            RequesterLayoutDebug.ensureSelected(tab);
            return true;
        }
        if (workspace==null && RequesterLayoutDebug.isEnabled()) {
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
        if(workspace!=null && tab==1)hoveredSlot=null;
        if(hostedModal&&keyCode!=GLFW.GLFW_KEY_TAB)return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean charTyped(char codePoint, int modifiers) {
        boolean wasHosted=hostedModal;syncInputPosition();if(unsafeSlots||wasHosted&&(!hostedModal||workspace==null))return true;
        if (tab == 1 && canEdit() && intervalInput != null && intervalInput.isFocused()) {
            return intervalInput.charTyped(codePoint, modifiers);
        }
        return hostedModal||super.charTyped(codePoint, modifiers);
    }

    @Override public boolean mouseScrolled(double mx, double my, double deltaX, double deltaY) {
        boolean wasHosted=hostedModal;syncInputPosition();if(unsafeSlots||wasHosted&&(!hostedModal||workspace==null))return true;
        if(tab==1&&workspace!=null&&workspace.settings.panel().inside(mx,my)&&deltaY!=0)
            setSettingsScroll(workspace.settings.offset()-(int)Math.copySign(Math.max(1,Math.round(Math.abs(deltaY)*Math.max(1,workspace.caption*2))),deltaY));
        return tab == 1 || super.mouseScrolled(mx, my, deltaX, deltaY);
    }

    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){
        boolean wasHosted=hostedModal;syncInputPosition();
        if(unsafeSlots||wasHosted&&(!hostedModal||workspace==null))return true;
        if(workspace!=null&&tab==1&&settingsScrollDrag&&button==0){setSettingsScroll(workspace.scrollFromThumb(my,settingsScrollGrab));return true;}
        if(hostedModal&&intervalInput!=null&&intervalInput.isFocused()&&intervalInput.visible)intervalInput.mouseDragged(mx,my,button,dx,dy);
        return (workspace!=null&&tab==1)||super.mouseDragged(mx,my,button,dx,dy);
    }
    @Override public boolean mouseReleased(double mx,double my,int button){
        boolean wasHosted=hostedModal;syncInputPosition();
        settingsScrollDrag=false;
        return unsafeSlots||wasHosted||(workspace!=null&&tab==1)||super.mouseReleased(mx,my,button);
    }
    @Override public void mouseMoved(double mx, double my) {
        boolean wasHosted=hostedModal;syncInputPosition();if(unsafeSlots||wasHosted)return;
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
        if(hostedModal){RequesterExternalUi.requestItems(this);return;}
        if (!unsafeSlots && !suspendedForPicker) saveDraft();
        if(!restoreSlots())unsafeSlots=true;
        workspace=null;releaseGlass();
        super.onClose();
    }

    @Override public void removed() {
        if(hostedModal)return;
        boolean handoff=RequesterExternalUi.presentationSwitch(this);
        if(!restoreSlots())unsafeSlots=true;
        workspace=null;measuredW=-1;releaseGlass();
        RequesterEmiCompat.setSettingsScreen(false);
        if(!handoff)super.removed();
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
