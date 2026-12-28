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
    static int requiredHeight(int pad,int peer,int control,int head){
        return 2*pad+head+peer+Math.max(20,control)*6+peer*5+peer+control;
    }
    static RequesterMerchantLayout fit(int x,int y,int w,int h,int pad,int peer,int control,int head,RequesterWorkspace.Geometry geo){
        var panel=new RequesterWorkspace.Rect(x,y,w,h);
        int[] plan=geo.panel(panel,pad,0,head,peer,control,peer);
        if(!RequesterWorkspace.validPanel(plan))return null;
        var content=RequesterWorkspace.rect(plan,0);
        var band=RequesterWorkspace.rect(plan,4);
        var body=RequesterWorkspace.rect(plan,8);
        var footer=RequesterWorkspace.rect(plan,12);
        if(content.w()<180||footer.w()<105||body.h()<Math.max(20,control)*6+peer*5)return null;
        int rowH=Math.max(20,control);
        int[] rowsH={rowH,rowH,rowH,rowH,rowH,rowH},gaps={0,peer,peer,peer,peer,peer};
        int[] receipt=geo.rows(body,0,rowsH,gaps);
        if(receipt==null||receipt.length!=27||receipt[1]!=0||receipt[2]!=0)return null;
        var rows=new RequesterWorkspace.Rect[6];
        for(int i=0;i<rows.length;i++)rows[i]=RequesterWorkspace.rect(receipt,3+i*4);
        int pageW=Math.min(50,content.w()/3);
        var heading=new RequesterWorkspace.Rect(band.x(),band.y(),band.w()-pageW-peer,band.h());
        var page=new RequesterWorkspace.Rect(band.right()-pageW,band.y(),pageW,Math.max(1,head-peer-1));
        var divider=new RequesterWorkspace.Rect(band.x(),band.bottom()-1,band.w(),1);
        int[] buttons=geo.peers(footer,3,peer,35,footer.w(),"CENTER");
        if(buttons==null||buttons.length!=12)return null;
        var prev=RequesterWorkspace.rect(buttons,0);
        var next=RequesterWorkspace.rect(buttons,4);
        var cancel=RequesterWorkspace.rect(buttons,8);
        return new RequesterMerchantLayout(panel,heading,page,divider,rows,prev,next,cancel,pad,peer);
    }
}
