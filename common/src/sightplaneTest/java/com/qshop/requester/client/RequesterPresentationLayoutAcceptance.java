package com.qshop.requester.client;

import java.util.Arrays;

/** Receipts captured from the actual shared UiContainerWorkspace.fit in UI Lib
 * workspace1 (44f200a), at GUI1-4, six window resolutions incl. 1280x960.
 * Tests consumer safety without depending on Minecraft or copying the helper. */
public final class RequesterPresentationLayoutAcceptance {
    private static int checks;
    private static final int[][] RECEIPTS = {
        {1920,1080,12,6,12,20,18,28,36,28,33,1,27,0, 766, 436, 388, 208, 766, 436, 388, 67, 766, 509, 174, 111, 968, 509, 186, 135, 779, 555, 78, 981, 555, 981, 615},
        {1600,900,12,6,12,20,18,28,36,28,33,1,27,0, 606, 346, 388, 208, 606, 346, 388, 67, 606, 419, 174, 111, 808, 419, 186, 135, 619, 465, 78, 821, 465, 821, 525},
        {1280,960,12,6,12,20,18,28,36,28,33,1,27,0, 446, 376, 388, 208, 446, 376, 388, 67, 446, 449, 174, 111, 648, 449, 186, 135, 459, 495, 78, 661, 495, 661, 555},
        {1280,720,12,6,12,20,18,28,36,28,33,1,27,0, 446, 256, 388, 208, 446, 256, 388, 67, 446, 329, 174, 111, 648, 329, 186, 135, 459, 375, 78, 661, 375, 661, 435},
        {1024,768,12,6,12,20,18,28,36,28,33,1,27,0, 318, 280, 388, 208, 318, 280, 388, 67, 318, 353, 174, 111, 520, 353, 186, 135, 331, 399, 78, 533, 399, 533, 459},
        {2560,1440,12,6,12,20,18,28,36,28,33,1,27,0, 1086, 616, 388, 208, 1086, 616, 388, 67, 1086, 689, 174, 111, 1288, 689, 186, 135, 1099, 735, 78, 1301, 735, 1301, 795},
        {960,540,6,3,12,10,9,14,18,14,17,1,14,0, 306, 199, 347, 141, 306, 199, 347, 34, 306, 236, 159, 83, 479, 236, 174, 104, 313, 260, 75, 486, 260, 486, 317},
        {800,450,6,3,12,10,9,14,18,14,17,1,14,0, 226, 154, 347, 141, 226, 154, 347, 34, 226, 191, 159, 83, 399, 191, 174, 104, 233, 215, 75, 406, 215, 406, 272},
        {640,480,6,3,12,10,9,14,18,14,17,1,14,0, 146, 169, 347, 141, 146, 169, 347, 34, 146, 206, 159, 83, 319, 206, 174, 104, 153, 230, 75, 326, 230, 326, 287},
        {640,360,6,3,12,10,9,14,18,14,17,1,14,0, 146, 109, 347, 141, 146, 109, 347, 34, 146, 146, 159, 83, 319, 146, 174, 104, 153, 170, 75, 326, 170, 326, 227},
        {512,384,6,3,12,10,9,14,18,14,17,1,14,0, 82, 121, 347, 141, 82, 121, 347, 34, 82, 158, 159, 83, 255, 158, 174, 104, 89, 182, 75, 262, 182, 262, 239},
        {1280,720,6,3,12,10,9,14,18,14,17,1,14,0, 466, 289, 347, 141, 466, 289, 347, 34, 466, 326, 159, 83, 639, 326, 174, 104, 473, 350, 75, 646, 350, 646, 407},
        {640,360,4,2,12,7,6,9,13,13,12,1,10,0, 153, 120, 333, 120, 153, 120, 333, 24, 153, 146, 154, 74, 316, 146, 170, 94, 158, 163, 74, 321, 163, 321, 219},
        {533,300,4,2,12,7,6,9,13,13,12,1,10,0, 100, 90, 333, 120, 100, 90, 333, 24, 100, 116, 154, 74, 263, 116, 170, 94, 105, 133, 74, 268, 133, 268, 189},
        {426,320,4,2,12,7,6,9,13,13,12,1,10,0, 46, 100, 333, 120, 46, 100, 333, 24, 46, 126, 154, 74, 209, 126, 170, 94, 51, 143, 74, 214, 143, 214, 199},
        {426,240,4,2,12,7,6,9,13,13,12,1,10,0, 46, 60, 333, 120, 46, 60, 333, 24, 46, 86, 154, 74, 209, 86, 170, 94, 51, 103, 74, 214, 103, 214, 159},
        {341,256,4,2,12,7,6,9,13,13,12,1,10,1, 85, 26, 170, 203, 85, 26, 170, 24, 85, 52, 170, 74, 85, 135, 170, 94, 98, 69, 74, 90, 152, 90, 208},
        {853,480,4,2,12,7,6,9,13,13,12,1,10,0, 260, 180, 333, 120, 260, 180, 333, 24, 260, 206, 154, 74, 423, 206, 170, 94, 265, 223, 74, 428, 223, 428, 279},
        {480,270,3,2,12,5,5,7,13,13,12,1,8,0, 76, 77, 327, 116, 76, 77, 327, 22, 76, 101, 152, 72, 235, 101, 168, 92, 80, 117, 74, 239, 117, 239, 173},
        {320,240,3,2,12,5,5,7,13,13,12,1,8,1, 76, 22, 168, 195, 76, 22, 168, 22, 76, 46, 168, 72, 76, 125, 168, 92, 88, 62, 74, 80, 141, 80, 197},
        {640,360,3,2,12,5,5,7,13,13,12,1,8,0, 156, 122, 327, 116, 156, 122, 327, 22, 156, 146, 152, 72, 315, 146, 168, 92, 160, 162, 74, 319, 162, 319, 218},
    };
    public static void main(String[] args) {
        int stacked=0,wide=0,standardHeaders=0;
        for(int[] a:RECEIPTS){
            int width=a[0],height=a[1],pad=a[2],peer=a[3],caption=a[4],outer=a[5],section=a[6],gutter=a[7],control=a[8],compact=a[9],stockReserve=a[10],hairline=a[11],headingH=a[12];
            int[] packed=Arrays.copyOfRange(a,13,a.length);
            var w=RequesterWorkspace.from(packed,width,height,pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,compact);
            check(w!=null,"valid UI Lib receipt: "+width+"x"+height);
            if(w.stacked)stacked++;else wide++;
            check(w.coordinates().length==120,"60 real slots");
            var screen=new RequesterWorkspace.Rect(0,0,width,height);
            check(screen.contains(w.contentBounds(0))&&screen.contains(w.contentBounds(1)),"both pages fit");
            check(w.contentBounds(0).x()==w.contentBounds(1).x()&&w.contentBounds(0).y()==w.contentBounds(1).y(),"common header");
            for(int i=0;i<60;i++){
                var actual=w.nativeHit(i);check((i<24?w.container:w.inventory).contains(actual),"native section assignment");
                for(int j=0;j<i;j++)check(!actual.intersects(w.nativeHit(j)),"non-overlap "+i+"/"+j);
            }
            int[] xy=w.coordinates();
            int[] stockGlass=w.glassRects(0);
            check(stockGlass.length==12,"one header + two real inventory panes in glass batch");
            checkGlass(stockGlass,screen);
            // Header visual allocation may grow the Settings body but cannot
            // displace the canonical item plane or change a single native hit.
            check(w.headerContent.equals(w.header.inset(pad)),"one actual inset");
            check(w.headerContent.bottom()-w.itemsTab.bottom()>=peer+hairline&&w.headerContent.bottom()-w.settingsTab.bottom()>=peer+hairline,"tabs above full-width bottom rule");
            RequesterWorkspace.Rect[] titleBands={w.purchasedTitle,w.suppliedTitle,w.playerTitle};
            int[] first={0,12,24};
            int[] widths={72,72,162};
            for(int j=0;j<3;j++){
                var band=titleBands[j];var hit=w.nativeHit(first[j]);
                check(band.x()==hit.x()&&band.w()==widths[j],"title rule spans actual slot content width");
                check(hit.y()-band.bottom()==peer&&band.h()>=headingH,"semantic gap below rule");
            }
            if(w.enhanceSettingsHeaders(headingH,height))standardHeaders++;
            check(Arrays.equals(xy,w.coordinates())&&Arrays.equals(stockGlass,w.glassRects(0)),"settings headings don't move slots/stock panes");
            check(w.glassRects(1).length==8,"one header + one real settings pane in glass batch");
            checkGlass(w.glassRects(1),screen);
            check(xy[2]-xy[0]==18 && xy[2*4+1]-xy[1]==18,"native purchase order");
            check(xy[2*12]-xy[0]>=72 && xy[2*12+1]==xy[1],"native supply starts at index 12");
            check(xy[2*25]-xy[2*24]==18&&xy[2*33+1]-xy[2*24+1]==18,"native player slots");
            check(xy[2*51+1]-xy[2*24+1]>=54,"hotbar after player rows");
            xy[0]=-1;check(w.coordinates()[0]!=-1,"defensive coordinates");
            var s=w.settings;
            check(s.ownership().x()==s.avatar().x()&&s.targetTitle().x()==s.preview().x()&&s.targetTitle().w()==s.choose().w(),"left group shares title/content");
            check(s.automation().x()==s.input().x()&&s.notifications().x()==s.toggles()[0].x()&&s.notifications().w()==s.toggles()[0].w(),"right group shares title/content");
            check(s.preview().y()-s.targetTitle().bottom()==peer&&s.intervalLabel().y()-s.automation().bottom()==peer&&s.toggles()[0].y()-s.notifications().bottom()==peer,"semantic gap after settings title rules");
            var controls=new RequesterWorkspace.Rect[]{s.ownership(),s.avatar(),s.ownerName(),s.ownerStatus(),s.claim(),s.targetTitle(),
                s.preview(),s.choose(),s.automation(),s.intervalLabel(),s.input(),s.unit(),s.notifications(),s.toggles()[0],s.toggles()[1],s.toggles()[2]};
            for(int i=0;i<controls.length;i++){
                check(s.panel().contains(controls[i]),"all controls within one settings panel");
                for(int j=0;j<i;j++)check(!controls[i].intersects(controls[j]),"no hit overlap in settings "+i+"/"+j);
            }
            check(s.unit().h()==s.input().h()&&s.unit().x()-s.input().right()==peer&&s.input().h()>=compact,"equal-height normative interval controls");
            check(s.panel().contains(s.divider()),"semantic separator");
            int[] bad=packed.clone();bad[19]=0;
            check(RequesterWorkspace.from(bad,width,height,pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,compact)==null,"overlapping native groups refused");
            bad=packed.clone();bad[17]=-1;
            check(RequesterWorkspace.from(bad,width,height,pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,compact)==null,"negative coordinate refused");
            check(RequesterWorkspace.from(new int[2],width,height,pad,peer,caption,stockReserve,hairline,outer,section,gutter,control,compact)==null,"invalid ABI refused");
            int rosterH=RequesterMerchantLayout.requiredHeight(pad,peer,control);
            var m=RequesterMerchantLayout.fit(0,0,250,rosterH,pad,peer,control);
            check(m!=null,"all roster controls fit");
            for(int i=0;i<m.rows().length;i++){
                check(m.panel().contains(m.rows()[i])&&m.rows()[i].h()>=Math.max(20,control),"full row hit");
                if(i>0)check(!m.rows()[i].intersects(m.rows()[i-1]),"row hits independent");
                check(!m.rows()[i].intersects(m.prev())&&!m.rows()[i].intersects(m.next())&&!m.rows()[i].intersects(m.cancel()),"footer no overlap");
            }
            check(m.prev().w()==m.next().w()&&m.next().w()==m.cancel().w(),"equal footer peers");
            check(m.heading().x()==m.rows()[0].x() && m.rows()[0].y()-m.heading().bottom()==peer,"roster title and rows share the same content inset/gap");
        }
        // Reproduce the real fractional QShop local zoom at the QA resolution
        // and smaller/greater zooms. A projected band must align with the
        // *same actual content edges* as the projected panel/body.
        final double[] zooms={0.7,0.85,1.0,1.1266,1.25,1.5};
        for(int[] a:RECEIPTS){
            int w=a[0],h=a[1],pad=a[2],peer=a[3],control=a[8];
            int modalH=RequesterMerchantLayout.requiredHeight(pad,peer,control);
            if(modalH>h || w<250)continue;
            var m=RequesterMerchantLayout.fit((w-250)/2,(h-modalH)/2,250,modalH,pad,peer,control);
            for(double local:zooms){
                // A base zoom that clips a pane is not offered by QShop UI.
                if(250*local>w||modalH*local>h)continue;
                var pane=RequesterMerchantLayout.screenRect(m.panel(),w,h,local);
                var band=RequesterMerchantLayout.screenRect(m.headerBand(),w,h,local);
                var label=RequesterMerchantLayout.screenRect(m.pageLabel(),w,h,local);
                check(pane!=null&&band!=null&&label!=null&&pane.contains(band)&&band.contains(label),"actual merchant title/page within the single root pane");
                check(band.bottom()-label.bottom()>=1,"actual page label above physical rule");
                for(int i=0;i<m.rows().length;i++){
                    var row=RequesterMerchantLayout.screenRect(m.rows()[i],w,h,local);
                    check(row!=null&&row.x()==band.x()&&row.right()==band.right(),"actual title rule spans row content under fractional zoom");
                    check(!band.intersects(row),"actual header and selection hits disjoint");
                    if(i>0)check(!row.intersects(RequesterMerchantLayout.screenRect(m.rows()[i-1],w,h,local)),"scaled native row hits remain disjoint");
                }
                int x=(int)Math.round(w/2.0+(m.headerBand().x()-w/2.0)*local);
                int right=(int)Math.round(w/2.0+(m.headerBand().right()-w/2.0)*local);
                check(band.x()==x&&band.right()==right,"actual crop is projected exactly once");
            }
        }
        check(stacked>0&&wide>0,"both layout modes exercised");
        check(standardHeaders==RECEIPTS.length,"all normally sized receipts fit standard heading bands");
        System.out.println("Requester workspace receipt acceptance passed: "+checks+" checks; "+wide+" side-by-side, "+stacked+" stacked, "+standardHeaders+" budgets with enhanced settings heading");
    }
    private static void checkGlass(int[] tuples,RequesterWorkspace.Rect screen){
        for(int i=0;i<tuples.length;i+=4){
            var r=new RequesterWorkspace.Rect(tuples[i],tuples[i+1],tuples[i+2],tuples[i+3]);
            check(screen.contains(r),"glass in screen coordinates");
            for(int j=0;j<i;j+=4)check(!r.intersects(new RequesterWorkspace.Rect(tuples[j],tuples[j+1],tuples[j+2],tuples[j+3])),"glass panes disjoint");
        }
    }
    private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
}
