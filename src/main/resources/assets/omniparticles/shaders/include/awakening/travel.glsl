// What is left of a leap at one row of the score, 1 to 0. The game has moved the player at once,
// client/awakening_body.py shows the body on its way by the same curves.
float leapLeft(float row){
#ifdef VM_BIO
    return actionId()==2.?1.-ease(.02,.62,(row-510.)/60.):0.;
#elif defined(VM_ECHO)
    return actionId()==2.?1.-ease(.095,.20,(row-510.)/60.):0.;
#elif defined(VM_MOTION)
    float u=ramp(.08,.33,(row-426.)/60.);
    if(actionId()==2.)return .5+.5*cos(PI*ramp(.25,.60,(row-510.)/60.));
    return actionId()==1.?(u<1.?exp2(-10.*u):0.):0.;
#else
    return 0.;
#endif
}
vec3 travel(float row){
#ifdef VM_ECHO
    // The player is set down at the goal when the picture stands still, their own eye with them.
    if(actionId()==3.&&vmBatch<2.){
        float t=(row-624.)/60.;
        if(ownEyes())return mark3;
        return mix(goal*ease(.58,.89,t),mark3,ease(.9,1.15,t));
    }
#endif
#ifdef VM_MOTION
    // Over the head of the prey.
    if(actionId()==2.){float l=leapLeft(row);return leap*l+vec3(0.,4.*l*(1.-l)*min(1.,length(leap)),0.);}
#endif
    return leap*leapLeft(row);
}
// Place of a hand. Arms turn with the body, which may face a little away from the effect; in the
// player's own view they hang from the eye, as in voxel_morph_cast_ion.h.
vec3 handAt(float side,float back){
    float row=max(336.,vmRow-back),k=side<.5?12.:14.;
    vec3 v=scoreRead(row,k,32.);
    if(turnover<1.)v=mix(scoreRead(pastRow,k,32.),v,turnover);
    vec2 look=Info.xy;
    if(ownEyes()){
        vec3 root=scoreRead(row,60.,32.);
        if(turnover<1.)root=mix(scoreRead(pastRow,60.,32.),root,turnover);
        v-=root-vec3(0.,.703125+.10125-1.62,0.);
        v.yz=turn(v.yz,.72*look.x);
        v+=vec3(0.,1.62+1.45/16.,2./16.);
    }else v*=1.0666667;
    v.xz=turn(v.xz,look.y);
    return v+travel(row);
}
// A quad that lies on the ground. The sprite coordinates run from -1 to 1 across it.
void groundQuad(vec3 p,vec2 half2,float angle,vec2 dg){
    vec2 d=turn(dg*half2,angle);
    gl_Position=clipOf(p+vec3(d.x,0.,d.y));
}
vec3 unit3(float a){return a<.5?vec3(1.,0.,0.):a<1.5?vec3(0.,1.,0.):vec3(0.,0.,1.);}
// The twelve edges of a cube of half size one.
void edgeOf(float e,out vec3 a,out vec3 b){
    float x=floor(e*.25);
    vec2 s=vec2(mod(e,2.),mod(floor(e*.5),2.))*2.-1.;
    vec3 c=unit3(mod(x+1.,3.))*s.x+unit3(mod(x+2.,3.))*s.y;
    a=c-unit3(x);
    b=c+unit3(x);
}
// One step of a clockwork per unit: most of the turn at once, a small recoil, then rest.
float tock(float x){return floor(x)+outBack(ramp(0.,.62,fract(x)));}
