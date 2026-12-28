package com.qshop.requester.client;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.gui.GuiGraphics;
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
    static boolean enabled(){var b=bridge;return b!=null && b.enabled();}
    static boolean draw(GuiGraphics g,String role,int x,int y,int w,int h,int flags){
        var b=bridge;return b!=null && b.draw(g,role,x,y,w,h,flags);
    }
    static boolean text(GuiGraphics g,Component text,int x,int y,int w,int h,String role,boolean center,int argb){
        var b=bridge;return b!=null && b.text(g,text,x,y,w,h,role,center,argb);
    }
    static int metric(String role,int fallback){var b=bridge;return b==null?fallback:b.metric(role,fallback);}
    static int color(String role,int fallback){var b=bridge;return b==null?fallback:b.color(role,fallback);}
    static int state(boolean hovered,boolean selected,boolean enabled,boolean focused){
        return (hovered?HOVER:0)|(selected?SELECTED:0)|(!enabled?DISABLED:0)|(focused?FOCUS:0);
    }
    private RequesterPresentation() {}
}
