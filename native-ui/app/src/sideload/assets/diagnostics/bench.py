"""只在隔离的临时会话目录内运行。输出固定枚举、数值和自身校验摘要。"""
import os, sys, pathlib, json, time, shutil, zipfile, tempfile, hashlib
import subprocess as sp
from xml.etree import ElementTree as ET
P=pathlib.Path

def office(p):
    ns='http://schemas.openxmlformats.org/'
    sheet=ns+'spreadsheetml/2006/main'
    rel=ns+'officeDocument/2006/relationships'
    def link(kind,target):
        return f'<Relationships xmlns="{ns}package/2006/relationships"><Relationship Id="rId1" Type="{rel}/{kind}" Target="{target}"/></Relationships>'
    mime='application/vnd.openxmlformats-officedocument.spreadsheetml.'
    rows=''.join(f'<row r="{i}"><c r="A{i}"><v>{i*10}</v></c><c r="B{i}"><v>{i}</v></c></row>' for i in range(1,11))
    with zipfile.ZipFile(p,'x',zipfile.ZIP_DEFLATED) as z:
        z.writestr('[Content_Types].xml',f'<Types xmlns="{ns}package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Override PartName="/xl/workbook.xml" ContentType="{mime}sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="{mime}worksheet+xml"/></Types>')
        z.writestr('_rels/.rels',link('officeDocument','xl/workbook.xml'))
        z.writestr('xl/workbook.xml',f'<workbook xmlns="{sheet}" xmlns:r="{rel}"><sheets><sheet name="Deck" sheetId="1" r:id="rId1"/></sheets></workbook>')
        z.writestr('xl/_rels/workbook.xml.rels',link('worksheet','worksheets/sheet1.xml'))
        z.writestr('xl/worksheets/sheet1.xml',f'<worksheet xmlns="{sheet}"><sheetData>{rows}</sheetData></worksheet>')
    with zipfile.ZipFile(p) as z:
        assert z.testzip() is None
        vals=[int(v[1][0].text) for v in ET.fromstring(z.read('xl/worksheets/sheet1.xml'))[0]]
        assert vals==list(range(1,11))
        return [len(vals),sum(vals)]

def pack(p):
    import zipimport
    zpath=str(p/'deck.zip')
    with zipfile.ZipFile(zpath,'x')as z:
        z.writestr('deck67.py','def calc(x):return x*7')
    ns={}
    exec(zipimport.zipimporter(zpath).get_code('deck67'),ns)
    return ns['calc'](6)

def run(*cmd):
    p=sp.run(cmd,stdout=sp.PIPE,stderr=sp.PIPE,timeout=12)
    if p.returncode:
        raise ChildProcessError(p.returncode)
    return p.stdout.decode().strip()

def files():
    d=P('data');d.mkdir()
    for i in range(4):(d/str(i)).mkdir()
    for i in range(120):
        f=d/f'note{i:03}.txt';f.write_text(f'{i:03}')
        f.rename(d/str(i%4)/f.name)
    vals=[]
    for i in range(4):
        items=[int(x.read_text())for x in (d/str(i)).iterdir()]
        assert len(items)==30 and all(x%4==i for x in items)
        vals.extend(items)
    assert sorted(vals)==list(range(120))
    return sum(vals)

def code():
    d=P('src');d.mkdir()
    for i in range(60):
        (d/f'm{i:02}.py').write_text(f'def cost(x):return x+{i}'+(' # OLD_PRICE' if i in [7,31,53]else ''))
    hits=[p for p in d.iterdir() if 'OLD_PRICE' in p.read_text()]
    assert len(hits)==3
    for p in hits:p.write_text(p.read_text().replace('x+','x+2*'))
    total=0
    for p in d.iterdir():
        ns={};exec(p.read_text(),ns);total+=ns['cost'](1)
    assert total==1921
    return total

def git():
    run('git','init','repo')
    (P('repo')/'a').write_text('A')
    run('git','-C','repo','add','a')
    run('git','-C','repo','-c','user.name=DeckBench','-c','user.email=bench@example.invalid','commit','-m','first')
    run('git','clone','repo','copy')
    assert P('copy/a').read_text()=='A'
    return 1

def analysis():
    import sqlite3
    c=sqlite3.connect(':memory:')
    c.execute('create table t(x int)')
    c.executemany('insert into t values(?)',((i,)for i in range(1,10001)))
    x=c.execute('select avg(x) from t').fetchone()[0];c.close()
    assert x==5000.5
    return x

def media():
    import wave
    with wave.open('s.wav','wb') as w:
        w.setparams((1,2,48000,0,'NONE',''));w.writeframes(bytes(96000))
    run('ffmpeg','-nostdin','-v','error','-i','s.wav','s.flac')
    return run('ffprobe','-v','error','-show_entries','stream=codec_name,sample_rate,duration','-of','csv=p=0','s.flac')

def web():
    P('package.json').write_text(json.dumps({'name':'deck','version':'1.0.0','scripts':{'test':'node t.js'}}))
    P('t.js').write_text("console.log('Deck'.toUpperCase())")
    return run('npm','--offline','--silent','test').endswith('DECK')

def build():
    P('sum.c').write_text('#include <stdio.h>\nint main(){int s=0;for(int i=1;i<=100;i++)s+=i;printf("%d",s);return 0;}')
    run('cc','sum.c','-o','sum')
    return run('./sum')

def measure(fn):
    start=time.perf_counter_ns()
    try:v=fn()
    except Exception as ex:v=type(ex).__name__+(str(ex.args[0])if isinstance(ex,ChildProcessError)else '')
    return [v,round((time.perf_counter_ns()-start)/1e6,2)]

def main():
    meta=dict(sha=hashlib.sha256(P(__file__).read_bytes()).hexdigest(),py=sys.version.split()[0],tty=os.isatty(1))
    meta['bin']={t:bool(shutil.which(t))for t in 'rg git ffmpeg ffprobe node npm cc gcc clang pip apk libreoffice pdftotext'.split()}
    meta['bridge']=bool(os.getenv('INFINITY_TOOL_BRIDGE_NONCE'))
    for tool,key in [('git','hostGit'),('rg','hostRg'),('ffmpeg','hostFfmpeg')]:
        meta[key]=(shutil.which(tool) or '').startswith('/run/infinity/bin/')
    meta['imports']={t:measure(lambda:bool(__import__(t)))[0]for t in 'requests numpy pandas PIL docx openpyxl fitz pip'.split()}
    print('D67'+json.dumps(meta,separators=(',',':')),flush=True)
    root=os.getcwd()
    for i in range(3):
        os.chdir(tempfile.mkdtemp(dir=root,prefix='sample67-'))
        tests=[files,code,git,lambda:sum(json.loads(json.dumps({'id':n,'v':n*n}))['v']for n in range(1,101)),
               lambda:office(P('a.xlsx')),analysis,media,web,build,lambda:pack(P('.')),lambda:len(run('rg','-l','OLD_PRICE','src').splitlines())]
        print('D67'+json.dumps([measure(f)for f in tests],separators=(',',':')),flush=True)
    os.chdir(root)
if __name__=='__main__':main()
