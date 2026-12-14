"""Compare the source Bedrock CORE_LOAN branch to the real Forge coated human shader,
not a recreation of either image. No client, local save, or installation is touched."""
import argparse
import json
import sys
from pathlib import Path
from PIL import Image, ImageDraw
from desktop_shader_gpu import DesktopGpu
import morph_eye_shader_qa as eye
import paired_body_coat_frames as ref

OUT=ref.ROOT/"build/shader-pairs/gravity-loan"
def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--bedrock",type=Path,required=True)
    ap.add_argument("--engine",type=Path,required=True)
    ap.add_argument("--glfw",type=Path,default=ref.ROOT/"build/shader-pairs/native/glfw.dll")
    cfg=ap.parse_args()
    sys.path.insert(0,str(cfg.bedrock/"tools"))
    import grain_gl as gl
    OUT.mkdir(parents=True,exist_ok=True)
    v,f=ref.intrinsic_source(gl,cfg.engine,False)
    if "extra>=128. && g.id<240." not in v:raise ValueError("Bedrock loan rule changed")
    jv,jf=[ref.java_shader(ref.SH/"core"/("morph_body."+ext)) for ext in ("vsh","fsh")]
    rows=[];fails=0
    atlas=Image.new("RGB",(6*178,2*130),"#172231");pen=ImageDraw.Draw(atlas)
    with DesktopGpu(cfg.glfw.resolve(),OUT/"native") as gpu:
        hardware=gpu.hardware()
        for name,vs,fs,attr in [("src",v,f,"TEXCOORD_0"),("dst",jv,jf,"UV0")]:
            if err:=gpu.linked(name,vs,fs,attr,[]):raise RuntimeError(err)
        scene=gl.Scene(cfg.engine,gpu,2)
        scene.mesh("bedrock","particles.geo.json");gpu.mesh(2,"java",eye.mesh())
        for coat in range(1,7):
            for t,clock in enumerate((1.15,2.02,2.75)):
                case=dict(clock=clock,speed=.37+t*.16,stride=.91+t*.45)
                source,java=ref.draws(gl,scene,"human",coat,case)
                # appearance.py sets extra bit 7 before storing phase+2*extra.
                words=list(source["uniforms"]["EXTRA_ACTOR_UNIFORM1"]);words[2]+=256
                source["uniforms"]["EXTRA_ACTOR_UNIFORM1"]=words
                java["uniforms"]["BodyClaimMode"]=[1]
                src=ref.read_image(gpu,source);dst=ref.read_image(gpu,java)
                off={**java,"uniforms":{**java["uniforms"],"BodyClaimMode":[0]}}
                colored={**java,"uniforms":{**java["uniforms"],"BodyAnchors":[0,0,0,0]}}
                via_mask={**java,"uniforms":{**java["uniforms"],"BodyClaimMode":[2],
                    **{"BodyClaimWords[%d]"%i:[16777215 if i<10 else 0] for i in range(72)}}}
                metric=ref.img_stats(src,dst)
                by_mask=ref.img_stats(src,ref.read_image(gpu,via_mask))
                off_delta=ref.img_stats(dst,ref.read_image(gpu,off))
                coat_delta=ref.img_stats(dst,ref.read_image(gpu,colored))
                ok=(metric["mask_mismatch"]==0 and metric["above_one_rgb"]==0 and
                    by_mask["mask_mismatch"]==0 and by_mask["above_one_rgb"]==0 and
                    off_delta["rgb_differ"]>200 and coat_delta["rgb_differ"]>400)
                rows.append(dict(coat=ref.COATS[coat],clock=clock,**metric,passed=ok,
                    via_mask_rgb_differ=by_mask["rgb_differ"],unclipped_differ=off_delta["rgb_differ"],
                    no_coat_differ=coat_delta["rgb_differ"]))
                if not ok:fails+=1
                if t==0:
                    x=(coat-1)*178;pen.text((x+2,0),ref.COATS[coat],fill="white")
                    atlas.paste(src.resize((173,115)),(x+2,13));atlas.paste(dst.resize((173,115)),(x+2,133))
                print("LOAN_PAIR",coat,t,ok,metric["rgb_differ"],by_mask["rgb_differ"],off_delta["rgb_differ"],flush=True)
    atlas.save(OUT/"source-forge-loan.png")
    (OUT/"results.json").write_text(json.dumps(dict(scope="Offscreen same-input shader frames. Not MCStudio game footage.",
        renderer=hardware,source_sha256=ref.sha(v.encode()),java_sha256=ref.sha(jv.encode()),rows=rows),indent=2),encoding="utf8")
    print("LOAN_PAIR_DONE rows=%d exact=%d mask_exact=%d failures=%d"%(len(rows),
        sum(r["rgb_differ"]==0 for r in rows),sum(r["via_mask_rgb_differ"]==0 for r in rows),fails))
    return bool(fails)
if __name__=="__main__":raise SystemExit(main())
