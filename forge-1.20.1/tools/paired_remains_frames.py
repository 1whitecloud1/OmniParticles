"""Offline comparison of the production Bedrock death material and Forge morph_remains.
Reads the live source pack and installed engine read-only; writes only under build/shader-pairs/remains.
No in-game verification is inferred from this test.
"""
import argparse,hashlib,json,sys
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw
from desktop_shader_gpu import DesktopGpu
from paired_body_coat_frames import SH,ROOT,SIZE,SLOTS,java_shader,feedback,read_image,img_stats
import morph_eye_shader_qa as eye

def sha(text):return hashlib.sha256(text.encode()).hexdigest()

def cases():
    # Java adapter has already translated world snapshots to source's four actor words.
    # cover no impulse, heavy vertical/horizontal impulse, smaller and larger bodies,
    # bare skin vs four armor classes, falling from above, and separate moving target/pile.
    for label,direction,light,sz,packed,drift,height in [
      ("bare",(.62,.32,-1),.93,1.,0,(0,0,0),0),
      ("armored",(-.65,.48,-1),.68,1.,4+5*8+6*64+3*512,(7,8,-5),10),
      ("large",(.8,.56,1),.86,1.75,3+7*512,(-21,-9,11),20),
      ("small",(.45,.8,-.75),.35,.55,6+2*8,(6,15,8),8)]:
        for seq in ("fall","gather"):
            for i,t in enumerate((0,.09,.23,.37,.52,.68,.86,1)):
                phase=t if seq=="fall" else 1-t
                feet=np.array((0.,float(height),0.)) if seq=="fall" else np.array((t*10.,3*np.sin(t*2.1),-4*t))
                ground=np.zeros(3);anchor=feet+(ground-feet)*phase
                size=sz if seq=="fall" else 1+(sz-1)*phase
                arrays=((phase,sz,packed,2),(*drift,size),(*(feet-anchor),0),(*(ground-anchor),0))
                yield label,seq,i,t,light,sz,direction,arrays

def main():
    ap=argparse.ArgumentParser()
    ap.add_argument("--bedrock",type=Path,required=True);ap.add_argument("--engine",type=Path,required=True)
    ap.add_argument("--glfw",type=Path,default=ROOT/"build/shader-pairs/native/glfw.dll")
    args=ap.parse_args();sys.path.insert(0,str(args.bedrock/"tools"));import grain_gl as src
    out=ROOT/"build/shader-pairs/remains";out.mkdir(parents=True,exist_ok=True)
    material=src.Source(args.engine)
    vs=material.stage("voxel_morph_remains.vertex",2,("USE_UV_ANIM",))
    fs=material.stage("voxel_morph_grains.fragment",2,("USE_UV_ANIM",))
    vj=java_shader(SH/"core/morph_remains.vsh");fj=java_shader(SH/"core/morph_body.fsh")
    rows=[];first={};last={}
    tile=Image.new("RGB",(8*144,4*212),(21,27,35));d=ImageDraw.Draw(tile)
    with DesktopGpu(args.glfw.resolve(),out/"native") as gpu:
        hardware=gpu.hardware()
        for name,v,f,uv in (("src",vs,fs,"TEXCOORD_0"),("dst",vj,fj,"UV0")):
            err=gpu.linked(name,v,f,uv,["gl_Position","grainColor","skinSample","sceneLight"])
            if err:raise RuntimeError(f"{name}: {err}")
        scene=src.Scene(args.engine,gpu,2);scene.mesh("original","particles.geo.json")
        gpu.mesh(2,"forge",eye.mesh())
        for label,seq,i,t,light,sz,direction,words in cases():
            cam=src.camera(direction=direction,centre=(0.,11*sz,0.),span=56.*max(.8,sz),aspect=SIZE[0]/SIZE[1])
            a=scene.draw("src","original",words,cam);a["uniforms"].update(UV_ANIM=[0,0,1,1],TILE_LIGHT_COLOR=[light]*3+[1])
            b=dict(program="dst",mesh="forge",textures=["skin","atlas","functions"],overlay=False,
                uniforms=dict(cam,**{"EXTRA_ACTOR_UNIFORM"+str(n+1):list(w) for n,w in enumerate(words)},
                              RemainsLight=[light,0,9000,10000],RemainsDyes=[-1]*4,RemainsLightUv=[0,0],
                              BodyFog=[.9,.9,.9,0],Sampler0=[0],Sampler2=[2]))
            ia,ib=read_image(gpu,a),read_image(gpu,b)
            fa=feedback(gpu,a,[4]*4);fb=feedback(gpu,b,[4]*4)
            metrics={}
            for name,x,y in zip(("clip_abs","pigment_abs","skin_abs","light_fog_abs"),fa,fb):
                aa=x.reshape(SLOTS,6,-1)[:,[0,1,2,5],:];bb=y.reshape(SLOTS,6,-1)[:,[0,1,2,4],:]
                metrics[name]=float(np.abs(aa-bb).max())
            pixel=img_stats(ia,ib)
            img=np.asarray(ia).astype(np.uint8)
            key=(label,seq)
            if i==0:first[key]=img
            change_from_first=int(np.any(img!=first[key],axis=2).sum())
            change_since_last=int(np.any(img!=last.get(key,img),axis=2).sum())
            last[key]=img
            ok=pixel["source_painted"]>100 and pixel["rgb_differ"]==0 and max(metrics.values())<2e-5 and (i==0 or change_since_last>30)
            rows.append(dict(case=label,sequence=seq,index=i,progress=t,words=words,temporal_pixels=change_since_last,
                             different_from_start=change_from_first,passes=ok,**metrics,**pixel))
            if label in ("bare","armored"):
                yy=(0 if label=="bare" else 2)+(0 if seq=="fall" else 1);x=i*144;y=yy*212
                d.text((x+2,y+2),f"{label} {seq} {t:.2f}",fill="white")
                tile.paste(ia.resize((140,96)),(x+2,y+16));tile.paste(ib.resize((140,96)),(x+2,y+113))
    tile.save(out/"paired-grid.png")
    meta=dict(scope="Original resource pack death material + engine headers against Forge shipping shader and quad geometry, not MCStudio gameplay.",
              gl=hardware,source_vertex=sha(vs),source_fragment=sha(fs),java_vertex=sha(vj),java_fragment=sha(fj),
              engine=args.engine.parents[2].name,grains=1728,vertices=1728*36,viewport=SIZE)
    (out/"results.json").write_text(json.dumps(dict(meta=meta,rows=rows),indent=2,allow_nan=False)+"\n",encoding="utf8")
    ok=sum(r["passes"] for r in rows)
    print("REMAINS_PAIRED pass=%d/%d exact_rgb=%d changed_px=%d clip_max=%g temporal_min=%d renderer=%s"%
       (ok,len(rows),sum(r["rgb_differ"]==0 for r in rows),sum(r["rgb_differ"] for r in rows),
       max(r["clip_abs"] for r in rows),min(r["temporal_pixels"] for r in rows if r["index"]>0),hardware))
    return int(ok!=len(rows))

if __name__=="__main__":sys.exit(main())
