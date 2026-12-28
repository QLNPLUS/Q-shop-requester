package com.qshop.requester.client;

import java.lang.reflect.Method;
import java.util.Arrays;

/** CPU acceptance consumes the actual shared UI Lib, not a second planner.
 * Run with the matching density-generation UI Lib jar on the classpath. */
public final class RequesterPresentationLayoutAcceptance {
    private static int checks;
    private static class Shared implements RequesterWorkspace.Geometry {
        final double scale;
        Shared(double scale){this.scale=scale;}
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
        Object scale()throws ReflectiveOperationException{return Class.forName("dev.sightplane.ui.UiScale").getConstructor(double.class).newInstance(scale);}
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
        static int[][] profiles(String name,double scale,boolean reserve)throws ReflectiveOperationException{
            Object d=density(name);
            return (int[][])call("UiDensity","candidateTokensProjected",new Class[]{double.class,boolean.class,d.getClass()},scale,reserve,d);
        }
    }
    private static int px(int p,int s){return Math.max(1,(int)Math.round((double)p/s));}
    private static void check(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
    private static void sameInset(RequesterWorkspace.Rect frame,RequesterWorkspace.Rect content,int pad){
        check(content.x()-frame.x()==pad&&content.y()-frame.y()==pad&&frame.right()-content.right()==pad&&frame.bottom()-content.bottom()==pad,"four equal content insets");
    }
    public static void main(String[] args)throws Exception{
        int viable=0,side=0,stacked=0,scroll=0,fallback=0,rosters=0,compact=0;
        for(int[] size:new int[][]{{1920,1080},{1600,1000},{1280,960},{1280,720},{2560,1440},{1024,768}})for(int scale=1;scale<=4;scale++)
          for(String preference:new String[]{"COMPACT","DEFAULT","COMFORTABLE"})for(boolean longLabels:new boolean[]{false,true}){
            int w=size[0]/scale,h=size[1]/scale;
            Shared geo=new Shared(scale);
            RequesterWorkspace candidate=null;int chosen=-1;
            int[][] pp=Shared.profiles(preference,scale,true);
            for(int i=0;i<pp.length;i++){
                int[] t=pp[i];
                int rail=t[4],pad=t[0],peer=t[3],pane=t[1],outer=t[5],section=t[2];
                Object ui=geo.scale();
                int caption=(int)ui.getClass().getMethod("descriptionLineHeight").invoke(ui),
                    control=Math.max(13,(int)ui.getClass().getMethod("controlHeight").invoke(ui)),
                    head=(int)ui.getClass().getMethod("headingCap").invoke(ui)+peer+1,
                    stock=head+peer,title=Math.max(head,control+peer+1)+2*pad;
                var raw=Shared.workspace(w,h,title,stock,pad,pane,peer,outer);
                candidate=RequesterWorkspace.from(raw,w,h,pad,peer,caption,stock,1,outer,section,pane,control,rail,head,t[6],px(longLabels?190:40,scale),px(longLabels?150:70,scale),px(longLabels?110:65,scale),geo);
                if(candidate!=null){chosen=i;break;}
            }
            if(candidate==null){fallback++;continue;}
            viable++;if(chosen>0)compact++;
            var a=candidate;if(a.stacked)stacked++;else side++;
            sameInset(a.header,a.headerContent,a.pad);
            sameInset(a.settings.panel(),a.settings.viewport(),a.pad);
            check(a.settings.rail().x()==a.settings.viewport().right()&&a.settings.rail().right()<=a.settings.panel().right(),"scroll in shared right inset");
            var screen=new RequesterWorkspace.Rect(0,0,w,h);
            check(screen.contains(a.contentBounds(0))&&screen.contains(a.contentBounds(1)),"both tabs safe");
            check(a.coordinates().length==120,"60 real slots");
            int[] original=a.coordinates();
            for(int k=0;k<60;k++){
                RectCheck(a,k);
                for(int j=0;j<k;j++)check(!a.nativeHit(k).intersects(a.nativeHit(j)),"non-overlap");
            }
            check(a.settings.claim().x()-a.settings.ownerName().right()==a.peer&&a.settings.unit().x()-a.settings.input().right()==a.peer,"shared anchored owner/control rows");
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
            RequesterMerchantLayout m=null;int rosterH=0,rosterPad=0;
            Object ui=geo.scale();int control=(int)ui.getClass().getMethod("controlHeight").invoke(ui),heading=(int)ui.getClass().getMethod("headingCap").invoke(ui);
            for(int[] profile:Shared.profiles(preference,scale,false)){
                int pad=profile[0],peer=profile[3],head=heading+peer+1,glyph=profile[6];
                int fitH=RequesterMerchantLayout.requiredHeight(pad,peer,control,head,glyph);
                if(fitH+2*profile[5]>h||250+2*profile[5]>w)continue;
                m=RequesterMerchantLayout.fit((w-250)/2,(h-fitH)/2,250,fitH,pad,peer,control,head,glyph,px(40,scale),px(50,scale),geo);
                if(m!=null){rosterH=fitH;rosterPad=pad;break;}
            }
            if(m!=null){
                rosters++;
                check(m.rows()[0].x()==m.headerBand().x()&&m.rows()[0].w()==m.headerBand().w(),"header/row equal edges");
                check(Math.abs(m.prev().w()-m.next().w())<=1&&Math.abs(m.next().w()-m.cancel().w())<=1,"same-tier equal-fill footer peers");
                check(m.prev().x()==m.panel().x()+rosterPad&&m.cancel().right()==m.panel().right()-rosterPad,"footer common content edges");
                check(m.prev().bottom()==m.panel().bottom()-rosterPad,"footer bottom inset");
                for(int i=0;i<6;i++){check(m.panel().contains(m.rows()[i]),"real row hit");if(i>0)check(!m.rows()[i].intersects(m.rows()[i-1]),"no row overlap");check(m.rows()[i].contains(m.mediaIcons()[i])&&m.rows()[i].contains(m.rowLabels()[i])&&m.rows()[i].contains(m.rowArrows()[i]),"shared anchored media row");}
                for(double local:new double[]{0.8,1,1.1266,1.5})if(250*local<=w&&rosterH*local<=h){
                    var panel=RequesterMerchantLayout.screenRect(m.panel(),w,h,local); var band=RequesterMerchantLayout.screenRect(m.headerBand(),w,h,local); var row=RequesterMerchantLayout.screenRect(m.rows()[0],w,h,local);
                    check(panel.contains(band)&&band.x()==row.x()&&band.right()==row.right(),"actual fractional projection");
                }
            }
          }
        check(viable>0&&side>0&&stacked>0&&scroll>0&&rosters>0,"all domain modes exercised: "+viable+"/"+side+"/"+stacked+"/"+scroll+"/"+rosters);
        check(RequesterWorkspace.from(null,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,new Shared(1))==null,"unsafe empty receipt");
        System.out.println("Requester density: "+checks+" checks, "+viable+" layouts, "+side+" side, "+stacked+" stacked, "+scroll+" scroll, "+compact+" compact alternatives, "+fallback+" safe fallback, "+rosters+" rosters");
    }
    private static void RectCheck(RequesterWorkspace w,int i){
        var hit=w.nativeHit(i);check((i<24?w.container:w.inventory).contains(hit),"native real section "+i);
        check(hit.w()==18&&hit.h()==18,"unchanged slot pitch");
    }
}
