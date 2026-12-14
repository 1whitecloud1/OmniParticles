"""Actual Bedrock pilot vertex stage vs the production Forge body. No game boot.
Only inactive camera/skill routes are constant-folded; active mesh, packed quantization,
wingBodyPose functions, and both materials run as authored on the same GPU."""
import argparse
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

from desktop_shader_gpu import DesktopGpu
import paired_body_coat_frames as ref
import morph_eye_shader_qa as eye

OUT=ref.ROOT/"build/shader-pairs/wing-pilot"
HEAD=1<<22
PHASES=(
    ("rest",0,0,128,15), ("lift-early",9,4,66,15),
    ("lift",26,7,16,15), ("cruise",31,13,128,15),
    ("bank-left",31,11,120,3), ("bank-right",31,11,120,27),
    ("climb",31,6,61,16), ("dive",31,7,223,15),
    ("coast",22,5,142,15), ("land-tail",7,3,139,13),
)


def source(gl,engine):
    loader=gl.Source(engine)
    v=loader.stage("voxel_morph_grains.vertex",2,("USE_UV_ANIM",))
    f=loader.stage("voxel_morph_grains.fragment",2,("USE_UV_ANIM",))
    # Every case is the human worn-pilot branch, not the old wing-as-body loan,
    # first-person fallback, arrival proxy, or another simultaneously selected skill.
    constants={
        "f.form=field(header,1.,4.);":"f.form=0.;",
        "f.eyes=field(header,4.,2.)>.5;":"f.eyes=false;",
        "f.proxy=field(header,8.,2.)>.5;":"f.proxy=false;",
        "f.skill=field(header,64.,16.);":"f.skill=9.;",
        "bool forcing=EXTRA_ACTOR_UNIFORM1.z<0.;":"bool forcing=false;",
        "bool swollen=scaleCode>2.5;":"bool swollen=false;",
        "bool arriving=header>=8388608.;":"bool arriving=false;",
        "bool pilot=hasWings && f.data.x<0.;":"bool pilot=true;",
    }
    for term,value in constants.items():
        if v.count(term)!=1:
            raise ValueError("authored dispatch changed: "+term)
        v=v.replace(term,value)
    return v,f


def sample(gl,scene,key,scale_id,scale,pose,clock):
    q,drive,packedPitch,packedBank=pose
    speed,stride,fall=97,63,174
    a=speed+(stride<<8)+(fall<<16)
    b=128+(128<<8)
    motion=[clock,speed/255,stride/256*(2*math.pi),fall/255]
    source_str=(1 if q else 0)|(q<<15)|(drive<<20)
    # body.py::wings puts negative -1-growth in x when the attached wings
    # own their separate meshes. Zero growth exercises all human grains here.
    header=HEAD+(scale_id<<4)+(9<<6)
    view=gl.camera(direction=(.92,.23,-.76),centre=(0.,13.*scale,0.),
                   span=47.*scale,aspect=ref.SIZE[0]/ref.SIZE[1])
    src=scene.draw("src","bedrock",((clock,a,b,header),(0,0,0,0),(0,0,31<<19,source_str),
                                    (-1,31+(packedBank<<5),packedPitch<<2,0)),view)
    src["uniforms"].update(TILE_LIGHT_COLOR=[.91,.91,.91,1.],UV_ANIM=[0,0,1,1])
    _,dst=ref.draws(gl,scene,"human",0,dict(clock=clock))
    dst["uniforms"].update(view)
    dst["uniforms"].update(BodyFrom=[1,0,scale,0],BodyTo=[1,0,scale,0],BodyMotion=motion,
        BodyPath=[128/127.5-1,128/127.5-1,-1,1],BodyLight=[.91,1,9000,10000],
        BodyPilot=[q/31,drive/15,packedPitch/255*2-1,(packedBank-15)/15])
    return src,dst


def feedback(gpu,src,dst):
    a=ref.feedback(gpu,src,[4,4,4,4]); b=ref.feedback(gpu,dst,[4,4,4,4])
    def ordered(x,java):
        return x.reshape(ref.SLOTS,6,-1)[:,[0,1,2,4] if java else [0,1,2,5],:]
    result={}
    for k,x,y in zip(("clip_abs","pigment_alpha_abs","skin_abs","light_fog_abs"),a,b):
        delta=np.abs(ordered(x,False)-ordered(y,True))
        if not np.isfinite(delta).all():raise ValueError("non-finite "+k)
        result[k]=float(delta.max())
    return result


def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--bedrock",type=Path,required=True)
    ap.add_argument("--engine",type=Path,required=True)
    ap.add_argument("--glfw",type=Path,default=ref.ROOT/"build/shader-pairs/native/glfw.dll")
    args=ap.parse_args()
    sys.path.insert(0,str(args.bedrock/"tools"))
    import grain_gl as gl
    OUT.mkdir(parents=True,exist_ok=True)
    v,f=source(gl,args.engine)
    jv,jf=(ref.java_shader(ref.SH/"core"/("morph_body."+ext)) for ext in ("vsh","fsh"))
    marks=("gl_Position","grainColor","skinSample","sceneLight")
    rows=[]
    canvas=Image.new("RGB",(5*186,4*129),"#19242c")
    pen=ImageDraw.Draw(canvas)
    metadata={"source_stage":ref.sha(v.encode()),"java_stage":ref.sha(jv.encode()),
              "source_wing":ref.sha((gl.PACK/"shaders/glsl/voxel_morph_wing_motion.h").read_bytes()),
              "java_wing":ref.sha((ref.SH/"include/morph_body/voxel_morph_wing_pilot.glsl").read_bytes())}
    with DesktopGpu(args.glfw.resolve(),OUT/"native") as gpu:
        metadata["renderer"]=gpu.hardware()
        for label,vs,fs,uv in (("src",v,f,"TEXCOORD_0"),("dst",jv,jf,"UV0")):
            if issue:=gpu.linked(label,vs,fs,uv,marks):
                raise RuntimeError(f"{label}: {issue}")
        scene=gl.Scene(args.engine,gpu,2)
        scene.mesh("bedrock","particles.geo.json")
        gpu.mesh(2,"java",eye.mesh())
        for size_code,scale in enumerate((1.,.35,2.)):
            for i,(key,*packed) in enumerate(PHASES):
                clock=2.75+i*.16
                src,dst=sample(gl,scene,key,size_code,scale,packed,clock)
                a,b=ref.read_image(gpu,src),ref.read_image(gpu,dst)
                ctl={**dst,"uniforms":{**dst["uniforms"],"BodyPilot":[0,0,0,0]}}
                c=ref.read_image(gpu,ctl)
                delta=ref.img_stats(a,b)
                unposed=ref.img_stats(b,c)["rgb_differ"]
                metrics=feedback(gpu,src,dst)
                rows.append(dict(key=key,scale=scale,packed=packed,unposed_changed=unposed,
                                 **delta,**metrics))
                if size_code==0:
                    u,w=(i%5)*186,(i//5)*258
                    pen.text((u+3,w+3),key,fill="white")
                    canvas.paste(a.resize((177,118)),(u+3,w+16))
                    canvas.paste(b.resize((177,118)),(u+3,w+138))
                    print(key,"clip",metrics["clip_abs"],"pixels",delta["rgb_differ"],"off",unposed,flush=True)
    canvas.save(OUT/"source-java-wing-pilot.png")
    (OUT/"results.json").write_text(json.dumps(dict(
        scope="Same-control off-screen compiled Bedrock human pilot vs Forge body; not native recordings",
        meta=metadata,vertices=1728*36,size=ref.SIZE,rows=rows),indent=2,allow_nan=False),encoding="utf8")
    print("WING_PILOT_PAIR",len(rows),"exactRGB",sum(not r["rgb_differ"] for r in rows),
          "maskMismatch",sum(r["mask_mismatch"] for r in rows),"maxClip",max(r["clip_abs"] for r in rows),flush=True)
    return any(r["source_painted"]<200 or r["clip_abs"]>.001 or
               (r["key"]!="rest" and r["unposed_changed"]<200) for r in rows)
if __name__=="__main__":raise SystemExit(main())
