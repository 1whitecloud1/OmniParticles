// `r` is the grain at rest, face towards +z, the player's left on +x. Shared by the virtual world's
// player and by the living body in the main world.
// How much of the awakening the hair may take.
#ifndef RITE_HEAD
#define RITE_HEAD .77
#endif
// How far the awakening has spread into this grain. The face and the middle of the shirt
// always keep the skin, the seam along the forearm keeps some cloth.
float spread(float part,vec3 r,float shell,vec4 h,vec2 state,float t){
    float a=abs(r.x),front=9.;
    if(part>1.5&&part<3.5){
        float arm=r.y-12.;
        front=min(.06+arm*.067+.054*r.z,.7+(12.-arm)*.064-.053*(a-6.));
        float seam=cos(2.*atan(r.z,a-6.)+arm*.77+.61*(h.y-.5));
        front+=.68*smoothstep(1.5,5.2,arm)*smoothstep(.29,.91,seam)+.12*(1.-shell);
    }else if(part>3.5){
        front=.53+r.y*.065+.091*(3.5-a)-.035*r.z;
    }else if(part<.5){
        if(!((r.z>1.&&r.y<30.)||r.z>2.8))front=.73+.066*(32.-r.y)+.066*r.z+.051*(3.5-a);
    }else if(!(a<1.8&&r.z>0.)){
        float shoulder=.37+.092*(3.5-a)+.141*abs(21.5-r.y+(a-3.5));
        front=min(shoulder,.52+.124*(3.5-a)+.069*(24.-r.y)+.045*r.z);
    }
    front+=(h.z-.5)*.26+(h.x-.5)*.087;
    float flick=.5+.5*sin(9.*t-9.*front+3.2*h.y);
    float k=smoothstep(-.19,.175,state.x-front)*state.y*(.75+.14*flick+.11*h.x);
    return k*(part<.5?RITE_HEAD:1.)*mix(.68,1.,shell);
}
