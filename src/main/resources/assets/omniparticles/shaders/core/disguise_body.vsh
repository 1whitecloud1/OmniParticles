#version 150
// Trait 10 and trait 17 from voxel_morph_grains.vertex. The split stand-in is a
// real second grain body, never a full vanilla humanoid. Camera samples are local.
in vec3 Position;in vec2 UV0;
uniform mat4 WORLD,WORLDVIEW,WORLDVIEWPROJ,PROJ;
uniform vec4 Disguise; // source form (0 human), size, source state integer, source clock seconds
uniform vec4 Detail;   // skill 5/7 or 0 for standing proxy, coat, local eyes, rim preference
uniform vec4 SkillData,Armor,MotionA,MotionB;
uniform vec2 BodyLightUv;uniform vec4 BodyLight;uniform sampler2D Sampler2;
uniform vec4 Claim0,Claim1,Claim2,Claim3,Claim4,Claim5,Claim6,Claim7,Claim8,Claim9,Claim10,Claim11,Claim12,Claim13,Claim14,Claim15,Claim16,Claim17;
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
#moj_import <omniparticles:morph_body/java_body_pose.glsl>
#moj_import <omniparticles:scout_body/claims.glsl>
#moj_import <omniparticles:attached_organs/voxel_morph_grain_frame.glsl>

#moj_import <omniparticles:scout_body/eyes.glsl>
#moj_import <omniparticles:disguise/camo.glsl>
#moj_import <omniparticles:disguise/decoy.glsl>
#moj_import <omniparticles:disguise/eyes.glsl>
bool hiddenCell(float id){
    int k=int(id)/24;float word=0.;
    if(k<4)word=Claim0[k-0];
    else if(k<8)word=Claim1[k-4];
    else if(k<12)word=Claim2[k-8];
    else if(k<16)word=Claim3[k-12];
    else if(k<20)word=Claim4[k-16];
    else if(k<24)word=Claim5[k-20];
    else if(k<28)word=Claim6[k-24];
    else if(k<32)word=Claim7[k-28];
    else if(k<36)word=Claim8[k-32];
    else if(k<40)word=Claim9[k-36];
    else if(k<44)word=Claim10[k-40];
    else if(k<48)word=Claim11[k-44];
    else if(k<52)word=Claim12[k-48];
    else if(k<56)word=Claim13[k-52];
    else if(k<60)word=Claim14[k-56];
    else if(k<64)word=Claim15[k-60];
    else if(k<68)word=Claim16[k-64];
    else if(k<72)word=Claim17[k-68];
    return (int(word) & (1 << (int(id)%24)))!=0;
}
void main(){
    Grain g;Frame f;
    decodeParticleVertex(UV0,g.id,f.face,f.corner);f.corner+=Position;
    bodyCell(g.id,g.rest,g.halfSize,g.part,g.localId);g.seed=grainSeed(g.id);
    f.form=Disguise.x;f.size=Disguise.y;f.state=Disguise.z;f.skill=Detail.x;f.eyes=Detail.z>.5;
    if(f.form<.5)javaArmShape(g);
    f.proxy=f.skill==0.;f.time=mod(Disguise.w+1024.*Detail.y,1024.);f.data=SkillData;
    f.damage=0.;f.palette=0.;gShowBorder=Detail.w>.5;
    // Actual unrelated wound/loan IDs remain missing, including during split.
    if(hiddenCell(g.id)){gl_Position=vec4(3.,3.,1.,1.);grainColor=skinSample=sceneLight=vec4(0.);return;}
    Motion m=Motion(f.time,MotionA.x,MotionA.y,MotionA.z,MotionA.w,MotionB.xy,vec2(0.));
    setSwell(MotionB.z,MotionB.w);
    Pose p;
    bool posed=f.form<.5 && !f.proxy && !f.eyes && javaJointActive(g.part);
    if(f.form<.5){
        Grain jointCell=g;Motion gait=m;
        if(posed)javaPoseCell(jointCell,gait);
        p=humanPose(jointCell,gait,false,f.size);
    }else if(f.form<1.5)p=cubePose(g,m,false);else p=swarmPose(g,m);
    float coat=Detail.y,level=0.;
    if(!f.proxy){RibbonSection sec=RibbonSection(vec3(0.),vec3(0.,0.,1.));
        variantPose(p,f.form+1.,0.,coat,level,g,m,sec);swellPose(p,g,m,f.form+1.,0.,sec.origin);}
    float metalId=armorCode(g,Armor),fleck=.77+.44*g.seed.y;
    Look look;
    look.center=p.center;look.halfSize=p.halfSize;look.angles=p.angles;look.stretch=vec3(0.);
    look.color=metal(metalId,fallbackColor(g))*fleck;look.normal=vec3(0.,0.,-1.);
    look.surface=vec4(0.);look.tint=vec3(1.);look.skin=1.-step(.5,metalId);look.glow=0.;look.alpha=1.;
    look.flatLight=look.sheen=look.rim=0.;look.gone=false;look.owned=false;
    bool star=false;if(!f.proxy){float keep=1.;star=swellInk(look.color,keep,look.glow,g,f.time,coat);look.skin*=keep;}
    if(f.proxy)decoyFigure(look,g,f);else if(f.skill==5.)decoyBody(look,g,f);else camouflage(look,g,f);
    mat3 rot=orientation(look.angles);vec3 face_=f.face<=1.?vec3(0.,2.*f.face-1.,0.):f.face<=3.?vec3(0.,0.,2.*(f.face-2.)-1.):vec3(2.*(f.face-4.)-1.,0.,0.);
    vec3 n=rot*face_,offset=rot*(f.corner*look.halfSize),center=look.center*f.size;
    if(posed && !look.owned){
        mat3 jointRotation=mat3(javaJoint(g.part));
        offset=jointRotation*offset;
        n=jointRotation*n;
    }
    offset+=look.stretch*(dot(offset,look.stretch)>=0.?.5:-.5);
    vec3 vertex=center+offset*f.size;vec4 raw=vec4(-vertex.x,24.-vertex.y,vertex.z,1.);
    vec3 normal=normalize(mat3(WORLD)*vec3(-n.x,-n.y,n.z));
    float diffuse=(1.+normal.y)*.5*.55-.1*normal.x*normal.x+.1*normal.z*normal.z+.45;
    vec3 tileLight=BodyLight.x>=0.?vec3(BodyLight.x):texelFetch(Sampler2,ivec2(BodyLightUv),0).rgb;
    vec3 light=clamp(tileLight*mix(1.,diffuse,BodyLight.y),vec3(.22),vec3(1.4));
    light=mix(light,clamp(tileLight*.88,vec3(.22),vec3(1.)),clamp(look.flatLight,0.,1.));
    light=mix(light,vec3(1.),clamp(look.glow,0.,1.));
    gl_Position=WORLDVIEWPROJ*raw;vec3 seen=(WORLDVIEW*raw).xyz;
    float fog=smoothstep(BodyLight.z,max(BodyLight.z+.001,BodyLight.w),length(seen));
    vec3 color=look.color;float alpha=look.alpha,skin=look.skin;
    if(look.rim>0.){
        vec3 facing=normalize((WORLDVIEW*vec4(-look.normal.x,-look.normal.y,look.normal.z,0.)).xyz+vec3(.00001));
        float grazing=1.-abs(dot(facing,normalize(seen+vec3(.00001))));
        vec3 fringe=g.rest.x<0.?vec3(.15,.74,1.):mix(vec3(1.,.26,.78),vec3(1.,.55,.12),step(16.,g.rest.y));
        float k=smoothstep(.35,.95,grazing)*look.rim;color=mix(color,fringe,k);light=mix(light,vec3(1.),k);
    }
    if(f.eyes){
        gl_Position=disguiseEyes(look,g,m,f,f.skill==5.?f.data.w:0.);
        color=look.color;skin=look.skin;alpha=look.alpha;fog=0.;
        light=mix(clamp(tileLight,vec3(.34),vec3(1.1)),vec3(1.),clamp(look.glow,0.,1.));
    }else if(look.gone)gl_Position=vec4(3.,3.,1.,1.);
    else if(star&&!look.owned)gl_Position=stormStar(center,look.halfSize.x*f.size,f.face,f.corner,starPulse(f.time,g.seed),color,alpha);
    skin=clamp(skin,0.,1.);
    if(gEdgeStar){vec4 ink=edgeStarInk(coat,f.face,g.seed,f.time);color=ink.rgb;alpha*=ink.a;light=vec3(1.);skin=0.;}
    else if(coat>.5&&!f.proxy&&!(star&&!look.owned&&!f.eyes)&&(coat<6.5||moteSeed(g.id).x>.54)){
        float pigment=f.skill==7.?1.-field(f.state,1.,64.)/63.:1.;
        if(metalId>=1.)pigment*=.62;if(look.owned)pigment*=.5;float emissive;
        vec3 ink=variantInk(coat,f.form+1.,0.,level,g,m,p.center,emissive);
        color=mix(color,ink*mix(1.,fleck,.35),pigment);
        skin=mix(skin,-variantIdentity(f.form+1.,0.,coat)*skin,pigment);
        light=mix(light,max(light,vec3(1.06)),clamp(emissive*pigment,0.,1.));
    }
    grainColor=vec4(color,alpha);skinSample=vec4(javaSkinUV(g,f.face),skin,fleck);sceneLight=vec4(light,fog);
}
