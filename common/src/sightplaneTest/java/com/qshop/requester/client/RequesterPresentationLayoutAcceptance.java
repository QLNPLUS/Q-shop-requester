package com.qshop.requester.client;

/** No artificial menus: this only verifies our settings-page geometry. */
public final class RequesterPresentationLayoutAcceptance {
    private static int checks;

    public static void main(String[] args) {
        for (int scale=1; scale<=4; scale++) {
            int gutter=logical(28,scale), margin=logical(20,scale), peer=logical(6,scale);
            int section=logical(18,scale), support=logical(12,scale);
            for (int width : new int[]{320,360,390,400,420,480,640,854,1280,1920}) {
                for (int height : new int[]{240,270,320,480,540,960,1080}) {
                    var p=RequesterFormPlan.fit(width,height,gutter,margin,peer,section,support,22);
                    int left=(width-176)/2;
                    check(p.top() >= 24 && p.top()+p.pageHeight() <=height, "tabs and all settings fit");
                    check(p.top()+166 <= height, "native inventory fits at the same origin");
                    check(left+p.ownerX() >= 0 && left+p.timingX()+176 <= width, "horizontal fit");
                    check(p.previewY() == 54+support && p.ownerH()>=p.previewY()+34, "native preview text and icon fit");
                    check(p.inputY() >= p.intervalLabelY()+9+peer, "text and input separated");
                    check(p.actionY() >= p.inputY()+16+peer, "action below input");
                    check(p.actionY()+2*p.checkPitch()+12 <= p.timingH()-8, "all notification hits fit");
                    check(p.remainingWidth(p.timingX()+24) == 144, "right text inset");
                    if(p.split()) {
                        check(p.timingX()-(p.ownerX()+176)==gutter, "lib pane gutter");
                        check(p.intervalLabelY()==8, "wide settings header");
                    } else {
                        check(p.ownerX()==0 && p.timingX()==0, "one common panel");
                        check(p.intervalLabelY() >= p.previewY()+34+peer, "no status/interval overlap");
                    }
                }
            }
        }
        System.out.println("Requester optional UI layout passed: "+checks+" checks");
    }
    private static int logical(int px,int scale){return Math.max(1,(int)Math.round(px/(double)scale));}
    private static void check(boolean ok,String message){checks++; if(!ok) throw new AssertionError(message);}
}
