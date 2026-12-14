"""Offline differential test of real Bedrock body-force packing against the desktop uniforms.
Exercises shader responses, not a claim that every game-world trigger was played."""
import argparse,json,math,sys
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw
import paired_body_coat_frames as ref
import paired_body_motion_frames as move
from desktop_shader_gpu import DesktopGpu
import morph_eye_shader_qa as eye

ROOT=Path(__file__).resolve().parents[1];OUT=ROOT/"build/shader-pairs/body-force"
KINDS={1:"brake",2:"ice",3:"blue_ice",4:"wall",5:"jump",6:"sand_jump",7:"snow_jump",8:"water_jump",
       9:"press",10:"release",11:"draft",12:"step",15:"dive",16:"current",17:"column_up",18:"column_down",19:"honey",
       20:"slime",21:"sink",22:"frost",23:"rain",24:"wind",30:"honey_jump"}

def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--bedrock",type=Path,required=True);ap.add_argument("--engine",type=Path,required=True)
    ap.add_argument("--glfw",type=Path,default=ROOT/"build/shader-pairs/native/glfw.dll")
    cfg=ap.parse_args();sys.path.insert(0,str(cfg.bedrock/"tools"));import grain_gl as gl
    OUT.mkdir(parents=True,exist_ok=True)
    v,fs=ref.intrinsic_source(gl,cfg.engine,False);assert v.count("bool hasForce=false;")==1
    v=v.replace("bool hasForce=false;","bool hasForce=endpoints.x<0. && endpoints.y<0. && EXTRA_ACTOR_UNIFORM3.w<0.;")
    jv,jf=[ref.java_shader(ref.SH/"core"/("morph_body."+ext)) for ext in ("vsh","fsh")]
    rows=[];pairs=[];controls={};atlas=Image.new("RGB",(6*150,4*200),"#203141");pen=ImageDraw.Draw(atlas)
    with DesktopGpu(cfg.glfw.resolve(),OUT/"native") as gpu:
        for name,vs,fs1,uv,fields in (("src",v,fs,"TEXCOORD_0",["gl_Position","particleColor","skinSample","sceneLight","tintBAndFog"]),
                ("dst",jv,jf,"UV0",["gl_Position","grainColor","skinSample","sceneLight"])):
            err=gpu.linked(name,vs,fs1,uv,fields)
            if err: raise ValueError(err)
        scene=gl.Scene(cfg.engine,gpu,2);scene.mesh("bedrock","particles.geo.json");gpu.mesh(2,"java",eye.mesh())
        meta=dict(renderer=gpu.hardware(),bedrock=ref.sha(v.encode()),java=ref.sha(jv.encode()))
        for k in (0,*KINDS):
            for phase in (.22,.57):
                # Fixture intentionally uses fixed world time for changing force versus no-force control.
                sr,ds=ref.draws(gl,scene,"human",3,dict(clock=2.45))
                a=sr["uniforms"];b=ds["uniforms"]
                azcode,elev=13,(3 if k in (5,6,7,8,12,15,17,18,19,20,21,22,30) else 0)
                az,el=azcode*math.tau/64,elev*math.tau/12
                tr=round(phase*63);pw=12;reach=4
                word=k+32*tr+2048*pw+32768*azcode+2097152*(3+elev)
                stride=round(.91*256/math.tau)%256
                if k:
                    a["EXTRA_ACTOR_UNIFORM1"][:2]=[-1-(1+256*(word&65535)),-1-(1+256*(word>>16))]
                    a["EXTRA_ACTOR_UNIFORM3"][3]=-1-(stride+256*reach)
                    b["BodyForceData"]=[k,tr/63,pw/15,2*reach]
                    b["BodyForceDirection"]=[math.cos(az)*math.cos(el),math.sin(el),math.sin(az)*math.cos(el)]
                else: a["EXTRA_ACTOR_UNIFORM3"][3]=stride*math.tau/256
                b["BodyMotion"][2]=stride*math.tau/256
                im=ref.read_image(gpu,sr);jm=ref.read_image(gpu,ds)
                row=dict(kind=k,name=KINDS.get(k,"none"),phase=phase,**ref.img_stats(im,jm),**ref.stats(gpu,sr,ds))
                if k==0:controls[phase]=np.array(im)
                row["source_changed_vs_no_force"]=int(np.any(np.asarray(im)!=controls[phase],axis=2).sum())
                rows.append(row)
                if k and phase==.22:
                    i=list(KINDS).index(k);x=(i%6)*150;y=(i//6)*200
                    pen.text((x+3,y+1),row["name"],fill="white")
                    atlas.paste(im.resize((145,90)),(x+2,y+15));atlas.paste(jm.resize((145,90)),(x+2,y+105))
                if k and phase==.57:print(row["name"],row["source_changed_vs_no_force"],row["rgb_differ"],row["clip_abs"],flush=True)
        for fall,impact,sx,sz in ((0,-1,0,0),(.85,-1,0,0),(.90,.05,1,3),(.8,.20,4,6),(.83,.45,8,11),(.83,.8,12,14)):
            sr,ds=ref.draws(gl,scene,"human",1,dict(clock=1.97));a=sr["uniforms"];b=ds["uniforms"]
            a["EXTRA_ACTOR_UNIFORM3"][2]=2+fall;a["EXTRA_ACTOR_UNIFORM4"][3]=impact;a["EXTRA_ACTOR_UNIFORM2"][2:]=[sx,sz]
            b["BodyMotion"][3]=fall;b["BodyPath"][2]=impact;b["BodyAnchors"][:2]=[sx,sz]
            im=ref.read_image(gpu,sr);jm=ref.read_image(gpu,ds)
            rows.append(dict(name="fall/land",fall=fall,impact=impact,**ref.img_stats(im,jm),**ref.stats(gpu,sr,ds)))
    atlas.save(OUT/"source-java-force.png")
    (OUT/"results.json").write_text(json.dumps(dict(meta=meta,scope=__doc__,rows=rows),indent=2),encoding="utf8")
    print("FORCE_PAIRS",len(rows),"rgbExact",sum(r["rgb_differ"]==0 for r in rows),"mask",sum(r["mask_mismatch"] for r in rows),
          "colour",sum(r["rgb_differ"] for r in rows),"max_clip",max(r["clip_abs"] for r in rows))
    return int(any(r["clip_abs"]>.001 for r in rows))
if __name__=="__main__":raise SystemExit(main())