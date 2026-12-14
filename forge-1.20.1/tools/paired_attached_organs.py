"""Actual desktop GPU A/B: original NetEase GLSL/materials vs production Forge attached-organ assets.
Isolated parts only; not a claim that an MCStudio client or whole multiplayer scene was shown.
"""
import argparse,base64,hashlib,json,sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw
from paired_body_coat_frames import ROOT,SH,java_shader,img_stats,read_image,BG,SIZE
from desktop_shader_gpu import DesktopGpu
import morph_eye_shader_qa as eye

NAMES=("wings","halo","claw")
ELEMENTS=(None,"steam","storm","pulse","lantern","water","amber")
FORMS=("human","cube","swarm","puddle","ribbon","ball","paper","sand","shell")
OUT=ROOT/"build/shader-pairs/attached-organs"
FXROOT=ROOT/"build/generated/omniAssets/assets/omniparticles/textures/grains"

def main():
    ap=argparse.ArgumentParser();ap.add_argument("--bedrock",type=Path,required=True);ap.add_argument("--engine",type=Path,required=True)
    ap.add_argument("--glfw",type=Path,default=ROOT/"build/shader-pairs/native/glfw.dll")
    ap.add_argument("--audit-noadd",action="store_true",help="A/B the actor-position multiply-add without editing production while a client is running")
    ap.add_argument("--source-indices",action="store_true",help="Investigate residual raster rounding from cyclic (230 vs 023) triangle order")
    args=ap.parse_args();base=args.bedrock;sys.path[:0]=[str(base/"tools"/"organ_preview"),str(base/"tools"),str(base/"behavior_pack_03ffeccc")]
    import grain_gl as gl
    import attachments as preview
    from VoxelMorphScripts.client.grains import attachments as at,organ_body as ob,body as b
    from VoxelMorphScripts.client.grains.wing_strokes import WingStroke
    out=OUT/"noadd-candidate" if args.audit_noadd else OUT;out.mkdir(parents=True,exist_ok=True)
    rows=[];grid=Image.new("RGB",(7*160,9*207),"#192333");pens=ImageDraw.Draw(grid)
    with DesktopGpu(args.glfw.resolve(),out/"native") as gpu:
        hardware=gpu.hardware();print("GL",hardware,flush=True)
        scene=gl.Scene(args.engine,gpu,2)
        vs=scene.source.stage("voxel_morph_attachments.vertex",2,("USE_UV_ANIM",))
        fs=scene.source.stage("voxel_morph_grains.fragment",2,("USE_UV_ANIM",))
        def link(name,v,f,uv):
            diagnostic=gpu.linked(name,v,f,uv,[]);print(name,diagnostic or "linked",flush=True)
            if diagnostic:raise RuntimeError(name+": "+diagnostic)
        link("source",vs,fs,"TEXCOORD_0")
        for name in NAMES:
            stage=java_shader(SH/"core"/("attached_"+name+".vsh"))
            if args.audit_noadd:stage=stage.replace("+Position;",";").replace("if (flags<4194304.","if (Position.x!=0. || flags<4194304.")
            link(name,stage,java_shader(SH/"core"/"attached_organ.fsh"),"UV0")
        scene.mesh("source_mesh","particles.geo.json")
        encoded=np.frombuffer(base64.b64decode(eye.mesh()),"<f4").reshape(1728,36,2)
        if args.source_indices:encoded=encoded.reshape(1728,6,6,2)[:,:,[0,1,2,5,3,4],:].reshape(1728,36,2)
        for i,(s,e) in enumerate(((0,466),(466,814),(814,1600))):gpu.mesh(2,NAMES[i],eye.encode(encoded[s:e]))
        scene.texture_file("java_atlas",FXROOT/"bedrock_atlas.png"); scene.texture_file("java_design",FXROOT/"bedrock_functions.png")
        gpu.texture(2,"light",1,1,eye.encode(np.full((1,1,4),255,np.uint8)))
        def test(tag,form,element,mask,words,eyes=False,expect=True,save=False):
            lens=gl.camera(direction=(.45,.32,-1.),centre=(0,14,0),span=83,aspect=SIZE[0]/SIZE[1])
            src=scene.draw("source","source_mesh",words,lens,eyes);src["uniforms"]["UV_ANIM"]=[0,0,1,1]
            original=read_image(gpu,src)
            dst=[]
            for i,name in enumerate(NAMES):
                if mask&(1<<i):
                    row=scene.draw(name,name,words,lens,eyes)
                    row["textures"]=["java_atlas","skin","java_design","light"]
                    row["uniforms"].update(Sampler0=[0],Sampler1=[1],Sampler2=[2],Sampler3=[3],OrganLightUv=[0,0],
                        OrganFogDistance=[9000,10000],OrganFog=[.9,.9,.9,0])
                    dst.append(row)
            java=scene.render(dst,SIZE,clear=BG);stats=img_stats(original,java)
            ok=stats["rgb_differ"]==0 and (stats["source_painted"]>0 if expect else stats["source_painted"]==0)
            rows.append(dict(tag=tag,form=form,element=element or "neutral",mask=mask,expected_pixels=expect,**stats,passed=ok))
            if save:
                x=ELEMENTS.index(element)*160;y=FORMS.index(form)*207
                pens.text((x+2,y+2),form+"/"+str(element or "neutral"),fill="white")
                grid.paste(original.resize((156,94)),(x+2,y+16));grid.paste(java.resize((156,94)),(x+2,y+111))
            if len(rows)<=3 or not ok or len(rows)%35==0: print(len(rows),tag,form,element,mask,stats["source_painted"],stats["rgb_differ"],flush=True)
        for form in FORMS:
            for el in ELEMENTS:
                for mask in (1,2,4,7):
                    _,_,parts=preview.sample(form,mask,el);test("wear",form,el,mask,parts,save=mask==7)
        for i,name in enumerate(NAMES):
            for frac in (.35,.67):
                _,_,parts=preview.sample("human",1<<i,"water",levels={name:frac});test("growth"+str(frac),"human","water",1<<i,parts)
        for el in ELEMENTS:
            baseView=b.View("human",0,True,0,(0.,0.,0.),0.,b.STILL,show_border=True)
            def action(i,data,now=120,eyes=False):
                view=baseView._replace(first_person=eyes)
                row=dict(element=el,**data)
                if i==0:values=ob.wings(row,now,view,WingStroke())
                elif i==1:values=ob.halo(row,now,4 if row.get("intercept_tick") else 0)
                else:values=ob.claw(row,now,0,0)
                k=[None,None,None];k[i]=values;return at.uniforms(view,1,at.SOCKETS["human"],now,*k)
            for tag,i,row,eyes,visible in (
                ("dashing",0,dict(phase="flight",gust_tick=117,dash_tick=117,flight_tick=100),False,True),
                ("shield_eyes",0,dict(phase="shield",shield_until=134),True,True),
                ("quiet_eyes",0,dict(phase="ready"),True,False),
                ("ring_guard",1,dict(mode="guard",intercept_tick=118),False,True),
                ("ring_deployed",1,dict(mode="guard",ring_out=True),False,False),
                ("ring_marks",1,dict(mode="guard",intercept_tick=118),True,True),
                ("charge",2,dict(phase="charging",since=115,surge=True),False,True),
                ("sweep",2,dict(phase="sweep",since=118,windup=11),False,True),
                ("slam",2,dict(phase="slam",since=115,surge=True),True,True)):
                test(tag,"human",el,1<<i,action(i,row,eyes=eyes),eyes,visible)
        grid.save(out/"paired-grid.png")
    result=dict(scope="Offline GPU with original Bedrock shader source, installed engine headers, natively generated source buffers vs disjoint Java UV ranges; no Bedrock game or Java networking in this comparison.",hardware=hardware,
        engine=args.engine.parents[2].name,source_stage=hashlib.sha256(vs.encode()).hexdigest(),rows=rows)
    (out/"results.json").write_text(json.dumps(result,ensure_ascii=False,indent=2),"utf-8")
    good=sum(x["passed"] for x in rows);print(f"ATTACHED_PAIR {good}/{len(rows)}, exact={sum(not x['rgb_differ'] for x in rows)}",flush=True)
    return 0 if good==len(rows) else 1

if __name__=="__main__":raise SystemExit(main())
