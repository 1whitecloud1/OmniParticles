// The performance: one texture row per 60 Hz frame. tools/awakening_offline/score.py packs it.
uniform sampler2D Sampler0;
vec3 scoreRead(float row,float k,float span){
    vec3 hi=textureLod(Sampler0,(vec2(k,row)+.5)/vec2(72.,1024.),0.).rgb;
    vec3 lo=textureLod(Sampler0,(vec2(k+1.,row)+.5)/vec2(72.,1024.),0.).rgb;
    return ((256.*hi+lo)/257.-.5)*span;
}
#ifdef VM_ARENA
// In the main world the body is the player's own, drawn by the ordinary body shaders: sixteenths of
// a block to the pixel, where the solver works a sixteenth smaller. Every place that hangs on the
// body grows by as much, leaves the last pose as gently as the body does, and goes along with a leap.
const float BODY_PIXEL=.0625;
float pastRow,turnover,sunk;
vec3 travel(float row);
vec3 score3(float row,float k,float span){
    vec3 v=scoreRead(row,k,span);
    if(turnover<1.)v=mix(scoreRead(pastRow,k,span),v,turnover);
    if(k==12.||k==14.||(k>=20.&&k<=60.&&mod(k,4.)==0.))v=v*1.0666667+travel(row)-vec3(0.,sunk,0.);
    return v;
}
#else
const float BODY_PIXEL=.05859375;
vec3 score3(float row,float k,float span){return scoreRead(row,k,span);}
#endif
void joint(float row,float j,out vec3 p,out vec4 q){
    float k=20.+4.*j;
    p=score3(row,k,32.);
    vec3 v=score3(row,k+2.,2.);
    q=normalize(vec4(v,sqrt(max(0.,1.-dot(v,v)))));
}
// Which bone carries a rest-pose grain, and the grain's place on it. `rest` is in model
// pixels with the face towards +z.
void bone(float part,vec3 rest,out float j,out vec3 d){
    vec3 o;
    if(part<.5){j=9.;o=vec3(0.,24.,0.);}
    else if(part<1.5){j=4.;o=vec3(0.,12.,0.);}
    else if(part<3.5){
        float left=part<2.5?1.:0.,low=rest.y<18.?1.:0.;
        j=5.+2.*left+low;
        o=vec3(left>.5?6.:-6.,low>.5?18.:22.6,0.);
    }else{
        float left=part<4.5?1.:0.,low=rest.y<6.?1.:0.;
        j=2.*left+low;
        o=vec3(left>.5?2.:-2.,low>.5?6.:12.,0.);
    }
    d=(rest-o)*BODY_PIXEL;
}
