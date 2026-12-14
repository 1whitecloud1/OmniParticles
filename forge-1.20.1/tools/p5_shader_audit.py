"""Extended same-camera @2d GLSL vs @op GLSL audit of modes 7,13-16,24-27.

Developer tooling only. Requires the existing Bedrock SDK headers, @2d source
checkout and x64 GLFW native jar. Does not launch either game or edit source.
Writes to the requested output (defaults to build/shader-pairs/p5-audit).
"""
from __future__ import annotations

import argparse
import ast
import importlib
import itertools
import json
from pathlib import Path
import sys

import numpy as np
from PIL import Image, ImageDraw

import paired_shader_frames as pair
from desktop_shader_gpu import DesktopGpu


MODES = {7:"variantBurst",13:"variantObject",14:"variantObject",15:"variantObject",
         16:"puddleSurface",24:"reactionBurst",25:"ternaryBurst",26:"auraHalo",27:"alchemyField"}
SIZE = (512,288)
OWN = 1024
BASE_TICK = 21
NULL = (0.,0.,0.)


def original_vertex(engine, mode):
    family = "VM_FX_BASE" if mode < 17 else "VM_FX_COMBAT"
    vs = engine.stage("voxel_morph_fx.vertex",2,(family,"USE_UV_ANIM"))
    start = vs.index("    // Each in-game material selects one family")
    end = vs.index("    if (bit.gone ||",start)
    assert MODES[mode]+"(bit,f);" in vs[start:end]
    return vs[:start]+f"    {MODES[mode]}(bit,f);\n"+vs[end:]


def faint(uniforms, own):
    return (tuple(uniforms[0][:3])+(uniforms[0][3]+OWN,), *uniforms[1:]) if own else uniforms


def fixtures(base, fx, catalog, variants, pools, BASE):
    from types import SimpleNamespace
    cams = {
        "observer": base.camera(direction=(.38,.55,-1.),centre=(0.,14.,0.),span=134.,aspect=SIZE[0]/SIZE[1]),
        "near-own": fx.eyes(position=(25.,32.,144.),forward=(-.12,-.16,-1.),fovy=72.,aspect=SIZE[0]/SIZE[1]),
    }
    name_by_index = ("steam","storm","pulse","lantern","water","amber")
    motif_coat = (0,1,2,3,4,5,0,5,2,5,3,0)
    paths={"chain_arc","hydro_vortex","whip_slash","sand_surge"}
    for index,motif in enumerate(variants.MOTIFS):
        recipes = name_by_index if motif=="sand_surge" else (name_by_index[motif_coat[index]],)
        for recipe, attitude, t in itertools.product(recipes,cams,(.27,.63)):
            own = attitude=="near-own"
            view=SimpleNamespace(local="owner",clock=BASE_TICK,first_person=own)
            cue=dict(owner="owner",recipe=recipe,motif=motif,pos=(0.,0.,0.),power=.83)
            if motif in paths:
                cue.update(end=(1.8,.45,.95),aimed=True)
            seconds,packer = variants.burst(cue,view)
            uniforms=faint(packer(view,seconds*t)[1],own)
            yield f"variant-{motif}-{recipe}-{attitude}-{t}",7,uniforms,cams[attitude],True
        if motif in paths:
            view=SimpleNamespace(local="owner",clock=BASE_TICK,first_person=False)
            cue=dict(owner="owner",recipe=name_by_index[motif_coat[index]],motif=motif,
                     pos=(0.,0.,0.),end=(0.,0.,0.),aimed=True)
            seconds,packer=variants.burst(cue,view)
            yield f"no-contact-{motif}",7,packer(view,seconds*.64)[1],cams["observer"],False

    for kind, styles in variants.OBJECT_STYLES.items():
        for style, attitude, clock in itertools.product(styles,cams,(BASE_TICK,61)):
            own = attitude=="near-own"
            view=SimpleNamespace(local="owner",clock=clock,first_person=own)
            data=dict(kind=kind,style=style,start=(-.75,.25,.3) if kind=="tether_arc" else (0.,0.,0.),
                      radius=2.5 if style=="sand_ring" else 1.)
            tip=(.75,.6,-.35) if kind=="tether_arc" else (0.,0.,0.)
            uniforms=faint(variants.object_uniforms(view,"owner",data,tip)[2],own)
            yield f"object-{style}-{attitude}-{clock}",variants.MODES[kind],uniforms,cams[attitude],True

    for recipe,attitude,topology in itertools.product(name_by_index,cams,("flat","drop")):
        own = attitude=="near-own"
        view=SimpleNamespace(local="owner",clock=BASE_TICK if topology=="flat" else 61,first_person=own)
        cells=[(x,0,z, min(7,int((x*x+z*z)**.5)*2),0) for x in range(-2,3) for z in range(-2,3)
               if x*x+z*z<=5]
        if topology=="drop":
            cells=[(x,y if z<=0 else y-1,z,depth,5) for x,y,z,depth,_ in cells]
            cells.extend(((0,-1,0,8,3),(0,-2,1,8,6),(-1,-1,1,8,7)))
        row=pools.sample((0.,0.,0.),cells,pools.TINTS[recipe],recipe in ("storm","pulse","amber"))
        uniforms=faint(pools.uniforms(view,"owner",row),own)
        yield f"puddle-{recipe}-{topology}-{attitude}",16,uniforms,cams[attitude],True

    directions={"piston_burst":3.5,"hydro_hammer":5.,"railgun_boost":6.,"crystal_shatter":3.,"electro_conduct":2.3}
    source=fx.Q
    for index,reaction in enumerate(catalog.REACTION_IDS):
        a,b=catalog.REACTION_PAIRS[index]
        reach=directions.get(reaction,0.)
        if reach:
            end=(reach*3.2,0.,-reach*15.6)
        else:
            end=NULL
        power,radius=BASE[reaction]
        ages=tuple(source.REACTION_SECONDS[index]*q for q in (.17,.45,.76))
        for attitude,age in itertools.product(cams,ages):
            own=attitude=="near-own"
            uniforms=source.reaction_burst(BASE_TICK,age,index,end,16*radius,a,b,power,
                        3 if reaction=="electro_conduct" else 0,(24.,18.,-88.),own)
            yield f"binary-{reaction}-{attitude}-{round(age*1000)}ms",24,faint(uniforms,own),cams[attitude],True
    index=catalog.REACTION_IDS.index("electro_conduct")
    for rounds in (3,4):
        for age in (.16,.34,.62):
            uniforms=source.reaction_burst(BASE_TICK,age,index,(8.,0.,-52.),96.,
                         "water","storm",1.,rounds,(24.,18.,-88.),False)
            yield f"conduct-{rounds}-rounds-{round(age*1000)}ms",24,uniforms,cams["observer"],True

    for index,(first,second) in enumerate(catalog.COEXIST_PAIRS):
        for trigger in (name for name in name_by_index if name not in (first,second)):
            planned=[catalog.reaction_of(primer,trigger) for primer in (second,first)]
            primary,secondary=sorted(planned,key=lambda name:-BASE[name][0])
            duration=source.TERNARY_SECONDS
            r=16*max(BASE[primary][1],BASE[secondary][1])
            for attitude,age in itertools.product(cams,(.11,.48,1.12)):
                own=attitude=="near-own"
                uniforms=source.ternary_burst(BASE_TICK,age,(24.,18.,-88.),r,index,trigger,
                           catalog.REACTION_IDS.index(primary),catalog.REACTION_IDS.index(secondary),own)
                yield f"coexist-{index}-{trigger}-{attitude}-{round(age*1000)}ms",25,faint(uniforms,own),cams[attitude],True

    groups=[((c,),-1) for c in name_by_index]+list((pair,i) for i,pair in enumerate(catalog.COEXIST_PAIRS))
    for (coats,index),attitude,age,exposed in itertools.product(groups,cams,(.18,.65),(False,True)):
        own=attitude=="near-own"
        seconds=1.25 if age<.6 else .13
        values=source.aura_halo(BASE_TICK,age,coats,index,exposed,seconds,own)
        yield f"halo-{'-'.join(coats)}-{attitude}-{int(exposed)}-{age}",26,values,cams[attitude],True

    field_radii=(3.,2.5,3.5,2.5,3.,1.2)
    field_coats=("lantern","amber","storm","pulse","water","steam")
    motions=(NULL,NULL,NULL,(.0,0.,-.33333333),(.049,0.,-.049),NULL)
    for index,style in enumerate(catalog.ALCHEMY_STYLES):
        for attitude,age,remaining in itertools.product(cams,(.17,.52),(.13,1.7)):
            own=attitude=="near-own"
            start=(-17.6,-1.6,28.8) if style=="enchanted_rail" else NULL
            values=source.alchemy_field(BASE_TICK,age,index,start,16*field_radii[index],motions[index],
                                        field_coats[index],remaining,own)
            yield f"alchemy-{style}-{attitude}-{remaining}-{age}",27,faint(values,own),cams[attitude],True

    authored=(("shell_vent","storm",(2.5,0.,-.7),3.,1.),
              ("elastic_wave","pulse",None,3.,1.),
              ("prism_talisman","amber",None,.85,.25),
              ("geyser_pillar","steam",None,.85,.25),
              ("lotus_lantern","lantern",None,.85,.25),
              ("hydro_vortex","water",None,.85,.25))
    for (motif,coat,end,radius,power),attitude,age in itertools.product(authored,cams,(.28,.66)):
        own=attitude=="near-own"
        view=SimpleNamespace(local="owner",clock=BASE_TICK,first_person=own)
        cue=dict(owner="owner",recipe=coat,motif=motif,pos=(0.,0.,0.),end=end,radius=radius,power=power)
        duration,frame=variants.burst(cue,view)
        uniforms=faint(frame(view,duration*age)[1],own)
        yield f"repair-{motif}-{attitude}-{age}",7,uniforms,cams[attitude],True


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ("bedrock","engine","desktop-glfw"):
        parser.add_argument("--"+name,type=Path,required=True)
    parser.add_argument("--mode",action="append",type=int,choices=MODES)
    parser.add_argument("--output",type=Path,default=pair.PROJECT/"build/shader-pairs/p5-audit")
    args=parser.parse_args()
    out=args.output.resolve()
    out.mkdir(parents=True,exist_ok=True)
    sys.path.insert(0,str(args.bedrock.resolve()/"tools"))
    base=importlib.import_module("grain_gl")
    fx=importlib.import_module("audit_grain_fx")
    catalog=importlib.import_module("VoxelMorphScripts.reaction_catalog")
    variants=importlib.import_module("VoxelMorphScripts.client.grains.variant_fx")
    pools=importlib.import_module("VoxelMorphScripts.client.grains.puddle_fx")
    source_rules=args.bedrock/"behavior_pack_03ffeccc/VoxelMorphScripts/server/variants/reactions.py"
    names=ast.parse(source_rules.read_text("utf-8-sig"))
    BASE=next(ast.literal_eval(node.value) for node in names.body if isinstance(node,ast.Assign)
              and any(isinstance(t,ast.Name) and t.id=="BASE" for t in node.targets))
    engine=base.Source(args.engine)
    original_frag=engine.stage("voxel_morph_grains.fragment",2,("USE_UV_ANIM",))
    current_vertex=pair.TARGET.with_suffix(".vsh").read_bytes()
    java_frag=pair.desktop_to_es(pair.TARGET.with_suffix(".fsh").read_text("utf-8"))
    results, program_info, previews=[],{},{}
    with DesktopGpu(args.desktop_glfw,out/"native") as browser:
        scene=base.Scene(args.engine,browser,2)
        scene.mesh("fx","grain_fx.geo.json")
        for name,mode,values,camera,paint in fixtures(base,fx,catalog,variants,pools,BASE):
            if args.mode and mode not in args.mode:
                continue
            sa,ja=f"p5source{mode}",f"p5java{mode}"
            if mode not in program_info:
                print(f"P5_AUDIT compile={mode}",flush=True)
                sv=original_vertex(engine,mode)
                jv,provenance=pair.java_mode_program(current_vertex,mode)
                pair.build(browser,sa,sv,original_frag,"TEXCOORD_0")
                pair.build(browser,ja,pair.desktop_to_es(jv.decode()),java_frag,"UV0")
                program_info[mode]={"source_sha":pair.sha(sv.encode()),"java_sha":pair.sha(jv),"java_source":provenance}
            src=pair.layout(scene,sa,values,camera)
            dst=pair.layout(scene,ja,values,camera,True)
            visual_a=scene.render([src],SIZE,pair.BG)
            visual_b=scene.render([dst],SIZE,pair.BG)
            image=pair.compare_pixels(visual_a,visual_b)
            data=pair.compare_signature(pair.sig(browser,base,src),pair.sig(browser,base,dst))
            floats=all(v is not None and v<=2e-5 for v in data["max_relative_error"].values())
            pixels=image["identical_rgb_pixels"]==image["all_pixels"]
            visible=image["source_painted_px"]>0 if paint else image["source_painted_px"]==0
            ok=floats and pixels and visible and data["visibility_mismatches"]==0
            results.append(dict(name=name,mode=mode,expected_visible=paint,ok=ok,pixels=image,geometry=data,
                                uniforms=values,camera=camera))
            if mode not in previews and paint and visible:
                previews[mode]=(name,visual_a,visual_b)
            if not ok:
                print(f"P5_AUDIT_FAIL {name} {image} {data}",flush=True)
        renderer=browser.call("hardware")
    for key in program_info:
        clips=[r for r in results if r["mode"]==key]
        print(f"P5_AUDIT mode={key} passed={sum(r['ok'] for r in clips)}/{len(clips)} "
              f"rgb={sum(r['pixels']['identical_rgb_pixels'] for r in clips)}"
              f"/{sum(r['pixels']['all_pixels'] for r in clips)}",flush=True)
    proof={"renderer":renderer,"dimensions":SIZE,
           "scope":"fixed dispatch arm; original GLSL + same-camera neutral engine uniforms; offline, not Minecraft",
           "programs":program_info,"cases":len(results),"passes":sum(r["ok"] for r in results),"results":results}
    (out/"results.json").write_text(json.dumps(proof,indent=2)+"\n",encoding="utf-8")
    if previews:
        canvas=Image.new("RGB",(SIZE[0]*2,(SIZE[1]+22)*len(previews)),(20,25,35))
        labels=ImageDraw.Draw(canvas)
        for k,(_, (name,source,java)) in enumerate(sorted(previews.items())):
            y=k*(SIZE[1]+22)
            canvas.paste(source,(0,y))
            canvas.paste(java,(SIZE[0],y))
            labels.text((8,y+SIZE[1]+4),"Bedrock: "+name,fill=(240,240,240))
            labels.text((SIZE[0]+8,y+SIZE[1]+4),"Forge: "+name,fill=(240,240,240))
        canvas.save(out/"representatives.png")
    print(f"P5_AUDIT totals={proof['passes']}/{proof['cases']} renderer={renderer}",flush=True)
    return 0 if proof["cases"]==proof["passes"] else 1


if __name__=="__main__":
    sys.exit(main())
