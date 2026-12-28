package com.qshop.requester.client;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;

final class RequesterTheme {
    private RequesterTheme(){}
    static boolean items(GuiGraphics g,int x,int y,Iterable<Slot> realSlots){
        if(!RequesterPresentation.draw(g,"panel",x,y,176,166,0))return false;
        for (Slot slot : realSlots)
            if(slot.isActive()) RequesterPresentation.draw(g,"slot",x+slot.x-1,y+slot.y-1,18,18,0);
        return true;
    }
    static boolean settings(GuiGraphics g,int x,int y,RequesterFormPlan p){
        if(p==null)return false;
        if(!p.split())return RequesterPresentation.draw(g,"panel",x,y,176,p.pageHeight(),0);
        if(!RequesterPresentation.draw(g,"panel",x+p.ownerX(),y,176,p.ownerH(),0))return false;
        RequesterPresentation.draw(g,"panel",x+p.timingX(),y,176,p.timingH(),0);
        return true;
    }
    static boolean button(GuiGraphics g,int x,int y,int w,int h,Component label,boolean hot,boolean enabled){
        int flags=RequesterPresentation.state(hot,false,enabled,false);
        if(!RequesterPresentation.draw(g,"button",x,y,w,h,flags))return false;
        RequesterPresentation.text(g,label,x+2,y,Math.max(1,w-4),h,"body",true,RequesterPresentation.color(enabled?"text":"muted",0xffffffff));
        return true;
    }
}
