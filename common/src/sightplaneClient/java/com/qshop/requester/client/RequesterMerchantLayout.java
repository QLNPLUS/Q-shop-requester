package com.qshop.requester.client;

/** A roster page of up to six genuine shop records; all rectangles are shared by
 * native Buttons and drawing. The modal is the only resting surface. */
record RequesterMerchantLayout(RequesterWorkspace.Rect panel,RequesterWorkspace.Rect heading,
    RequesterWorkspace.Rect pageLabel,RequesterWorkspace.Rect divider,RequesterWorkspace.Rect[] rows,RequesterWorkspace.Rect[] mediaIcons,RequesterWorkspace.Rect[] rowLabels,RequesterWorkspace.Rect[] rowArrows,
    RequesterWorkspace.Rect prev,RequesterWorkspace.Rect next,RequesterWorkspace.Rect cancel,RequesterWorkspace.Rect prevIcon,RequesterWorkspace.Rect nextIcon,int pad,int peer,int physicalInset,int rowH,int afterSection) {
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
    static int requiredHeight(int pad,int peer,int control,int head,int glyph){
        return 2*pad+head+peer+Math.max(control,Math.max(16,glyph)+2*peer)*6+peer*5+peer+control;
    }
    static int requiredHeightFormal(int pad,int peer,int control,int head,int glyph,int afterSection){
        return 2*pad+head+afterSection+Math.max(control,Math.max(16,glyph)+2*peer)*6+peer*5+afterSection+control;
    }
    static RequesterMerchantLayout fit(int x,int y,int w,int h,int pad,int peer,int control,int head,int glyph,int pageHeight,int pageText,int footerText,RequesterWorkspace.Geometry geo){
        return fit(x,y,w,h,pad,peer,control,head,glyph,pageHeight,pageText,footerText,0,0,peer,geo);
    }
    static RequesterMerchantLayout fit(int x,int y,int w,int h,int pad,int peer,int control,int head,int glyph,int pageHeight,int pageText,int footerText,
                                       int physicalInset,int rowH,int afterSection,RequesterWorkspace.Geometry geo){
        var panel=new RequesterWorkspace.Rect(x,y,w,h);
        int[] plan=geo.panel(panel,pad,0,head,afterSection,control,afterSection);
        if(!RequesterWorkspace.validPanel(plan))return null;
        var content=RequesterWorkspace.rect(plan,0);
        var band=RequesterWorkspace.rect(plan,4);
        var body=RequesterWorkspace.rect(plan,8);
        var footer=RequesterWorkspace.rect(plan,12);
        int merchantRowH=Math.max(control,Math.max(16,glyph)+2*peer);
        if(content.w()<180||body.h()<merchantRowH*6+peer*5)return null;
        int[] rowsH={merchantRowH,merchantRowH,merchantRowH,merchantRowH,merchantRowH,merchantRowH},gaps={0,peer,peer,peer,peer,peer};
        int[] receipt=geo.rows(body,0,rowsH,gaps);
        if(receipt==null||receipt.length!=27||receipt[1]!=0||receipt[2]!=0)return null;
        var rows=new RequesterWorkspace.Rect[6];
        for(int i=0;i<rows.length;i++)rows[i]=RequesterWorkspace.rect(receipt,3+i*4);
        int pageW=Math.max(1,pageText+2*peer);
        RequesterWorkspace.Rect heading,page;
        if(physicalInset==0){
            int[] headingParts=geo.anchor(band,peer,new int[]{1,pageW},new int[]{1,pageW},new int[]{band.w(),pageW},new int[]{3,2},new int[]{0,pageHeight});
            if(headingParts==null||headingParts.length!=8)return null;
            heading=RequesterWorkspace.rect(headingParts,0);page=RequesterWorkspace.rect(headingParts,4);
        }else{
            int[] trailing=geo.formalTrailing(band,rowH,peer,new int[]{pageW},new int[]{pageHeight});
            if(trailing==null||trailing.length!=4)return null;
            page=RequesterWorkspace.rect(trailing,0);
            heading=new RequesterWorkspace.Rect(band.x(),band.y(),page.x()-band.x()-peer,band.h());
            if(!band.contains(page)||heading.w()<=0)return null;
        }
        var divider=new RequesterWorkspace.Rect(band.x(),band.bottom()-1,band.w(),1);
        var icons=new RequesterWorkspace.Rect[6];var labels=new RequesterWorkspace.Rect[6];var arrows=new RequesterWorkspace.Rect[6];
        for(int i=0;i<6;i++){
            int[] rowPlan=geo.panel(rows[i],peer,0,0,0,0,0);
            if(!RequesterWorkspace.validPanel(rowPlan))return null;
            var inner=RequesterWorkspace.rect(rowPlan,0);
            int[] parts=geo.anchor(inner,peer,new int[]{16,1,glyph},new int[]{16,1,glyph},new int[]{16,inner.w(),glyph},new int[]{0,1,0},new int[]{16,0,glyph});
            if(parts==null||parts.length!=12)return null;
            icons[i]=RequesterWorkspace.rect(parts,0);labels[i]=RequesterWorkspace.rect(parts,4);arrows[i]=RequesterWorkspace.rect(parts,8);
        }
        int[] buttons=geo.fill(footer,3,peer,Math.max(glyph,footerText)+2*peer);
        if(buttons==null||buttons.length!=12)return null;
        var prev=RequesterWorkspace.rect(buttons,0);var next=RequesterWorkspace.rect(buttons,4);var cancel=RequesterWorkspace.rect(buttons,8);
        int[] pa=geo.peers(prev,1,0,glyph,glyph,"CENTER"),na=geo.peers(next,1,0,glyph,glyph,"CENTER");
        if(pa==null||pa.length!=4||na==null||na.length!=4)return null;
        var prevIcon=RequesterWorkspace.rect(pa,0);var nextIcon=RequesterWorkspace.rect(na,0);
        return new RequesterMerchantLayout(panel,heading,page,divider,rows,icons,labels,arrows,prev,next,cancel,prevIcon,nextIcon,pad,peer,physicalInset,rowH,afterSection);
    }
}
