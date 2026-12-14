"""Check compiled Forge event subscribers for dynamic listener-name collisions.
Forge EventBus 6.2 IEventListenerFactory uses package, declaring *simple* name, method
and event *simple* name. Nested Registration classes in one package therefore collide.
Reads only local compiled class files. Usage: python tools/check_event_subscriber_keys.py
"""
from pathlib import Path
import argparse, struct, collections
from io import BytesIO
ROOT=Path(__file__).resolve().parents[1]
SUB='Lnet/minecraftforge/eventbus/api/SubscribeEvent;'

def item(f,n): return f.read(n)
def u1(f): return item(f,1)[0]
def u2(f): return int.from_bytes(item(f,2),'big')
def u4(f): return int.from_bytes(item(f,4),'big')

def pairs(f,p):
    for _ in range(u2(f)):u2(f);value(f,p)
def annotation(f,p):
    name=p[u2(f)];pairs(f,p);return name
def value(f,p):
    kind=chr(u1(f))
    if kind=='e':u2(f);u2(f)
    elif kind=='@':annotation(f,p)
    elif kind=='[':
        for _ in range(u2(f)):value(f,p)
    else:u2(f)

def methods(path):
    f=BytesIO(path.read_bytes());assert u4(f)==0xcafebabe
    u2(f);u2(f);n=u2(f);p=[None]*n;i=1
    sizes={3:4,4:4,5:8,6:8,7:2,8:2,9:4,10:4,11:4,12:4,15:3,16:2,17:4,18:4,19:2,20:2}
    while i<n:
        tag=u1(f)
        if tag==1:p[i]=item(f,u2(f)).decode('utf-8','replace')
        elif tag==7:p[i]=u2(f)
        else:item(f,sizes[tag])
        i+=2 if tag in (5,6) else 1
    u2(f);owner=p[p[u2(f)]];u2(f);item(f,2*u2(f))
    for group in (0,1):
        for _ in range(u2(f)):
            u2(f);name=p[u2(f)];desc=p[u2(f)];found=False
            for _ in range(u2(f)):
                attr=p[u2(f)];data=item(f,u4(f))
                if group and attr=='RuntimeVisibleAnnotations':
                    a=BytesIO(data)
                    for _ in range(u2(a)):
                        if annotation(a,p)==SUB:found=True
            if found and desc.startswith('(L') and ';' in desc:
                event=desc[2:desc.index(';')];pkg,_,clazz=owner.rpartition('/')
                key=(pkg,clazz.split('$')[-1],name,event.split('/')[-1].split('$')[-1])
                yield key,owner+'.'+name+desc

def main():
    ap=argparse.ArgumentParser(description=__doc__);ap.add_argument('--classes',type=Path,default=ROOT/'build/classes/java/main')
    cfg=ap.parse_args();registry=collections.defaultdict(set)
    for path in cfg.classes.rglob('*.class'):
        for key,name in methods(path):registry[key].add(name)
    if not registry:raise SystemExit('No compiled @SubscribeEvent found. Build Java classes first.')
    bad={k:sorted(v) for k,v in registry.items() if len(v)>1}
    for key,names in bad.items():print('Collision',key,*names,sep='\n  ')
    print('FORGE_LISTENER_KEYS: annotated=%d unique=%d collisions=%d'%(
          sum(len(v) for v in registry.values()),len(registry),len(bad)))
    return int(bool(bad))
if __name__=='__main__':raise SystemExit(main())
