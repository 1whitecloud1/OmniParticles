#version 150
// Desktop binding for the Bedrock intrinsic-body branch (voxel_morph.vertex).
// Only unsupported world/engine actor branches are omitted from this program.
in vec3 Position;
in vec2 UV0;

uniform mat4 WORLD;
uniform mat4 WORLDVIEW;
uniform mat4 WORLDVIEWPROJ;
uniform mat4 PROJ;
uniform vec4 BodyFrom;     // form, tile, scale, unused
uniform vec4 BodyTo;
uniform vec4 BodyMotion;   // source seconds, speed, stride, fall
uniform vec4 BodyPilot;    // shared wing spread, drive, signed pitch, signed bank
uniform vec4 BodyPath;     // trail X/Z, impact (or ribbon anchor 3), transition phase
uniform vec4 BodyAnchors;  // landing slide / ribbon anchor 1 + 2, coat, level
uniform vec4 BodyStyle;    // posture transition, packed swell code, packed colors, reserved
uniform vec4 BodyArmor;    // reserved palette source codes in head/chest/legs/feet order
uniform vec4 BodyLight;    // Java ambient, directional mix, FogStart, FogEnd
uniform vec4 BodyForceData; // kind, phase, strength, reach in model px
uniform vec3 BodyForceDirection;
uniform vec4 BodyFlight; // source flight delta in body-local pixels; synchronized progress
uniform vec4 BodyGate;   // aperture relative to the start, then real gate thickness in pixels
uniform float BodyTransitMode; // ordinary=0, preview=60, flight=61, squeezed flight=62
uniform float BodyClaimMode; // 1: source CORE_LOAN prefix; 2: occupied IDs with a wound or socket
uniform float BodyClaimWords[72];
uniform float BodyFlowProbe;   // zero outside isolated native draws
uniform sampler2D Sampler2;
uniform vec2 BodyLightUv;

out vec4 grainColor;
out vec4 skinSample;
out vec4 sceneLight;
const vec2 UV_ANIM=vec2(0.);
#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_grain.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_pose.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_wing_pilot.glsl>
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
#moj_import <omniparticles:morph_body/java_body_pose.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_body_force.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_attachment_flow.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_transfer.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_claim_mask.glsl>

Pose bodyEndpoint(float form, float tile, float size, Grain g, Motion m, float coat, float level) {
    RibbonSection section;
    Motion gait=m;
    if(form==1. && BodyTransitMode==0. && BodyPilot.x>0.) {
        gait.speed*=1.-BodyPilot.x;
        gait.vertical*=1.-BodyPilot.x;
    }
    if(form<1.5)javaArmShape(g);
    Grain jointCell=g;
    if(form==1. && javaJointActive(g.part))javaPoseCell(jointCell,gait);
    Pose p=bodyPose(form,tile,size,jointCell,gait,section);
    variantPose(p,form,tile,coat,level,g,m,section);
    if (swellForm(form,tile)) swellPose(p,g,m,form,tile,section.origin);
    vec3 scale=(form==4. || form==6.) ? vec3(1.,size,1.) : vec3(size);
    p.center*=scale;
    p.halfSize*=scale;
    return p;
}

void main() {
    Grain g;
    float face;
    vec3 corner;
    decodeParticleVertex(UV0,g.id,face,corner);
    corner+=Position;
    bodyCell(g.id,g.rest,g.halfSize,g.part,g.localId);
    g.seed=grainSeed(g.id);
    float a=BodyFrom.x, b=BodyTo.x, phase=BodyPath.w, coat=BodyAnchors.z, level=BodyAnchors.w;
    // Source stores a stance phase as (float32)(128 + q), then subtracts 128.
    // At exponent 7 one ULP is 2^-16. Explicit roundEven avoids drivers folding +128-128.
    if(BodyStyle.x>.5)phase=roundEven(phase*65536.)*(1./65536.);
    vec2 sizes=vec2(BodyFrom.z,BodyTo.z), tiles=vec2(BodyFrom.y,BodyTo.y);
    Motion m=Motion(BodyMotion.x,BodyMotion.y,BodyMotion.z,BodyMotion.w,BodyPath.z,BodyPath.xy,BodyAnchors.xy);
    setSwell(BodyStyle.y,BodyStyle.z);
    float t=grainProgress(a,b,phase,g);
    float form=t<.5?a:b, tile=t<.5?tiles.x:tiles.y;
    float scale=mix(sizes.x,sizes.y,t);
    vec3 stretch=vec3(0.);
    float energy=0.;
    // A single call site for the full pose tree. The second vertex pose is
    // evaluated only during a morph. This avoids duplicating the inlined tree.
    int slots=phase>0. && phase<1. ? 2 : 1;
    Pose start=Pose(vec3(0.),vec3(0.),vec3(0.)), p=start;
    for (int i=0; i<slots; i++) {
        bool target=i==1 || phase>=1.;
        p=bodyEndpoint(target?b:a,target?tiles.y:tiles.x,target?sizes.y:sizes.x,g,m,coat,level);
        if (i==0) start=p;
    }
    if (slots==2) p=travel(a,b,start,p,g,m,t,phase,travelForce(a,b,tiles.x,tiles.y,BodyStyle.x),stretch,energy);

    if(form==1. && BodyTransitMode==0. && BodyPilot.x>0.) flyingPilot(p,g,m.clock,scale,BodyPilot);
    vec3 vertex=boxVertex(p,corner);
    vertex+=stretch*(dot(vertex-p.center,stretch)>=0.?.5:-.5);
    vec3 faceNormal;
    if (face<=1.) faceNormal=vec3(0.,2.*face-1.,0.);
    else if (face<=3.) faceNormal=vec3(0.,0.,2.*(face-2.)-1.);
    else faceNormal=vec3(2.*(face-4.)-1.,0.,0.);
    vec3 n=orientation(p.angles)*faceNormal;
    if(form==1. && javaJointActive(g.part)) {
        mat3 jointRotation=mat3(javaJoint(g.part));
        vertex=p.center+jointRotation*(vertex-p.center);
        n=jointRotation*n;
    }
    vec4 mediumDust=vec4(0.);
    if (BodyForceData.x>.5) {
        vec3 center=p.center/scale, offset=(vertex-p.center)/scale;
        bodyForce(center,offset,mediumDust,g,m,BodyForce(BodyForceData.x,BodyForceData.y,
                  BodyForceData.z,BodyForceData.w,BodyForceDirection));
        p.center=center*scale;
        vertex=(center+offset)*scale;
    }
    bool inFlight=BodyTransitMode==61. || BodyTransitMode==62.;
    if(inFlight) vertex=transferVertex(BodyTransitMode==62.,vertex,p.center,g.seed,BodyFlight.xyz,
                                       BodyGate.xyz,BodyGate.w,BodyFlight.w);
    vec3 flowInk=vec3(0.);
    float feed=0.;
    if(BodyStyle.w>0. && !inFlight)feed=feedAttachment(g,BodyStyle.w,form,tile,scale,p.center,vertex,flowInk);
    bool unshown=feed<0.;
    if(!inFlight && BodyClaimMode>.5){
        if(BodyClaimMode<1.5)unshown=unshown||g.id<240.;
        else unshown=unshown||claimedGrain(g.id,BodyClaimWords[int(g.id)/24]);
    }
    if(BodyFlowProbe>=9.){
        unshown=unshown || (BodyFlowProbe==9. ? g.id>=240. : g.id<240.);
    } else if(BodyFlowProbe>0.) {
        bool donor=BodyFlowProbe>=5.;
        float lane=BodyFlowProbe-(donor?5.:1.);
        float slot=attachmentSource(g);
        bool match=lane>=3.?slot>0.:slot==(lane==0.?1.:lane==1.?64.:4096.);
        unshown=unshown||!match||(donor?feed!=0.:feed<=0.);
    }
    if(unshown){gl_Position=vec4(3.,3.,1.,1.);grainColor=skinSample=sceneLight=vec4(0.);return;}
    vec4 raw=vec4(-vertex.x,24.-vertex.y,vertex.z,1.);
    gl_Position=WORLDVIEWPROJ*raw;
    // World light integration, not a replacement for the authored pigment.
    vec3 worldNormal=normalize(mat3(WORLD)*vec3(-n.x,-n.y,n.z));
    // _lightIntensity from the source FANCY entity material (sky coefficient here 1).
    float diffuse=(1.+worldNormal.y)*.5*.55-.10*worldNormal.x*worldNormal.x
                  +.10*worldNormal.z*worldNormal.z+.45;
    vec3 tileLight=BodyLight.x>=0.?vec3(BodyLight.x):texelFetch(Sampler2,ivec2(BodyLightUv),0).rgb;
    vec3 light=clamp(tileLight*mix(1.,diffuse,BodyLight.y),vec3(.22),vec3(1.4));
    float opacity=1.;

    float metalId=armorCode(g,BodyArmor), fleck=.77+.44*g.seed.y;
    float glint=max(0.,dot(n,normalize(vec3(.37,.82,-.44))));
    vec3 ink=metal(metalId,fallbackColor(g))*fleck;
    if (metalId>=2.) ink+=vec3(.22,.19,.12)*pow(glint,10.)*g.seed.z;
    float skin=1.-step(.5,metalId);
    if (form==2. && (tile==1. || tile==15.) && abs(2.*(g.id+.5)/1728.-1.)<.16) {
        ink=vec3(.42,.50,.59)*fleck+vec3(.22)*glint;
        skin=0.;
    }
    if (form==2. && tile==6.) {
        ink=mix(vec3(.05,.30,.62),vec3(.45,.90,1.),g.seed.y);
        skin=0.;
    } else if (form==2. && shellTile(tile) && g.part>.5) {
        vec3 plateInk=shellPlateInk(tile);
        if (shellPlate(g.id)) {
            ink=plateInk*(.9+.16*g.seed.y)*mix(.78,1.12,corner.y*.5+.5);
            if (tile==20.) ink+=vec3(.24,.26,.30)*pow(glint,8.)*g.seed.z;
        } else ink=plateInk*.34*(.92+.16*g.seed.y);
        skin=0.;
    }
    bool isShellPlate=form==2. && shellTile(tile) && shellPlate(g.id);
    bool shellCloth=form==2. && shellTile(tile) && g.part>.5 && !isShellPlate;
    bool shellFace=form==2. && shellTile(tile) && g.part<.5;
    if (coat>.5 && form>=1. && form<=3. && (coat<6.5 || moteSeed(g.id).x>.54)) {
        float emissive;
        float shellRole=variantRole(coat,form,form==2.?tile:0.,g);
        vec3 pigmentInk=variantInk(coat,form,form==2.?tile:0.,level,g,m,p.center/max(.01,t<.5?sizes.x:sizes.y),emissive);
        float pigment=metalId>=1.?.62:1.;
        if(isShellPlate) {
            float baseBlend=tile==5.||tile==19.?.32:.24;
            pigment*=clamp(baseBlend+.4*clamp(emissive,0.,1.),0.,.5);
        }
        ink=mix(ink,pigmentInk*mix(1.,fleck,.35),pigment);
        if(shellCloth && shellRole<.5) ink*=.5;
        if(shellFace) skin*=.9;
        else skin=-variantIdentity(form,form==2.?tile:0.,coat)*skin;
        light=mix(light,max(light,vec3(1.06)),clamp(emissive,0.,1.));
    }
    bool star=false;
    if (swellForm(form,tile)) {
        float keep=1., glow=0.;
        vec3 beforeSwell=ink;
        star=swellInk(ink,keep,glow,g,m.clock,coat);
        if (!star && isShellPlate && coat>.5) {
            ink=mix(beforeSwell,ink,.35);
            glow=max(glow,.15);
        }
        skin*=keep;
        light=mix(light,max(light,vec3(1.12)),clamp(glow,0.,1.));
    }
    if (energy>0.) {
        ink=mix(ink,travelInk(g),energy*.8);
        skin*=1.-energy*.7;
        light=mix(light,max(light,vec3(1.18)),energy);
    }
    if (BodyTransitMode==60.) {
        ink=mix(vec3(.14,.66,.88),vec3(.65,.96,1.),g.seed.x);
        skin=0.; light=vec3(.95,.98,1.); opacity=.48;
    }
    if (mediumDust.a>0.) {
        ink=mix(ink,mediumDust.rgb*fleck,mediumDust.a);
        skin*=1.-mediumDust.a;
    }
    if(feed>0.){ink=mix(ink,flowInk,feed);skin*=1.-feed;light=mix(light,vec3(1.18),feed);}
    else if(star && !inFlight && energy<=0. && mediumDust.a<=0.) gl_Position=stormStar(p.center,p.halfSize.x,face,corner,
                                        starPulse(m.clock,g.seed),ink,opacity);
    vec3 seen=(WORLDVIEW*raw).xyz;
    float fog=smoothstep(BodyLight.z,max(BodyLight.z+.001,BodyLight.w),length(seen));
    grainColor=vec4(ink,opacity);
    skinSample=vec4(javaSkinUV(g,face),skin,fleck);
    sceneLight=vec4(light,fog);
}