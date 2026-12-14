// The human branch of Bedrock voxel_morph_wing_motion.h::flyingBody.
// Inputs are decoded from the same source-width wing words as the external rig.
void flyingPilot(inout Pose look, Grain g, float time, float scale, vec4 pose) {
    float air=pose.x, drive=pose.y;
    float lean=-air*clamp(.18+.86*drive+.46*pose.z,.06,1.37);
    float bank=pose.w*.51*air;
    vec3 center=look.center/scale;
    if (g.part<.5) {
        // Keep the neck's sightline above the lowered shoulders.
        center.yz=turn(-.78*lean)*(center.yz-vec2(24.,0.))+vec2(24.,0.);
        look.angles.x-=.78*lean;
    } else if (g.part>1.5) {
        float side=g.rest.x>0.?1.:-1.;
        bool arm=g.part<3.5;
        vec3 pivot=arm?vec3(side*6.,23.,0.):vec3(side*2.,12.,0.);
        float open=side*air*(arm?.77-.41*drive:.09);
        float trail=air*(arm?-.45:-.15+side*.12+.07*sin(time*4.+side));
        vec3 limb=center-pivot;
        limb.xy=turn(open)*limb.xy;
        limb.yz=turn(trail)*limb.yz;
        center=pivot+limb;
        look.angles.x+=trail;
        look.angles.z+=open;
    }
    center.y-=16.;
    center.yz=turn(lean)*center.yz;
    center.xy=turn(bank)*center.xy;
    center.y+=16.;
    look.center=center*scale;
    look.angles.x+=lean;
    look.angles.z+=bank;
}
