#version 150
// The 2d voxel_morph_grains / scoutBody branch. Inputs are the same 1728 packed face slots;
// world matrices, texture/light bindings and network-to-source clock are the desktop seam.
in vec3 Position;in vec2 UV0;
uniform mat4 WORLD,WORLDVIEW,WORLDVIEWPROJ,PROJ;
uniform vec4 ScoutState; // original form (0 human), size, original integer state word, clock (s)
uniform vec4 ScoutGoal; // local unscaled model pixels xyz; coat
uniform vec4 ScoutArmor;
uniform float ScoutView; // 0 world, 1 owner transfer with border off, 2 owner transfer with border on
uniform vec2 BodyLightUv;
uniform vec4 BodyLight;
uniform sampler2D Sampler2;
const vec2 UV_ANIM=vec2(0.);
out vec4 grainColor,skinSample,sceneLight;
#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_grain.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_pose.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_shell_body.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_base_phase.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_recipe.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_variant_body.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_storm_stars.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_swell.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_transition.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_color.glsl>
#moj_import <omniparticles:morph_body/java_arm_atlas.glsl>
#moj_import <omniparticles:morph_body/java_arm_skin.glsl>
#moj_import <omniparticles:scout_body/claims.glsl>
#moj_import <omniparticles:attached_organs/voxel_morph_grain_frame.glsl>
#moj_import <omniparticles:scout_body/scout.glsl>
#moj_import <omniparticles:scout_body/eyes.glsl>
void main(){
    Grain g;Frame f;
    decodeParticleVertex(UV0,g.id,f.face,f.corner);f.corner+=Position;
    bodyCell(g.id,g.rest,g.halfSize,g.part,g.localId);g.seed=grainSeed(g.id);
    f.form=ScoutState.x;f.size=ScoutState.y;f.state=ScoutState.z;f.time=mod(ScoutState.w+1024.*ScoutGoal.w,1024.);f.data=ScoutGoal;
    // Claims use the server's unmodified lattice, even for a slim owner.
    bool scoutBorrowed=scoutGrain(g.rest,g.id);
    if(f.form<.5)javaArmShape(g);
    float coat=ScoutGoal.w;
    Motion m=Motion(f.time,0.,0.,0.,-1.,vec2(128./127.5-1.),vec2(0.));
    setSwell(0.,0.);
    Pose p;
    if(f.form<.5)p=humanPose(g,m,false,f.size);else if(f.form<1.5)p=cubePose(g,m,false);else p=swarmPose(g,m);
    RibbonSection section=RibbonSection(vec3(0.),vec3(0.,0.,1.));variantPose(p,f.form+1.,0.,coat,0.,g,m,section);
    float metalId=armorCode(g,ScoutArmor), fleck=.77+.44*g.seed.y;
    Look look;
    look.center=p.center;look.halfSize=p.halfSize;look.angles=p.angles;look.stretch=vec3(0.);
    look.color=metal(metalId,fallbackColor(g))*fleck;look.glow=0.;look.skin=1.-step(.5,metalId);
    look.alpha=1.;look.gone=false;look.owned=false;
    scoutBody(look,g,f,scoutBorrowed);
    if(look.gone){gl_Position=vec4(3.,3.,1.,1.);grainColor=skinSample=sceneLight=vec4(0.);return;}
    vec3 n=orientation(look.angles)*(f.face<=1.?vec3(0.,2.*f.face-1.,0.):f.face<=3.?vec3(0.,0.,2.*(f.face-2.)-1.):vec3(2.*(f.face-4.)-1.,0.,0.));
    vec3 offset=orientation(look.angles)*(f.corner*look.halfSize);
    offset+=look.stretch*(dot(offset,look.stretch)>=0.?.5:-.5);
    vec3 vertex=(look.center+offset)*f.size;
    vec4 raw=vec4(-vertex.x,24.-vertex.y,vertex.z,1.);
    vec3 normal=normalize(mat3(WORLD)*vec3(-n.x,-n.y,n.z));float diffuse=(1.+normal.y)*.5*.55-.1*normal.x*normal.x+.1*normal.z*normal.z+.45;
    vec3 light=mix(clamp(texelFetch(Sampler2,ivec2(BodyLightUv),0).rgb*diffuse,vec3(.22),vec3(1.4)),vec3(1.),clamp(look.glow,0.,1.));
    float skin=clamp(look.skin,0.,1.);vec3 color=look.color;float coatGlow=0.;
    if(coat>.5&&(coat<6.5||moteSeed(g.id).x>.54)){
        float pigment=metalId>=1.?.62:1.;if(look.owned)pigment*=.5;float emissive;
        vec3 ink=variantInk(coat,f.form+1.,0.,0.,g,m,p.center,emissive);
        color=mix(color,ink*mix(1.,fleck,.35),pigment);skin=mix(skin,-variantIdentity(f.form+1.,0.,coat)*skin,pigment);
        coatGlow=clamp(emissive*pigment,0.,1.);light=mix(light,max(light,vec3(1.06)),coatGlow);
    }
    gl_Position=WORLDVIEWPROJ*raw;
    float fog=smoothstep(BodyLight.z,max(BodyLight.z+.001,BodyLight.w),length((WORLDVIEW*raw).xyz));
    // body.py forces world projection while scouting, but NOT during its 19.5-tick
    // reassembly: the pilot sees original eyeGrain; other players see the full coil.
    if(ScoutView>.5){
        gShowBorder=ScoutView>1.5;
        gl_Position=eyeGrain(g,f.face,f.corner,m,f.form+1.,f.form+1.,1.);
        vec3 tile=texelFetch(Sampler2,ivec2(BodyLightUv),0).rgb;
        light=mix(clamp(tile,vec3(.34),vec3(1.1)),vec3(1.),clamp(look.glow,0.,1.));
        light=mix(light,max(light,vec3(1.06)),coatGlow);
        fog=0.;
    }
    grainColor=vec4(color,look.alpha);skinSample=vec4(javaSkinUV(g,f.face),skin,fleck);sceneLight=vec4(light,fog);
}

