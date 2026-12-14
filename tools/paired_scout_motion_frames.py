"""Run raw Bedrock combat-body shader vs Forge scout_body on the same native GL device.
All input models, skin and engine stage adapters are read from the given read-only reference.
No game or normal game save is opened. Output: build/shader-pairs/scout.
"""
import argparse, sys, json, numpy as np, re
from pathlib import Path
from PIL import Image,ImageDraw
import paired_body_coat_frames as body
from desktop_shader_gpu import DesktopGpu
from morph_eye_shader_qa import mesh,encode

def main():
    p=argparse.ArgumentParser();p.add_argument('--bedrock',type=Path,required=True);p.add_argument('--engine',type=Path,required=True);p.add_argument('--quick',action='store_true');p.add_argument('--pilot',action='store_true',help='check original pilot-only first-person transfer, both rim settings');p.add_argument('--all-coats',action='store_true');p.add_argument('--clock-probe',action='store_true',help='only verify the source packed float time hypothesis before changing production');args=p.parse_args()
    sys.path.insert(0,str(args.bedrock/'tools'));import grain_gl as gl
    target=body.ROOT/'build/shader-pairs/scout';target.mkdir(parents=True,exist_ok=True)
    # Set the immutable dispatch flags for this healthy, world-rendered scout to shorten driver compile. No
    # active scout equation, shader claim, colour, position, or fragment expression is substituted.
    loader=gl.Source(args.engine);vs=loader.stage('voxel_morph_grains.vertex',2,('USE_UV_ANIM',));fs=loader.stage('voxel_morph_grains.fragment',2,('USE_UV_ANIM',))
    sub={'f.skill=field(header,64.,16.);':'f.skill=6.;','f.eyes=field(header,4.,2.)>.5;':'f.eyes=false;','f.proxy=field(header,8.,2.)>.5;':'f.proxy=false;',
         'bool forcing=EXTRA_ACTOR_UNIFORM1.z<0.;':'bool forcing=false;', 'bool arriving=header>=8388608.;':'bool arriving=false;',
         'bool swollen=scaleCode>2.5;':'bool swollen=false;','if (!f.proxy) wounds(look,sourceGrain,f,rim);':'/* healthy only: no active wounds or regrowth */'}
    if args.pilot: sub.pop('f.eyes=field(header,4.,2.)>.5;')
    for old,new in sub.items():
        if old not in vs:raise ValueError('reference has changed: '+old)
        vs=vs.replace(old,new)
    vj=body.java_shader(body.SH/'core/scout_body.vsh');fj=body.java_shader(body.SH/'core/morph_body.fsh')
    if args.clock_probe:
        vj=vj.replace('f.time=ScoutState.w;', 'f.time=mod(ScoutState.w+1024.*ScoutGoal.w,1024.);');target=target/'clock-probe';target.mkdir(parents=True,exist_ok=True)
    if args.pilot or args.all_coats:
        target=target/(('pilot' if args.pilot else 'world')+('-all' if args.all_coats else ''));target.mkdir(parents=True,exist_ok=True)
    rows=[];pairs=[]
    with DesktopGpu((body.ROOT/'build/shader-pairs/native/glfw.dll').resolve(),target/'native') as gpu:
        print('GPU',gpu.hardware(),flush=True)
        for name,v,f,uv in [('bed',vs,fs,'TEXCOORD_0'),('java',vj,fj,'UV0')]:
            e=gpu.linked(name,v,f,uv,['gl_Position','grainColor','skinSample','sceneLight'])
            if e:raise RuntimeError(name+': '+str(e))
            print('linked',name,flush=True)
        scene=gl.Scene(args.engine,gpu,2);scene.mesh('src','particles.geo.json');gpu.mesh(2,'dst',mesh())
        gpu.texture(2,'lightmap',16,16,encode(np.full((16,16,4),255,dtype=np.uint8)))
        cases=[(1,0,1.25),(1,0,2.0),(2,.22,2.23),(2,.385,2.49),(2,.52,2.57),(2,.68,2.68),(2,.77,2.82),(2,.88,2.91),(2,.98,3.00)]
        for form in ([0] if args.quick else (0,1,2)):
            for coat in ([0] if args.quick else (range(7) if args.all_coats else (0,2,5))):
                import itertools
                for (phase,q,t),border in itertools.product(cases,((True,False) if args.pilot else (True,))):
                    if args.pilot and phase==1: continue
                    # visible scan, drain toward the waypoint, wake at destination
                    y=28 if q<.692 else 25;goal=(23,y,-12) if phase==2 else (0,0,0)
                    w=1+2*phase+16*round(q*255)
                    cam=gl.camera(direction=(.7,.3,-1),centre=(8,16,0),span=65,aspect=body.SIZE[0]/body.SIZE[1])
                    a=scene.draw('bed','src',((t+1024*coat,0,32896,4194304+6*64+form+4*int(args.pilot)),(0,0,0,0),(0,0,float(31*524288) if border else -1.-31*524288,w),(*goal,0)),cam)
                    a['uniforms'].update(TILE_LIGHT_COLOR=[1,1,1,1],UV_ANIM=[0,0,1,1])
                    b={'program':'java','mesh':'dst','textures':['skin','atlas','lightmap'],'overlay':False,'uniforms':dict(cam,ScoutState=[form,1,w,(t+1024*coat)%1024],ScoutGoal=[*goal,coat],
                        ScoutView=[int(args.pilot)*(1+int(border))],BodyLight=[1,1,9000,10000],BodyLightUv=[0,0],BodyFog=[.9,.9,.9,0],ScoutArmor=[0,0,0,0],Sampler0=[0],Sampler2=[2])}
                    im1,im2=body.read_image(gpu,a),body.read_image(gpu,b);out=body.img_stats(im1,im2)
                    if form==0 and coat==0 and border:pairs.append((q,im1,im2))
                    ap,_,_,_=body.feedback(gpu,a,[4,4,4,4]);bp,_,_,_=body.feedback(gpu,b,[4,4,4,4])
                    av=ap.reshape(body.SLOTS,6,4)[:,[0,1,2,5]];bv=bp.reshape(body.SLOTS,6,4)[:,[0,1,2,4]]
                    delta=float(np.max(np.abs(av-bv))); hidden=np.isclose(av.reshape(1728,24,4)[:,0],(3,3,1,1)).all(1).sum()
                    rows.append(dict(form=form,coat=coat,pilot=args.pilot,border=border,phase=phase,q=q,clock=t,hidden=int(hidden),clip=delta,**out))
                    print(form,coat,phase,q,'hidden',hidden,'rgb',out['rgb_differ'],'clip',delta,flush=True)
        atlas=Image.new('RGB',(9*144,204),'#1c2938');pen=ImageDraw.Draw(atlas)
        for i,(q,p,r) in enumerate(pairs):pen.text((i*144+3,2),str(q),fill='white');atlas.paste(p.resize((144,94)),(i*144,16));atlas.paste(r.resize((144,94)),(i*144,110))
        atlas.save(target/'paired.png')
    (target/'results.json').write_text(json.dumps(rows,indent=2)+'\n','utf-8')
    print('SCOUT_GPU_PAIR n=%d identical=%d total_diffs=%d hidden_counts=%s'%(len(rows),sum(r['rgb_differ']==0 for r in rows),sum(r['rgb_differ'] for r in rows),sorted(set(r['hidden'] for r in rows))),flush=True)
if __name__=='__main__':main()

