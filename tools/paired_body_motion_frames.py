"""Same-frame Bedrock stage vs production Forge GPU vertex and framebuffer comparisons.
All reference math is from the live Bedrock pack and matching MCStudio shader includes.
Ordinary cross-forms and the full directed routes for 61/62; not game recordings."""
import argparse, hashlib, io, json, math, sys
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw
import paired_body_coat_frames as ref
from desktop_shader_gpu import DesktopGpu
import morph_eye_shader_qa as eye

FORMS=[("native",0,0),("human",1,0),("cube",2,0),("swarm",3,0),("ribbon",2,2),
       ("ball",2,1),("paper",2,3),("sand",2,4),("shell",2,10),("puddle",2,6)]
PHASES=(0.,.10,.28,.50,.72,.9,1.)
ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/"build/shader-pairs/body-motion"

def source(gl,engine):
    # All our auto codes are exactly 0,60,61,62; each has either no autoGeometry
    # operation or its authored transfer/ghost operation. Keep original 60/61/62
    # uniforms and dispatch verbatim; strip only the auto-skill branch unused here.
    v,f=ref.intrinsic_source(gl,engine,False)
    a="float autoCode=0.;"
    assert v.count(a)==1
    v=v.replace(a,"float autoCode=mod(floor(EXTRA_ACTOR_UNIFORM4.x/8192.),64.);")
    a=v.index("} else if (autoCode!=60. && !boundItem)")
    b=v.index("    vec4 glimpseAt=",a)
    v=v[:a]+"}\n"+v[b:]
    return v,f

def shapes():
    for index,((an,a,ta),(bn,b,tb)) in enumerate(zip(FORMS,FORMS[1:]+FORMS[:1])):
        for q in PHASES: yield f"{an}-{bn}",q,a,ta,b,tb,0,(index%6)+1,False
    for an,a,ta,bn,b,tb in (("paper",2,3,"paper-wall",2,7),("shell-core",2,10,"ice",2,12),
                              ("cube",2,0,"cube-braced",2,18)):
        for q in PHASES: yield f"{an}-{bn}",q,a,ta,b,tb,0,2,True
    for mode in (61,62):
        for f in (1,3):
            for q in PHASES: yield f"mode{mode}-{'human' if f==1 else 'swarm'}",q,f,0,f,0,mode,0,False
    yield "mode60-ghost",0,1,0,1,0,60,0,False

def make(gl,scene,name,q,a,ta,b,tb,mode,coat,stance):
    clock=1.25+q;scale=.85 if mode else 1.
    src,dst=ref.draws(gl,scene,"human",coat,dict(clock=clock))
    # Oblique camera captures the complete body and aperture filament.
    camera=gl.camera(direction=(.69,.38,-1.),centre=(0,11.,0.),span=58.,aspect=ref.SIZE[0]/ref.SIZE[1])
    src["uniforms"].update(camera);dst["uniforms"].update(camera)
    phase=1. if mode else q
    u=src["uniforms"];v=dst["uniforms"]
    route=(27.,1.2,-22.);gate=(12.,12.,-10.);depth=3.0
    tx,tz,impact=.24,-.18,-1.
    ax=az=0
    if b==2 and tb==2:
        ax=ref.pack_anchor(0,0,16);az=ref.pack_anchor(-6,0,30);impact=ref.pack_anchor(-9,1,44)
    style=128. if stance else 0.
    u.update(EXTRA_ACTOR_UNIFORM1=[a+8*ta,b+8*tb,phase+style,clock],
             EXTRA_ACTOR_UNIFORM2=[scale,scale,ax,az],
             EXTRA_ACTOR_UNIFORM3=[.51,0,2,1.47],EXTRA_ACTOR_UNIFORM4=[coat*524288,tx,tz,impact])
    v.update(BodyFrom=[a,ta,scale,0],BodyTo=[b,tb,scale,0],BodyMotion=[clock,.51,1.47,0],
             BodyPath=[tx,tz,impact,phase],BodyAnchors=[ax,az,coat,0],BodyStyle=[int(stance),0,0,0],
             BodyFlight=[0,0,0,0],BodyGate=[0,0,0,0],BodyTransitMode=[mode])
    if mode:
        if mode==62:
            u.update(EXTRA_ACTOR_UNIFORM1=[a,b,gate[0],clock],EXTRA_ACTOR_UNIFORM2=[scale,depth,route[0],route[2]],
                EXTRA_ACTOR_UNIFORM3=[gate[2],0,2,route[1]],EXTRA_ACTOR_UNIFORM4=[mode*8192,0,q,gate[1]])
        elif mode==61:
            u.update(EXTRA_ACTOR_UNIFORM1=[a,b,1,clock],EXTRA_ACTOR_UNIFORM2=[scale,scale,route[0],route[2]],
                EXTRA_ACTOR_UNIFORM3=[0,0,2,route[1]],EXTRA_ACTOR_UNIFORM4=[mode*8192,0,q,-1])
        else:
            clock=0
            u.update(EXTRA_ACTOR_UNIFORM1=[1,1,1,0],EXTRA_ACTOR_UNIFORM2=[scale,scale,0,0],
                EXTRA_ACTOR_UNIFORM3=[0,0,2,0],EXTRA_ACTOR_UNIFORM4=[60*8192,0,0,-1])
        v.update(BodyMotion=[clock,0,0,0],BodyPath=[0,0,-1,1],BodyAnchors=[0,0,0,0],
                 BodyFlight=[*route,q],BodyGate=[*gate,depth])
    return src,dst

def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--bedrock",required=True,type=Path);ap.add_argument("--engine",required=True,type=Path)
    ap.add_argument("--glfw",type=Path,default=ROOT/"build/shader-pairs/native/glfw.dll")
    a=ap.parse_args();sys.path.insert(0,str(a.bedrock/"tools"));import grain_gl as gl
    OUT.mkdir(parents=True,exist_ok=True);v,f=source(gl,a.engine)
    jv,jf=[ref.java_shader(ref.SH/"core"/("morph_body."+ext)) for ext in ("vsh","fsh")]
    meta=dict(bedrock_stage=ref.sha(v.encode()),java_stage=ref.sha(jv.encode()),
        transfer_source=ref.sha((gl.PACK/"shaders/glsl/voxel_morph_transfer.h").read_bytes()),
        java_transfer=ref.sha((ref.SH/"include/morph_body/voxel_morph_transfer.glsl").read_bytes()))
    rows=[];first={};mont=Image.new("RGB",(7*120,6*168),"#1f2d39");pen=ImageDraw.Draw(mont)
    with DesktopGpu(a.glfw.resolve(),OUT/"native") as gpu:
        meta["renderer"]=gpu.hardware()
        for n,vs,fs,uv,fields in (("src",v,f,"TEXCOORD_0",["gl_Position","particleColor","skinSample","sceneLight","tintBAndFog"]),
                ("dst",jv,jf,"UV0",["gl_Position","grainColor","skinSample","sceneLight"])):
            err=gpu.linked(n,vs,fs,uv,fields)
            if err:raise RuntimeError(str(err))
        scene=gl.Scene(a.engine,gpu,2);scene.mesh("bedrock","particles.geo.json");gpu.mesh(2,"java",eye.mesh())
        for case in shapes():
            name,q,*_=case
            sr,ds=make(gl,scene,*case);im=ref.read_image(gpu,sr);jm=ref.read_image(gpu,ds)
            imstat=ref.img_stats(im,jm);metrics=ref.stats(gpu,sr,ds)
            baseline=first.setdefault(name,(np.array(im),np.array(jm)))
            changed_src=int(np.any(np.asarray(im)!=baseline[0],axis=2).sum())
            changed_dst=int(np.any(np.asarray(jm)!=baseline[1],axis=2).sum())
            rows.append(dict(name=name,q=q,source_departure_pixels=changed_src,java_departure_pixels=changed_dst,
                             **imstat,**metrics))
            series=["native-human","cube-swarm","puddle-native","paper-paper-wall","mode61-human","mode62-human"]
            if name in series:
                y=series.index(name)*168;x=PHASES.index(q)*120
                pen.text((x+2,y+2),f"{name} {q:.2f}",fill="white")
                mont.paste(im.resize((120,76)),(x,y+16));mont.paste(jm.resize((120,76)),(x,y+92))
            if q==.5 or name.startswith("mode60"):print(name,q,imstat["rgb_differ"],imstat["mask_mismatch"],metrics,flush=True)
    mont.save(OUT/"source-java-travel.png")
    (OUT/"results.json").write_text(json.dumps(dict(scope="offline pack+engine vs production Forge, same inputs, no native Bedrock recording",
        meta=meta,vertices=1728*36,size=ref.SIZE,rows=rows),indent=2),encoding="utf8")
    median=max(r["clip_abs"] for r in rows)
    print("MOTION_PAIRS",len(rows),"exactRGB",sum(r["rgb_differ"]==0 for r in rows),
          "differingPixels",sum(r["rgb_differ"] for r in rows),"maskMismatch",sum(r["mask_mismatch"] for r in rows),
          "maxClipError",median,"rows",OUT)
    return int(any(r["source_painted"]<15 or r["clip_abs"]>.001 for r in rows))
if __name__=="__main__":raise SystemExit(main())