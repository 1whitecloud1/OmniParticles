#version 150
// Source voxel_morph_mob.vertex; engine actor constants mapped to Forge below.
in vec3 Position;
in vec2 UV0;
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform mat4 WORLDVIEW, WORLDVIEWPROJ, PROJ;
uniform vec4 EXTRA_ACTOR_UNIFORM1,EXTRA_ACTOR_UNIFORM2,EXTRA_ACTOR_UNIFORM3,EXTRA_ACTOR_UNIFORM4;
uniform vec2 MobLightUv,MobFogRange;
out vec4 grainColor,sceneLight;
#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_grain.glsl>
#moj_import <omniparticles:mob_particle/voxel_morph_entity_profiles.glsl>
#moj_import <omniparticles:mob_particle/voxel_morph_entity.glsl>
#moj_import <omniparticles:mob_particle/voxel_morph_mob_cells.glsl>
#moj_import <omniparticles:mob_particle/voxel_morph_mob_live.glsl>
#moj_import <omniparticles:mob_particle/voxel_morph_mob_debris.glsl>
#moj_import <omniparticles:mob_particle/voxel_morph_mob_shell.glsl>
void main() {

    vec4 body=EXTRA_ACTOR_UNIFORM1, joints=EXTRA_ACTOR_UNIFORM2;
    vec4 flow=EXTRA_ACTOR_UNIFORM3, focus=EXTRA_ACTOR_UNIFORM4;

    grainColor=sceneLight=vec4(0.);
    gl_Position=vec4(3.,3.,1.,1.);
    bool shell=body.x<0.;
    if (body.w<1.5 || (!shell && !entityAtlasReady())) return;
    Grain g;
    float face;
    vec3 corner;
    decodeParticleVertex(UV0,g.id,face,corner);
    // Opposite UV faces of the carrier address adjacent, independent cells.
    g.id=2.*g.id+mod(face,2.);
    bool fallen=body.w>=4.;
    if (shell && !fallen && g.id>=(body.w==2.5 ? 48. : 288.)) return;
    g.seed=grainSeed(g.id);
    float pose=fallen ? floor(focus.w) : mod(joints.w,256.);
    float clip=fallen ? 1. : floor(joints.w/256.)/30.;
    Motion m=Motion(fallen?0.:body.z,fallen?0.:joints.x,fallen?0.:joints.y,0.,clip,
                    vec2(clip,0.),vec2(pose,fallen?0.:joints.z));
    vec3 ink;
    float mask=0.;
    bool cells=false;
    Pose p;
    if (shell) p=mobShell(body,focus,g,m,ink);
    else p=mobPose(body.x,body.y,g,m,ink,mask,cells);
    float opacity=1.;
    if (fallen) {
        mobDebris(p,ink,g,body.z,joints,flow,focus.xyz);
        opacity=fract(focus.w)*2.;
    } else if (body.w!=2.5) {
        if (cells) mobCellMotion(p,g,m);
        mobImpact(p,ink,g,focus);
        if (!shell && entitySlot(body.x)==E_CREEPER && clip>0.) {
            p.center*=1.+.24*clip*clip;
            ink=mix(ink,vec3(1.),.7*clip*(.5+.5*sin(clip*TAU*8.)));
        }
        if (body.w==3.) mobGiant(p,ink,g,flow,body.z,body.y);
        else if (flow.w>0.) mobPeel(p,ink,g,flow,focus.xyz,body.z);
        if (!shell && entitySlot(body.x)==E_SLIME && mask==2.) {
            opacity=cells ? .46 : .71;
            if (!cells && (face<2. || face>=4.)) return;
        }
    }
    if (p.halfSize.x<.001) return;
    vec3 normal;
    vec3 v=mobFace(p,face,corner,normal);
    gl_Position=WORLDVIEWPROJ*vec4(-v.x,24.-v.y,v.z,1.);
    float shade=(.91+.16*normal.y+.09*normal.x)*(.77+.44*g.seed.y);
    grainColor=vec4(ink*shade,opacity);
    sceneLight=vec4(clamp(texelFetch(Sampler2,ivec2(MobLightUv),0).rgb,vec3(.34),vec3(1.2)),smoothstep(MobFogRange.x,max(MobFogRange.x+.001,MobFogRange.y),length((WORLDVIEW*vec4(-v.x,24.-v.y,v.z,1.)).xyz)));
}
