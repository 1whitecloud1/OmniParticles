"""Short same-input GPU comparison for body donor flow, never the three attachment meshes."""
import argparse
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
import paired_body_coat_frames as ref
from desktop_shader_gpu import DesktopGpu
import morph_eye_shader_qa as eye

OUT=ref.ROOT/"build/shader-pairs/body-attachment-flow"
LEVELS=(0,8,16,25,42,63)
CASES=(("human",0,1),("human",0,2),("human",0,4),("human",0,7),("cube",1,7),("puddle",6,7))

def state(gl,scene,form,coat,mask,level):
    src,dst=ref.draws(gl,scene,form,coat,dict(clock=1.71,speed=.19,stride=1.2))
    pivot=(0,15,0) if form=="human" else (0,10,0)
    camera=gl.camera(direction=(.6,.32,1.),centre=pivot,span=52.,aspect=ref.SIZE[0]/ref.SIZE[1])
    word=sum(level<<(6*i) for i in range(3) if mask&(1<<i))
    src["uniforms"].update(camera);dst["uniforms"].update(camera)
    # EXACT original Appearance._draw() packing, as 4 * word plus a vertical residue.
    src["uniforms"]["EXTRA_ACTOR_UNIFORM3"][2]+=4*word
    dst["uniforms"]["BodyStyle"][3]=word
    dst["uniforms"]["BodyFlowProbe"]=[0]
    return word,src,dst

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bedrock",required=True,type=Path)
    parser.add_argument("--engine",required=True,type=Path)
    parser.add_argument("--glfw",type=Path,default=ref.ROOT/"build/shader-pairs/native/glfw.dll")
    args=parser.parse_args()
    sys.path.insert(0,str(args.bedrock/"tools"))
    import grain_gl as gl
    OUT.mkdir(parents=True,exist_ok=True)
    # The ordinary-body helper removes irrelevant native-block, force, first-person
    # and skill dispatch. Restore the live source loan decoder; feedAttachment is unedited.
    sv,sf=ref.intrinsic_source(gl,args.engine,False)
    assert sv.count("float loans=0.;")==1
    sv=sv.replace("float loans=0.;","float loans=floor(vertical*.25);")
    jv,jf=[ref.java_shader(ref.SH/"core"/("morph_body."+e)) for e in ("vsh","fsh")]
    rows=[]
    grid=Image.new("RGB",(6*120,len(CASES)*170),"#1f2d39")
    label=ImageDraw.Draw(grid)
    packs=dict(bedrock_vertex=ref.sha(sv.encode()),java_vertex=ref.sha(jv.encode()),
        source_flow=ref.sha((gl.PACK/"shaders/glsl/voxel_morph_attachment_flow.h").read_bytes()),
        port_flow=ref.sha((ref.SH/"include/morph_body/voxel_morph_attachment_flow.glsl").read_bytes()))
    with DesktopGpu(args.glfw.resolve(),OUT/"native") as gpu:
        packs["renderer"]=gpu.hardware()
        print(packs["renderer"],"compile body source and production",flush=True)
        for name,v,f,uv,fields in (("src",sv,sf,"TEXCOORD_0",["gl_Position"]),("dst",jv,jf,"UV0",["gl_Position"])):
            if error:=gpu.linked(name,v,f,uv,fields):raise RuntimeError(name+" "+error)
            print("linked",name,flush=True)
        scene=gl.Scene(args.engine,gpu,2)
        scene.mesh("bedrock","particles.geo.json")
        gpu.mesh(2,"java",eye.mesh())
        for i,(form,coat,mask) in enumerate(CASES):
            baseline=None
            for k,level in enumerate(LEVELS):
                word,a,b=state(gl,scene,form,coat,mask,level)
                x,y=ref.read_image(gpu,a),ref.read_image(gpu,b)
                if k==0:baseline=np.asarray(x)
                diff=int(np.any(np.asarray(x)!=baseline,axis=2).sum())
                stats=ref.img_stats(x,y)
                ac=ref.feedback(gpu,a,[4])[0].reshape(1728,-1,4)[:,0,:]
                bc=ref.feedback(gpu,b,[4])[0].reshape(1728,-1,4)[:,0,:]
                clip=lambda v:(v[:,0]==3.) & (v[:,1]==3.) & (v[:,2]==1.) & (v[:,3]==1.)
                skipA,skipB=clip(ac),clip(bc)
                active=~skipA & ~skipB
                error=float(np.max(np.abs(ac[active]-bc[active]),initial=0))
                row=dict(form=form,coat=ref.COATS[coat],mask=mask,level=level,loan_word=word,
                    rgb_changed_from_unworn=diff,source_donors_hidden=int(skipA.sum()),java_donors_hidden=int(skipB.sum()),
                    hidden_id_diff=int((skipA!=skipB).sum()),clip_abs=error,**stats)
                rows.append(row)
                gx,gy=k*120,i*170
                label.text((gx+3,gy+3),f"{form} {mask:x} {level}/63",fill="white")
                grid.paste(x.resize((120,76)),(gx,gy+16));grid.paste(y.resize((120,76)),(gx,gy+92))
            print(form,mask,"rgb",sum(q["rgb_differ"] for q in rows[-6:]),
                "end donor count",rows[-1]["source_donors_hidden"],"head absolute error",max(q["clip_abs"] for q in rows[-6:]),flush=True)
    grid.save(OUT/"source-java-body-flow.png")
    (OUT/"results.json").write_text(json.dumps(dict(scope="GPU ordinary body donor flow (not organ meshes, Kinematics/MCStudio/Forge gameplay)",
        samples=rows,meta=packs),indent=2,allow_nan=False)+"\n",encoding="utf-8")
    counts={1:144,2:72,4:144,7:360}
    good=all(not r["hidden_id_diff"] and r["clip_abs"]<2e-5 and r["source_painted"]>0 and
        (r["level"]!=63 or r["source_donors_hidden"]==counts[r["mask"]]) for r in rows)
    print("BODY_DONOR_PAIR",len(rows),"geometry_paired",good,"exact_rgb",sum(r["rgb_differ"]==0 for r in rows),
        "differing_pixels",sum(r["rgb_differ"] for r in rows),"hidden_id_diff",sum(r["hidden_id_diff"] for r in rows),flush=True)
    return int(not good)

if __name__=="__main__":raise SystemExit(main())
