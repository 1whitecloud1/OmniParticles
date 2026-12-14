"""Compare passive Bedrock ordinary voxel_morph and production Forge morph_body with the same inputs.
No game is launched; outputs are written only beneath build/shader-pairs/body-coats.
"""
import argparse
import base64
import ctypes
import hashlib
import io
import itertools
import json
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image,ImageDraw
from desktop_shader_gpu import DesktopGpu, U, TF_BUFFER
import morph_eye_shader_qa as eye

ROOT=Path(__file__).resolve().parents[1]
SH=ROOT/"src/main/resources/assets/omniparticles/shaders"
OUT=ROOT/"build/shader-pairs/body-coats"
FORMS=dict(human=(1,0),cube=(2,0),swarm=(3,0),ball=(2,1),ribbon=(2,2),paper=(2,3),
           sand=(2,4),shell=(2,5),puddle=(2,6))
COATS=("neutral","steam","storm","pulse","lantern","water","amber")
SIZE=(384,256)
BG=(.1450980392,.1882352941,.2666666667)
SLOTS=1728*6
ACTIONS=(("stone",5),("ice",12),("obsidian",13),("magma",14),("wood",19),("metal",20))


def sha(data): return hashlib.sha256(data).hexdigest()
def unpack_matrix(xs):return np.asarray(xs).reshape((4,4),order="F")
def cols(m):return m.reshape(-1,order="F").tolist()


def java_shader(path):
    def incl(m): return java_shader(SH/"include"/(m[1]+".glsl" if not m[1].endswith(".glsl") else m[1]))
    return re.sub(r'(?m)^[ \t]*#moj_import <omniparticles:([^>]+)>.*$',incl,path.read_text("utf-8"))


def intrinsic_source(gl,engine,full):
    # Every source function comes directly from the active Bedrock resource pack and
    # its matching local engine. Only unreachable *dispatch arms* are eliminated in
    # these ordinary third-person form 1..3 samples; no active equation is transplanted.
    loader=gl.Source(engine)
    vs=loader.stage("voxel_morph.vertex",2,("USE_UV_ANIM",))
    fs=loader.stage("voxel_morph.fragment",2,("USE_UV_ANIM",))
    if full: return vs,fs
    p=vs.index("Pose posed(float")
    a=vs.index("    if (form==7.)",p)
    b=vs.index("    RibbonSection section;",a)
    vs=vs[:a]+vs[b:]
    def sub(pattern, repl):
        nonlocal vs
        vs,n=re.subn(pattern,repl,vs,count=1)
        if n!=1: raise ValueError("Bedrock layout changed: "+pattern)
    sub(r'float autoCode=mod\(floor\(EXTRA_ACTOR_UNIFORM4\.x/8192\.\),64\.\);','float autoCode=0.;')
    sub(r'bool firstPerson = mod\(floor\(EXTRA_ACTOR_UNIFORM4\.x/4096\.\),2\.\)>\.5;','bool firstPerson=false;')
    sub(r'bool hasForce=endpoints\.x<0\.[^\n;]*;','bool hasForce=false;')
    sub(r'float loans=floor\(vertical\*\.25\);','float loans=0.;')
    return vs,fs


def feedback(gpu,draw,fields):
    # Direct float32 read; avoid three ~5 MB base64 copies per sample.
    width=sum(fields);count=gpu.bind(draw);g=gpu.gl;buf=gpu.identifier("Buffers")
    a=np.empty((count,width),"<f4")
    g["BindBuffer"](TF_BUFFER,buf.value);g["BufferData"](TF_BUFFER,a.nbytes,None,0x88E1)
    g["BindBufferBase"](TF_BUFFER,0,buf.value); g["Enable"](0x8C89)
    g["BeginTransformFeedback"](0);g["DrawArrays"](0,0,count);g["EndTransformFeedback"]()
    g["Disable"](0x8C89);g["GetBufferSubData"](TF_BUFFER,0,a.nbytes,a.ctypes.data)
    g["BindBufferBase"](TF_BUFFER,0,0);g["DeleteBuffers"](1,ctypes.byref(buf))
    if err:=g["GetError"](): raise RuntimeError(f"transform feedback GL error {err:#x}")
    return np.split(a,np.cumsum(fields[:-1]),axis=1)


def camera_for(gl,form,case):
    direction=(.62,.33,-1.)
    center=(0.,14.,0.)
    span=43.
    if form in ("puddle","sand"):center=(0.,2.,0.);direction=(.68,.66,-.92);span=31.
    if form in ("cube","ball"):center=(0.,7.,0.);span=37.
    if form=="ribbon":center=(0.,3.,23.);direction=(.98,.43,-.12);span=43.
    if case.get("turn"):direction=(.35,.47,.83);center=(-4.,5.,20.);span=58.
    return gl.camera(direction=direction,centre=center,span=span,aspect=SIZE[0]/SIZE[1])


def pack_anchor(x,y,z):
    fields=[min(255,max(0,128+round(2*v))) for v in (x,y,z)]
    return 1+fields[0]+256*fields[1]+65536*fields[2]


def draws(gl,scene,form,coat,case):
    f,t=FORMS[form];t=case.get("tile",t)
    camera=camera_for(gl,form,case)
    sourcecode=f+8*t
    fromform, fromtile=case.get("from",(f,t));fromcode=fromform+8*fromtile
    clock=case["clock"]; phase=case.get("phase",1.)
    speed,stride=case.get("speed",.37),case.get("stride",.91)
    fall,trailx,trailz=.0,.0,.15
    impact=-1.;ax=az=0.
    if form=="ribbon":
        pts=((0,0,16),(0,0,32),(0,0,48)) if not case.get("turn") else ((-8,1,10),(-15,0,21),(-11,0,37))
        ax,az,impact=(pack_anchor(*p) for p in pts)
    level=case.get("level",0)
    word=clock if not level else -1-clock-512*level
    armor=case.get("armor",(0,0,0,0))
    armorword=sum(v*8**i for i,v in enumerate(armor))
    skey=case.get("skin","skin")
    light=case.get("light",.93)
    src=scene.draw("src","bedrock",((fromcode,sourcecode,phase,word),(1,1,ax,az),
                      (speed,16777215.,2+fall,stride),(coat*524288.+armorword,trailx,trailz,impact)),camera)
    src["textures"][1]=skey
    src["uniforms"].update(TILE_LIGHT_COLOR=[light,light,light,1.],UV_ANIM=[0,0,1,1])
    dst={"program":"dst","mesh":"java","textures":[skey,"atlas","functions"],"overlay":False,
         "uniforms":dict(camera,BodyFrom=[fromform,fromtile,1,0],BodyTo=[f,t,1,0],
              BodyMotion=[clock,speed,stride,fall],BodyPath=[trailx,trailz,impact,phase],
              BodyAnchors=[ax,az,coat,level],BodyStyle=[0,0,16777215,0],BodyArmor=list(armor),
              BodyLight=[light,1,9000,10000],BodyLightUv=[0,0],BodyFog=[.9,.9,.9,0],
              BodyForceData=[0,0,0,0],BodyForceDirection=[0,0,0],Sampler0=[0],Sampler2=[2])}
    return src,dst


def read_image(gpu,d):
    return Image.open(io.BytesIO(base64.b64decode(gpu.render(2,SIZE,BG,[d])))).convert("RGB")


def img_stats(x,y):
    a=np.asarray(x,dtype=np.int16);b=np.asarray(y,dtype=np.int16)
    bg=np.rint(np.asarray(BG)*255).astype(np.int16)
    masks=np.any(a!=bg,2),np.any(b!=bg,2)
    changed=np.abs(a-b).max(axis=2)
    return {"source_painted":int(masks[0].sum()),"java_painted":int(masks[1].sum()),
            "mask_mismatch":int((masks[0]!=masks[1]).sum()),"rgb_differ":int((changed!=0).sum()),
            "above_one_rgb":int((changed>1).sum()),"max_rgb":int(changed.max(initial=0)),
            "source_sha":sha(a.astype(np.uint8).tobytes()),"java_sha":sha(b.astype(np.uint8).tobytes())}


def stats(gpu,src,dst):
    apos,aink,askin,alight,atint=feedback(gpu,src,[4,3,4,4,4])
    bpos,bink,bskin,blight=feedback(gpu,dst,[4,4,4,4])
    # The Bedrock mesh writer has (012,023), Minecraft QUADS has (012,230).
    # Normalize duplicate entries/triangle-start order; both use identical diagonals.
    def face(x,java):return x.reshape(SLOTS,6,-1)[:,[0,1,2,4] if java else [0,1,2,5],:]
    def diff(x,y):
        d=np.abs(face(x,False)-face(y,True))
        return float(d.max()) if np.isfinite(d).all() else float("inf")
    return {"clip_abs":diff(apos,bpos),"pigment_abs":diff(aink,bink[:,:3]),
            "skin_abs":diff(askin,bskin),"light_abs":diff(alight[:,:3],blight[:,:3]),
            "alpha_abs":diff(alight[:,3:],bink[:,3:]),"fog_abs":diff(atint[:,3:],blight[:,3:])}


def cases(group):
    samples=[("t0",dict(clock=1.15)),("t_motion",dict(clock=2.02)),("t_chart",dict(clock=2.02,skin="chart",light=.68))]
    for name,case in samples:
        for form,coat in itertools.product(FORMS,range(7)):
            if group=="quick" and (name!="t0" or form not in ("human","ball","shell") or coat not in (0,1)):continue
            yield name,form,coat,case
    if group=="quick":return
    for material,tile in ACTIONS:
        for coat in (0,1,2,3,4,5,6):
            yield "plate_"+material,"shell",coat,dict(clock=1.73,tile=tile,light=.77)
    for key,form,tile in (("paper_wall","paper",7),("sand_buried","sand",9),("ball_laden","ball",15)):
        for coat in (2,4,6):yield key,form,coat,dict(clock=2.31,tile=tile)
    for coat in range(1,7):
        yield "ribbon_turn","ribbon",coat,dict(clock=1.29,turn=True)
        yield "transition","cube",coat,dict(clock=1.16,phase=.47,**{"from":(1,0)})
        yield "charged","human",coat,dict(clock=3.125,level=2)
        yield "armoured","human",coat,dict(clock=1.86,armor=(0,3,0,1))


def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--bedrock",type=Path,required=True);ap.add_argument("--engine",type=Path,required=True)
    ap.add_argument("--glfw",type=Path,default=ROOT/"build/shader-pairs/native/glfw.dll")
    ap.add_argument("--group",choices=("quick","all"),default="all")
    ap.add_argument("--full-source",action="store_true",help="Do not prune inactive Bedrock dispatch arms.")
    cfg=ap.parse_args();sys.path.insert(0,str(cfg.bedrock/"tools"));import grain_gl as gl
    out=OUT/(cfg.group+("-whole" if cfg.full_source else ""));out.mkdir(parents=True,exist_ok=True)
    vs,fs=intrinsic_source(gl,cfg.engine,cfg.full_source)
    vj,fj=(java_shader(SH/"core"/("morph_body."+ext)) for ext in ("vsh","fsh"))
    meta=dict(bedrock_stage=sha(vs.encode()),bedrock_fragment=sha(fs.encode()),
              java_stage=sha(vj.encode()),java_fragment=sha(fj.encode()),engine=cfg.engine.parents[2].name,
              ordinary_vertex_resource=sha((gl.PACK/"shaders/glsl/voxel_morph.vertex").read_bytes()),
              geometry=sha((gl.PACK/"models/entity/particles.geo.json").read_bytes()),
              reference_steve_skin=sha((cfg.engine.parents[1]/"resource_packs/vanilla/textures/entity/steve.png").read_bytes()),
              full_source=cfg.full_source)
    rows=[];imprints={};atlas=Image.new("RGB",(7*164,9*222),"#172231");pen=ImageDraw.Draw(atlas)
    with DesktopGpu(cfg.glfw.resolve(),out/"native") as gpu:
        meta["renderer"]=gpu.hardware()
        print("GL",meta["renderer"],"compiling reference",flush=True)
        for name,v,f,uv,fields in (("src",vs,fs,"TEXCOORD_0",["gl_Position","particleColor","skinSample","sceneLight","tintBAndFog"]),
            ("dst",vj,fj,"UV0",["gl_Position","grainColor","skinSample","sceneLight"])):
            error=gpu.linked(name,v,f,uv,fields)
            if error: raise RuntimeError(f"{name}: {error}")
            print("linked",name,flush=True)
        scene=gl.Scene(cfg.engine,gpu,2)
        scene.mesh("bedrock","particles.geo.json")
        gpu.mesh(2,"java",eye.mesh())
        xx,yy=np.meshgrid(np.arange(64),np.arange(64))
        chart=np.stack([xx*4,yy*4,(xx^yy)*4,np.where((xx+yy)%13==0,0,255)],axis=-1).astype(np.uint8)
        gpu.texture(2,"chart",64,64,eye.encode(chart))
        for idx,(key,form,coat,case) in enumerate(cases(cfg.group)):
            src,dst=draws(gl,scene,form,coat,case)
            p,q=read_image(gpu,src),read_image(gpu,dst)
            metrics=stats(gpu,src,dst)
            row=dict(series=key,form=form,coat=COATS[coat],**case,**img_stats(p,q),**metrics)
            row["exact_rgb"]=row["rgb_differ"]==0
            row["passes"]=row["source_painted"]>100 and row["exact_rgb"] and max(metrics.values())<2e-5
            if key in ("t0","t_motion","t_chart"):
                im=np.asarray(p,dtype=np.int16)
                if key=="t0":imprints[form,coat,"t0"]=im
                if key=="t_motion":
                    earlier=imprints[form,coat,"t0"]
                    row["source_temporal_changed_pixels"]=int(np.any(im!=earlier,axis=2).sum())
                    row["source_temporal_change_sha"]=sha((im-earlier).tobytes())
                if coat==0:imprints[form,key,"neutral"]=im
                else:
                    neutral=imprints[form,key,"neutral"]
                    row["source_changed_vs_neutral_pixels"]=int(np.any(im!=neutral,axis=2).sum())
            rows.append(row)
            if key=="t0":
                x=coat*164;y=list(FORMS).index(form)*222
                pen.text((x+2,y+2),f"{form} {COATS[coat]}",fill="white")
                atlas.paste(p.resize((156,102)),(x+3,y+16));atlas.paste(q.resize((156,102)),(x+3,y+119))
            if idx%15==0 or idx<6: print(f"{idx+1}: {key} {form}/{COATS[coat]} passes={row['passes']} pixels={row['rgb_differ']} {metrics}",flush=True)
        atlas.save(out/"paired-grid.png")
    report=dict(scope="Offline ordinary body GPU only, identical packed vertex data, skin, matrices, clock and engine FANCY directional input. No MCStudio game.",
                size=SIZE,vertices=1728*36,meta=meta,rows=rows)
    (out/"results.json").write_text(json.dumps(report,indent=2,allow_nan=False)+"\n",encoding="utf-8")
    bad=[r for r in rows if not r["passes"]]; painted=sum(r["source_painted"] for r in rows)
    print(f"BODY_COAT_PAIR passed={len(rows)-len(bad)}/{len(rows)} exact_rgb={sum(r['exact_rgb'] for r in rows)} differing_px={sum(r['rgb_differ'] for r in rows)} painted={painted} output={out}",flush=True)
    return bool(bad)

if __name__=="__main__": raise SystemExit(main())
