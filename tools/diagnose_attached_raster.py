"""Diagnose sub-pixel raster differences without changing source uniform words or material pixels."""
import argparse,sys
from pathlib import Path
import numpy as np
from paired_body_coat_frames import ROOT,SH,SIZE,java_shader,read_image,img_stats
from desktop_shader_gpu import DesktopGpu
from morph_eye_shader_qa import mesh,encode,decode

def main():
    ap=argparse.ArgumentParser();ap.add_argument("--bedrock",type=Path,required=True);ap.add_argument("--engine",type=Path,required=True);a=ap.parse_args()
    sys.path[:0]=[str(a.bedrock/"tools"/"organ_preview"),str(a.bedrock/"tools"),str(a.bedrock/"behavior_pack_03ffeccc")]
    import attachments,grain_gl as gl
    with DesktopGpu(ROOT/"build/shader-pairs/native/glfw.dll",ROOT/"build/shader-pairs/attached-organs") as g:
        scene=gl.Scene(a.engine,g,2);vs=scene.source.stage("voxel_morph_attachments.vertex",2,("USE_UV_ANIM",));fs=scene.source.stage("voxel_morph_grains.fragment",2,("USE_UV_ANIM",))
        v=java_shader(SH/"core"/"attached_wings.vsh");f=java_shader(SH/"core"/"attached_organ.fsh")
        uv=decode(mesh(),"<f4").reshape(1728,36,2)[:466];g.mesh(2,"java",encode(uv));scene.mesh("src","particles.geo.json",range(466))
        g.texture(2,"light",1,1,encode(np.full((1,1,4),255,np.uint8)))
        words=attachments.sample("puddle",1,"amber")[2];lens=gl.camera(direction=(.45,.32,-1),centre=(0,14,0),span=83,aspect=SIZE[0]/SIZE[1])
        def link(n,vert,frag,uv):
            err=g.linked(n,vert,frag,uv,["gl_Position","grainColor"]);assert not err,(n,err)
        link("source",vs,fs,"TEXCOORD_0");src=scene.draw("source","src",words,lens);src["uniforms"]["UV_ANIM"]=[0,0,1,1]
        x=read_image(g,src);s=decode(g.signatures(src,8),"<f4").reshape(-1,6,8)[:,[0,1,2,5]];tri="bool wings=g.id<466., halo=g.id>=466. && g.id<814.;"
        def compare(n,vert,frag):
            link(n,vert,frag,"UV0");d=scene.draw(n,"java",words,lens);d["textures"].append("light")
            d["uniforms"].update(Sampler0=[0],Sampler1=[1],Sampler2=[2],Sampler3=[3],OrganLightUv=[0,0],OrganFogDistance=[9000,10000],OrganFog=[.9,.9,.9,0])
            y=read_image(g,d);j=decode(g.signatures(d,8),"<f4").reshape(-1,6,8)[:,[0,1,2,4]]
            delta=np.abs(s-j);diff=img_stats(x,y)
            print(n,"px",diff["rgb_differ"],"max",delta.max((0,1)).tolist(),"clip_count",int(np.any(delta[:,:,:4]>0,2).sum()),flush=True)
        v2=v.replace("+Position;",";")
        v3=v2.replace("const bool wings=ORGAN_LANE==0, halo=ORGAN_LANE==1;",tri)
        v4=v3.replace("    if (wings && g.id>=466. || halo && (g.id<466. || g.id>=814.) || ORGAN_LANE==2 && g.id<814.) return;","")
        for n,t in (("current",v),("noAdd",v2),("dynamic",v3),("sourceLanes",v4),("core330",v4.replace("#version 150","#version 330 core"))):
            compare(n,t,f)
if __name__=="__main__":main()
