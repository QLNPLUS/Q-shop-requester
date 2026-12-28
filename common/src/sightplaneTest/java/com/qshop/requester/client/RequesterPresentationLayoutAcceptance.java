package com.qshop.requester.client;

import java.util.Arrays;

/** Receipts captured from the actual shared UiContainerWorkspace.fit in UI Lib
 * workspace1 (44f200a), at GUI1-4, six window resolutions incl. 1280x960.
 * Tests consumer safety without depending on Minecraft or copying the helper. */
public final class RequesterPresentationLayoutAcceptance {
    private static int checks;
    private static final int[][] RECEIPTS = {
        {1920,1080,12,6,12,20,18,28,0, 766, 462, 388, 156, 766, 462, 388, 36, 766, 504, 174, 90, 968, 504, 186, 114, 779, 529, 78, 981, 529, 981, 589},
        {1600,900,12,6,12,20,18,28,0, 606, 372, 388, 156, 606, 372, 388, 36, 606, 414, 174, 90, 808, 414, 186, 114, 619, 439, 78, 821, 439, 821, 499},
        {1280,960,12,6,12,20,18,28,0, 446, 402, 388, 156, 446, 402, 388, 36, 446, 444, 174, 90, 648, 444, 186, 114, 459, 469, 78, 661, 469, 661, 529},
        {1280,720,12,6,12,20,18,28,0, 446, 282, 388, 156, 446, 282, 388, 36, 446, 324, 174, 90, 648, 324, 186, 114, 459, 349, 78, 661, 349, 661, 409},
        {1024,768,12,6,12,20,18,28,0, 318, 306, 388, 156, 318, 306, 388, 36, 318, 348, 174, 90, 520, 348, 186, 114, 331, 373, 78, 533, 373, 533, 433},
        {2560,1440,12,6,12,20,18,28,0, 1086, 642, 388, 156, 1086, 642, 388, 36, 1086, 684, 174, 90, 1288, 684, 186, 114, 1099, 709, 78, 1301, 709, 1301, 769},
        {960,540,6,3,12,10,9,14,0, 306, 207, 347, 126, 306, 207, 347, 24, 306, 234, 159, 78, 479, 234, 174, 99, 313, 253, 75, 486, 253, 486, 310},
        {800,450,6,3,12,10,9,14,0, 226, 162, 347, 126, 226, 162, 347, 24, 226, 189, 159, 78, 399, 189, 174, 99, 233, 208, 75, 406, 208, 406, 265},
        {640,480,6,3,12,10,9,14,0, 146, 177, 347, 126, 146, 177, 347, 24, 146, 204, 159, 78, 319, 204, 174, 99, 153, 223, 75, 326, 223, 326, 280},
        {640,360,6,3,12,10,9,14,0, 146, 117, 347, 126, 146, 117, 347, 24, 146, 144, 159, 78, 319, 144, 174, 99, 153, 163, 75, 326, 163, 326, 220},
        {512,384,6,3,12,10,9,14,0, 82, 129, 347, 126, 82, 129, 347, 24, 82, 156, 159, 78, 255, 156, 174, 99, 89, 175, 75, 262, 175, 262, 232},
        {1280,720,6,3,12,10,9,14,0, 466, 297, 347, 126, 466, 297, 347, 24, 466, 324, 159, 78, 639, 324, 174, 99, 473, 343, 75, 646, 343, 646, 400},
        {640,360,4,2,12,7,6,9,0, 153, 121, 333, 118, 153, 121, 333, 22, 153, 145, 154, 74, 316, 145, 170, 94, 158, 162, 74, 321, 162, 321, 218},
        {533,300,4,2,12,7,6,9,0, 100, 91, 333, 118, 100, 91, 333, 22, 100, 115, 154, 74, 263, 115, 170, 94, 105, 132, 74, 268, 132, 268, 188},
        {426,320,4,2,12,7,6,9,0, 46, 101, 333, 118, 46, 101, 333, 22, 46, 125, 154, 74, 209, 125, 170, 94, 51, 142, 74, 214, 142, 214, 198},
        {426,240,4,2,12,7,6,9,0, 46, 61, 333, 118, 46, 61, 333, 22, 46, 85, 154, 74, 209, 85, 170, 94, 51, 102, 74, 214, 102, 214, 158},
        {341,256,4,2,12,7,6,9,1, 85, 27, 170, 201, 85, 27, 170, 22, 85, 51, 170, 74, 85, 134, 170, 94, 98, 68, 74, 90, 151, 90, 207},
        {853,480,4,2,12,7,6,9,0, 260, 181, 333, 118, 260, 181, 333, 22, 260, 205, 154, 74, 423, 205, 170, 94, 265, 222, 74, 428, 222, 428, 278},
        {480,270,3,2,12,5,5,7,0, 76, 77, 327, 116, 76, 77, 327, 22, 76, 101, 152, 72, 235, 101, 168, 92, 80, 117, 74, 239, 117, 239, 173},
        {320,240,3,2,12,5,5,7,1, 76, 22, 168, 195, 76, 22, 168, 22, 76, 46, 168, 72, 76, 125, 168, 92, 88, 62, 74, 80, 141, 80, 197},
        {640,360,3,2,12,5,5,7,0, 156, 122, 327, 116, 156, 122, 327, 22, 156, 146, 152, 72, 315, 146, 168, 92, 160, 162, 74, 319, 162, 319, 218},
    };
    public static void main(String[] args) {
        int stacked=0,wide=0;
        for(int[] a:RECEIPTS){
            int width=a[0],height=a[1],pad=a[2],peer=a[3],caption=a[4],outer=a[5],section=a[6],gutter=a[7];
            int[] packed=Arrays.copyOfRange(a,8,a.length);
            var w=RequesterWorkspace.from(packed,width,height,pad,peer,caption,outer,section,gutter);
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
            check(s.unit().h()==s.input().h()&&s.unit().x()-s.input().right()==peer,"equal-height interval controls");
            check(s.panel().contains(s.divider()),"semantic separator");
            int[] bad=packed.clone();bad[19]=0;
            check(RequesterWorkspace.from(bad,width,height,pad,peer,caption,outer,section,gutter)==null,"overlapping native groups refused");
            bad=packed.clone();bad[17]=-1;
            check(RequesterWorkspace.from(bad,width,height,pad,peer,caption,outer,section,gutter)==null,"negative coordinate refused");
            check(RequesterWorkspace.from(new int[2],width,height,pad,peer,caption,outer,section,gutter)==null,"invalid ABI refused");
            var m=RequesterMerchantLayout.fit(0,0,250,214,pad,peer);
            check(m!=null,"all roster controls fit");
            for(int i=0;i<m.rows().length;i++){
                check(m.panel().contains(m.rows()[i])&&m.rows()[i].h()>=18,"full row hit");
                if(i>0)check(!m.rows()[i].intersects(m.rows()[i-1]),"row hits independent");
                check(!m.rows()[i].intersects(m.prev())&&!m.rows()[i].intersects(m.next())&&!m.rows()[i].intersects(m.cancel()),"footer no overlap");
            }
            check(m.prev().w()==m.next().w()&&m.next().w()==m.cancel().w(),"equal footer peers");
        }
        check(stacked>0&&wide>0,"both layout modes exercised");
        System.out.println("Requester workspace receipt acceptance passed: "+checks+" checks; "+wide+" side-by-side, "+stacked+" stacked");
    }
    private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
}
