"""Original Bedrock combat mob shaders vs Java shipping program, geometry, sprites and rig.
Run only against the two source workspaces. No ordinary game or Gradle task is opened.
Uses the installed Bedrock engine headers and resource pack; no synthetic shader stage.
"""
import argparse,base64,hashlib,io,json,re,sys
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw
from desktop_shader_gpu import DesktopGpu
import paired_body_coat_frames as ref

ROOT,SH=ref.ROOT,ref.SH
OUT=ROOT/'build/shader-pairs/mob-particle'
def b64png(name):
    f=ROOT/'src/main/asset-sources'/name
    return base64.b64decode(b''.join(p.read_bytes().strip() for p in sorted(f.glob('*.part.base64'))),validate=True)
def upload(gpu,key,data):
    with Image.open(io.BytesIO(data)) as im:
        pixels=im.convert('RGBA')
        gpu.texture(2,key,*pixels.size,base64.b64encode(pixels.tobytes()))
def carrier():
    # Read the actual production buffer ordering. Reject an unrecognized addressing formula.
    path=ROOT/'src/main/java/com/whitecloud233/modid/omniparticles/client/render/MobParticleRenderer.java'
    code=''.join(path.read_text(encoding='utf8').split()).split('VertexBuffergeometry(){',1)[1]
    assert 'slot<864*6' in code and 'u=(slot%128*8+1.5f)/1024f,v=(slot/128*8+1.5f)/1024f,x=u+5f/1024f,y=v+5f/1024f;' in code
    corners=re.findall(r'\.uv\(([ux]),([vy])\)\.endVertex\(\)',code);assert len(corners)==4,corners
    faces=864*6;vs=np.zeros((faces,6,2),dtype='<f4')
    for j in range(faces):
        u,v=(j%128*8+1.5)/1024,(j//128*8+1.5)/1024
        values={'u':u,'v':v,'x':u+5/1024,'y':v+5/1024}
        points=[(values[x],values[y]) for x,y in corners]
        vs[j]=[points[i] for i in (0,1,2,2,3,0)]
    return base64.b64encode(vs.tobytes())
def digest(blob):return hashlib.sha256(blob).hexdigest()
def verify_authored_inputs(pack):
    names=('layout','decode','grain','entity_profiles','entity','entity_gear','joints',
           'mob_cells','mob_live','mob_shell','mob_debris')
    def token_text(s):
        s=re.sub(r'//[^\n]*|/\*[\s\S]*?\*/','',s)
        s=re.sub(r'#include\s+"(voxel_morph_[^"]+)\.h"',r'import:\1',s)
        s=re.sub(r'#moj_import\s*<omniparticles:mob_particle/(voxel_morph_[^>]+)\.glsl>',r'import:\1',s)
        s=re.sub(r'LAYOUT_BINDING\([02]\)\s*uniform\s+(?:highp\s+)?sampler2D\s+TEXTURE_[02]\s*;','',s)
        s=re.sub(r'#if\s+__VERSION__\s*>=\s*300','#if 1',s)
        return ''.join(s.replace('TEXTURE_0','Sampler0').replace('TEXTURE_2','Sampler1').split())
    sig={}
    for short in names:
        base='voxel_morph_'+short
        source=token_text((pack/'shaders/glsl'/(base+'.h')).read_text(encoding='utf-8-sig'))
        group='morph_body' if short in ('layout','decode','grain') else 'mob_particle'
        java=token_text((SH/'include'/group/(base+'.glsl')).read_text(encoding='utf-8-sig'))
        if source!=java:raise AssertionError('authored geometry/material include has diverged: '+base)
        sig[base]=digest(source.encode())
    return sig
def extras():
    from VoxelMorphScripts import entity_catalog as cat
    from VoxelMorphScripts.client.assimilation import parameters as pos
    from VoxelMorphScripts.client.motion import joint_flags
    for key,variant,juvenile in [('zombie',0,False),('cow',0,False),('sheep',14,False),
                                   ('creeper',0,False),('chicken',0,True)]:
        for k,(speed,stride,pitch,yaw) in enumerate([(0,0,0,0),(.78,1.45,2,5),
                    (.83,3.8,-12,-29),(.1,4.1,8,24)]):
            row=dict(key=key,mode='live',tile=cat.FORMS[key].tile(variant,juvenile),
                     scale=.5 if juvenile else 1.,born=0,until=360,
                     contact=(.08,1.07,.3),hit=27 if k>=2 else -100,power=.9 if k>=2 else 0.)
            if k==3:row.update(beam=30,layers=4,loss=.52)
            pose=cat.POSES.index('attack') if k==2 and key=='zombie' else cat.POSES.index('sheared') if k==2 and key=='sheep' else 0
            phase=(8+6*k) if key=='creeper' or pose else 30
            joint=(speed,stride,joint_flags(pitch,yaw,False,0),pose+256*phase)
            w=pos.live(row,28+k,(0.,0.,0.),24.,joint,(.56,1.64,-.75))
            yield key+['-idle','-step','-turn','-strip'][k],w,8 if juvenile else 13,48
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--bedrock',type=Path,required=True)
    parser.add_argument('--engine',type=Path,required=True)
    parser.add_argument('--glfw',type=Path,default=ROOT/'build/shader-pairs/native/glfw.dll')
    args=parser.parse_args();sys.path.insert(0,str(args.bedrock/'tools'))
    import grain_gl as gl
    sys.path.insert(0,str(args.bedrock/'behavior_pack_03ffeccc'))
    from audit_mob_bodies import cases
    pack=gl.PACK
    includes=verify_authored_inputs(pack)
    OUT.mkdir(exist_ok=True,parents=True)
    loader=gl.Source(args.engine)
    vs=loader.stage('voxel_morph_mob.vertex',2,('USE_UV_ANIM',));fs=loader.stage('voxel_morph_grains.fragment',2,('USE_UV_ANIM',))
    js=ref.java_shader(SH/'core/mob_particle.vsh');jf=ref.java_shader(SH/'core/mob_particle.fsh')
    pairs=[('mob_cells','morph_mob_cells','bedrock_mob_cells'),('functions','morph_functions','bedrock_functions')]
    atlas={}
    src_data={}
    dst_data={}
    for name,orig,java in pairs:
        a=(pack/'textures/entity'/(orig+'.png')).read_bytes();b=b64png(java)
        if a!=b:raise ValueError('Forge atlas is not the source atlas: '+name)
        src_data[name]=a;dst_data[name]=b;atlas[name]=digest(a)
    original_names=['zombie','sheep-cyan','creeper','slime','chicken','iron-golem','hit',
       'beam','scatter','pile','gather','giant','shell-loose','shell-live','shell-beam','shell-scatter','shell-pile','shell-gather']
    sample=list(cases());assert len(sample)==len(original_names)
    sample=[(n,*s) for n,s in zip(original_names,sample)]+list(extras())
    cols=6;grid=Image.new('RGB',(cols*155,((len(sample)+cols-1)//cols)*208),(28,31,40));pen=ImageDraw.Draw(grid)
    rows=[]
    with DesktopGpu(args.glfw.resolve(),OUT/'native') as gpu:
        hardware=gpu.hardware()
        for key,v,f,uv in [('src',vs,fs,'TEXCOORD_0'),('dst',js,jf,'UV0')]:
            error=gpu.linked(key,v,f,uv,['gl_Position','grainColor','sceneLight'])
            if error:raise RuntimeError(key+' link: '+error)
        scene=gl.Scene.__new__(gl.Scene);scene.version,scene.browser=2,gpu
        scene.mesh('original','mob_cells.geo.json');gpu.mesh(2,'forge',carrier())
        assert gpu.meshes['original'][1]==gpu.meshes['forge'][1]==864*36
        for n,data in src_data.items():upload(gpu,'src_'+n,data)
        for n,data in dst_data.items():upload(gpu,'dst_'+n,data)
        light=(226,227,238,255);gpu.texture(2,'light',1,1,base64.b64encode(bytes(light)))
        for i,(label,words,height,span) in enumerate(sample):
            ori=(.56,.29,-1.) if i%2==0 else (-.48,.39,-1.)
            cam=gl.camera(ori,centre=(0.,height,0.),span=span,aspect=ref.SIZE[0]/ref.SIZE[1])
            a=scene.draw('src','original',words,cam);a['textures']=['src_mob_cells','light','src_functions']
            a['uniforms'].update(TILE_LIGHT_COLOR=[v/255. for v in light],UV_ANIM=[0,0,1,1])
            b=dict(program='dst',mesh='forge',textures=['dst_mob_cells','dst_functions','light'],overlay=False,
                   uniforms=dict(cam,**{'EXTRA_ACTOR_UNIFORM%d'%(j+1):list(w) for j,w in enumerate(words)},
                       Sampler0=[0],Sampler1=[1],Sampler2=[2],MobLightUv=[0,0],MobFogRange=[9000,10000],MobFog=[.9,.9,.9,0.]))
            sa,sb=ref.read_image(gpu,a),ref.read_image(gpu,b);p=ref.img_stats(sa,sb)
            mx={}
            for key,x,y in zip(('clip','grain','light'),ref.feedback(gpu,a,[4]*3),ref.feedback(gpu,b,[4]*3)):
                x=x.reshape(864*6,6,4)[:,[0,1,2,5],:];y=y.reshape(864*6,6,4)[:,[0,1,2,4],:]
                mx[key]=float(np.abs(x-y).max())
            # Counterfactual uses the same camera, clock, species, atlas and layout.
            # Only the activation words are silenced, so a nonzero change is not a viewpoint change.
            action=label.endswith(('-step','-turn','-strip')) or label in ('hit','beam','scatter','gather')
            changed=None
            if action:
                w=[list(x) for x in words]
                if w[0][3]>=4:
                    if w[0][3]==4:w[0][2]=0.
                    else:w[2][3]=0.
                else:
                    w[1]=[0.,0.,0.,0.];w[2]=[0.,0.,0.,0.];w[3][3]=481. # fully entered, zero impulse
                quiet=dict(b,uniforms=dict(b['uniforms'],**{'EXTRA_ACTOR_UNIFORM%d'%(j+1):v for j,v in enumerate(w)}))
                changed=int(np.any(np.asarray(sb)!=np.asarray(ref.read_image(gpu,quiet)),axis=2).sum())
            passed=(p['source_painted']>0 and p['mask_mismatch']==0 and not p['above_one_rgb'] and max(mx.values())<2e-5
                    and (not action or changed>3))
            rows.append(dict(label=label,passed=passed,feedback_max=mx,changed_vs_quiet=changed,**p))
            x,y=i%cols*155,i//cols*208
            pen.text((x+3,y+2),label,fill='white')
            grid.paste(sa.resize((151,91)),(x+2,y+18));grid.paste(sb.resize((151,91)),(x+2,y+114))
    grid.save(OUT/'bedrock-vs-forge.png')
    out=dict(hardware=hardware,engine_headers='full',engine_build=args.engine.parents[2].name,
         mesh_vertices=864*36,independent_grains=1728,atlases=atlas,normalized_includes=includes,source_sha=[digest(vs.encode()),digest(fs.encode())],
         candidate_sha=[digest(js.encode()),digest(jf.encode())],rows=rows)
    (OUT/'results.json').write_text(json.dumps(out,indent=2,allow_nan=False)+'\n',encoding='utf8')
    print('MOB_PAIR',hardware,'pass',sum(r['passed'] for r in rows),'of',len(rows),'exact',sum(not r['rgb_differ'] for r in rows),
          'maxclip',max(r['feedback_max']['clip'] for r in rows),'maxrgb',max(r['max_rgb'] for r in rows))
    for r in rows:
        if not r['passed']:print(r['label'],r['source_painted'],r['mask_mismatch'],r['rgb_differ'],r['max_rgb'],r['feedback_max'])
    return int(not all(r['passed'] for r in rows))
if __name__=='__main__':sys.exit(main())
