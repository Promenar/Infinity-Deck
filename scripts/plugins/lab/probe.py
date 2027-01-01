"""只向独立实验应用提供本地静态目录快照，返回固定数值和插件 ID。"""
import argparse
import json
from pathlib import Path
import re
import shlex
import subprocess

APP = "com.promenar.infinity.debug.barelab"
COMPONENT = APP + "/com.promenar.infinity.plugins.PluginLabReceiver"
ACTION = "com.promenar.infinity.pluginlab."

def invoke(index=None, hold=False):
    check=subprocess.check_output(["adb","shell","run-as",APP,"pwd"], text=True).strip()
    if not check.endswith("/"+APP):
        raise RuntimeError("目标不是本轮实验身份")
    if index:
        data=Path(index).read_bytes()
        if not 1<=len(data)<=262144:
            raise ValueError("目录体积不合规")
        cmd=shlex.join(["run-as",APP,"sh","-c",
            "mkdir -p files && cat > files/candidate.json && mv files/candidate.json files/index.json"])
        subprocess.run(["adb","shell","-T",cmd], input=data,check=True,timeout=15)
    reply=subprocess.check_output(["adb","shell","am","broadcast","--include-stopped-packages",
        "-a",ACTION+("HOLD" if hold else "TEST"),"-n",COMPONENT],text=True,timeout=25)
    match=re.search(r'completed: result=1, data="(\{.*\})"', reply)
    if not match:
        code=re.search(r'completed: result=(-?\d+)(?:, data="(failed_\w+)")?',reply)
        if not code or code.groups() == ("0", None):
            raise RuntimeError("没有实验回执，系统可能延迟了广播。请检查实验宿主状态，勿计入执行耗时。")
        raise RuntimeError(("实验调用失败",code.groups()))
    result=json.loads(match[1])
    allowed={"available","updates","added","exit","ms","full","office","runtime","combined",
             "native","changed","discovered","untrusted","timeout","rejected"}
    if set(result)-allowed or any(type(v)!=int and
            (k not in {"added","available","updates"} or not re.fullmatch("[a-z0-9_,]*",v))
            for k,v in result.items()):
        raise ValueError("回执字段异常")
    return result

if __name__=="__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--index",type=Path)
    cli.add_argument("--hold",action="store_true")
    opt=cli.parse_args()
    result=invoke(opt.index,opt.hold)
    print(json.dumps(result,sort_keys=True))
    raise SystemExit(int(result.get("exit")!=0))
