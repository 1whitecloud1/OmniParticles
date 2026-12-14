"""Compare all authored mode 31 machine cases with the exact generated Java family lanes.
An offline GPU test, independent of Forge world screenshots and input receipts.
"""
import argparse
import importlib
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
from desktop_shader_gpu import DesktopGpu
import paired_shader_frames as qa

LANES=((0,3,"shellEffect"),(4,10,"swarmEffect"),(11,14,"ribbonEffect"),
       (15,17,"ballEffect"),(18,21,"groundEffect"),(22,23,"parryEffect"),
       (24,25,"handoffEffect"),(26,26,"swarmEffect"))
SIZE=(448,252)
PARENT=qa.PROJECT/"build/shader-pairs/forms-parity"


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for key in ("bedrock","engine","desktop-glfw"):
        parser.add_argument("--"+key,type=Path,required=True)
    cfg=parser.parse_args()
    sys.path.insert(0,str(cfg.bedrock/"tools"))
    gl=importlib.import_module("grain_gl")
    data=importlib.import_module("audit_grain_fx")
    source=gl.Source(cfg.engine)
    vertex=source.stage("voxel_morph_fx.vertex",2,("VM_FX_FORMS","USE_UV_ANIM"))
    fragment=source.stage("voxel_morph_grains.fragment",2,("USE_UV_ANIM",))
    java_frag=qa.TARGET.with_suffix(".fsh").read_text("utf8")
    outputs=qa.PROJECT/"build/generated/omniBedrockShaders/assets/omniparticles/shaders/core"
    rows=[]
    meta={}
    pages={}
    with DesktopGpu(cfg.desktop_glfw,PARENT/"native") as gpu:
        scene=gl.Scene(cfg.engine,gpu,2)
        scene.mesh("fx","grain_fx.geo.json")
        renderer=gpu.call("hardware")
        for row in data.form_cases():
            camera=gl.camera(direction=row["view"],centre=row["centre"],span=row["span"],aspect=SIZE[0]/SIZE[1])
            rows.append((row["label"],row["uniforms"],camera))
        for name,uniforms,camera in data.own_form_views():
            rows.append((name,uniforms[0],camera))
        results=[]
        for low,high,call in LANES:
            selected=[r for r in rows if low<=int(r[1][0][2])<=high]
            suffix=f"p{low:02d}_{high:02d}" if low!=high else f"p{low:02d}"
            java=(outputs/f"bedrock_fx_31_{suffix}.vsh").read_bytes()
            start=vertex.index("    // Each in-game material selects one family")
            end=vertex.index("    if (bit.gone ||",start)
            original=vertex[:start]+f"    {call}(bit,f);\n"+vertex[end:]
            qa.build(gpu,"Bedrock"+suffix,original,fragment,"TEXCOORD_0")
            qa.build(gpu,"Forge"+suffix,qa.desktop_to_es(java.decode("utf8")),qa.desktop_to_es(java_frag),"UV0")
            meta[suffix]={"source_expanded_sha":qa.sha(original.encode()),"forge_generated_sha":qa.sha(java)}
            group=[]
            for label,words,camera in selected:
                k=int(words[0][2])
                request=qa.layout(scene,"Bedrock"+suffix,words,camera)
                port=qa.layout(scene,"Forge"+suffix,words,camera,True)
                a=scene.render([request],SIZE,qa.BG)
                b=scene.render([port],SIZE,qa.BG)
                signature=qa.compare_signature(qa.sig(gpu,gl,request),qa.sig(gpu,gl,port))
                pixels=qa.compare_pixels(a,b)
                active=pixels["source_painted_px"]>0
                exact=(signature["visibility_mismatches"]==0 and pixels["max_channel_diff"]==0 and
                       all(v is not None and v<=2e-5 for v in signature["max_relative_error"].values()))
                result={"label":label,"kind":k,"source_uniforms":words,"camera":camera,
                        "active":active,"exact":exact,"signature":signature,"pixels":pixels}
                results.append(result)
                group.append(result)
                if active and k not in pages and not label.startswith("own"):
                    pages[k]=(label,a,b)
            print(f"mode31 {low}..{high}: {sum(x['exact'] for x in group)}/{len(group)} equal, "
                  f"{sum(x['active'] for x in group)} visible",flush=True)
    PARENT.mkdir(parents=True,exist_ok=True)
    stack=Image.new("RGB",(896*3, (SIZE[1]+22)*9),(15,21,35))
    ink=ImageDraw.Draw(stack)
    for k,(label,a,b) in sorted(pages.items()):
        px=896*(k%3);py=(SIZE[1]+22)*(k//3)
        stack.paste(a,(px,py));stack.paste(b,(px+SIZE[0],py))
        ink.text((px+4,py+SIZE[1]+2),f"{k}  Bedrock | Forge  {label}",fill=(230,240,255))
    stack.save(PARENT/"pairs.png")
    active=sum(x["active"] for x in results)
    exact=sum(x["exact"] for x in results)
    report={"test":"same camera original authored GPU comparison, not runtime Bedrock play",
            "renderer":renderer,"size":SIZE,"lanes":meta,"total":len(results),"active":active,
            "exact":exact,"visible_kinds":sorted(pages),"results":results}
    (PARENT/"results.json").write_text(json.dumps(report,ensure_ascii=True,indent=2)+"\n",encoding="utf-8")
    print(f"OMNI_FORMS_AB exact={exact}/{len(results)} visible={active} kinds={len(pages)}/27 gpu={renderer}",flush=True)
    return int(exact!=len(results) or len(pages)!=27)


if __name__=="__main__":
    sys.exit(main())
