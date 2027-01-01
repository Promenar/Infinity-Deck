"""生成两类资源插件及整合版共用的测试载荷，只用一次性实验签名。"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import secrets
import shutil
import subprocess
import sys
import tempfile
from urllib.request import urlopen
from urllib.parse import urlsplit
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
SDK = Path(os.environ.get("ANDROID_HOME", Path.home()/"Library/Android/sdk"))
TOOLS = SDK/"build-tools/37.0.0"
NDK = SDK/"ndk/28.2.13676358/toolchains/llvm/prebuilt"
LIB = "libpyext_infinity_stats.so"
CLI = "libdecksum.so"
PINS = {
    ("openpyxl", "3.1.4"): "ec17f6483f2b8f7c88c57e5e5d3b0de0e3fb9ac70edc084d28e864f5b33bbefd",
    ("openpyxl", "3.1.5"): "5282c12b107bffeef825f4617dc029afaf41d0ea60823bbb665ef3079dc79de2",
    ("et_xmlfile", "2.0.0"): "7a91720bc756843502c3b7504c77b8fe44217c85c537d85037f0f536151b2caa",
}

def payload(data, digest):
    if hashlib.sha256(data).hexdigest() != digest:
        raise ValueError("素材摘要不符")
    return data

def publish(stage, target):
    if target.exists() or target.is_symlink():
        raise FileExistsError("请指定全新的输出目录")
    stage.rename(target)

def fetch(url, host):
    u=urlsplit(url)
    if u.scheme!="https" or u.netloc!=host:
        raise ValueError("下载源不符")
    with urlopen(url,timeout=30) as r:
        if r.url!=url:
            raise ValueError("下载地址发生变化")
        return r.read(2_000_000)

def wheel(name,version):
    meta=json.loads(fetch(f"https://pypi.org/pypi/{name}/{version}/json","pypi.org"))
    url,=[e["url"] for e in meta["urls"] if e["digests"]["sha256"]==PINS[name,version] and not e["yanked"]]
    return payload(fetch(url,"files.pythonhosted.org"),PINS[name,version])

def run(*args,**opts):
    return subprocess.run(args,check=True,**opts)

def key(folder):
    ks=folder/"local.jks"
    env=dict(os.environ,LAB_SIGN=secrets.token_hex(24))
    run("keytool","-genkeypair","-keystore",ks,"-alias","test","-keyalg","RSA","-keysize","3072",
        "-validity","30","-dname","CN=Infinity Lab Only","-storepass:env","LAB_SIGN","-noprompt",env=env)
    return ks,env

def package(folder,output,signer,name,v,files):
    doc=folder/"manifest.xml"
    doc.write_text(f'''<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="com.promenar.infinity.pluginlab.{name}" android:versionCode="{v}" android:versionName="1.{v-1}.0">
    <uses-sdk android:minSdkVersion="31" android:targetSdkVersion="36"/>
    <application android:label="Infinity Lab {name}" android:hasCode="false"
        android:allowBackup="false" android:extractNativeLibs="true">
        <activity android:name="android.app.Activity" android:exported="true" android:permission="android.permission.DUMP">
            <intent-filter><action android:name="com.promenar.infinity.pluginlab.DISCOVER"/></intent-filter>
        </activity>
    </application>
</manifest>''')
    pkg=folder/"unsigned.apk"
    aligned=folder/"aligned.apk"
    run(TOOLS/"aapt2","link","-I",SDK/"platforms/android-37.0/android.jar","--manifest",doc,"-o",pkg)
    with zipfile.ZipFile(pkg,"a",zipfile.ZIP_STORED) as z:
        z.writestr("assets/infinity/plugin.json",json.dumps(dict(id=name,minHostProtocol=1,maxHostProtocol=1)))
        z.writestr("assets/infinity/payload.json", json.dumps({k:hashlib.sha256(d).hexdigest() for k,d in files.items()}))
        for path,data in files.items():
            z.writestr(path,data)
    run(TOOLS/"zipalign","-P","16","-f","4",pkg,aligned)
    ks,env=signer
    run(TOOLS/"apksigner","sign","--ks",ks,"--ks-pass","env:LAB_SIGN","--v4-signing-enabled","false",
        "--out",output,aligned,env=env)
    run(TOOLS/"apksigner","verify",output)
    public=run("keytool","-exportcert","-alias","test","-keystore",ks,
               "-storepass:env","LAB_SIGN",env=env,capture_output=True).stdout
    return hashlib.sha256(public).hexdigest()

def main(target):
    target=target.resolve()
    if target != ROOT/"native-ui/app/build/pluginLab" and ROOT/"artifacts" not in target.parents:
        raise ValueError("实验输出只能放在隔离构建目录")
    if target.exists():
        raise FileExistsError("请指定新的实验输出目录")
    target.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=target.parent) as tmp:
        folder=Path(tmp)
        stage=folder/"out"
        stage.mkdir()
        trust=key(folder)
        certs=set()
        wheels={k:wheel(*k) for k in PINS}
        libs=stage/"jniLibs"
        run(sys.executable,HERE/"build.py","--out",libs)
        abi=libs/"arm64-v8a"
        tools,=NDK.glob("*/bin")
        run(tools/"llvm-strip","--strip-unneeded",abi/LIB)
        run(tools/"aarch64-linux-android31-clang","-fPIE","-pie","-s","-Wl,-z,max-page-size=16384",
            HERE/"runtime.c","-o",abi/CLI)
        for name,v in [("office",1),("office",2),("runtime",1)]:
            if name=="office":
                files={"assets/infinity/sheet.whl":wheels["openpyxl",f"3.1.{v+3}"],
                       "assets/infinity/xml.whl":wheels["et_xmlfile","2.0.0"]}
            else:
                files={"lib/arm64-v8a/"+f:(abi/f).read_bytes() for f in (LIB,CLI)}
            stem=name+str(v)
            cert=package(folder,stage/(stem+".apk"),trust,name,v,files)
            if v==2:
                for filename,data in files.items():
                    out=stage/filename
                    out.parent.mkdir(parents=True,exist_ok=True)
                    out.write_bytes(data)
            certs.add(cert)
        (stage/"host").mkdir()
        cert,=certs
        (stage/"host/lab-cert.txt").write_text(cert)
        # 负样本用另一个签名，测试加载过程对发布者的校验。
        folder2=folder/"untrusted"
        folder2.mkdir()
        package(folder,stage/"untrusted.apk",key(folder2),"runtime",1,files)
        publish(stage,target)

if __name__ == "__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out",required=True,type=Path)
    main(parser.parse_args().out)
