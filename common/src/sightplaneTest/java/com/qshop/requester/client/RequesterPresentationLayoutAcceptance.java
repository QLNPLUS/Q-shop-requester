package com.qshop.requester.client;

import java.util.Arrays;

/** Receipts captured from the actual shared UiContainerWorkspace.fit in UI Lib
 * workspace1 (44f200a), at GUI1-4, six window resolutions incl. 1280x960.
 * Tests consumer safety without depending on Minecraft or copying the helper. */
public final class RequesterPresentationLayoutAcceptance {
    private static int checks;
    private static final int[][] RECEIPTS = {
        {1920,1080,12,6,12,20,18,28,36,28,0, 766, 450, 388, 180, 766, 450, 388, 60, 766, 516, 174, 90, 968, 516, 186, 114, 779, 541, 78, 981, 541, 981, 601},
        {1600,900,12,6,12,20,18,28,36,28,0, 606, 360, 388, 180, 606, 360, 388, 60, 606, 426, 174, 90, 808, 426, 186, 114, 619, 451, 78, 821, 451, 821, 511},
        {1280,960,12,6,12,20,18,28,36,28,0, 446, 390, 388, 180, 446, 390, 388, 60, 446, 456, 174, 90, 648, 456, 186, 114, 459, 481, 78, 661, 481, 661, 541},
        {1280,720,12,6,12,20,18,28,36,28,0, 446, 270, 388, 180, 446, 270, 388, 60, 446, 336, 174, 90, 648, 336, 186, 114, 459, 361, 78, 661, 361, 661, 421},
        {1024,768,12,6,12,20,18,28,36,28,0, 318, 294, 388, 180, 318, 294, 388, 60, 318, 360, 174, 90, 520, 360, 186, 114, 331, 385, 78, 533, 385, 533, 445},
        {2560,1440,12,6,12,20,18,28,36,28,0, 1086, 630, 388, 180, 1086, 630, 388, 60, 1086, 696, 174, 90, 1288, 696, 186, 114, 1099, 721, 78, 1301, 721, 1301, 781},
        {960,540,6,3,12,10,9,14,18,14,0, 306, 204, 347, 132, 306, 204, 347, 30, 306, 237, 159, 78, 479, 237, 174, 99, 313, 256, 75, 486, 256, 486, 313},
        {800,450,6,3,12,10,9,14,18,14,0, 226, 159, 347, 132, 226, 159, 347, 30, 226, 192, 159, 78, 399, 192, 174, 99, 233, 211, 75, 406, 211, 406, 268},
        {640,480,6,3,12,10,9,14,18,14,0, 146, 174, 347, 132, 146, 174, 347, 30, 146, 207, 159, 78, 319, 207, 174, 99, 153, 226, 75, 326, 226, 326, 283},
        {640,360,6,3,12,10,9,14,18,14,0, 146, 114, 347, 132, 146, 114, 347, 30, 146, 147, 159, 78, 319, 147, 174, 99, 153, 166, 75, 326, 166, 326, 223},
        {512,384,6,3,12,10,9,14,18,14,0, 82, 126, 347, 132, 82, 126, 347, 30, 82, 159, 159, 78, 255, 159, 174, 99, 89, 178, 75, 262, 178, 262, 235},
        {1280,720,6,3,12,10,9,14,18,14,0, 466, 294, 347, 132, 466, 294, 347, 30, 466, 327, 159, 78, 639, 327, 174, 99, 473, 346, 75, 646, 346, 646, 403},
        {640,360,4,2,12,7,6,9,13,13,0, 153, 121, 333, 117, 153, 121, 333, 21, 153, 144, 154, 74, 316, 144, 170, 94, 158, 161, 74, 321, 161, 321, 217},
        {533,300,4,2,12,7,6,9,13,13,0, 100, 91, 333, 117, 100, 91, 333, 21, 100, 114, 154, 74, 263, 114, 170, 94, 105, 131, 74, 268, 131, 268, 187},
        {426,320,4,2,12,7,6,9,13,13,0, 46, 101, 333, 117, 46, 101, 333, 21, 46, 124, 154, 74, 209, 124, 170, 94, 51, 141, 74, 214, 141, 214, 197},
        {426,240,4,2,12,7,6,9,13,13,0, 46, 61, 333, 117, 46, 61, 333, 21, 46, 84, 154, 74, 209, 84, 170, 94, 51, 101, 74, 214, 101, 214, 157},
        {341,256,4,2,12,7,6,9,13,13,1, 85, 28, 170, 200, 85, 28, 170, 21, 85, 51, 170, 74, 85, 134, 170, 94, 98, 68, 74, 90, 151, 90, 207},
        {853,480,4,2,12,7,6,9,13,13,0, 260, 181, 333, 117, 260, 181, 333, 21, 260, 204, 154, 74, 423, 204, 170, 94, 265, 221, 74, 428, 221, 428, 277},
        {480,270,3,2,12,5,5,7,13,13,0, 76, 78, 327, 113, 76, 78, 327, 19, 76, 99, 152, 72, 235, 99, 168, 92, 80, 115, 74, 239, 115, 239, 171},
        {320,240,3,2,12,5,5,7,13,13,1, 76, 24, 168, 192, 76, 24, 168, 19, 76, 45, 168, 72, 76, 124, 168, 92, 88, 61, 74, 80, 140, 80, 196},
        {640,360,3,2,12,5,5,7,13,13,0, 156, 123, 327, 113, 156, 123, 327, 19, 156, 144, 152, 72, 315, 144, 168, 92, 160, 160, 74, 319, 160, 319, 216},
    };
    public static void main(String[] args) {
        int stacked=0,wide=0,standardHeaders=0;
        for(int[] a:RECEIPTS){
            int width=a[0],height=a[1],pad=a[2],peer=a[3],caption=a[4],outer=a[5],section=a[6],gutter=a[7],control=a[8],compact=a[9];
            int[] packed=Arrays.copyOfRange(a,10,a.length);
            var w=RequesterWorkspace.from(packed,width,height,pad,peer,caption,outer,section,gutter,control,compact);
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
            int headingH=Math.max(caption,Math.round(20f*peer/6)+pad+1);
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
            var controls=new RequesterWorkspace.Rect[]{s.ownership(),s.avatar(),s.ownerName(),s.ownerStatus(),s.claim(),s.targetTitle(),
                s.preview(),s.choose(),s.automation(),s.intervalLabel(),s.input(),s.unit(),s.notifications(),s.toggles()[0],s.toggles()[1],s.toggles()[2]};
            for(int i=0;i<controls.length;i++){
                check(s.panel().contains(controls[i]),"all controls within one settings panel");
                for(int j=0;j<i;j++)check(!controls[i].intersects(controls[j]),"no hit overlap in settings "+i+"/"+j);
            }
            check(s.unit().h()==s.input().h()&&s.unit().x()-s.input().right()==peer&&s.input().h()>=compact,"equal-height normative interval controls");
            check(s.panel().contains(s.divider()),"semantic separator");
            int[] bad=packed.clone();bad[19]=0;
            check(RequesterWorkspace.from(bad,width,height,pad,peer,caption,outer,section,gutter,control,compact)==null,"overlapping native groups refused");
            bad=packed.clone();bad[17]=-1;
            check(RequesterWorkspace.from(bad,width,height,pad,peer,caption,outer,section,gutter,control,compact)==null,"negative coordinate refused");
            check(RequesterWorkspace.from(new int[2],width,height,pad,peer,caption,outer,section,gutter,control,compact)==null,"invalid ABI refused");
            int rosterH=RequesterMerchantLayout.requiredHeight(pad,peer,control);
            var m=RequesterMerchantLayout.fit(0,0,250,rosterH,pad,peer,control);
            check(m!=null,"all roster controls fit");
            for(int i=0;i<m.rows().length;i++){
                check(m.panel().contains(m.rows()[i])&&m.rows()[i].h()>=Math.max(20,control),"full row hit");
                if(i>0)check(!m.rows()[i].intersects(m.rows()[i-1]),"row hits independent");
                check(!m.rows()[i].intersects(m.prev())&&!m.rows()[i].intersects(m.next())&&!m.rows()[i].intersects(m.cancel()),"footer no overlap");
            }
            check(m.prev().w()==m.next().w()&&m.next().w()==m.cancel().w(),"equal footer peers");
        }
        check(stacked>0&&wide>0,"both layout modes exercised");
        check(standardHeaders>0,"standard heading rects exercised");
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
