package com.qshop.requester.client;

/** Native Requester domain adapter. Generic framed content, row projection and
 * scrollbar geometry are receipts from Sightplane UI Lib via the optional host. */
final class RequesterWorkspace {
    record Rect(int x,int y,int w,int h) {
        int right(){return x+w;} int bottom(){return y+h;}
        boolean inside(double mx,double my){return mx>=x&&mx<right()&&my>=y&&my<bottom();}
        boolean contains(Rect b){return b.w>0&&b.h>0&&b.x>=x&&b.y>=y&&b.right()<=right()&&b.bottom()<=bottom();}
        boolean intersects(Rect b){return x<b.right()&&right()>b.x&&y<b.bottom()&&bottom()>b.y;}
    }
    interface Geometry {
        int[] panel(Rect frame,int p,int rail,int head,int after,int foot,int before);
        int[] rows(Rect viewport,int offset,int[] heights,int[] gaps);
        int[] peers(Rect row,int count,int gap,int minimum,int preferred,String align);
        int[] fill(Rect row,int count,int gap,int minimum);
        int[] anchor(Rect row,int gap,int[] min,int[] preferred,int[] max,int[] flags,int[] heights);
        int[] thumb(Rect rail,int visible,int content,int offset);
        int scrollOffset(Rect rail,int visible,int content,int offset,double coordinate,double grab);
        // Additive optional V2 receipts; old core/Lib still use the proven V1 path.
        default int[] formalMetrics(int[] controls,int insetPx){return new int[0];}
        default int[] formalTrailing(Rect band,int rowH,int peer,int[] widths,int[] heights){return new int[0];}
        default int[] formFrame(int screenW,int screenH,int prefL,int prefR,int minL,int minR,int pad,int gutter,int outer,int band,int after,int rail,int natural){return new int[0];}
        default int[] formProbe(Rect body,int gutter,int minL,int minR,int section){return new int[0];}
        default int[] formColumns(Rect body,int gutter,int minL,int minR,int section,int offset,int[] ah,int[] ag,int[] bh,int[] bg){return new int[0];}
    }
    record FormalPage(Rect frame,Rect content,Rect band,Rect body,Rect rail,Rect firstTab,Rect secondTab,
                      int densityPx,int rowH,int nestedRowH,int afterSection,boolean stacked) {}
    record Settings(Rect panel,Rect viewport,Rect rail,int maximum,int total,int offset,
                    Rect ownership,Rect avatar,Rect ownerName,Rect ownerStatus,Rect claim,
                    Rect targetTitle,Rect preview,Rect previewIcon,Rect[] previewText,Rect[] previewPlain,Rect choose,Rect automation,Rect intervalLabel,Rect input,Rect unit,Rect notifications,
                    Rect[] toggles,Rect[] toggleLabels,Rect[] toggleChecks,Rect divider,boolean vertical) {
        boolean visible(Rect r){return viewport.contains(r);}
    }
    final Rect root,header,headerContent,container,inventory,heading,itemsTab,settingsTab,purchasedTitle,suppliedTitle,playerTitle;
    Settings settings;
    FormalPage formalPage;
    final int[] xy;
    final int pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,railWidth,headingH,screenH,bodyCap;
    final int claimText,unitText,tabText,chooseText,toggleText,headingText,headingCap;
    final boolean stacked,modal;
    final int screenW,physicalInset;
    final Geometry geometry;

    private RequesterWorkspace(Rect root,Rect header,Rect container,Rect inventory,boolean stacked,boolean modal,
        int gx,int gy,int step,int px,int py,int hx,int hy,int pad,int peer,int caption,int stockReserve,int hairline,int outer,int section,int gutter,int control,int railWidth,int headingH,int screenH,int bodyCap,int claimText,int unitText,int tabText,int chooseText,int toggleText,int headingText,int headingCap,int screenW,int physicalInset,Geometry geometry) {
        this.root=root;this.header=header;this.container=container;this.inventory=inventory;
        this.stacked=stacked;this.modal=modal;this.pad=pad;this.peer=peer;this.caption=caption;
        this.stockReserve=stockReserve;this.hairline=hairline;
        this.outer=outer;this.section=section;this.gutter=gutter;this.control=control;
        this.bodyCap=bodyCap;this.claimText=claimText;this.unitText=unitText;this.tabText=tabText;
        this.chooseText=chooseText;this.toggleText=toggleText;this.headingText=headingText;this.headingCap=headingCap;
        this.railWidth=railWidth;this.headingH=headingH;this.screenH=screenH;this.screenW=screenW;this.physicalInset=physicalInset;this.geometry=geometry;
        int[] plan=geometry.panel(header,pad,0,0,0,0,0);
        headerContent=validPanel(plan)?rect(plan,0):new Rect(0,0,0,0);
        int tabW=Math.max(1,tabText+2*peer);
        int tabH=control;
        int[] tabs=geometry.peers(new Rect(headerContent.x,headerContent.y,headerContent.w,tabH),2,peer,tabW,tabW,"END");
        itemsTab=tabs!=null&&tabs.length==8?rect(tabs,0):new Rect(0,0,0,0);
        settingsTab=tabs!=null&&tabs.length==8?rect(tabs,4):new Rect(0,0,0,0);
        heading=new Rect(headerContent.x,headerContent.y,itemsTab.x-peer-headerContent.x,headerContent.h-peer-hairline);
        // Native fixed grids keep exactly their real 18-unit frames. The shared
        // workspace centers an unequal-width group on stacked pages; titles
        // follow that actual native grid rather than fake a ninth slot.
        if(modal){
            purchasedTitle=suppliedTitle=playerTitle=new Rect(0,0,0,0);
            xy=new int[0]; // Settings never owns, simulates, or moves parent's native slot coordinates.
        }else{
            int headBand=stockReserve-peer;
            purchasedTitle=new Rect(gx-1,gy-stockReserve-1,72,headBand);
            suppliedTitle=new Rect(gx+step-1,purchasedTitle.y,72,headBand);
            playerTitle=new Rect(px-1,py-stockReserve-1,162,headBand);
            xy=new int[120];
            for(int k=0;k<24;k++){int j=k%12;set(k,gx+(k/12)*step+(j%4)*18,gy+(j/4)*18);}
            for(int k=0;k<27;k++)set(k+24,px+(k%9)*18,py+(k/9)*18);
            for(int k=0;k<9;k++)set(k+51,hx+k*18,hy);
        }
        settings=makeSettings(0);
    }
    private void set(int i,int x,int y){xy[2*i]=x-root.x;xy[2*i+1]=y-root.y;}
    Rect nativeHit(int i){return new Rect(root.x+xy[2*i]-1,root.y+xy[2*i+1]-1,18,18);}
    Rect contentBounds(int page){return page==0?root:formalPage!=null?formalPage.frame:
            new Rect(root.x,root.y,root.w,Math.max(header.bottom(),settings.panel.bottom())-root.y);}
    Rect navBand(int page){return page==1&&formalPage!=null?formalPage.band:headerContent;}
    Rect navTab(int page,int tab){return page==1&&formalPage!=null?(tab==0?formalPage.firstTab:formalPage.secondTab):(tab==0?itemsTab:settingsTab);}
    Rect navFallbackHeading(int page){if(page!=1||formalPage==null)return heading;Rect b=formalPage.band;
        return new Rect(b.x,b.y,Math.max(1,formalPage.firstTab.x-peer-b.x),formalPage.rowH); }
    int[] coordinates(){return xy.clone();}
    boolean enhanceSettingsHeaders(int ignored,int screenH){return settings!=null;}
    void settingsScroll(int offset){
        Settings revised=makeSettings(Math.max(0,Math.min(settings.maximum,offset)));
        if(revised!=null)settings=revised;
    }
    Rect thumb(){
        int[] a=geometry.thumb(settings.rail,settings.viewport.h,settings.total,settings.offset);
        return a!=null&&a.length==4?rect(a,0):new Rect(0,0,0,0);
    }
    int scrollFromThumb(double coordinate,double grab){
        return geometry.scrollOffset(settings.rail,settings.viewport.h,settings.total,settings.offset,coordinate,grab);
    }
    int[] glassRects(int page){return page==1&&formalPage!=null?tuples(formalPage.frame):modal?tuples(contentBounds(1)):page==0?tuples(header,container,inventory):tuples(header,settings.panel());}
    static int[] tuples(Rect... rects){
        int[] a=new int[rects.length*4];
        for(int i=0;i<rects.length;i++){Rect r=rects[i];a[i*4]=r.x;a[i*4+1]=r.y;a[i*4+2]=r.w;a[i*4+3]=r.h;}
        return a;
    }
    static RequesterWorkspace from(int[] a,int width,int height,int pad,int peer,int caption,int stockReserve,int hairline,int outer,int section,int gutter,int control,int railWidth,int headingH,int bodyCap,int claimText,int unitText,int tabText,int chooseText,int toggleText,int headingText,int headingCap,Geometry geo) {
        return from(a,width,height,pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,railWidth,headingH,bodyCap,claimText,unitText,tabText,chooseText,toggleText,headingText,headingCap,0,geo);
    }
    static RequesterWorkspace from(int[] a,int width,int height,int pad,int peer,int caption,int stockReserve,int hairline,int outer,int section,int gutter,int control,int railWidth,int headingH,int bodyCap,int claimText,int unitText,int tabText,int chooseText,int toggleText,int headingText,int headingCap,int physicalInset,Geometry geo) {
        if(a==null||a.length!=24||a[0]<0||a[0]>1||geo==null||pad<1||railWidth<1||railWidth>pad)return null;
        for(int i=1;i<a.length;i++)if(a[i]<0||a[i]>8192)return null;
        Rect root=rect(a,1),header=rect(a,5),storage=rect(a,9),player=rect(a,13);
        if(physicalInset!=0){
            // Keep every previously valid independent native Items layout.
            // V1 occasionally moved its item origin upward for settings. V2
            // gives that form its own frame, but must not silently move items.
            var old=from(a,width,height,pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,railWidth,headingH,
                    bodyCap,claimText,unitText,tabText,chooseText,toggleText,headingText,headingCap,0,geo);
            if(old!=null&&old.root.y()!=root.y()){
                int[] shifted=a.clone();int dy=old.root.y()-root.y();
                for(int index:new int[]{2,6,10,14,18,21,23})shifted[index]+=dy;
                return from(shifted,width,height,pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,railWidth,headingH,
                    bodyCap,claimText,unitText,tabText,chooseText,toggleText,headingText,headingCap,physicalInset,geo);
            }
        }
        if(!new Rect(0,0,width,height).contains(root)||!root.contains(header)||!root.contains(storage)||!root.contains(player)||
                header.intersects(storage)||header.intersects(player)||storage.intersects(player))return null;
        var w=new RequesterWorkspace(root,header,storage,player,a[0]==1,false,a[17],a[18],a[19],a[20],a[21],a[22],a[23],
                pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,railWidth,headingH,height,bodyCap,claimText,unitText,tabText,chooseText,toggleText,headingText,headingCap,width,physicalInset,geo);
        if(w.settings==null&&physicalInset==0&&root.y>outer){
            int[] shifted=a.clone();int dy=root.y-outer;
            for(int index:new int[]{2,6,10,14,18,21,23})shifted[index]-=dy;
            return from(shifted,width,height,pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,railWidth,headingH,bodyCap,claimText,unitText,tabText,chooseText,toggleText,headingText,headingCap,physicalInset,geo);
        }
        if(w.settings==null||!header.contains(w.headerContent)||!w.headerContent.contains(w.heading)||!w.headerContent.contains(w.itemsTab)||!w.headerContent.contains(w.settingsTab)||w.headerContent.bottom()-w.settingsTab.bottom()<peer+hairline
                ||!storage.contains(w.purchasedTitle)||!storage.contains(w.suppliedTitle)||!player.contains(w.playerTitle))return null;
        int[] storagePlan=geo.panel(storage,pad,0,0,0,0,0), playerPlan=geo.panel(player,pad,0,0,0,0,0);
        if(!validPanel(storagePlan)||!validPanel(playerPlan))return null;
        Rect storageContent=rect(storagePlan,0), playerContent=rect(playerPlan,0);
        for(int k=0;k<60;k++){
            Rect hit=w.nativeHit(k);
            if(!(k<24?storageContent:playerContent).contains(hit))return null;
            for(int j=0;j<k;j++)if(hit.intersects(w.nativeHit(j)))return null;
            if(hit.intersects(w.purchasedTitle)||hit.intersects(w.suppliedTitle)||hit.intersects(w.playerTitle))return null;
        }
        if(!storageContent.contains(w.purchasedTitle)||!storageContent.contains(w.suppliedTitle)||!playerContent.contains(w.playerTitle))return null;
        return w;
    }
    /** The secondary business form has its own fixed responsive geometry and
     * no real or simulated inventory grid. The same shared row planner and
     * measured controls are used, centered over the live parent canvas. */
    static RequesterWorkspace modal(int width,int height,int pad,int peer,int line,int titleH,int hairline,int outer,int section,int gutter,
                                    int control,int rail,int headingH,int bodyCap,int claimText,int unitText,int tabText,int chooseText,int toggleText,int headingText,int headingCap,Geometry geo){
        return modal(width,height,pad,peer,line,titleH,hairline,outer,section,gutter,control,rail,headingH,bodyCap,claimText,unitText,tabText,chooseText,toggleText,headingText,headingCap,0,geo);
    }
    static RequesterWorkspace modal(int width,int height,int pad,int peer,int line,int titleH,int hairline,int outer,int section,int gutter,
                                    int control,int rail,int headingH,int bodyCap,int claimText,int unitText,int tabText,int chooseText,int toggleText,int headingText,int headingCap,int physicalInset,Geometry geo){
        int minimum=minColumn(peer,bodyCap,claimText,unitText,chooseText,toggleText,headingText,headingCap);
        int available=width-2*outer;
        // Keep the approved two-column settings form's useful logical width;
        // choose measured narrower columns or a stacked form when necessary.
        int widthWanted=Math.min(available,2*Math.max(150,minimum)+gutter+2*pad);
        if(widthWanted<minimum+2*pad||titleH<=0||height<=2*outer+titleH||geo==null)return null;
        int x=(width-widthWanted)/2;
        var origin=new Rect(x,outer,widthWanted,titleH);
        var probe=new RequesterWorkspace(origin,origin,null,null,false,true,0,0,0,0,0,0,0,pad,peer,line,headingH+peer,hairline,outer,section,gutter,control,rail,headingH,height,bodyCap,claimText,unitText,tabText,chooseText,toggleText,headingText,headingCap,width,physicalInset,geo);
        if(!probe.validSettingsModal())return null;
        int total=probe.contentBounds(1).h(),y=Math.max(outer,(height-total)/2);
        var root=probe.formalPage==null?new Rect(x,y,widthWanted,total):probe.formalPage.frame;
        var header=probe.formalPage==null?new Rect(x,y,widthWanted,titleH):new Rect(root.x,root.y,root.w,probe.formalPage.band.h+2*pad);
        var result=new RequesterWorkspace(root,header,null,null,false,true,0,0,0,0,0,0,0,pad,peer,line,headingH+peer,hairline,outer,section,gutter,control,rail,headingH,height,bodyCap,claimText,unitText,tabText,chooseText,toggleText,headingText,headingCap,width,physicalInset,geo);
        return result.validSettingsModal()&&result.contentBounds(1).bottom()<=height-outer?result:null;
    }
    private boolean validSettingsModal(){
        return settings!=null&&(formalPage!=null||header.contains(headerContent)&&headerContent.contains(heading)&&headerContent.contains(itemsTab)&&
            headerContent.contains(settingsTab)&&headerContent.bottom()-settingsTab.bottom()>=peer+hairline);
    }
    private static int minColumn(int peer,int bodyCap,int claimText,int unitText,int chooseText,int toggleText,int headingText,int headingCap){
        int cw=Math.max(1,claimText+2*peer),uw=Math.max(1,unitText+2*peer);
        int min=Math.max(20+cw+2*peer+Math.max(1,bodyCap*3),uw+peer+24);
        min=Math.max(min,Math.max(chooseText+2*peer,toggleText+bodyCap+peer));
        return Math.max(min,headingText+headingCap+peer);
    }
    static Rect rect(int[] a,int i){return new Rect(a[i],a[i+1],a[i+2],a[i+3]);}
    static boolean validPanel(int[] a){return a!=null&&a.length==20&&a[2]>0&&a[3]>0;}
    private static int sum(int[] h,int[] gaps){int n=0;for(int i=0;i<h.length;i++)n+=h[i]+gaps[i];return n;}
    private static int[] concat(int[] a,int[] b){int[] c=java.util.Arrays.copyOf(a,a.length+b.length);System.arraycopy(b,0,c,a.length,b.length);return c;}
    private static Rect row(int[] plan,int i){return rect(plan,3+i*4);}
    private static boolean validRows(int[] a,int count){return a!=null&&a.length==3+4*count;}
    private Settings makeSettings(int offset) {
        if(physicalInset!=0)return makeFormalSettings(offset);
        int panelY=header.bottom()+peer;
        int line=Math.max(1,caption),row=Math.max(control,line+peer),avatarSize=20;
        int claimW=Math.max(1,claimText+2*peer),unitW=Math.max(1,unitText+2*peer);
        // Native head/stack render sizes and the measured edit/action minima
        // constrain the shared flex solution; no per-page ratio widths.
        int minColumn=minColumn(peer,bodyCap,claimText,unitText,chooseText,toggleText,headingText,headingCap);
        int contentW=root.w-2*pad;
        boolean side=contentW>=2*minColumn+gutter;
        int ownerH=Math.max(avatarSize,Math.max(row,2*line)),previewH=Math.max(16,3*line),headH=headingH;
        int[] ah={headH,ownerH,headH,previewH,row}, ag={0,peer,section,peer,peer};
        int[] bh={headH,line,row,headH,row,row,row}, bg={0,peer,peer,section,peer,peer,peer};
        int natural=side?Math.max(sum(ah,ag),sum(bh,bg)):sum(ah,ag)+section+sum(bh,bg);
        int panelH=Math.min(natural+2*pad,screenH-outer-panelY);
        int minVisible=Math.max(Math.max(ownerH,previewH),Math.max(row,headH));
        if(panelH<minVisible+2*pad+peer)return null;
        Rect panel=new Rect(root.x,panelY,root.w,panelH);
        int[] frame=geometry.panel(panel,pad,railWidth,0,0,0,0);
        if(!validPanel(frame))return null;
        Rect v=rect(frame,0),rail=rect(frame,16);
        int total=natural,maximum=Math.max(0,total-v.h),at=Math.min(maximum,Math.max(0,offset));
        Rect lv=v,rv=v;
        if(side){
            int[] columns=geometry.fill(v,2,gutter,minColumn);
            if(columns==null||columns.length!=8)return null;
            lv=rect(columns,0);rv=rect(columns,4);
        }
        if(lv.w<minColumn||rv.w<minColumn)return null;
        int[] a,b;
        if(side){
            int aTail=natural-sum(ah,ag),bTail=natural-sum(bh,bg);
            if(aTail>0){ah=concat(ah,new int[]{aTail});ag=concat(ag,new int[]{0});}
            if(bTail>0){bh=concat(bh,new int[]{bTail});bg=concat(bg,new int[]{0});}
            a=geometry.rows(lv,at,ah,ag);b=geometry.rows(rv,at,bh,bg);
            if(!validRows(a,ah.length)||!validRows(b,bh.length)||a[1]!=maximum||b[1]!=maximum||a[2]!=at||b[2]!=at)return null;
        }else{
            bg=bg.clone();bg[0]=section;
            int[] h=concat(ah,bh),g=concat(ag,bg);
            a=geometry.rows(v,at,h,g);
            if(!validRows(a,h.length)||a[1]!=maximum||a[2]!=at)return null;
            b=new int[3+4*bh.length];System.arraycopy(a,0,b,0,3);
            System.arraycopy(a,3+4*ah.length,b,3,4*bh.length);
        }
        Rect divider=side?new Rect(lv.right(),v.y,gutter,v.h):new Rect(v.x,row(b,0).y-Math.max(1,section/2),v.w,hairline);
        return settingsFields(panel,v,rail,maximum,total,at,a,b,row,line,avatarSize,claimW,unitW,divider,side);
    }
    /** V2: once-inset outer frame + common formal bands + one viewport/rail.
     * Actual section rows have measured kinds/heights, never forced to control H. */
    private Settings makeFormalSettings(int offset){
        int[] top=geometry.formalMetrics(new int[]{control,control},physicalInset),nested=geometry.formalMetrics(new int[0],physicalInset);
        if(top==null||top.length!=3||nested==null||nested.length!=3)return null;
        int titleH=top[0],after=top[2],headH=nested[0],afterSection=nested[2];
        if(titleH<1||headH<1||after<1||afterSection<1)return null;
        int minimum=minColumn(peer,bodyCap,claimText,unitText,chooseText,toggleText,headingText,headingCap);
        int tabW=Math.max(1,tabText+2*peer);
        // Two-pass: only the library chooses real frame and columns. Requester
        // supplies its native avatar/preview heights and observed text minima.
        int[] probe=geometry.formFrame(screenW,screenH,Math.max(162,minimum),Math.max(162,minimum),minimum,minimum,pad,gutter,outer,titleH,after,railWidth,0);
        if(probe==null||probe.length!=24)return null;
        Rect probeBody=rect(probe,12);
        int[] cols=geometry.formProbe(probeBody,gutter,minimum,minimum,afterSection);
        if(cols==null||cols.length!=14||cols[0]!=2)return null;
        boolean side=cols[1]==0;
        int line=Math.max(1,caption),rowH=Math.max(control,line+peer),avatar=20;
        int ownerH=Math.max(avatar,Math.max(rowH,2*line)),previewH=Math.max(16,3*line);
        // Headings → first actual row use section gap. Supporting/peer rows
        // remain compact; domain order and media/native controls are unchanged.
        int[] ah={headH,ownerH,headH,previewH,rowH},ag={0,afterSection,section,afterSection,peer};
        int[] bh={headH,line,rowH,headH,rowH,rowH,rowH},bg={0,afterSection,peer,section,afterSection,peer,peer};
        int[] trial=geometry.formColumns(probeBody,gutter,minimum,minimum,section,0,ah,ag,bh,bg);
        if(!validColumns(trial,ah.length,bh.length,side))return null;
        int[] frame=geometry.formFrame(screenW,screenH,Math.max(162,minimum),Math.max(162,minimum),minimum,minimum,pad,gutter,outer,titleH,after,railWidth,trial[2]);
        if(frame==null||frame.length!=24)return null;
        Rect panel=rect(frame,0),content=rect(frame,4),band=rect(frame,8),v=rect(frame,12),rail=rect(frame,20);
        // Library guarantees complete row projection, including scroll; reject
        // if either committed column width differs from the measurement pass.
        int[] finalCols=geometry.formProbe(v,gutter,minimum,minimum,afterSection);
        if(finalCols==null||finalCols.length!=14||finalCols[1]!=cols[1]||finalCols[4]!=cols[4]||finalCols[8]!=cols[8])return null;
        if(v.h<Math.max(Math.max(ownerH,previewH),Math.max(rowH,headH)))return null;
        int[] projected=geometry.formColumns(v,gutter,minimum,minimum,section,offset,ah,ag,bh,bg);
        if(!validColumns(projected,ah.length,bh.length,side))return null;
        int[] tabs=geometry.formalTrailing(band,top[1],peer,new int[]{tabW,tabW},new int[]{control,control});
        if(tabs==null||tabs.length!=8)return null;
        Rect items=rect(tabs,0),options=rect(tabs,4);
        if(!band.contains(items)||!band.contains(options)||items.intersects(options))return null;
        int total=projected[2],maximum=projected[3],at=projected[4];
        int[] a=adaptRows(projected,19,ah.length),b=adaptRows(projected,19+4*ah.length,bh.length);
        Settings result=settingsFields(panel,v,rail,maximum,total,at,a,b,rowH,line,avatar,
                Math.max(1,claimText+2*peer),Math.max(1,unitText+2*peer),new Rect(0,0,0,0),side);
        if(result!=null)formalPage=new FormalPage(panel,content,band,v,rail,items,options,physicalInset,top[1],nested[1],after,!side);
        return result;
    }
    private static boolean validColumns(int[] r,int a,int b,boolean side){
        return r!=null&&r.length==19+4*(a+b)&&r[0]==2&&r[1]==(side?0:1)&&r[5]==a&&r[6]==b;
    }
    private static int[] adaptRows(int[] source,int start,int count){
        int[] a=new int[3+4*count];a[0]=source[2];a[1]=source[3];a[2]=source[4];System.arraycopy(source,start,a,3,4*count);return a;
    }
    private Settings settingsFields(Rect panel,Rect v,Rect rail,int maximum,int total,int at,int[] a,int[] b,int row,int line,
                                    int avatarSize,int claimW,int unitW,Rect divider,boolean side){
        Rect ownership=row(a,0),identity=row(a,1),targetTitle=row(a,2),preview=row(a,3),choose=row(a,4);
        int[] owner=geometry.anchor(identity,peer,new int[]{avatarSize,1,claimW},new int[]{avatarSize,1,claimW},new int[]{avatarSize,identity.w,claimW},new int[]{0,1,0},new int[]{avatarSize,2*line,row});
        if(owner==null||owner.length!=12)return null;
        Rect avatar=rect(owner,0),identityText=rect(owner,4),claim=rect(owner,8);
        int[] names=geometry.rows(identityText,0,new int[]{line,line},new int[]{0,0});
        if(!validRows(names,2))return null;
        Rect ownerName=row(names,0),ownerStatus=row(names,1);
        int previewNativeSize=16;
        int[] media=geometry.anchor(preview,peer,new int[]{previewNativeSize,1},new int[]{previewNativeSize,1},new int[]{previewNativeSize,preview.w},new int[]{2,1},new int[]{previewNativeSize,0});
        if(media==null||media.length!=8)return null;
        Rect previewIcon=rect(media,0),previewTextArea=rect(media,4);
        int[] lines=geometry.rows(previewTextArea,0,new int[]{line,line,line},new int[]{0,0,0}),
              plain=geometry.rows(preview,0,new int[]{line,line,line},new int[]{0,0,0});
        if(!validRows(lines,3)||!validRows(plain,3))return null;
        Rect[] previewText={row(lines,0),row(lines,1),row(lines,2)}, previewPlain={row(plain,0),row(plain,1),row(plain,2)};
        Rect automation=row(b,0),intervalLabel=row(b,1),field=row(b,2),notifications=row(b,3);
        int[] pair=geometry.anchor(field,peer,new int[]{24,unitW},new int[]{24,unitW},new int[]{field.w,unitW},new int[]{1,0},new int[]{row,row});
        if(pair==null||pair.length!=8)return null;
        Rect input=rect(pair,0),unit=rect(pair,4);
        Rect[] toggles={row(b,4),row(b,5),row(b,6)},toggleLabels=new Rect[3],toggleChecks=new Rect[3];
        int size=Math.max(1,Math.min(bodyCap,row));
        for(int i=0;i<3;i++){
            int[] parts=geometry.anchor(toggles[i],peer,new int[]{1,size},new int[]{1,size},new int[]{toggles[i].w,size},new int[]{1,0},new int[]{0,size});
            if(parts==null||parts.length!=8)return null;
            toggleLabels[i]=rect(parts,0);toggleChecks[i]=rect(parts,4);
        }
        return new Settings(panel,v,rail,maximum,total,at,ownership,avatar,ownerName,ownerStatus,claim,targetTitle,preview,previewIcon,previewText,previewPlain,choose,automation,intervalLabel,input,unit,notifications,toggles,toggleLabels,toggleChecks,divider,side);
    }
}
