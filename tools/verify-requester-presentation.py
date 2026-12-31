"""Isolated binary contract checks (not Minecraft runtime or visual proof).

Compiles the actual optional Requester port against minimal Minecraft types.
Each case runs in a fresh JVM, as when starting a game with different installed
mods. No mocking framework, loader, third-party library, or internet is needed.
"""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "common/src/sightplaneClient/java/com/qshop/requester/client"
BASE = "com.qshop.requester.client"
HOST = "com.qshop.client.presentation.ShopUi"
SLOTS = "com.qshop.client.presentation.ShopNativeSlots"
SLOT_SRC = """
import java.util.List;
public final class ShopNativeSlots {
    public static Object capture(List<?> slots){return slots;}
    public static boolean apply(Object token,List<?> slots,int[] xy){return token==slots&&xy.length==120;}
    public static boolean matches(Object token,List<?> slots){return token==slots;}
    public static boolean restore(Object token,List<?> slots){return token==slots;}
}"""
STUB = {
    "net.minecraft.client.gui.GuiGraphics": "public final class GuiGraphics {}",
    "net.minecraft.client.gui.Font": "public final class Font {}",
    "net.minecraft.client.gui.components.EditBox": "public final class EditBox {}",
    "net.minecraft.network.chat.Component": "public interface Component {}",
}
HOST_SRC = """
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
public final class ShopUi {
    public static boolean live = true;
    public static boolean worldBackdropEnabled(){return live;}
    public static boolean draw(GuiGraphics g,String role,int x,int y,int w,int h,int flags){
        return live && role.equals("slot") && x==5 && y==6 && w==18 && h==18 && flags==3;
    }
    public static boolean text(GuiGraphics g,Component c,int x,int y,int w,int h,String role,boolean center,int argb){
        return live && role.equals("body") && x==1 && y==2 && w==30 && h==12 && center && argb==-1;
    }
    public static int color(String role,int legacy){return live?legacy+1:legacy;}
    WORKSPACE
    VISUALS
}"""
MAIN = """
public final class Acceptance {
    static void ok(boolean x){if(!x)throw new AssertionError();}
    static boolean draw(){return RequesterPresentation.draw(null,"slot",5,6,18,18,3);}
    static boolean caption(){return RequesterPresentation.text(null,null,1,2,30,12,"body",true,-1);}
    public static void main(String[] args) throws Exception {
        String mode=args[0];
        if(mode.equals("absent") || mode.equals("old") || mode.equals("ui1") || mode.equals("ui2-controls1") || mode.equals("ui2-controls2")) {
            ok(!RequesterPresentation.enabled() && !draw() && !caption());
            ok(RequesterPresentation.workspace(640,480,22,12,6,14,3,10)==null);
            ok(RequesterPresentation.capture(java.util.List.of())==null);
            ok(!RequesterPresentation.panelGlass(null,640,480,new int[]{0,0,10,10}));
            ok(RequesterPresentation.inputField(null,1,2,30,16,null,8)==null);
            ok(RequesterPresentation.color("text",4)==4);
        } else {
            ok(RequesterPresentation.enabled());
            ok(draw() && caption());
            ok(RequesterPresentation.panelGlass(null,640,480,new int[]{0,0,10,10}));
            ok(RequesterPresentation.panelHeader(null,null,1,2,30,16,1.0,new int[0]));
            ok(RequesterPresentation.inputField(null,1,2,30,16,null,8)!=null);
            int[] xy=RequesterPresentation.workspace(640,480,22,12,6,14,3,10);
            ok(xy!=null && xy.length==120);
            java.util.List<?> slots=java.util.List.of("fixture");
            Object binding=RequesterPresentation.capture(slots);
            ok(binding!=null && RequesterPresentation.apply(binding,slots,xy) && RequesterPresentation.matches(binding,slots));
            Class<?> host=Class.forName("com.qshop.client.presentation.ShopUi");
            if(mode.equals("broken")){
                ok(RequesterPresentation.color("text",4)==4);
                ok(!RequesterPresentation.enabled() && !draw());
                ok(RequesterPresentation.restore(binding,slots));
                RequesterPresentation.closeScreen();
            } else {
                ok(RequesterPresentation.color("text",4)==5);
                host.getField("live").setBoolean(null,false);
                ok(!RequesterPresentation.enabled() && !draw() && !caption());
                ok(RequesterPresentation.restore(binding,slots));
                RequesterPresentation.closeScreen();
                ok(!RequesterPresentation.panelGlass(null,640,480,new int[]{0,0,10,10}));
                ok(RequesterPresentation.color("text",4)==4);
                host.getField("live").setBoolean(null,true);
                ok(RequesterPresentation.enabled() && draw() && caption());
            }
        }
        ok(RequesterPresentation.state(true,true,false,true)==15);
        System.out.println("Requester optional presentation contract passed: "+mode);
    }
}"""

def save(where, name, source):
    path=where.joinpath(*name.split(".")).with_suffix(".java")
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text("package "+name.rsplit(".",1)[0]+";\n"+source,encoding="utf-8")
    return str(path)

def run():
    java_home=os.environ.get("JAVA_HOME")
    java=str(Path(java_home)/"bin"/"java") if java_home else shutil.which("java")
    javac=str(Path(java_home)/"bin"/"javac") if java_home else shutil.which("javac")
    if not (java and javac):
        raise SystemExit("Set JAVA_HOME or install a JDK >=17.")
    with tempfile.TemporaryDirectory() as tmp:
        tmp=Path(tmp)
        base, classes=tmp/"src",tmp/"classes"
        classes.mkdir()
        cs=[save(base,name,source) for name,source in STUB.items()]
        subprocess.run([javac,"--release","17","-d",str(classes),str(CLIENT/"RequesterPresentation.java"),str(CLIENT/"RequesterWorkspace.java"),
                        save(base,BASE+".Acceptance",MAIN),*cs],check=True)
        for mode in ["absent","old","ui1","ui2-controls1","ui2-controls2","enabled","broken"]:
            extra=tmp/mode
            extra.mkdir()
            if mode!="absent":
                workspace="" if mode in ("old","ui1") else "public static int[] workspace(int a,int b,int c,int d,int e,int f,int g,int h,int i,int j,int k,int l){return live&&c==2&&d==4&&e==3&&f==18?new int[120]:null;}"
                visuals="" if mode in ("old","ui1","ui2-controls1") else """
                    public static boolean panelGlass(GuiGraphics g,int w,int h,int[] rects){return live&&w==640&&h==480&&rects.length==4;}
                    public static boolean panelHeader(GuiGraphics g,Component c,int x,int y,int w,int h,double scale,int[] trail){return live&&scale==1&&x==1&&trail.length==0;}
                    public static EditBox inputField(Font f,int x,int y,int w,int h,Component c,int cap){return live&&cap==8?new EditBox():null;}
                    public static void closeScreen(){}
                    public static int[][] densityCandidates(double s,boolean r){return new int[0][];}
                    public static int[] fontRoleTokensPx(){return new int[0];}
                    public static int[] fontRoleTokens(double s){return new int[0];}
                    public static int formalHeaderHeight(double s,int pixels){return pixels;}
                    public static int[] panelPlan(int a,int b,int c,int d,int e,int f,int g,int h,int i,int j){return new int[0];}
                    public static int[] formRows(int a,int b,int c,int d,int e,int[] f,int[] g){return new int[0];}
                    public static int[] equalPeers(int a,int b,int c,int d,int e,int f,int g,int h,String align){return new int[0];}
                    public static int[] anchoredRow(int a,int b,int c,int d,int e,int[] f,int[] g,int[] h,int[] i,int[] j){return new int[0];}
                    public static int[] fillPeers(int a,int b,int c,int d,int e,int f,int g){return new int[0];}
                    public static int textWidth(Component c,String role,double scale){return 0;}
                    public static int[] scrollThumb(int a,int b,int c,int d,int e,int f,int g){return new int[0];}
                    public static int scrollOffset(int a,int b,int c,int d,int e,int f,int g,double y,double grab){return 0;}
                """
                if mode=="ui2-controls2":visuals=visuals.replace("panelHeader(","sectionHeader(")
                host_src=HOST_SRC.replace("WORKSPACE",workspace).replace("VISUALS",visuals)
                if mode=="old":host_src=host_src.replace("worldBackdropEnabled(", "enabled(")
                if mode=="broken":host_src=host_src.replace("return live?legacy+1:legacy;", 'throw new NoSuchMethodError("fixture");')
                path=save(base,HOST,host_src)
                sources=[path]
                if mode in ("ui2-controls1","ui2-controls2","enabled","broken"):sources.append(save(base,SLOTS,SLOT_SRC))
                subprocess.run([javac,"--release","17","-cp",str(classes),"-d",str(extra),*sources],check=True)
            subprocess.run([java,"-cp",os.pathsep.join([str(classes),str(extra)]),BASE+".Acceptance",mode],check=True)
if __name__=="__main__":
    run()
