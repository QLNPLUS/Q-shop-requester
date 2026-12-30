package com.qshop.requester.client;

import java.lang.reflect.Method;
import java.util.Arrays;

/** CPU acceptance consumes the actual shared UI Lib, not a second planner.
 * Run with the matching density-generation UI Lib jar on the classpath. */
public final class RequesterPresentationLayoutAcceptance {
    private static int checks;
    private static class Shared implements RequesterWorkspace.Geometry {
        final double scale,fontFactor;
        Shared(double scale,double fontFactor){this.scale=scale;this.fontFactor=fontFactor;}
        static Object call(String type,String method,Class<?>[] types,Object... args){
            try{return Class.forName("dev.sightplane.ui."+type).getMethod(method,types).invoke(null,args);}
            catch(ReflectiveOperationException e){throw new AssertionError("actual shared receipt unavailable",e);}
        }
        public int[] panel(RequesterWorkspace.Rect r,int p,int rail,int head,int after,int foot,int before){
            return (int[])call("UiPanelContent","planRects",new Class[]{int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class},r.x(),r.y(),r.w(),r.h(),p,rail,head,after,foot,before);
        }
        public int[] rows(RequesterWorkspace.Rect r,int at,int[] h,int[] g){
            return (int[])call("UiFormViewport","planRects",new Class[]{int.class,int.class,int.class,int.class,int.class,int[].class,int[].class},r.x(),r.y(),r.w(),r.h(),at,h,g);
        }
        Object scroll(int visible,int total,int offset) throws ReflectiveOperationException{
            return Class.forName("dev.sightplane.ui.UiScrollModel").getConstructor(int.class,int.class,int.class).newInstance(visible,Math.max(visible,total),offset);
        }
        Object track(RequesterWorkspace.Rect r)throws ReflectiveOperationException{
            return Class.forName("dev.sightplane.ui.UiGeometry$Rect").getConstructor(int.class,int.class,int.class,int.class).newInstance(r.x(),r.y(),r.w(),r.h());
        }
        Object axis()throws ReflectiveOperationException{return Class.forName("dev.sightplane.ui.UiScrollModel$Axis").getField("VERTICAL").get(null);}
        Object font()throws ReflectiveOperationException{return Class.forName("dev.sightplane.ui.UiFontScale").getConstructor(double.class).newInstance(fontFactor);}
        Object scale()throws ReflectiveOperationException{Object f=font();return Class.forName("dev.sightplane.ui.UiScale").getConstructor(double.class,f.getClass()).newInstance(scale,f);}
        int[] physical()throws ReflectiveOperationException{Object f=font();return (int[])f.getClass().getMethod("tokensPx").invoke(f);}
        int[] roles(double local)throws ReflectiveOperationException{Object f=font();return (int[])f.getClass().getMethod("projected",double.class).invoke(f,scale*local);}
        int header(double local,int control)throws ReflectiveOperationException{
            return (int)call("UiSectionHeader","formalBandForTransform",new Class[]{double.class,double.class,int.class,int[].class},scale,local,control,physical());
        }
        public int[] peers(RequesterWorkspace.Rect r,int count,int gap,int minimum,int preferred,String align){
            try{
                Object track=track(r),a=Class.forName("dev.sightplane.ui.UiAnchor$Align").getField(align).get(null);
                Object result=call("UiAnchor","equalPeers",new Class[]{track.getClass(),int.class,int.class,int.class,int.class,a.getClass()},track,count,gap,minimum,preferred,a);
                var maybe=(java.util.Optional<?>)result;var list=maybe.isPresent()?(java.util.List<?>)maybe.get():java.util.List.of();
                int[] packed=new int[4*list.size()];int j=0;
                for(Object cell:list)for(String axis:new String[]{"x","y","w","h"})packed[j++]=(int)cell.getClass().getMethod(axis).invoke(cell);
                return packed;
            }catch(ReflectiveOperationException e){throw new AssertionError(e);}
        }
        public int[] fill(RequesterWorkspace.Rect r,int count,int gap,int minimum){
            try{
                Object track=track(r);
                var maybe=(java.util.Optional<?>)call("UiAnchor","fillEqualPeers",new Class[]{track.getClass(),int.class,int.class,int.class},track,count,gap,minimum);
                var list=maybe.isPresent()?(java.util.List<?>)maybe.get():java.util.List.of();
                int[] packed=new int[4*list.size()];int j=0;
                for(Object cell:list)for(String axis:new String[]{"x","y","w","h"})packed[j++]=(int)cell.getClass().getMethod(axis).invoke(cell);
                return packed;
            }catch(ReflectiveOperationException e){throw new AssertionError(e);}
        }
        public int[] anchor(RequesterWorkspace.Rect r,int gap,int[] min,int[] pref,int[] max,int[] flags,int[] heights){
            return (int[])call("UiAnchor","rowRects",new Class[]{int.class,int.class,int.class,int.class,int.class,int[].class,int[].class,int[].class,int[].class,int[].class},r.x(),r.y(),r.w(),r.h(),gap,min,pref,max,flags,heights);
        }
        public int[] thumb(RequesterWorkspace.Rect r,int visible,int content,int offset){
            try{Object m=scroll(visible,content,offset),track=track(r),axis=axis(),scale=scale();
                Object a=m.getClass().getMethod("thumb",track.getClass(),axis.getClass(),scale.getClass()).invoke(m,track,axis,scale);
                return new int[]{(int)a.getClass().getMethod("x").invoke(a),(int)a.getClass().getMethod("y").invoke(a),(int)a.getClass().getMethod("w").invoke(a),(int)a.getClass().getMethod("h").invoke(a)};
            }catch(ReflectiveOperationException e){throw new AssertionError(e);}
        }
        public int scrollOffset(RequesterWorkspace.Rect r,int visible,int content,int offset,double coord,double grab){
            try{Object m=scroll(visible,content,offset),track=track(r),axis=axis(),scale=scale();
                return (int)m.getClass().getMethod("offsetAt",track.getClass(),axis.getClass(),scale.getClass(),double.class,double.class).invoke(m,track,axis,scale,coord,grab);
            }catch(ReflectiveOperationException e){throw new AssertionError(e);}
        }
        static int[] workspace(int w,int h,int title,int caption,int pad,int pane,int gap,int outer){
            return (int[])call("UiContainerWorkspace","fit",new Class[]{int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class},w,h,2,4,3,18,title,caption,pad,pane,gap,outer);
        }
        static Object density(String name)throws ReflectiveOperationException{return Class.forName("dev.sightplane.ui.UiDensity").getField(name).get(null);}
        int[][] profiles(String name,double local,boolean reserve)throws ReflectiveOperationException{
            Object d=density(name),f=font();
            return (int[][])call("UiDensity","candidateTokensProjected",new Class[]{double.class,boolean.class,d.getClass(),f.getClass()},scale*local,reserve,d,f);
        }
        int text(int normalPx,double local){return Math.max(1,(int)Math.round(normalPx*fontFactor/(scale*local)));}
        int[][] physicalProfiles(String name)throws ReflectiveOperationException{
            Object d=density(name),f=font();return (int[][])call("UiDensity","candidateTokens",new Class[]{d.getClass(),f.getClass()},d,f);
        }
        public int[] formalMetrics(int[] controls,int insetPx){return formalMetrics(1.0,controls,insetPx);}
        int[] formalMetrics(double local,int[] controls,int insetPx){
            try{return (int[])call("UiFormalHeader","bandForTransform",new Class[]{double.class,double.class,int[].class,int.class,int[].class},scale,local,controls,insetPx,physical());}
            catch(ReflectiveOperationException e){throw new AssertionError(e);}
        }
        public int[] formalTrailing(RequesterWorkspace.Rect band,int rowH,int peer,int[] widths,int[] heights){
            return (int[])call("UiFormalHeader","trailingRects",new Class[]{int[].class,int.class,int.class,int[].class,int[].class},RequesterWorkspace.tuples(band),rowH,peer,widths,heights);
        }
        public int[] formFrame(int sw,int sh,int pl,int pr,int ml,int mr,int pad,int gutter,int outer,int band,int after,int rail,int natural){
            Class<?>[] i=new Class<?>[15];Arrays.fill(i,int.class);
            return (int[])call("UiFormColumns","frameRects",i,sw,sh,pl,pr,ml,mr,pad,gutter,outer,band,after,0,0,rail,natural);
        }
        public int[] formProbe(RequesterWorkspace.Rect b,int gutter,int ml,int mr,int sec){
            Class<?>[] i=new Class<?>[8];Arrays.fill(i,int.class);
            return (int[])call("UiFormColumns","columnRects",i,b.x(),b.y(),b.w(),b.h(),gutter,ml,mr,sec);
        }
        public int[] formColumns(RequesterWorkspace.Rect b,int gutter,int ml,int mr,int sec,int at,int[] ah,int[] ag,int[] bh,int[] bg){
            return (int[])call("UiFormColumns","planRects",new Class[]{int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int.class,int[].class,int[].class,int[].class,int[].class},
                    b.x(),b.y(),b.w(),b.h(),gutter,ml,mr,sec,at,ah,ag,bh,bg);
        }
    }
    private static int px(int p,int s){return Math.max(1,(int)Math.round((double)p/s));}
    private static void check(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
    private static void sameInset(RequesterWorkspace.Rect frame,RequesterWorkspace.Rect content,int pad){
        check(content.x()-frame.x()==pad&&content.y()-frame.y()==pad&&frame.right()-content.right()==pad&&frame.bottom()-content.bottom()==pad,"four equal content insets");
    }
    public static void main(String[] args)throws Exception{
        int viable=0,side=0,stacked=0,scroll=0,fallback=0,rosters=0,compact=0;int[] accepted=new int[3];int modalCount=0;
        for(int[] size:new int[][]{{1920,1080},{1600,1000},{1280,960},{1280,720},{2560,1440},{1024,768}})for(int scale=1;scale<=4;scale++)
          for(String preference:new String[]{"COMPACT","DEFAULT","COMFORTABLE"})for(boolean longLabels:new boolean[]{false,true})for(double factor:new double[]{.75,1,1.5}){
            int w=size[0]/scale,h=size[1]/scale;
            Shared geo=new Shared(scale,factor);int[] roles=geo.roles(1);
            RequesterWorkspace modal=null;
            for(int[] t:geo.profiles(preference,1,true)){
                int peer=t[3],control=Math.max(13,roles[7]),head=geo.header(1,0),
                    title=Math.max(geo.header(1,control),control+peer+1)+2*t[0];
                modal=RequesterWorkspace.modal(w,h,t[0],peer,roles[6],title,1,t[5],t[2],t[1],control,t[4],head,roles[1],
                        geo.text(longLabels?190:40,1),geo.text(longLabels?150:70,1),geo.text(longLabels?110:65,1),
                        geo.text(longLabels?180:100,1),geo.text(longLabels?220:150,1),geo.text(longLabels?200:110,1),roles[0],geo);
                if(modal!=null)break;
            }
            if(modal!=null){
                modalCount++;check(modal.modal&&modal.coordinates().length==0&&modal.container==null&&modal.inventory==null,"modal owns no native slots");
                var box=modal.contentBounds(1);
                check(Math.abs(box.x()+box.right()-w)<=1&&Math.abs(box.y()+box.bottom()-h)<=1,"modal centered independently of item canvas");
                check(modal.glassRects(1).length==4&&Arrays.equals(modal.glassRects(1),RequesterWorkspace.tuples(box)),"one actual modal outer frame");
                var initial=modal.settings;
                for(int at:new int[]{0,initial.maximum()/2,initial.maximum()})modal.settingsScroll(at);
                check(modal.coordinates().length==0&&modal.settings.offset()==initial.maximum(),"modal scroll cannot mutate parent slots");
            }
            RequesterWorkspace candidate=null;int chosen=-1;
            int[][] pp=geo.profiles(preference,1,true);
            for(int i=0;i<pp.length;i++){
                int[] t=pp[i];
                int rail=t[4],pad=t[0],peer=t[3],pane=t[1],outer=t[5],section=t[2];
                check(t[6]==roles[1]&&t[7]==roles[3],"density leaves font roles invariant");
                int caption=roles[6],control=Math.max(13,roles[7]),head=geo.header(1,0),
                    stock=head+peer,title=Math.max(geo.header(1,control),control+peer+1)+2*pad;
                var raw=Shared.workspace(w,h,title,stock,pad,pane,peer,outer);
                candidate=RequesterWorkspace.from(raw,w,h,pad,peer,caption,stock,1,outer,section,pane,control,rail,head,t[6],geo.text(longLabels?190:40,1),geo.text(longLabels?150:70,1),geo.text(longLabels?110:65,1),
                    geo.text(longLabels?180:100,1),geo.text(longLabels?220:150,1),geo.text(longLabels?200:110,1),roles[0],geo);
                if(candidate!=null){chosen=i;break;}
            }
            if(candidate==null){fallback++;continue;}
            viable++;accepted[factor==.75?0:factor==1?1:2]++;if(chosen>0)compact++;
            var a=candidate;if(a.stacked)stacked++;else side++;
            sameInset(a.header,a.headerContent,a.pad);
            sameInset(a.settings.panel(),a.settings.viewport(),a.pad);
            check(a.settings.rail().x()==a.settings.viewport().right()&&a.settings.rail().right()<=a.settings.panel().right(),"scroll in shared right inset");
            var screen=new RequesterWorkspace.Rect(0,0,w,h);
            check(screen.contains(a.contentBounds(0))&&screen.contains(a.contentBounds(1)),"both tabs safe");
            check(a.coordinates().length==120,"60 real slots");
            check(a.bodyCap==roles[1]&&a.caption==roles[6]&&a.control>=roles[7],"exact scaled fonts/real controls");
            check(a.nativeHit(1).x()-a.nativeHit(0).x()==18&&a.nativeHit(4).y()-a.nativeHit(0).y()==18&&a.nativeHit(25).x()-a.nativeHit(24).x()==18&&a.nativeHit(33).y()-a.nativeHit(24).y()==18,"fixed native pitch at all fonts");
            int[] original=a.coordinates();
            for(int k=0;k<60;k++){
                RectCheck(a,k);
                for(int j=0;j<k;j++)check(!a.nativeHit(k).intersects(a.nativeHit(j)),"non-overlap");
            }
            check(a.settings.claim().x()-a.settings.ownerName().right()==a.peer&&a.settings.unit().x()-a.settings.input().right()==a.peer,"shared anchored owner/control rows");
            check(a.settings.choose().w()>=a.chooseText+2*a.peer&&a.settings.toggleLabels()[0].w()>=a.toggleText,"measured settings copy remains full size");
            check(a.settings.preview().contains(a.settings.previewIcon())&&a.settings.preview().contains(a.settings.previewText()[0])&&!a.settings.previewIcon().intersects(a.settings.previewText()[0]),"shared native preview media row");
            check(a.purchasedTitle.x()==a.nativeHit(0).x()&&a.suppliedTitle.x()==a.nativeHit(12).x()&&a.playerTitle.x()==a.nativeHit(24).x(),"title/native starts coincide");
            check(a.nativeHit(0).y()-a.purchasedTitle.bottom()==a.peer,"real grid title gap");
            int max=a.settings.maximum();
            boolean[] reachable=new boolean[16];
            for(int offset=0;offset<=max;offset++){
                a.settingsScroll(offset);var s=a.settings;
                check(s.offset()==offset,"exact clamped shared offset");
                var fields=new RequesterWorkspace.Rect[]{s.ownership(),s.avatar(),s.ownerName(),s.ownerStatus(),s.claim(),s.targetTitle(),s.preview(),s.choose(),s.automation(),s.intervalLabel(),s.input(),s.unit(),s.notifications(),s.toggles()[0],s.toggles()[1],s.toggles()[2]};
                for(int i=0;i<fields.length;i++)reachable[i]|=s.visible(fields[i]);
            }
            for(boolean value:reachable)check(value,"every settings field fully reachable");
            if(max>0){scroll++;check(a.scrollFromThumb(a.settings.rail().y(),0)==0,"scroll first");var thumb=a.thumb();check(a.scrollFromThumb(thumb.y(),0)==max,"scroll end");}
            check(Arrays.equals(original,a.coordinates()),"settings scroll never remaps native slots");
            for(double local:new double[]{.8,1,1.1266,1.5}){
                RequesterMerchantLayout m=null;int rosterPad=0;
                int[] lr=geo.roles(local);int control=lr[7];
                for(int[] profile:geo.profiles(preference,local,false)){
                    int pad=profile[0],peer=profile[3],head=Math.max(geo.header(local,lr[6]),lr[6]+peer+1),glyph=lr[1];
                    int fitH=RequesterMerchantLayout.requiredHeight(pad,peer,control,head,glyph);
                    if((fitH+2*profile[5])*local>h||(250+2*profile[5])*local>w)continue;
                    m=RequesterMerchantLayout.fit((w-250)/2,(h-fitH)/2,250,fitH,pad,peer,control,head,glyph,lr[6],geo.text(40,local),geo.text(50,local),geo);
                    if(m!=null){rosterPad=pad;break;}
                }
                if(m!=null){
                    rosters++;
                    check(m.rows()[0].x()==m.headerBand().x()&&m.rows()[0].w()==m.headerBand().w(),"header/row equal edges");
                    check(Math.abs(m.prev().w()-m.next().w())<=1&&Math.abs(m.next().w()-m.cancel().w())<=1,"same-tier equal-fill footer peers");
                    check(m.prev().x()==m.panel().x()+rosterPad&&m.cancel().right()==m.panel().right()-rosterPad,"footer common content edges");
                    check(m.prev().bottom()==m.panel().bottom()-rosterPad&&m.prev().h()>=lr[7],"scaled footer");
                    for(int i=0;i<6;i++){check(m.rows()[i].contains(m.mediaIcons()[i])&&m.rows()[i].contains(m.rowLabels()[i])&&m.rows()[i].contains(m.rowArrows()[i]),"shared anchored media row");check(m.mediaIcons()[i].w()==16&&m.mediaIcons()[i].h()==16,"native item independent of font");}
                    var panel=RequesterMerchantLayout.screenRect(m.panel(),w,h,local);var band=RequesterMerchantLayout.screenRect(m.headerBand(),w,h,local);var row=RequesterMerchantLayout.screenRect(m.rows()[0],w,h,local);
                    check(panel.contains(band)&&band.x()==row.x()&&band.right()==row.right(),"actual fractional projection");
                    var page=RequesterMerchantLayout.screenRect(m.pageLabel(),w,h,local);
                    check(band.h()*scale>=geo.physical()[0]+7&&(band.bottom()-page.bottom())*scale>=7,
                          "actual rounded physical title/trailing rule budget: "+scale+"/"+local+"/"+factor+" band="+band+" page="+page);
                }
            }
          }
        check(viable>0&&side>0&&stacked>0&&scroll>0&&rosters>0&&accepted[0]>0&&accepted[1]>0&&accepted[2]>0,"all domain modes exercised: "+viable+"/"+side+"/"+stacked+"/"+scroll+"/"+rosters);
        boolean masked=false;
        for(int scale=1;scale<=4;scale++)for(int j=15;j<30;j++){
            Shared before=new Shared(scale,j*.05),after=new Shared(scale,(j+1)*.05);
            if(Arrays.deepEquals(before.profiles("DEFAULT",1,true),after.profiles("DEFAULT",1,true))&&!Arrays.equals(before.physical(),after.physical()))masked=true;
        }
        check(masked,"raw font role signature catches physical changes masked by rounded density");
        check(modalCount>0,"settings-only modal independently fits");
        int[] topology=RequesterHostTopology.small();boolean[] identities=new boolean[60];
        check(topology.length==67&&topology[0]==1&&topology[1]==9&&topology[2]==3&&topology[3]==24,"host descriptor format");
        for(int row=0;row<3;row++)for(int col=0;col<9;col++){
            int id=topology[4+row*9+col];if(col==4)check(id==-1,"no fake central slot");
            else{check(id==(col<4?row*4+col:12+row*4+col-5),"separate purchased/supply role topology");check(!identities[id],"unique real storage id");identities[id]=true;}
        }
        for(int n=0;n<36;n++){int id=topology[31+n];check(id==24+n&&!identities[id],"exact backpack/hotbar order");identities[id]=true;}
        for(boolean present:identities)check(present,"all actual menu slots preserved once");
        check(RequesterWorkspace.from(null,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,new Shared(1,1))==null,"unsafe empty receipt");
        System.out.println("Requester density: "+checks+" checks, "+viable+" layouts, "+side+" side, "+stacked+" stacked, "+scroll+" scroll, "+compact+" compact alternatives, "+fallback+" safe fallback, "+rosters+" rosters, "+modalCount+" no-slot centered modals; font-scale 0.75/1/1.5="+Arrays.toString(accepted));
        if(formalPresent())formalMatrix();else System.out.println("Requester V2 matrix not requested: legacy library has no UiFormColumns ABI.");
    }
    private static boolean formalPresent(){
        try{Class.forName("dev.sightplane.ui.UiFormColumns");return true;}catch(ClassNotFoundException absent){return false;}
    }
    /** Independently validates the actual new library receipt, not a locally
     * reconstructed form planner. V1 tests above remain a matching old-lib regression. */
    private static void formalMatrix()throws Exception{
        int modal=0,independent=0,side=0,stack=0,scrolled=0,fallback=0,sameItems=0,merchants=0;
        for(int[] size:new int[][]{{1920,1080},{1600,1000},{1280,960},{1280,720},{2560,1440},{1024,768},{800,900},{640,800},{600,500}})
            for(int scale=1;scale<=4;scale++)for(String preference:new String[]{"COMPACT","DEFAULT","COMFORTABLE"})
                for(boolean longLabels:new boolean[]{false,true})for(double factor:new double[]{.75,1,1.5}){
            int w=size[0]/scale,h=size[1]/scale;Shared geo=new Shared(scale,factor);
            int[] roles=geo.roles(1);int[][] logical=geo.profiles(preference,1,true),physical=geo.physicalProfiles(preference);
            check(logical.length==physical.length,"captured density candidates align");
            RequesterWorkspace a=null,m=null;
            for(int i=0;i<logical.length;i++){
                int[] t=logical[i];int d=physical[i][0],p=t[0],peer=t[3],ctrl=Math.max(13,roles[7]),heading=geo.header(1,0),
                    stock=heading+peer,title=Math.max(geo.header(1,ctrl),ctrl+peer+1)+2*p;
                int claim=geo.text(longLabels?190:40,1),unit=geo.text(longLabels?150:70,1),tab=geo.text(longLabels?110:65,1),
                    choose=geo.text(longLabels?180:100,1),toggle=geo.text(longLabels?220:150,1),headingText=geo.text(longLabels?200:110,1);
                if(m==null)m=RequesterWorkspace.modal(w,h,p,peer,roles[6],title,1,t[5],t[2],t[1],ctrl,t[4],heading,roles[1],claim,unit,tab,choose,toggle,headingText,roles[0],d,geo);
                if(a==null){
                    int[] raw=Shared.workspace(w,h,title,stock,p,t[1],peer,t[5]);
                    a=RequesterWorkspace.from(raw,w,h,p,peer,roles[6],stock,1,t[5],t[2],t[1],ctrl,t[4],heading,roles[1],claim,unit,tab,choose,toggle,headingText,roles[0],d,geo);
                    if(a!=null){
                        var previous=RequesterWorkspace.from(raw,w,h,p,peer,roles[6],stock,1,t[5],t[2],t[1],ctrl,t[4],heading,roles[1],claim,unit,tab,choose,toggle,headingText,roles[0],geo);
                        if(previous!=null){check(previous.root.equals(a.root)&&Arrays.equals(previous.coordinates(),a.coordinates()),"V2 never changes actual item origin/mapping");sameItems++;}
                    }
                }
                if(m!=null&&a!=null)break;
            }
            for(double local:new double[]{.8,1,1.1266,1.5}){
                int[] rs=geo.roles(local);int[][] profiles=geo.profiles(preference,local,false);int[][] dp=geo.physicalProfiles(preference);
                for(int i=0;i<profiles.length;i++){
                    int[] t=profiles[i];int d=dp[i][0],pad=t[0],peer=t[3],control=rs[7],glyph=rs[1];
                    int[] met=geo.formalMetrics(local,new int[]{rs[6]},d);int fitH=RequesterMerchantLayout.requiredHeightFormal(pad,peer,control,met[0],glyph,met[2]);
                    if((fitH+2*t[5])*local>h||(250+2*t[5])*local>w)continue;
                    var x=RequesterMerchantLayout.fit((w-250)/2,(h-fitH)/2,250,fitH,pad,peer,control,met[0],glyph,rs[6],geo.text(40,local),geo.text(50,local),d,met[1],met[2],geo);
                    if(x==null)continue;
                    var band0=x.headerBand();var band=RequesterMerchantLayout.screenRect(band0,w,h,local);
                    var row=RequesterMerchantLayout.screenRect(new RequesterWorkspace.Rect(band0.x(),band0.y(),band0.w(),x.rowH()),w,h,local);
                    var pg=RequesterMerchantLayout.screenRect(x.pageLabel(),w,h,local);
                    check(band!=null&&pg!=null&&row!=null,"actual merchant local projections");
                    proveFormalHeader(geo,band,row,d,new RequesterWorkspace.Rect[]{pg},local);
                    check(x.rows()[0].y()-band0.bottom()==x.afterSection()&&x.prev().y()-x.rows()[5].bottom()==x.afterSection(),"formal merchant shared section gaps and footer");
                    check(x.prev().w()<=x.next().w()+1&&x.cancel().w()<=x.prev().w()+1,"same actual footer peers");
                    merchants++;break;
                }
            }
            if(m==null&&a==null){fallback++;continue;}
            if(m!=null&&a!=null&&m.formalPage.densityPx()==a.formalPage.densityPx())
                check(m.formalPage.equals(a.formalPage),"host modal and standalone use exactly same shared single frame");
            for(RequesterWorkspace q:new RequesterWorkspace[]{m,a})if(q!=null){
                if(q.modal)modal++;else independent++;
                var f=q.formalPage;var initial=q.settings;check(f!=null,"matching Lib must use formal shared receipt");
                check(q.glassRects(1).length==4&&Arrays.equals(q.glassRects(1),RequesterWorkspace.tuples(f.frame())),"single actual settings glass frame");
                check(q.contentBounds(1).equals(f.frame())&&Math.abs(2*f.frame().x()+f.frame().w()-w)<=1&&Math.abs(2*f.frame().y()+f.frame().h()-h)<=1,"centered separate settings");
                sameInset(f.frame(),f.content(),q.pad);
                check(f.band().x()==f.body().x()&&f.band().w()==f.body().w()&&f.body().y()-f.band().bottom()==f.afterSection(),"common content and formal heading/body gap");
                check(f.rail().x()==f.body().right()&&f.rail().right()<=f.frame().right(),"single rail inside right inset");
                check(f.firstTab().w()==f.secondTab().w()&&f.firstTab().h()==f.secondTab().h()&&f.firstTab().y()==f.secondTab().y()&&f.secondTab().x()-f.firstTab().right()==q.peer,"true equal trailing peers");
                check(Math.abs(2*(f.firstTab().y()-f.band().y())+f.firstTab().h()-f.rowH())<=1,"actual trailing button center in shared row");
                proveFormalHeader(geo,f.band(),f.rowH(),f.densityPx(),new RequesterWorkspace.Rect[]{f.firstTab(),f.secondTab()});
                proveFormalHeader(geo,initial.ownership(),f.nestedRowH(),f.densityPx(),new RequesterWorkspace.Rect[0]);
                if(f.stacked())stack++;else{side++;check(initial.targetTitle().right()+q.gutter==initial.automation().x(),"single actual column gutter");}
                int afterNested=geo.formalMetrics(new int[0],f.densityPx())[2];
                check(initial.avatar().y()>=initial.ownership().bottom()+afterNested&&Math.min(initial.avatar().y(),Math.min(initial.claim().y(),initial.ownerName().y()))==initial.ownership().bottom()+afterNested,"Owner divider/identity row uses section gap");
                check(initial.preview().y()-initial.targetTitle().bottom()==afterNested&&initial.intervalLabel().y()-initial.automation().bottom()==afterNested&&initial.toggles()[0].y()-initial.notifications().bottom()==afterNested,"each semantic heading uses shared after-section");
                int[] slots=q.coordinates();int mx=initial.maximum();if(mx>0)scrolled++;
                boolean[] visible=new boolean[16];
                for(int at=0;at<=mx;at++){q.settingsScroll(at);var s=q.settings;
                    check(s.offset()==at&&q.formalPage.frame().equals(f.frame()),"one exact offset, frame stays stable");
                    var fields=new RequesterWorkspace.Rect[]{s.ownership(),s.avatar(),s.ownerName(),s.ownerStatus(),s.claim(),s.targetTitle(),s.preview(),s.choose(),s.automation(),s.intervalLabel(),s.input(),s.unit(),s.notifications(),s.toggles()[0],s.toggles()[1],s.toggles()[2]};
                    for(int i=0;i<fields.length;i++)visible[i]|=s.visible(fields[i]);
                }
                for(boolean v:visible)check(v,"all real settings fields fully reachable");
                check(Arrays.equals(slots,q.coordinates()),"settings scroll never changes actual menu coordinates");
                if(q.modal)check(slots.length==0,"host modal owns zero native slots");
                else{check(slots.length==120&&q.glassRects(0).length==12,"item mode retains 60 true slots and previous item panes");}
            }
        }
        check(modal>0&&independent>0&&side>0&&stack>0&&scrolled>0&&sameItems>0&&merchants>0,"V2 matrix exercises all modes");
        Shared tiny=new Shared(4,1.5);int[] t=tiny.profiles("DEFAULT",1,true)[0],r=tiny.roles(1);int ctrl=Math.max(13,r[7]);
        check(RequesterWorkspace.modal(80,60,t[0],t[3],r[6],ctrl+2*t[0],1,t[5],t[2],t[1],ctrl,t[4],tiny.header(1,0),r[1],50,45,36,48,60,60,r[0],24,tiny)==null,"impossible formal settings refuses safely");fallback++;
        System.out.println("Requester Formal V2: "+modal+" host modals, "+independent+" independent, "+side+" two-column, "+stack+" stacked, "+scrolled+" shared scroll, "+sameItems+" exact legacy item mappings, "+merchants+" measured transformed V2 merchant headers, "+fallback+" safe no-fit.");
    }
    private static void proveFormalHeader(Shared geo,RequesterWorkspace.Rect band,int rowH,int inset,RequesterWorkspace.Rect[] controls)throws Exception{
        proveFormalHeader(geo,band,new RequesterWorkspace.Rect(band.x(),band.y(),band.w(),rowH),inset,controls,1.0);
    }
    private static void proveFormalHeader(Shared geo,RequesterWorkspace.Rect band,RequesterWorkspace.Rect projectedRow,int inset,RequesterWorkspace.Rect[] controls,double local)throws Exception{
        Object h=geo.track(band),row=geo.track(projectedRow),sc=geo.scale();
        Object density=Shared.density(inset==16?"COMPACT":inset==24?"DEFAULT":"COMFORTABLE");
        Class<?> styleType=Class.forName("dev.sightplane.ui.UiSectionHeader$Style"),measureType=Class.forName("dev.sightplane.ui.UiSectionHeader$TextMeasure");
        Object style=styleType.getMethod("section",sc.getClass()).invoke(null,sc);
        Object measure=java.lang.reflect.Proxy.newProxyInstance(measureType.getClassLoader(),new Class[]{measureType},
                (o,m,a)->Math.max(1,((String)a[0]).codePointCount(0,((String)a[0]).length())*((Integer)a[1])/2));
        java.util.List<Object> actual=new java.util.ArrayList<>();for(var c:controls)actual.add(geo.track(c));
        var plan=(java.util.Optional<?>)Shared.call("UiFormalHeader","measure",new Class[]{h.getClass(),h.getClass(),java.util.Collection.class,String.class,sc.getClass(),styleType,density.getClass(),measureType,double.class},h,row,actual,"Settings",sc,style,density,measure,local);
        check(plan.isPresent(),"real formal physical caption/controls measurement is feasible");
        Object p=plan.orElseThrow(),rule=p.getClass().getMethod("rule").invoke(p),ink=p.getClass().getMethod("row").invoke(p);
        int ruleY=(int)rule.getClass().getMethod("y").invoke(rule),inkY=(int)ink.getClass().getMethod("y").invoke(ink),inkH=(int)ink.getClass().getMethod("h").invoke(ink);
        check(ruleY-inkY-inkH==(inset==16?10:inset==24?12:16)&&(int)rule.getClass().getMethod("h").invoke(rule)==1,"exact physical title-divider clearance and hairline");
    }
    private static void RectCheck(RequesterWorkspace w,int i){
        var hit=w.nativeHit(i);check((i<24?w.container:w.inventory).contains(hit),"native real section "+i);
        check(hit.w()==18&&hit.h()==18,"unchanged slot pitch");
    }
}
