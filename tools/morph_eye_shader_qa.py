"""Offline Bedrock source eye-slice versus shipped Forge geometry and raster, not Minecraft capture."""
from pathlib import Path
import argparse
import base64
import io
import itertools
import json
import hashlib
import math

import numpy as np
from PIL import Image
from desktop_shader_gpu import DesktopGpu

ROOT=Path(__file__).resolve().parents[1]
TARGET=ROOT/"src/main/resources/assets/omniparticles/shaders/core"
REFERENCE=Path(__file__).with_name("morph_eye_reference.glsl")
OUT=ROOT/"build/morph-eye-pairs"
N=1728
BG=(.32,.39,.51)


def encode(array):
    return base64.b64encode(array.tobytes()).decode("ascii")


def mesh():
    vertices=np.zeros((N*6*6,2),dtype="<f4")
    for j in range(N*6):
        x,y=(j%128*8+1.5)/1024,(j//128*8+1.5)/1024
        u,v=x+5/1024,y+5/1024
        vertices[j*6:j*6+6]=[(x,y),(u,y),(u,v),(u,v),(x,v),(x,y)]
    return encode(vertices)


def uniform_pair(size, a,b,t,rim,lag,elapsed,left,stage,coat,timing):
    aspect=size[0]/size[1]
    fy=1./math.tan(math.radians(70)*.5)
    proj=[fy/aspect,0,0,0,0,fy,0,0,0,0,-1,-1,0,0,-.1,0]
    # Enforce the source's half-tick fields before passing decoded values to Forge.
    auto=34 if elapsed is not None else 0
    age=0 if elapsed is None else round(elapsed*60)
    remain=round(left*60)
    clock=2.375+timing
    motion=[clock,.14,-.25,lag]
    armor=[0,3,0,1]
    common={"PROJ":proj,"Sampler0":[0]}
    source=dict(common,EyeSource=[a,b,t,4 if rim else -5],MoveSource=motion,
                AutoSource=[auto,age+128*remain,stage,coat],ArmorSource=armor)
    java=dict(common,RimPose=[a,b,t,float(rim)],RimMotion=motion,RimAuto=[auto,age/60,remain/60,stage],
                RimLight=[1.,coat,0,0],RimArmor=armor)
    return source,java


def decode(encoded,fmt):
    return np.frombuffer(base64.b64decode(encoded),fmt)


def reference_error(gpu,size,case,pair):
    source,java=(dict(program=p,mesh="body",textures=["audit_skin"],uniforms=u,overlay=True)
                 for p,u in zip(("source","java"),pair))
    a,b=(decode(gpu.signatures(d,15),"<f4").reshape(-1,15) for d in (source,java))
    valid=lambda q:np.any(q[:,:2]!=3.,axis=1)
    shown_a,shown_b=valid(a),valid(b)
    good=shown_a&shown_b
    error=np.abs(a[good]-b[good])
    invalid=int((shown_a!=shown_b).sum())
    clip=float(error[:,:4].max(initial=0.))
    attrib=float(error[:,4:].max(initial=0.))
    views=(np.asarray(Image.open(io.BytesIO(base64.b64decode(gpu.render(2,size,BG,[d])))).convert("RGB"),
                      dtype=np.int16) for d in (source,java))
    x,y=views
    delta=np.abs(x-y).max(axis=2)
    return {"name":case,"resolution":size,"shown_vertices":int(shown_a.sum()),"visibility_differ":invalid,
            "ndc_abs_max":clip,"attributes_abs_max":attrib,"differing_rgb_pixels":int((delta!=0).sum()),
            "max_rgb_step":int(delta.max(initial=0)),
            "passed":invalid==0 and clip<=1e-6 and attrib<=1e-6 and int(delta.max(initial=0))<=1}


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--glfw",type=Path,default=ROOT/"build/shader-pairs/native/glfw.dll",
                        help="Existing x64 GLFW library (or Forge native jar).")
    args=parser.parse_args()
    cases=(
      ("disabled",1,1,1,False,0,None,0,0,0,0),
      ("human",1,1,1,True,0,None,0,0,0,.17),
      ("swarm",3,3,1,True,0,None,0,0,0,.53),
      ("early_sweep",1,3,.16,True,0,None,0,0,0,.2),
      ("mid_sweep",1,3,.48,True,0,None,0,0,0,.5),
      ("late_sweep",3,2,.86,True,0,None,0,0,0,.8),
      ("turn_left",1,1,1,True,19,None,0,0,0,0),
      ("view_kick",3,3,1,True,52,None,0,0,0,.35),
      ("glimpse_no_rim",1,1,1,False,0,.18,.49,0,0,.71),
      ("glimpse_plus_turn",1,1,1,True,17,.28,.39,0,0,.46),
      ("glimpse_after_end",1,1,1,False,0,.64,.03,0,0,.93),
      ("star_plain",1,1,1,True,0,None,0,3,0,.87),
      ("star_water",3,3,1,True,0,None,0,3,5,.43),
    )
    from paired_body_coat_frames import java_shader
    fs=java_shader(TARGET/"morph_eye.fsh")
    stage=java_shader(TARGET/"morph_eye.vsh")
    ref=REFERENCE.read_text("utf-8")
    rows=[]
    with DesktopGpu(args.glfw.resolve(),OUT/"native") as gpu:
        renderer=gpu.hardware()
        for name,vert,uv in (("source",ref,"TEXCOORD_0"),("java",stage,"UV0")):
            if err:=gpu.linked(name,vert,fs,uv,["gl_Position","grainColor","skinSample","sceneLight"]):
                raise RuntimeError(f"{name}: {err}")
        gpu.mesh(2,"body",mesh())
        yy,xx=np.mgrid[0:64,0:64]
        test_skin=np.stack([xx*4,yy*4,(xx^yy)*4,np.full_like(xx,255)],axis=2).astype(np.uint8)
        gpu.texture(2,"audit_skin",64,64,encode(test_skin))
        for size,row in itertools.product(((640,360),(512,384)),cases):
            name,*params=row
            rows.append(reference_error(gpu,size,name,uniform_pair(size,*params)))
    OUT.mkdir(parents=True,exist_ok=True)
    report={"scope":"Geometry, eye slice, fixed white light, synthetic nonuniform skin, no world/Bedrock client",
            "renderer":renderer,"body_cells":N,"vertex_count_per_pose":N*6*6,
            "source_sha":hashlib.sha256(ref.encode()).hexdigest(),
            "forge_sha":hashlib.sha256(stage.encode()).hexdigest(),"rows":rows}
    (OUT/"report.json").write_text(json.dumps(report,indent=2)+"\n",encoding="utf-8")
    failed=[r for r in rows if not r["passed"]]
    print(f"OMNI_EYE_PAIR passed={len(rows)-len(failed)}/{len(rows)} renderer={renderer}"
          f" vertices={len(rows)*N*6*6} visMismatch={sum(r['visibility_differ'] for r in rows)}"
          f" maxNdc={max(r['ndc_abs_max'] for r in rows):.9g} maxAttrib={max(r['attributes_abs_max'] for r in rows):.9g}"
          f" rgbDiffer={sum(r['differing_rgb_pixels'] for r in rows)} maxRgb={max(r['max_rgb_step'] for r in rows)}")
    for r in failed: print(r)
    return bool(failed)


if __name__=="__main__":
    raise SystemExit(main())
