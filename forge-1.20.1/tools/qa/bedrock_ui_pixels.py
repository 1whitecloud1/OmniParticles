"""Check the authored Bedrock UI payload; optionally compare identifiable opaque artwork
with the real Minecraft framebuffer (not the resource manager/texture itself).
Run: python tools/qa/bedrock_ui_pixels.py [--shot wheel-frame.png --gui 367x220 --body full]
A source-image comparison is not a two-client Bedrock-runtime comparison.
"""
import argparse, base64, hashlib, io, json, struct, zipfile
from pathlib import Path
from PIL import Image

parser = argparse.ArgumentParser()
parser.add_argument('--shot',type=Path); parser.add_argument('--gui')
parser.add_argument('--body',choices=['full']+['c%d'%i for i in range(8)],default='full')
parser.add_argument('--report',type=Path)
args = parser.parse_args()
root = Path(__file__).resolve().parents[2]
parts = sorted((root/'src/main/asset-sources/bedrock_ui').glob('*.b64'))
raw = b''.join(base64.b64decode(x.read_bytes().strip(),validate=True) for x in parts)
assert len(raw)==2408111 and hashlib.sha256(raw).hexdigest()=='4a9ce79b9a16c1274d24611d8e1955586784b0452d72cffb6fe3237a248148f3'
z=zipfile.ZipFile(io.BytesIO(raw))
names=[n for n in z.namelist() if n.endswith('.png')]
assert len(names)==199
d=json.loads(z.read('ui/bedrock_morph.json')); dims=json.loads(z.read('ui/bedrock_dimensions.json'))
child=lambda p,k:next(v for row in p['controls'] for name,v in row.items() if name.split('@')[0]==k)
def walk(node):
    yield node
    for row in node.get('controls',[]):
        for v in row.values(): yield from walk(v)
def art(id): return Image.open(io.BytesIO(z.read('textures/voxel_morph_ui/'+id+'.png'))).convert('RGBA')
for n in names:
    data=z.read(n); key=Path(n).stem
    assert list(struct.unpack('>II',data[16:24]))==dims[key]
    installed=root/'build/resources/main/assets/omniparticles'/n
    if installed.exists(): assert installed.read_bytes()==data, n
for obj in d.values():
    if not isinstance(obj,dict): continue
    for node in walk(obj):
        if node.get('texture','').startswith('textures/voxel_morph_ui/'): assert node['texture']+'.png' in names
        if 'uv' in node:
            frames=d[node['uv'].split('.')[-1]];w,h=dims[node['texture'].split('/')[-1]]
            assert frames['frame_count']*frames['frame_step']==w
            assert h==node['uv_size'][1] and frames['frame_step']==node['uv_size'][0]
result={'resource_files':len(names),'source_archive_sha256':hashlib.sha256(raw).hexdigest(),'hud_nodes':len(list(walk(d['hud'])))-1,'menu_nodes':len(list(walk(d['morph_menu'])))-1,
    'method':'Source archive integrity, references and source UV dimensions; optional real Java framebuffer sample. Does not establish Bedrock-native parity.'}
if args.shot:
    if not args.gui: parser.error('use measured gui width x height')
    shot=Image.open(args.shot).convert('RGB'); W,H=shot.size
    gw,gh=map(int,args.gui.lower().split('x'));sx=W/gw;sy=H/gh
    layout=min(1,gw/380,gh/228)
    body=child(child(child(d['morph_menu'],'wheel'),'body'),args.body)
    tex=art(body['texture'].split('/')[-1]);tw,th=tex.size
    w,h=body['size'];ox,oy=body['offset'];left=((gw/2)+(ox-w/2)*layout)*sx;top=((gh/2)+(oy-h/2)*layout)*sy
    ww=w*layout*sx;hh=h*layout*sy
    # Compare only fully opaque interior texels of a settled central body; never skin/sky/text/bloom.
    # Local variation guard prevents subpixel sample locations at texel edges dominating the result.
    errors=[];points=[];tp=tex.load();actual=shot.load()
    for y in range(max(0,int(top)+2),min(H,int(top+hh)-1)):
        for x in range(max(0,int(left)+2),min(W,int(left+ww)-1)):
            u=int((x+.5-left)*tw/ww);v=int((y+.5-top)*th/hh)
            if not(2<=u<tw-2 and 2<=v<th-2): continue
            ref=tp[u,v]
            if ref[3]!=255:continue
            neighbors=(tp[u-1,v],tp[u+1,v],tp[u,v-1],tp[u,v+1])
            if min(n[3] for n in neighbors)!=255 or max(abs(n[c]-ref[c]) for n in neighbors for c in range(3))>15:continue
            errors.append(max(abs(actual[x,y][c]-ref[c]) for c in range(3)))
    if not errors: raise RuntimeError('no comparable original opaque pixels')
    errors.sort();score=sum(x<=18 for x in errors)/len(errors)
    result['centre']={'screenshot':args.shot.name,'body':args.body,'pixels':len(errors),'median_max_channel_error':errors[len(errors)//2],'percent_within_18':round(100*score,3),'bounds':[round(n,2) for n in (left,top,ww,hh)],'pass':len(errors)>=100 and score>=.85}
    if not result['centre']['pass']:result['note']='Not a pass: inspect actual capture state, animation and/or renderer.'
print(json.dumps(result,ensure_ascii=False,indent=2))
if args.report:
    args.report.parent.mkdir(parents=True,exist_ok=True)
    args.report.write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n','utf8')
if args.shot and not result['centre']['pass']: raise SystemExit(1)
