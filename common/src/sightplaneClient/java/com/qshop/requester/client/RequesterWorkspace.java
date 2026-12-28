package com.qshop.requester.client;

/** Local interpretation of the shared UI Lib workspace. Every rectangle uses the
 * real screen's logical coordinates, including the native slot hit locations. */
final class RequesterWorkspace {
    record Rect(int x,int y,int w,int h) {
        int right(){return x+w;} int bottom(){return y+h;}
        boolean inside(double mx,double my){return mx>=x&&mx<right()&&my>=y&&my<bottom();}
        boolean contains(Rect b){return b.w>0&&b.h>0&&b.x>=x&&b.y>=y&&b.right()<=right()&&b.bottom()<=bottom();}
        boolean intersects(Rect b){return x<b.right()&&right()>b.x&&y<b.bottom()&&bottom()>b.y;}
        Rect inset(int p){return new Rect(x+p,y+p,w-2*p,h-2*p);}
    }
    record Settings(Rect panel,Rect ownership,Rect avatar,Rect ownerName,Rect ownerStatus,Rect claim,
                    Rect targetTitle,Rect preview,Rect choose,Rect automation,Rect intervalLabel,Rect input,Rect unit,Rect notifications,
                    Rect[] toggles,Rect divider,boolean vertical) {}
    final Rect root,header,headerContent,container,inventory,heading,itemsTab,settingsTab,purchasedTitle,suppliedTitle,playerTitle;
    Settings settings;
    final int[] xy;
    final int pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,compact;
    final boolean stacked;

    private RequesterWorkspace(Rect root,Rect header,Rect container,Rect inventory,boolean stacked,
        int gx,int gy,int step,int px,int py,int hx,int hy,int pad,int peer,int caption,int stockReserve,int hairline,int outer,int section,int gutter,int control,int compact,int screenH) {
        this.root=root;this.header=header;this.container=container;this.inventory=inventory;
        this.stacked=stacked;this.pad=pad;this.peer=peer;this.caption=caption;
        this.stockReserve=stockReserve;this.hairline=hairline;
        this.outer=outer;this.section=section;this.gutter=gutter;this.control=control;this.compact=compact;
        // The panel header consumes one already-inset content band. Keep its
        // full-width bottom rule separated from the genuine navigation tabs.
        headerContent=header.inset(pad);
        int tabW=Math.min(86,Math.max(44,(headerContent.w-peer*2)/4));
        int tabH=Math.min(control,headerContent.h-peer-hairline);
        int tabY=headerContent.y;
        settingsTab=new Rect(headerContent.right()-tabW,tabY,tabW,tabH);
        itemsTab=new Rect(settingsTab.x-peer-tabW,tabY,tabW,tabH);
        heading=new Rect(headerContent.x,headerContent.y,itemsTab.x-peer-headerContent.x,headerContent.h-peer-hairline);
        // The very same rectangular content as each fixed native grid. The
        // rule ends before the standard peer gap and the first real slot.
        int headBand=stockReserve-peer;
        purchasedTitle=new Rect(gx-1,gy-stockReserve-1,72,headBand);
        suppliedTitle=new Rect(gx+step-1,purchasedTitle.y,72,headBand);
        playerTitle=new Rect(px-1,py-stockReserve-1,162,headBand);
        xy=new int[120];
        // All 60 bindings use the existing native slot index and inventory type.
        for(int k=0;k<24;k++){int j=k%12;set(k,gx+(k/12)*step+(j%4)*18,gy+(j/4)*18);}
        for(int k=0;k<27;k++)set(k+24,px+(k%9)*18,py+(k/9)*18);
        for(int k=0;k<9;k++)set(k+51,hx+k*18,hy);
        settings=makeSettings(root,header,pad,peer,caption,outer,section,gutter,control,0,screenH);
    }
    private void set(int i,int x,int y){xy[2*i]=x-root.x;xy[2*i+1]=y-root.y;}
    Rect nativeHit(int i){return new Rect(root.x+xy[2*i]-1,root.y+xy[2*i+1]-1,18,18);}
    Rect contentBounds(int page){return page==0?root:
            new Rect(root.x,root.y,root.w,Math.max(header.bottom(),settings.panel.bottom())-root.y);}
    int[] coordinates(){return xy.clone();}
    boolean enhanceSettingsHeaders(int headingH,int screenH){
        Settings revised=makeSettings(root,header,pad,peer,caption,outer,section,gutter,control,headingH,screenH);
        if(revised==null && control>compact)
            revised=makeSettings(root,header,pad,peer,caption,outer,section,gutter,compact,headingH,screenH);
        if(revised==null && section>peer)
            revised=makeSettings(root,header,pad,peer,caption,outer,peer,gutter,compact,headingH,screenH);
        if(revised==null)return false; // keep accepted compact base, never move the slot plane
        settings=revised;return true;
    }
    int[] glassRects(int page){
        return page==0?tuples(header,container,inventory):tuples(header,settings.panel());
    }
    static int[] tuples(Rect... rects){
        int[] a=new int[rects.length*4];
        for(int i=0;i<rects.length;i++){Rect r=rects[i];a[i*4]=r.x;a[i*4+1]=r.y;a[i*4+2]=r.w;a[i*4+3]=r.h;}
        return a;
    }

    static RequesterWorkspace from(int[] a,int width,int height,int pad,int peer,int caption,int stockReserve,int hairline,int outer,int section,int gutter,int control,int compact) {
        if(a==null||a.length!=24||a[0]<0||a[0]>1)return null;
        for(int i=1;i<a.length;i++)if(a[i]<0||a[i]>8192)return null;
        Rect root=rect(a,1),header=rect(a,5),storage=rect(a,9),player=rect(a,13);
        if(!new Rect(0,0,width,height).contains(root)||!root.contains(header)||!root.contains(storage)||!root.contains(player)||
                header.intersects(storage)||header.intersects(player)||storage.intersects(player))return null;
        var w=new RequesterWorkspace(root,header,storage,player,a[0]==1,a[17],a[18],a[19],a[20],a[21],a[22],a[23],
                pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,compact,height);
        if(w.settings==null && root.y>Math.max(0,outer)){
            int[] shifted=a.clone();
            int dy=root.y-Math.max(0,outer);
            for(int index:new int[]{2,6,10,14,18,21,23})shifted[index]-=dy;
            return from(shifted,width,height,pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,compact);
        }
        if(w.settings==null && control>compact)
            return from(a,width,height,pad,peer,caption,stockReserve,hairline,outer,section,gutter,compact,compact);
        if(w.settings==null && section>peer)
            return from(a,width,height,pad,peer,caption,stockReserve,hairline,outer,peer,gutter,control,compact);
        if(w.settings==null || !header.contains(w.headerContent)||!w.headerContent.contains(w.heading)||!w.headerContent.contains(w.itemsTab)||!w.headerContent.contains(w.settingsTab)
                ||!storage.contains(w.purchasedTitle)||!storage.contains(w.suppliedTitle)||!player.contains(w.playerTitle))return null;
        for(int k=0;k<60;k++){
            Rect hit=w.nativeHit(k);
            if(!(k<24?storage:player).contains(hit))return null;
            for(int j=0;j<k;j++)if(hit.intersects(w.nativeHit(j)))return null;
            if(hit.intersects(w.purchasedTitle)||hit.intersects(w.suppliedTitle)||hit.intersects(w.playerTitle))return null;
        }
        return w;
    }
    private static Rect rect(int[] a,int i){return new Rect(a[i],a[i+1],a[i+2],a[i+3]);}
    private static Settings makeSettings(Rect root,Rect header,int pad,int gap,int caption,int outer,int section,int gutter,int control,int headingH,int screenH) {
        int panelY=header.bottom()+gap;
        boolean side=root.w-2*pad-gutter>=300;
        int cw=side?(root.w-2*pad-gutter)/2:root.w-2*pad;
        if(cw<150)return null;
        int left=root.x+pad, right=side?left+cw+gutter:left;
        int y=panelY+pad;
        int line=Math.max(9,caption-3), row=Math.max(control,line+gap), avatarSize=20;
        int headH=Math.max(line,headingH);
        Rect ownership=new Rect(left,y,cw,headH);y+=headH+gap;
        int ownerRow=Math.max(avatarSize,Math.max(row,2*line));
        Rect avatar=new Rect(left,y+(ownerRow-avatarSize)/2,avatarSize,avatarSize);
        int claimW=Math.min(64,Math.max(42,cw/3));
        Rect claim=new Rect(left+cw-claimW,y+(ownerRow-row)/2,claimW,row);
        int textY=y+(ownerRow-2*line)/2;
        Rect ownerName=new Rect(avatar.right()+gap,textY,claim.x-gap-avatar.right()-gap,line);
        Rect ownerStatus=new Rect(ownerName.x,textY+line,ownerName.w,line);
        y+=ownerRow+section;
        Rect targetTitle=new Rect(left,y,cw,headH); y+=headH+gap;
        Rect preview=new Rect(left,y,cw,Math.max(30,3*line));y=preview.bottom()+gap;
        Rect choose=new Rect(left,y,cw,row);y=choose.bottom();
        int automY=side?panelY+pad:y+section;
        Rect automation=new Rect(right,automY,cw,headH); automY+=headH+gap;
        Rect intervalLabel=new Rect(right,automY,cw,line); automY+=line+gap;
        int unitW=Math.max(56,cw/3);
        Rect input=new Rect(right,automY,cw-unitW-gap,row),unit=new Rect(input.right()+gap,automY,unitW,row);
        automY=input.bottom()+section;
        Rect notifications=new Rect(right,automY,cw,headH);automY=notifications.bottom()+gap;
        Rect[] toggles=new Rect[3];
        for(int i=0;i<3;i++){toggles[i]=new Rect(right,automY,cw,row);automY+=row+gap;}
        int end=Math.max(y,automY-gap)+pad;
        Rect panel=new Rect(root.x,panelY,root.w,end-panelY);
        if(panel.bottom()+Math.min(outer,4)>screenH)return null;
        Rect divider=side?new Rect(left+cw,panelY+pad,gutter,Math.max(1,panel.h-2*pad))
                         :new Rect(left,automation.y-Math.max(1,section/2),cw,1);
        return new Settings(panel,ownership,avatar,ownerName,ownerStatus,claim,targetTitle,preview,choose,automation,intervalLabel,input,unit,notifications,toggles,divider,side);
    }
}
