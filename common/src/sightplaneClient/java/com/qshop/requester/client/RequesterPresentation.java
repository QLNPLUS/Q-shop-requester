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
        int metric(String role,int fallback);
    }
    private record Handles(MethodHandle active,MethodHandle surface,MethodHandle caption,MethodHandle ink,MethodHandle spacing) implements Port {
        public boolean enabled() { try { return (boolean)active.invokeExact(); } catch(Throwable e){ return off(e); } }
        public boolean draw(GuiGraphics g,String role,int x,int y,int w,int h,int state) {
            try {return (boolean)surface.invokeExact(g,role,x,y,w,h,state);} catch(Throwable e){return off(e);}
        }
        public boolean text(GuiGraphics g,Component label,int x,int y,int w,int h,String role,boolean centered,int argb) {
            try {return (boolean)caption.invokeExact(g,label,x,y,w,h,role,centered,argb);} catch(Throwable e){return off(e);}
        }
        public int metric(String role,int fallback){try{return (int)spacing.invokeExact(role,fallback);}catch(Throwable e){off(e);return fallback;}}
        public int color(String role,int legacy) {
            try {return (int)ink.invokeExact(role,legacy);} catch(Throwable e){off(e);return legacy;}
        }
    }
    private static volatile Port bridge=bind();
    // This API is resolved separately so a manual opt-out or a rendering
    // incompatibility can never prevent restoring real menu positions.
    private record NativeApi(MethodHandle workspace,MethodHandle capture,MethodHandle apply,
                             MethodHandle matches,MethodHandle restore,MethodHandle glass,MethodHandle heading,MethodHandle inputField,MethodHandle close, MethodHandle density, MethodHandle controlHeight, MethodHandle headingCap, MethodHandle lineHeight, MethodHandle panel, MethodHandle rows, MethodHandle peers, MethodHandle anchored, MethodHandle fillPeers, MethodHandle textWidth, MethodHandle thumb, MethodHandle scrollOffset) {}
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
                l.findStatic(ui,"controlHeight",MethodType.methodType(int.class,double.class)),
                l.findStatic(ui,"headingCap",MethodType.methodType(int.class,double.class)),
                l.findStatic(ui,"descriptionLineHeight",MethodType.methodType(int.class,double.class)),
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
    private static int resolved(MethodHandle method,double scale){
        if(NATIVE==null||!enabled())return 0;
        try{return (int)method.invokeExact(scale);}catch(Throwable e){off(e);return 0;}
    }
    static int controlHeight(double scale){return NATIVE==null?0:resolved(NATIVE.controlHeight,scale);}
    static int headingCap(double scale){return NATIVE==null?0:resolved(NATIVE.headingCap,scale);}
    static int lineHeight(double scale){return NATIVE==null?0:resolved(NATIVE.lineHeight,scale);}
    static int textWidth(Component c,String role,double scale){
        if(NATIVE==null||!enabled())return 0;
        try{return (int)NATIVE.textWidth.invokeExact(c,role,scale);}catch(Throwable e){off(e);return 0;}
    }
    static final RequesterWorkspace.Geometry GEOMETRY=new RequesterWorkspace.Geometry(){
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
            return new Handles(l.findStatic(c,"enabled",MethodType.methodType(boolean.class)),
                l.findStatic(c,"draw",MethodType.methodType(boolean.class,GuiGraphics.class,String.class,int.class,int.class,int.class,int.class,int.class)),
                l.findStatic(c,"text",MethodType.methodType(boolean.class,GuiGraphics.class,Component.class,int.class,int.class,int.class,int.class,String.class,boolean.class,int.class)),
                l.findStatic(c,"color",MethodType.methodType(int.class,String.class,int.class)),
                l.findStatic(c,"metric",MethodType.methodType(int.class,String.class,int.class)));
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
    static int metric(String role,int fallback){var b=bridge;return NATIVE==null||b==null?fallback:b.metric(role,fallback);}
    static int color(String role,int fallback){var b=bridge;return NATIVE==null||b==null?fallback:b.color(role,fallback);}
    static int state(boolean hovered,boolean selected,boolean enabled,boolean focused){
        return (hovered?HOVER:0)|(selected?SELECTED:0)|(!enabled?DISABLED:0)|(focused?FOCUS:0);
    }
    private RequesterPresentation() {}
}
