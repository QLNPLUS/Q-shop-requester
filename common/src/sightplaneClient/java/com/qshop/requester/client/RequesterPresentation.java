package com.qshop.requester.client;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/**
 * Optional, client-only view port. An old QShop, absent/incompatible library, or the
 * user's "original" setting leaves all legacy paths intact. No shared/static menu
 * code references this class. Resolve once, but read the host's live preference.
 */
final class RequesterPresentation {
    static final int HOVER=1, SELECTED=2, DISABLED=4, FOCUS=8;
    private static final System.Logger LOG=System.getLogger("qshop_requester.ui");
    interface Port {
        boolean enabled();
        boolean draw(GuiGraphics g,String role,int x,int y,int w,int h,int state);
        boolean text(GuiGraphics g,Component caption,int x,int y,int w,int h,String role,boolean center,int color);
        int color(String role,int legacy);
    }
    private record Handles(MethodHandle active,MethodHandle surface,MethodHandle caption,MethodHandle ink) implements Port {
        public boolean enabled() { try { return (boolean)active.invokeExact(); } catch(Throwable e){ return off(e); } }
        public boolean draw(GuiGraphics g,String role,int x,int y,int w,int h,int state) {
            try {return (boolean)surface.invokeExact(g,role,x,y,w,h,state);} catch(Throwable e){return off(e);}
        }
        public boolean text(GuiGraphics g,Component label,int x,int y,int w,int h,String role,boolean centered,int argb) {
            try {return (boolean)caption.invokeExact(g,label,x,y,w,h,role,centered,argb);} catch(Throwable e){return off(e);}
        }
        public int color(String role,int legacy) {
            try {return (int)ink.invokeExact(role,legacy);} catch(Throwable e){off(e);return legacy;}
        }
    }
    private static volatile Port bridge=bind();
    // This API is resolved separately so a manual opt-out or a rendering
    // incompatibility can never prevent restoring real menu positions.
    private record NativeApi(MethodHandle workspace,MethodHandle capture,MethodHandle apply,
                             MethodHandle matches,MethodHandle restore,MethodHandle glass,MethodHandle heading,MethodHandle inputField,MethodHandle close, MethodHandle density, MethodHandle physicalFont, MethodHandle projectedFont, MethodHandle formalHeader, MethodHandle panel, MethodHandle rows, MethodHandle peers, MethodHandle anchored, MethodHandle fillPeers, MethodHandle textWidth, MethodHandle thumb, MethodHandle scrollOffset) {}
    private static final NativeApi NATIVE=bindNative();
    private static NativeApi bindNative(){
        try {
            ClassLoader loader=RequesterPresentation.class.getClassLoader();
            Class<?> ui=Class.forName("com.qshop.client.presentation.ShopUi",false,loader);
            Class<?> slots=Class.forName("com.qshop.client.presentation.ShopNativeSlots",false,loader);
            var l=MethodHandles.publicLookup();
            return new NativeApi(l.findStatic(ui,"workspace",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class)),
                l.findStatic(slots,"capture",MethodType.methodType(Object.class,List.class)),
                l.findStatic(slots,"apply",MethodType.methodType(boolean.class,Object.class,List.class,int[].class)),
                l.findStatic(slots,"matches",MethodType.methodType(boolean.class,Object.class,List.class)),
                l.findStatic(slots,"restore",MethodType.methodType(boolean.class,Object.class,List.class)),
                l.findStatic(ui,"panelGlass",MethodType.methodType(boolean.class,GuiGraphics.class,int.class,int.class,int[].class)),
                l.findStatic(ui,"panelHeader",MethodType.methodType(boolean.class,GuiGraphics.class,Component.class,int.class,int.class,int.class,int.class,double.class,int[].class)),
                l.findStatic(ui,"inputField",MethodType.methodType(EditBox.class,Font.class,int.class,int.class,int.class,int.class,Component.class,int.class)),
                l.findStatic(ui,"closeScreen",MethodType.methodType(void.class)),
                l.findStatic(ui,"densityCandidates",MethodType.methodType(int[][].class,double.class,boolean.class)),
                l.findStatic(ui,"fontRoleTokensPx",MethodType.methodType(int[].class)),
                l.findStatic(ui,"fontRoleTokens",MethodType.methodType(int[].class,double.class)),
                l.findStatic(ui,"formalHeaderHeight",MethodType.methodType(int.class,double.class,int.class)),
                l.findStatic(ui,"panelPlan",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class)),
                l.findStatic(ui,"formRows",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int[].class,int[].class)),
                l.findStatic(ui,"equalPeers",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,String.class)),
                l.findStatic(ui,"anchoredRow",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int[].class,int[].class,int[].class,int[].class,int[].class)),
                l.findStatic(ui,"fillPeers",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class)),
                l.findStatic(ui,"textWidth",MethodType.methodType(int.class,Component.class,String.class,double.class)),
                l.findStatic(ui,"scrollThumb",MethodType.methodType(int[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class)),
                l.findStatic(ui,"scrollOffset",MethodType.methodType(int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,double.class,double.class)));
        } catch (ClassNotFoundException | NoSuchMethodException | IllegalAccessException | LinkageError e) {
            return null;
        }
    }
    static int[] workspace(int width,int height,int titleH,int captionH,int pad,int gutter,int gap,int outer){
        if(NATIVE==null || !enabled())return null;
        try{return (int[])NATIVE.workspace.invokeExact(width,height,2,4,3,18,titleH,captionH,pad,gutter,gap,outer);}
        catch(Throwable e){off(e);return null;}
    }
    static int[][] densities(double scale,boolean reserve){
        if(NATIVE==null||!enabled())return new int[0][];
        try{int[][] p=(int[][])NATIVE.density.invokeExact(scale,reserve);return p==null?new int[0][]:p;}catch(Throwable e){off(e);return new int[0][];}
    }
    static int[] physicalFont(){
        if(NATIVE==null||!enabled())return new int[0];
        try{int[] f=(int[])NATIVE.physicalFont.invokeExact();return f==null?new int[0]:f;}catch(Throwable e){off(e);return new int[0];}
    }
    static int[] fontRoles(double scale){
        if(NATIVE==null||!enabled())return new int[0];
        try{int[] f=(int[])NATIVE.projectedFont.invokeExact(scale);return f==null?new int[0]:f;}catch(Throwable e){off(e);return new int[0];}
    }
    static int formalHeaderHeight(double scale,int trailingHeight){
        if(NATIVE==null||!enabled())return 0;
        try{return (int)NATIVE.formalHeader.invokeExact(scale,trailingHeight);}catch(Throwable e){off(e);return 0;}
    }
    static int textWidth(Component c,String role,double scale){
        if(NATIVE==null||!enabled())return 0;
        try{return (int)NATIVE.textWidth.invokeExact(c,role,scale);}catch(Throwable e){off(e);return 0;}
    }
    /** Additive formal settings ABI is independent of the original bridge so
     * older compatible cores retain their V1 behavior rather than losing UI. */
    private record FormalApi(MethodHandle density,MethodHandle metrics,MethodHandle trailing,MethodHandle frame,
                             MethodHandle probe,MethodHandle columns,MethodHandle paint,MethodHandle fits){}
    private static final FormalApi FORMAL=bindFormal();
    private static FormalApi bindFormal(){
        try{
            Class<?> ui=Class.forName("com.qshop.client.presentation.ShopUi",false,RequesterPresentation.class.getClassLoader());
            var l=MethodHandles.publicLookup();Class<?> i=int.class,a=int[].class;
            return new FormalApi(
                l.findStatic(ui,"formalDensityCandidates",MethodType.methodType(int[][].class,double.class,boolean.class)),
                l.findStatic(ui,"formalMetrics",MethodType.methodType(a,double.class,a,i)),
                l.findStatic(ui,"formalTrailing",MethodType.methodType(a,a,i,i,a,a)),
                l.findStatic(ui,"formColumnsFrame",MethodType.methodType(a,i,i,i,i,i,i,i,i,i,i,i,i,i,i,i)),
                l.findStatic(ui,"formColumnsProbe",MethodType.methodType(a,i,i,i,i,i,i,i,i)),
                l.findStatic(ui,"formColumnsPlan",MethodType.methodType(a,i,i,i,i,i,i,i,i,i,a,a,a,a)),
                l.findStatic(ui,"formalHeaderV2",MethodType.methodType(boolean.class,GuiGraphics.class,Component.class,a,a,double.class,i,a)),
                l.findStatic(ui,"formalHeaderFits",MethodType.methodType(boolean.class,Component.class,a,a,double.class,i,a)));
        }catch(ReflectiveOperationException|LinkageError absent){return null;}
    }
    static int[][] formalDensities(){return formalDensities(1.0,true);}
    static int[][] formalDensities(double local,boolean reserve){
        if(FORMAL==null||!enabled())return new int[0][];
        try{int[][] a=(int[][])FORMAL.density.invokeExact(local,reserve);return a==null?new int[0][]:a;}
        catch(Throwable e){off(e);return new int[0][];}
    }
    static int[] formalMetrics(double local,int[] controls,int insetPx){
        if(FORMAL==null||!enabled())return null;
        try{return (int[])FORMAL.metrics.invokeExact(local,controls,insetPx);}catch(Throwable e){off(e);return null;}
    }
    static boolean formalHeaderFits(Component title,RequesterWorkspace.Rect band,int rowH,int physicalInset,int[] trailing){
        return formalHeaderFits(title,band,new RequesterWorkspace.Rect(band.x(),band.y(),band.w(),rowH),1.0,physicalInset,trailing);
    }
    static boolean formalHeaderFits(Component title,RequesterWorkspace.Rect band,RequesterWorkspace.Rect row,double local,int physicalInset,int[] trailing){
        if(FORMAL==null||!enabled()||band==null||row==null)return false;
        try{return (boolean)FORMAL.fits.invokeExact(title,RequesterWorkspace.tuples(band),RequesterWorkspace.tuples(row),local,physicalInset,trailing);}
        catch(Throwable e){return off(e);}
    }
    static boolean formalHeaderV2(GuiGraphics g,Component title,RequesterWorkspace.Rect band,int rowH,int physicalInset,int[] trailing){
        return formalHeaderV2(g,title,band,new RequesterWorkspace.Rect(band.x(),band.y(),band.w(),rowH),1.0,physicalInset,trailing);
    }
    static boolean formalHeaderV2(GuiGraphics g,Component title,RequesterWorkspace.Rect band,RequesterWorkspace.Rect row,double local,int physicalInset,int[] trailing){
        if(FORMAL==null||!enabled()||band==null||row==null)return false;
        try{return (boolean)FORMAL.paint.invokeExact(g,title,RequesterWorkspace.tuples(band),RequesterWorkspace.tuples(row),local,physicalInset,trailing);}
        catch(Throwable e){return off(e);}
    }
    static final RequesterWorkspace.Geometry GEOMETRY=new RequesterWorkspace.Geometry(){
        public int[] formalMetrics(int[] controls,int insetPx){
            return RequesterPresentation.formalMetrics(1.0,controls,insetPx);
        }
        public int[] formalTrailing(RequesterWorkspace.Rect r,int rowH,int peer,int[] widths,int[] heights){
            if(FORMAL==null||!enabled())return null;
            try{return (int[])FORMAL.trailing.invokeExact(RequesterWorkspace.tuples(r),rowH,peer,widths,heights);}catch(Throwable e){off(e);return null;}
        }
        public int[] formFrame(int sw,int sh,int pl,int pr,int ml,int mr,int pad,int gutter,int outer,int band,int after,int rail,int total){
            if(FORMAL==null||!enabled())return null;
            try{return (int[])FORMAL.frame.invokeExact(sw,sh,pl,pr,ml,mr,pad,gutter,outer,band,after,0,0,rail,total);}catch(Throwable e){off(e);return null;}
        }
        public int[] formProbe(RequesterWorkspace.Rect r,int gutter,int ml,int mr,int section){
            if(FORMAL==null||!enabled())return null;
            try{return (int[])FORMAL.probe.invokeExact(r.x(),r.y(),r.w(),r.h(),gutter,ml,mr,section);}catch(Throwable e){off(e);return null;}
        }
        public int[] formColumns(RequesterWorkspace.Rect r,int gutter,int ml,int mr,int section,int offset,int[] ah,int[] ag,int[] bh,int[] bg){
            if(FORMAL==null||!enabled())return null;
            try{return (int[])FORMAL.columns.invokeExact(r.x(),r.y(),r.w(),r.h(),gutter,ml,mr,section,offset,ah,ag,bh,bg);}catch(Throwable e){off(e);return null;}
        }
        public int[] panel(RequesterWorkspace.Rect r,int p,int rail,int head,int after,int foot,int before){
            if(NATIVE==null||!enabled())return null;
            try{return (int[])NATIVE.panel.invokeExact(r.x(),r.y(),r.w(),r.h(),p,rail,head,after,foot,before);}
            catch(Throwable e){off(e);return null;}
        }
        public int[] rows(RequesterWorkspace.Rect r,int offset,int[] heights,int[] gaps){
            if(NATIVE==null||!enabled())return null;
            try{return (int[])NATIVE.rows.invokeExact(r.x(),r.y(),r.w(),r.h(),offset,heights,gaps);}
            catch(Throwable e){off(e);return null;}
        }
        public int[] peers(RequesterWorkspace.Rect r,int count,int gap,int minimum,int preferred,String align){
            if(NATIVE==null||!enabled())return null;
            try{return (int[])NATIVE.peers.invokeExact(r.x(),r.y(),r.w(),r.h(),count,gap,minimum,preferred,align);}
            catch(Throwable e){off(e);return null;}
        }
        public int[] anchor(RequesterWorkspace.Rect r,int gap,int[] min,int[] pref,int[] max,int[] flags,int[] heights){
            if(NATIVE==null||!enabled())return null;
            try{return (int[])NATIVE.anchored.invokeExact(r.x(),r.y(),r.w(),r.h(),gap,min,pref,max,flags,heights);}
            catch(Throwable e){off(e);return null;}
        }
        public int[] fill(RequesterWorkspace.Rect r,int count,int gap,int minimum){
            if(NATIVE==null||!enabled())return null;
            try{return (int[])NATIVE.fillPeers.invokeExact(r.x(),r.y(),r.w(),r.h(),count,gap,minimum);}
            catch(Throwable e){off(e);return null;}
        }
        public int[] thumb(RequesterWorkspace.Rect r,int visible,int content,int offset){
            if(NATIVE==null||!enabled())return null;
            try{return (int[])NATIVE.thumb.invokeExact(r.x(),r.y(),r.w(),r.h(),visible,content,offset);}
            catch(Throwable e){off(e);return null;}
        }
        public int scrollOffset(RequesterWorkspace.Rect r,int visible,int content,int offset,double coordinate,double grab){
            if(NATIVE==null||!enabled())return offset;
            try{return (int)NATIVE.scrollOffset.invokeExact(r.x(),r.y(),r.w(),r.h(),visible,content,offset,coordinate,grab);}
            catch(Throwable e){off(e);return offset;}
        }
    };
    static Object capture(List<?> slots){
        if(NATIVE==null || !enabled())return null;
        try{return (Object)NATIVE.capture.invokeExact(slots);}catch(Throwable e){off(e);return null;}
    }
    static boolean apply(Object token,List<?> slots,int[] xy){
        if(NATIVE==null || token==null)return false;
        try{return (boolean)NATIVE.apply.invokeExact(token,slots,xy);}catch(Throwable e){return off(e);}
    }
    static boolean matches(Object token,List<?> slots){
        if(NATIVE==null || token==null)return false;
        try{return (boolean)NATIVE.matches.invokeExact(token,slots);}catch(Throwable e){return off(e);}
    }
    static boolean restore(Object token,List<?> slots){
        if(NATIVE==null || token==null)return false;
        try{return (boolean)NATIVE.restore.invokeExact(token,slots);}catch(Throwable e){return off(e);}
    }
    static boolean panelGlass(GuiGraphics g,int width,int height,int[] rects){
        if(NATIVE==null||!enabled())return false;
        try{return (boolean)NATIVE.glass.invokeExact(g,width,height,rects);}catch(Throwable e){return off(e);}
    }
    static boolean panelHeader(GuiGraphics g,Component title,int x,int y,int w,int h,double scale,int[] trailing){
        if(NATIVE==null||!enabled())return false;
        try{return (boolean)NATIVE.heading.invokeExact(g,title,x,y,w,h,scale,trailing);}catch(Throwable e){return off(e);}
    }
    static EditBox inputField(Font font,int x,int y,int w,int h,Component label,int cap){
        if(NATIVE==null||!enabled())return null;
        try{return (EditBox)NATIVE.inputField.invokeExact(font,x,y,w,h,label,cap);}catch(Throwable e){off(e);return null;}
    }
    static void closeScreen(){
        if(NATIVE!=null)try{NATIVE.close.invokeExact();}catch(Throwable e){off(e);}
    }
    private static Port bind() {
        try {
            Class<?> c=Class.forName("com.qshop.client.presentation.ShopUi",false,RequesterPresentation.class.getClassLoader());
            var l=MethodHandles.publicLookup();
            return new Handles(l.findStatic(c,"worldBackdropEnabled",MethodType.methodType(boolean.class)),
                l.findStatic(c,"draw",MethodType.methodType(boolean.class,GuiGraphics.class,String.class,int.class,int.class,int.class,int.class,int.class)),
                l.findStatic(c,"text",MethodType.methodType(boolean.class,GuiGraphics.class,Component.class,int.class,int.class,int.class,int.class,String.class,boolean.class,int.class)),
                l.findStatic(c,"color",MethodType.methodType(int.class,String.class,int.class)));
        } catch (ClassNotFoundException | NoSuchMethodException | IllegalAccessException | LinkageError e) {
            return null;
        }
    }
    private static boolean off(Throwable cause) {
        if(cause instanceof Error e && !(e instanceof LinkageError)) throw e;
        if(bridge!=null) { bridge=null;LOG.log(System.Logger.Level.WARNING,"Optional QShop presentation adapter disabled; using the original Requester UI.",cause); }
        return false;
    }
    static boolean enabled(){var b=bridge;return NATIVE!=null && b!=null && b.enabled();}
    static boolean draw(GuiGraphics g,String role,int x,int y,int w,int h,int flags){
        var b=bridge;return NATIVE!=null && b!=null && b.draw(g,role,x,y,w,h,flags);
    }
    static boolean text(GuiGraphics g,Component text,int x,int y,int w,int h,String role,boolean center,int argb){
        var b=bridge;return NATIVE!=null && b!=null && b.text(g,text,x,y,w,h,role,center,argb);
    }
    static int color(String role,int fallback){var b=bridge;return NATIVE==null||b==null?fallback:b.color(role,fallback);}
    static int state(boolean hovered,boolean selected,boolean enabled,boolean focused){
        return (hovered?HOVER:0)|(selected?SELECTED:0)|(!enabled?DISABLED:0)|(focused?FOCUS:0);
    }
    private RequesterPresentation() {}
}
