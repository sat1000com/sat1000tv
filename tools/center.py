#!/usr/bin/env python3
"""يجهّز تحديثاً للموقع في مجلد updates/ ويوقّعه. يبقى الأحدث و3 نسخ قديمة، ويُحذف ما قبلها.
الاستخدام: center.py KEY VERSION PREV.zip "ملاحظة" ... [--add مسار] [--out مجلد] [--files مجلد]
المفتاح لا يوضع في المستودع أبداً."""
import sys,json,zipfile,hashlib,subprocess,base64,glob,os,datetime,argparse
a=argparse.ArgumentParser();a.add_argument('key');a.add_argument('version');a.add_argument('prev');a.add_argument('notes',nargs='+');a.add_argument('--add',action='append',default=[]);a.add_argument('--out',default='updates');a.add_argument('--files',default='site/files');x=a.parse_args()
sha=lambda b:hashlib.sha256(b).hexdigest(); vk=lambda s:[int(i) for i in s.split('.')]
F=sorted(set(json.load(zipfile.ZipFile(x.prev).open('manifest.json'))['files'])|set(x.add)); D={k:open(f'{x.files}/{k}','rb').read() for k in F}
today=datetime.date.today().isoformat(); os.makedirs(x.out,exist_ok=True); name=f'baladna-{x.version}.zip'; p=f'{x.out}/{name}'
with zipfile.ZipFile(p,'w',zipfile.ZIP_DEFLATED) as z:
    z.writestr('manifest.json',json.dumps({'product':'baladna','version':x.version,'min_version':'19.1','date':today,'notes_ar':x.notes,'files':{k:sha(v) for k,v in D.items()},'delete':[]},ensure_ascii=False,indent=1))
    for k,v in D.items(): z.writestr('files/'+k,v)
b=open(p,'rb').read(); j=json.dumps({'product':'baladna','version':x.version,'file':name,'sha256':sha(b),'size':len(b),'date':today,'notes_ar':x.notes},ensure_ascii=False,indent=1).encode()
open(f'{x.out}/latest.json','wb').write(j); open(f'{x.out}/latest.sig','wb').write(base64.b64encode(subprocess.run(['openssl','dgst','-sha256','-sign',x.key],input=j,stdout=subprocess.PIPE,check=True).stdout))
Z=sorted(glob.glob(f'{x.out}/baladna-*.zip'),key=lambda f:vk(os.path.basename(f)[8:-4]),reverse=True)
for f in Z[4:]: os.remove(f)
print(name,len(F),len(b),[os.path.basename(f) for f in Z[:4]])
