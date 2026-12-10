"""Verify the clean-device notification UX on a disposable Android emulator."""
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.run(["adb",*args],check=True,capture_output=True,text=True,timeout=45).stdout

def screen():
    adb("shell","uiautomator","dump","/data/local/tmp/focus-smoke.xml")
    return ET.fromstring(adb("exec-out","cat","/data/local/tmp/focus-smoke.xml"))

def wait_label(*labels):
    deadline=time.monotonic()+45
    last=[]
    while time.monotonic()<deadline:
        try:
            root=screen()
        except (subprocess.SubprocessError, ET.ParseError):
            time.sleep(2);continue
        last=[(n.get("package"),n.get("text") or n.get("content-desc")) for n in root.iter("node")]
        if any(pkg in ("com.android.permissioncontroller","com.google.android.permissioncontroller") for pkg,_ in last):
            raise AssertionError("First launch opened a system permission dialog before a request")
        for n in root.iter("node"):
            if (n.get("text") or n.get("content-desc") or "").strip() in labels:
                return n
        time.sleep(2)
    raise AssertionError(f"{labels} not found; last screen {last}")

def tap(n):
    x1,y1,x2,y2=map(int,re.findall(r"\d+",n.get("bounds")))
    adb("shell","input","tap",str((x1+x2)//2),str((y1+y2)//2))

def main():
    package=os.environ["APP_PACKAGE"]
    adb("shell","am","start","-W","-n",package+"/com.example.MainActivity")
    n=wait_label("Get Started")
    assert n.get("package")==package
    tap(n)
    n=wait_label("Skip for now / Continue as Guest")
    assert n.get("package")==package
    tap(n)
    n=wait_label("Set Up Permissions")
    assert n.get("package")==package
    tap(n)
    n=wait_label("Continue without blocking", "Not now")
    assert n.get("package")==package
    print("Clean launch, guest path, and Set Up Permissions tap passed.")

if __name__=="__main__":main()
