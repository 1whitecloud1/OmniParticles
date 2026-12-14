// Desktop binding of the Bedrock voxel_morph_attachments entry, with one fixed organ lane per program.
in vec3 Position;
in vec2 UV0;
uniform mat4 WORLDVIEWPROJ;
uniform mat4 PROJ;
uniform sampler2D Sampler3;
uniform vec2 OrganLightUv;
uniform vec2 OrganFogDistance;
const vec2 UV_ANIM=vec2(0.);
#define TEXTURE_2 Sampler2
#define TEXCOORD_0 UV0

#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_grain.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_recipe.glsl>
#moj_import <omniparticles:attached_organs/voxel_morph_grain_frame.glsl>
#moj_import <omniparticles:attached_organs/voxel_morph_arm_motion.glsl>
#moj_import <omniparticles:attached_organs/voxel_morph_organ_shapes.glsl>

#define VM_ATTACHMENT
vec3 socket=vec3(0.);
bool gShowBorder=true;
#moj_import <omniparticles:attached_organs/voxel_morph_grain_organs.glsl>

// One mesh, 466 wing + 348 halo + 588 claw + 198 surge grains. Unused
// ranges leave before any of the three design textures are sampled.
uniform vec4 EXTRA_ACTOR_UNIFORM1; // clock, motion, scale, flags and halo placement
uniform vec4 EXTRA_ACTOR_UNIFORM2; // halo state, prisms, timing, sockets
uniform vec4 EXTRA_ACTOR_UNIFORM3; // claw state, direction, action, wing state
uniform vec4 EXTRA_ACTOR_UNIFORM4; // feather mask and joint angles
out vec4 grainColor;
out vec4 skinSample;
out vec4 surfaceSample;
out vec3 surfaceTint;
out vec4 sceneLight;

// Each of a grain's six faces is a separate design particle. Keep its four
// corners together. Start near the arriving stream, then lock into the moving
// design, even if a stroke or a swing has already begun.
void growPart(inout Look look, Grain g, bool wings, bool halo, float k) {
    float side=wings ? (mod(g.localId,2.)<.5?1.:-1.) : sign(look.center.x);
    vec3 root=vec3(-socket.z-2.8,socket.x+.25,-.7);
    vec3 bend=vec3(-1.5,3.,-2.);
    vec3 ink=vec3(1.,.62,.27);
    if (wings) {
        root=vec3(side*3.5,socket.x+1.,socket.y+1.6);
        bend=vec3(-side*1.5,3.+4.*growOrder,2.);
        ink=vec3(.35,.87,1.);
    } else if (halo) {
        root=vec3(side*1.6,socket.x+6.5,socket.y+4.);
        bend=vec3(side*4.,-1.,2.);
        ink=vec3(1.,.88,.46);
    }
    float arc=4.*k*(1.-k);
    look.center=mix(root,look.center,k)+arc*(bend+(g.seed-.5)*2.6);
    look.halfSize*=k;
    look.stretch*=k;
    float shine=(.52+.35*g.seed.z)*(1.-smoothstep(.22,1.,k));
    look.color=mix(look.color,ink,shine);
    clawSample.z*=1.-shine;
    look.glow=max(look.glow,shine);
}

void main() {
    Grain g;
    Frame f;
    decodeParticleVertex(TEXCOORD_0,g.id,f.face,f.corner);
    grainColor=skinSample=surfaceSample=sceneLight=vec4(0.);
    surfaceTint=vec3(1.);
    gl_Position=vec4(3.,3.,1.,1.);
    float flags=EXTRA_ACTOR_UNIFORM1.w;
    const bool wings=ORGAN_LANE==0, halo=ORGAN_LANE==1;
    if (wings && g.id>=466. || halo && (g.id<466. || g.id>=814.) || ORGAN_LANE==2 && g.id<814.) return;
    bool surge=g.id>=1402.;
    if (flags<4194304. || g.id>=1600. || field(flags,wings?1.:(halo?2.:4.),2.)<.5 ||
        (surge && field(EXTRA_ACTOR_UNIFORM3.x,131072.,2.)<.5)) return;
    f.eyes=field(flags,8.,2.)>.5;
    gShowBorder=field(flags,16.,2.)>.5;
    if (wings && f.eyes && !gShowBorder) return;
    bool veiled=field(flags,32.,2.)>.5;
    f.time=EXTRA_ACTOR_UNIFORM1.x;
    f.size=EXTRA_ACTOR_UNIFORM1.z;
    f.form=0.; f.proxy=false; f.damage=0.; f.palette=0.;
    float motion=EXTRA_ACTOR_UNIFORM1.y;
    float left=wings ? field(EXTRA_ACTOR_UNIFORM2.y,16384.,64.) :
               (halo ? field(EXTRA_ACTOR_UNIFORM2.x,131072.,64.) : field(motion,65536.,64.));
    if (left>=63.) return;
    Motion m=Motion(f.time,field(motion,1.,256.)/255.,field(motion,256.,256.)*TAU/256.,
                    0.,-1.,vec2(0.),vec2(0.));
    float pivot=EXTRA_ACTOR_UNIFORM2.w;
    socket=vec3(field(pivot,1.,256.),field(pivot,256.,256.)-128.,field(pivot,65536.,256.))*.125;
    g.localId=g.id-(wings?0.:(halo?466.:(surge?1402.:814.)));
    g.seed=grainSeed(g.id);
    g.part=0.;
    g.rest=vec3(0.,socket.x,0.)+(g.seed-.5)*vec3(4.,2.,4.);
    g.halfSize=vec3(.28);
    Look look=Look(g.rest,g.halfSize,vec3(0.),vec3(0.),vec3(.74,.82,.96),vec3(0.,1.,0.),
                   vec4(0.),vec3(1.),0.,0.,1.,1.,0.,0.,false,true);
    if (wings) {
        f.skill=9.;
        f.state=EXTRA_ACTOR_UNIFORM3.w;
        f.data=EXTRA_ACTOR_UNIFORM4;
        organWings(look,g,m,f);
        if (!f.eyes) {
            float air=wingSpread(f);
            if (air>0.) flyingBody(look,g,f,true,air);
            // Lift the outer fan while the root skims the surface. Curl the
            // lower feathers backwards instead of pushing them through the floor.
            float low=max(0.,1.-socket.x/21.4)*(1.-air);
            look.center.y+=socket.x-21.4+low*abs(look.center.x)*.33;
            look.center.z+=socket.y-2.8+low*max(0.,2.-look.center.y);
            if (look.center.y<2. && low>0.) look.center.y=4./(4.-look.center.y);
        }
    } else if (halo) {
        f.skill=10.;
        f.state=EXTRA_ACTOR_UNIFORM2.x;
        f.data=vec4(EXTRA_ACTOR_UNIFORM2.yz,0.,0.);
        if (!f.eyes) {
            organHalo(look,g,m,f);
            float height=field(flags,64.,256.)*.125;
            float tilt=field(flags,16384.,256.)*.00872664626;
            look.center=vec3(0.,27.6,6.6)+(look.center-vec3(0.,27.6,6.6))*
                        mix(.66,1.,smoothstep(1.,21.,socket.x));
            look.center.yz=turn(tilt)*(look.center.yz-vec2(27.6,6.6))+
                           vec2(height,abs(socket.y)+3.8);
        }
    } else {
        f.skill=11.;
        f.state=EXTRA_ACTOR_UNIFORM3.x;
        float action=EXTRA_ACTOR_UNIFORM3.z;
        f.data=vec4(EXTRA_ACTOR_UNIFORM3.y,field(action,1.,64.),field(action,64.,256.),floor(action/16384.));
        vec4 held=vec4(0.);
        if (!f.eyes) organClaw(look,g,m,f,held);
    }
    float fog=0.;
    if (f.eyes) {
        gl_Position=organEyes(look,g,f,m);
        if (left>0. && gl_Position.x<2.) {
            float k=smoothstep(.12+.26*growOrder,.72+.26*growOrder,1.-left/63.);
            if (!wings && !halo) gl_Position.xy=mix(vec2(1.05,-1.08),gl_Position.xy,k);
            else if (halo && g.localId>=228.) gl_Position.y+=.17*(1.-k);
        }
        // Idle wings normally have no marker. With the border enabled, let a
        // few departing quills sweep up the outside of the view during equip.
        if (wings && left>0. && g.localId<48. && field(f.state,1.,4.)==0. && wingDriveCode(f)<0.) {
            float k=clamp((1.-left/63.-g.seed.z*.36)/.64,0.,1.);
            float side=mod(g.localId,2.)<.5?1.:-1.;
            float pulse=4.*k*(1.-k);
            look.color=mix(vec3(.46,.82,1.),look.color,k);
            look.glow=1.;
            look.alpha=.82*pulse;
            gl_Position=organQuad(f,vec2(side*(1.02-.17*pulse),-.78+1.48*k),
                                 vec2(side*(k-.5),1.),.055*pulse,.007*pulse,0.);
        }
    }
    else {
        if (look.gone) return;
        if (left>0.) {
            float delay=.14+.32*growOrder+.14*g.seed.y;
            float k=smoothstep(delay,delay+.40,1.-left/63.);
            if (k<=.001) return;
            growPart(look,g,wings,halo,k);
        }
        vec3 offset=f.corner*look.halfSize;
        offset+=look.stretch*(dot(offset,look.stretch)>=0.?.5:-.5);
        vec3 vertex=(look.center+offset)*f.size+Position;
        // Pinned paper faces its wall. Fold the parts onto the exposed face.
        if (socket.y<0.) vertex.z=abs(vertex.z);
        gl_Position=WORLDVIEWPROJ*vec4(-vertex.x,24.-vertex.y,vertex.z,1.);
        fog=clamp((abs(gl_Position.w)-OrganFogDistance.x)/max(.0001,OrganFogDistance.y-OrganFogDistance.x),0.,1.);
    }
    skinSample=clawSample;
    grainColor=vec4(look.color,veiled?look.alpha*.38:look.alpha);
    sceneLight=vec4(mix(clamp(texelFetch(Sampler3,ivec2(OrganLightUv),0).rgb,vec3(.34),vec3(1.1)),vec3(1.),clamp(look.glow,0.,1.)),fog);
}
