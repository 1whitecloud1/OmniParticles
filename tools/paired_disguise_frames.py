"""Same inputs, two compiled shaders: original NetEase Bedrock + Forge world/owner-eye decoy and camouflage.
No client, launcher or save access. Artifacts only under build/shader-pairs/disguise.
"""
import argparse,json,sys
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw
import paired_body_coat_frames as ref
from desktop_shader_gpu import DesktopGpu
import morph_eye_shader_qa as eye

def cases():
    data=(0x8e2121,0x323392,0xf6d03e,0x2acb58)
    for key,phase,stability,wet,armed,pulse,eyes,rim in [
        ('blend',1,13,0,0,255,0,1),('ripple',1,39,0,0,255,0,1),('perfect',2,63,0,0,255,0,1),
        ('silver',1,41,1,0,255,0,1),('ambush',2,63,0,1,255,0,1),('break',0,0,0,0,3,0,1),
        ('owner-rim',1,41,1,0,255,1,1),('owner-clear',1,41,1,0,255,1,0)]:
        yield key,7,0,eyes,rim,stability+64*wet+128*phase+512*pulse+131072*armed,data
    at=(15.,0.,-18.,0.)
    for key,split,swap in [('zip',95,0),('apart',255,0),('swap',255,172)]:
        yield key,5,0,0,1,1+2*split+512*swap,at
    yield 'direction-alert',5,0,1,1,0,(0.,0.,0.,3.)
    for key,pose,split,swap,fade in [('zip-in',3,89,0,0),('rock',0,255,0,0),('work',1,255,0,0),
        ('shiver',2,255,0,0),('watch',3,255,0,0),('ending',3,255,0,22),('swap-spiral',0,255,164,0)]:
        yield key,5,1,0,1,pose+4*split+1024*swap+262144*fade,(0.,0.,0.,0.)

def stage(gl,eng):
    loader=gl.Source(eng);v=loader.stage('voxel_morph_grains.vertex',2,('USE_UV_ANIM',))
    # Only unreachable selectors (outside these two traits) are constant-folded; the actual projection, lighting,
    # pigments, figure, owner body, first-person border and fragment functions come from the read-only source.
    for a,b in [('f.skill=field(header,64.,16.);','f.skill=field(header,64.,16.)<6.?5.:7.;'),
        ('bool forcing=EXTRA_ACTOR_UNIFORM1.z<0.;','bool forcing=false;'),('bool arriving=header>=8388608.;','bool arriving=false;'),
        ('bool swollen=scaleCode>2.5;','bool swollen=false;'),('if (!f.proxy) wounds(look,sourceGrain,f,rim);','/* healthy frame without wound balls */')]:
        if a not in v:raise RuntimeError('source branch changed: '+a)
        v=v.replace(a,b)
    return v,loader.stage('voxel_morph_grains.fragment',2,('USE_UV_ANIM',))

def main():
    ap=argparse.ArgumentParser();ap.add_argument('--bedrock',type=Path,required=True);ap.add_argument('--engine',type=Path,required=True)
    args=ap.parse_args();sys.path.insert(0,str(args.bedrock/'tools'));import grain_gl as gl
    out=ref.ROOT/'build/shader-pairs/disguise';out.mkdir(parents=True,exist_ok=True)
    canvas=Image.new('RGB',(5*154,4*190),'#19242c');pen=ImageDraw.Draw(canvas);rows=[]
    with DesktopGpu((ref.ROOT/'build/shader-pairs/native/glfw.dll').resolve(),out/'native') as gpu:
        v,f=stage(gl,args.engine);marks=['gl_Position','grainColor','skinSample','sceneLight']
        for tag,vs,fs,uv in [('bed',v,f,'TEXCOORD_0'),('java',ref.java_shader(ref.SH/'core/disguise_body.vsh'),
                ref.java_shader(ref.SH/'core/disguise_body.fsh'),'UV0')]:
            if e:=gpu.linked(tag,vs,fs,uv,marks):raise RuntimeError(tag+': '+str(e))
        scene=gl.Scene(args.engine,gpu,2);scene.mesh('src','particles.geo.json');gpu.mesh(2,'dst',eye.mesh())
        gpu.texture(2,'lightmap',16,16,eye.encode(np.full((16,16,4),255,dtype=np.uint8)))
        for i,(key,skill,proxy,eyes,rim,state,data) in enumerate(cases()):
            coat=0 if proxy else 2 if i%3==0 else 0;form=0;size=1;time=2.3125+i*.0625
            cam=gl.camera(direction=(.7,.3,-1),centre=(0,16,0),span=49,aspect=ref.SIZE[0]/ref.SIZE[1])
            header=4194304+(skill<<6)+(4*eyes)+(8*proxy)+form
            def frame(border):return float(31*524288) if border else -1.-31*524288
            a=scene.draw('bed','src',((time+1024*coat,0,32896,header),(0,0,0,0),(0,0,frame(rim),state),data),cam)
            a['uniforms'].update(TILE_LIGHT_COLOR=[1,1,1,1],UV_ANIM=[0,0,1,1])
            b=dict(program='java',mesh='dst',textures=['skin','atlas','lightmap'],overlay=False,uniforms=dict(cam,
                Disguise=[form,size,state,time],Detail=[0 if proxy else skill,coat,eyes,rim],SkillData=data,
                MotionA=[0,0,0,-1],MotionB=[128/127.5-1,128/127.5-1,0,0],Armor=[0,0,0,0],BodyLight=[1,1,9000,10000],
                BodyLightUv=[0,0],BodyFog=[.9,.9,.9,0],Sampler0=[0],Sampler2=[2]))
            ia,ib=ref.read_image(gpu,a),ref.read_image(gpu,b);stats=ref.img_stats(ia,ib)
            ap_=ref.feedback(gpu,a,[4,4,4,4]);bp_=ref.feedback(gpu,b,[4,4,4,4])
            for n,l,r in zip(('clip','color','skin','light'),ap_,bp_):
                l=l.reshape(ref.SLOTS,6,4)[:,[0,1,2,5]];r=r.reshape(ref.SLOTS,6,4)[:,[0,1,2,4]]
                # Occluded vertices are not visually relevant for pigment comparisons; both must be hidden for that exception.
                if n!='clip':
                    ac=ap_[0].reshape(ref.SLOTS,6,4)[:,[0,1,2,5]]
                    bc=bp_[0].reshape(ref.SLOTS,6,4)[:,[0,1,2,4]]
                    present=(abs(ac[:,:,:2])<=1).any(2)|(abs(bc[:,:,:2])<=1).any(2)
                    l,r=l[present],r[present]
                stats[n+'_linf']=float(np.max(np.abs(l-r))) if l.size else 0.
            rows.append(dict(key=key,**stats));u,w=(i%5)*154,(i//5)*190
            pen.text((u+2,w+2),key,fill='white');canvas.paste(ia.resize((144,80)),(u+2,w+18));canvas.paste(ib.resize((144,80)),(u+2,w+102))
            print(key,'rgb',stats['rgb_differ'],'sil',stats['mask_mismatch'],'clip',stats['clip_linf'],flush=True)
        renderer=gpu.hardware()
    canvas.save(out/'source-java-disguise.png');(out/'results.json').write_text(json.dumps({'renderer':renderer,'rows':rows},indent=2),'utf8')
    print('DISGUISE_PAIR',len(rows),'exact',sum(r['rgb_differ']==0 for r in rows),'silhouette',sum(r['mask_mismatch']==0 for r in rows),
        'total RGB pixels',sum(r['rgb_differ'] for r in rows),flush=True)
if __name__=='__main__':main()
