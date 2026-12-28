#version 150
// The ordinary numbered body, posed by the same 60 Hz performance as its public field.
in vec3 Position;
in vec2 UV0;
uniform mat4 View, Projection;
uniform sampler2D Sampler1;
uniform vec4 Score;   // route, row, previous row, transition
uniform vec4 Weights; // trunk, legs, presence, swing
uniform vec4 Gait;    // seconds, walk speed, stride, scale
uniform vec4 Look;    // pitch and yaw in radians, daylight, eyes
uniform vec4 Shape;   // body family, tile, element, ribbon end
uniform vec4 Trail;   // local velocity and ribbon anchors
uniform vec4 Eye, Light, Armor, Tint;
uniform float Claims[72];
out vec4 castAt, castEye, castNor, castCut, castMode;
out vec4 swatch, ink;
const vec2 UV_ANIM=vec2(0.);
#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_grain.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_pose.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_shell_body.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_base_phase.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_recipe.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_variant_body.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_color.glsl>
#moj_import <omniparticles:morph_body/java_arm_atlas.glsl>
#moj_import <omniparticles:morph_body/java_arm_skin.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_claim_mask.glsl>
#moj_import <omniparticles:awakening/cast.glsl>
#moj_import <omniparticles:awakening/cast_ion.glsl>
void main() {
    Grain g;
    vec3 corner;
    float face;
    decodeParticleVertex(UV0,g.id,face,corner);
    if (claimedGrain(g.id,Claims[int(g.id)/24])) {gl_Position=vec4(3.,3.,2.,1.);return;}
    corner+=Position;
    bodyCell(g.id,g.rest,g.halfSize,g.part,g.localId);
    g.seed=grainSeed(g.id);
    awake=Cast(Score.y,Score.x,Score.z,Score.w,Weights.x,Weights.y,Weights.z,Look.z,0.,Weights.w,Look.xy);
    float human=Shape.x==1.?1.:0.,size=Gait.w,coat=Shape.z;
    Motion m=Motion(Gait.x,Gait.y,Gait.z,0.,Shape.w,Trail.xy,Trail.zw);
    RibbonSection section;
    Grain shaped=g;
    if(human>.5)javaArmShape(shaped);
    Pose p=bodyPose(Shape.x,Shape.y,size,shaped,m,section);
    variantPose(p,Shape.x,Shape.y,coat,0.,g,m,section);
    vec3 normal=face<2.?vec3(0.,corner.y,0.):face<4.?vec3(0.,0.,corner.z):vec3(corner.x,0.,0.);
    vec3 n=orientation(p.angles)*normal,center=p.center*size,vertex=boxVertex(p,corner)*size;
    vec4 rotation=CAST_STILL;
    castCarry(g.part,g.rest.y,m,size,human,center,vertex,n,rotation);
    if(Look.w>.5)castOwnView(center,vertex,n);
    castGrow(g,m.clock,normal,corner,size,human,1.,center,vertex,n,rotation);
    vec3 view=(View*vec4(vertex*vec3(1.,1.,-1.)/16.,1.)).xyz;
    gl_Position=Projection*vec4(view,1.);
    if(Look.w>.5){
        // Cull whole grains rather than clipping individual corners into large triangles.
        vec3 eyeCell=(View*vec4(center*vec3(1.,1.,-1.)/16.,1.)).xyz;
        if(eyeCell.z>-.18 || (abs(eyeCell.x)<.1 && eyeCell.y>-.10))gl_Position=vec4(3.,3.,2.,1.);
    }
    float plate=armorCode(g,Armor),fleck=.77+.44*g.seed.y;
    vec3 base=metal(plate,fallbackColor(g))*fleck;
    float skin=1.-step(.5,plate),glow=0.;
    if(Shape.x==2. && Shape.y==6.){base=mix(vec3(.05,.3,.62),vec3(.45,.9,1.),g.seed.y);skin=0.;}
    else if(Shape.x==2. && shellTile(Shape.y) && g.part>.5){base=shellPlateInk(Shape.y)*(shellPlate(g.id)?fleck:.34);skin=0.;}
    if(coat>.5 && (coat<6.5 || moteSeed(g.id).x>.54)){
        vec3 pigment=variantInk(coat,Shape.x,Shape.y,0.,g,m,p.center,glow);
        base=mix(base,pigment,plate>.5?.62:1.);
        skin*=-variantIdentity(Shape.x,Shape.y,coat);
    }
    float shade=clamp(Light.x*(.76+.25*n.y+.08*n.z*n.z),.22,1.);
    float fog=smoothstep(Light.y,max(Light.y+.001,Light.z),length(view));
    swatch=vec4(javaSkinUV(g,face),skin,fleck*mix(shade,1.,clamp(glow,0.,1.)));
    ink=vec4(base*mix(shade,1.,clamp(glow,0.,1.)),fog);
}
