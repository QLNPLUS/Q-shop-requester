"""Isolated binary contract checks (not Minecraft runtime or visual proof).

Compiles the actual optional Requester port against only two Minecraft type names.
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
STUB = {
    "net.minecraft.client.gui.GuiGraphics": "public final class GuiGraphics {}",
    "net.minecraft.network.chat.Component": "public interface Component {}",
}
HOST_SRC = """
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
public final class ShopUi {
    public static boolean live = true;
    public static boolean enabled(){return live;}
    public static boolean draw(GuiGraphics g,String role,int x,int y,int w,int h,int flags){
        return live && role.equals("slot") && x==5 && y==6 && w==18 && h==18 && flags==3;
    }
    public static boolean text(GuiGraphics g,Component c,int x,int y,int w,int h,String role,boolean center,int argb){
        return live && role.equals("body") && x==1 && y==2 && w==30 && h==12 && center && argb==-1;
    }
    public static int color(String role,int legacy){return live?legacy+1:legacy;}
    METRIC
}"""
MAIN = """
public final class Acceptance {
    static void ok(boolean x){if(!x)throw new AssertionError();}
    static boolean draw(){return RequesterPresentation.draw(null,"slot",5,6,18,18,3);}
    static boolean caption(){return RequesterPresentation.text(null,null,1,2,30,12,"body",true,-1);}
    public static void main(String[] args) throws Exception {
        String mode=args[0];
        if(mode.equals("absent") || mode.equals("old")) {
            ok(!RequesterPresentation.enabled() && !draw() && !caption());
            ok(RequesterPresentation.metric("peerGap",6)==6 && RequesterPresentation.color("text",4)==4);
        } else {
            ok(RequesterPresentation.enabled());
            ok(draw() && caption());
            Class<?> host=Class.forName("com.qshop.client.presentation.ShopUi");
            if(mode.equals("broken")){
                ok(RequesterPresentation.metric("peerGap",6)==6);
                ok(!RequesterPresentation.enabled() && !draw());
            } else {
                ok(RequesterPresentation.metric("peerGap",6)==8 && RequesterPresentation.color("text",4)==5);
                host.getField("live").setBoolean(null,false);
                ok(!RequesterPresentation.enabled() && !draw() && !caption());
                ok(RequesterPresentation.metric("peerGap",6)==6 && RequesterPresentation.color("text",4)==4);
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
        subprocess.run([javac,"--release","17","-d",str(classes),str(CLIENT/"RequesterPresentation.java"),
                        save(base,BASE+".Acceptance",MAIN),*cs],check=True)
        for mode in ["absent","old","enabled","broken"]:
            extra=tmp/mode
            extra.mkdir()
            if mode!="absent":
                metric={"old":"","enabled":"public static int metric(String r,int n){return live?n+2:n;}",
                        "broken":'public static int metric(String r,int n){throw new NoSuchMethodError("fixture");}'}[mode]
                path=save(base,HOST,HOST_SRC.replace("METRIC",metric))
                subprocess.run([javac,"--release","17","-cp",str(classes),"-d",str(extra),path],check=True)
            subprocess.run([java,"-cp",os.pathsep.join([str(classes),str(extra)]),BASE+".Acceptance",mode],check=True)
if __name__=="__main__":
    run()
