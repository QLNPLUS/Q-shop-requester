package com.qshop.requester.client;

/** A roster page of up to six genuine shop records; all rectangles are shared by
 * native Buttons and drawing. The modal is the only resting surface. */
record RequesterMerchantLayout(RequesterWorkspace.Rect panel,RequesterWorkspace.Rect heading,
    RequesterWorkspace.Rect pageLabel,RequesterWorkspace.Rect divider,RequesterWorkspace.Rect[] rows,
    RequesterWorkspace.Rect prev,RequesterWorkspace.Rect next,RequesterWorkspace.Rect cancel,int pad,int peer) {
    RequesterWorkspace.Rect headerBand(){
        return new RequesterWorkspace.Rect(heading.x(),heading.y(),panel.w()-2*pad,heading.h());
    }
    /** Same centered, individually rounded and clipped actual GUI edges as
     * QShopScreen's root glass. Never scale the already projected rectangle. */
    static RequesterWorkspace.Rect screenRect(RequesterWorkspace.Rect r,int width,int height,double scale){
        if(r==null||width<1||height<1||!Double.isFinite(scale)||scale<=0)return null;
        int x=edge(r.x(),width,scale),y=edge(r.y(),height,scale);
        int right=edge(r.right(),width,scale),bottom=edge(r.bottom(),height,scale);
        return right>x&&bottom>y?new RequesterWorkspace.Rect(x,y,right-x,bottom-y):null;
    }
    private static int edge(int value,int viewport,double scale){
        double center=viewport/2.0;
        return Math.max(0,Math.min(viewport,(int)Math.round(center+(value-center)*scale)));
    }
    static int requiredHeight(int pad,int peer,int control){
        int row=Math.max(20,control),footer=Math.max(14,control),head=Math.max(18,control);
        return 2*pad+head+2*peer+row*6+Math.max(1,peer/2)*5+footer;
    }
    static RequesterMerchantLayout fit(int x,int y,int w,int h,int pad,int peer,int control){
        int innerW=w-2*pad,headH=Math.max(18,control),footerH=Math.max(14,control);
        int footerY=y+h-pad-footerH, rowTop=y+pad+headH+peer;
        int rowGap=Math.max(1,peer/2);
        int pitch=(footerY-peer-rowTop+rowGap)/6;
        int rowH=pitch-rowGap;
        if(innerW<180||rowH<Math.max(20,control))return null;
        int peerW=(innerW-2*peer)/3;
        if(peerW<35)return null;
        var panel=new RequesterWorkspace.Rect(x,y,w,h);
        var heading=new RequesterWorkspace.Rect(x+pad,y+pad,innerW-54,headH);
        var page=new RequesterWorkspace.Rect(x+w-pad-50,y+pad,50,Math.max(1,headH-peer-1));
        var divider=new RequesterWorkspace.Rect(x+pad,rowTop-peer,innerW,1);
        var rows=new RequesterWorkspace.Rect[6];
        for(int i=0;i<rows.length;i++)rows[i]=new RequesterWorkspace.Rect(x+pad,rowTop+i*pitch,innerW,rowH);
        int start=x+pad+(innerW-3*peerW-2*peer)/2;
        var prev=new RequesterWorkspace.Rect(start,footerY,peerW,footerH);
        var next=new RequesterWorkspace.Rect(prev.right()+peer,footerY,peerW,footerH);
        var cancel=new RequesterWorkspace.Rect(next.right()+peer,footerY,peerW,footerH);
        return new RequesterMerchantLayout(panel,heading,page,divider,rows,prev,next,cancel,pad,peer);
    }
}
