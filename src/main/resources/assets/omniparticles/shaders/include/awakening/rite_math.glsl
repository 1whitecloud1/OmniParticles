// Shared by the vertex and fragment programs of the last three awakenings.
// GLSL ES 1.00 subset: no integer arithmetic, no bit operations, constant loops.
#define PI 3.14159265
#define TAU 6.2831853
const vec3 ARENA_SUN=vec3(-.352,.722,-.596);
float sat(float x){return clamp(x,0.,1.);}
float ramp(float a,float b,float x){return clamp((x-a)/(b-a),0.,1.);}
float ease(float a,float b,float x){float u=ramp(a,b,x);return u*u*(3.-2.*u);}
float inCubic(float u){return u*u*u;}
float outCubic(float u){u=1.-u;return 1.-u*u*u;}
float outQuint(float u){u=1.-u;return 1.-u*u*u*u*u;}
// Mechanical arrival: overshoots by about a tenth and settles.
float outBack(float u){u-=1.;return 1.+u*u*(2.9*u+1.9);}
float bump(float a,float b,float x){return sin(PI*ramp(a,b,x));}
float h11(float p){p=fract(p*.1031);p*=p+33.33;p*=p+p;return fract(p);}
float h21(vec2 p){vec3 q=fract(vec3(p.xyx)*.1031);q+=dot(q,q.yzx+33.33);return fract((q.x+q.y)*q.z);}
vec3 h13(float p){vec3 q=fract(vec3(p)*vec3(.1031,.1030,.0973));q+=dot(q,q.yzx+33.33);return fract((q.xxy+q.yzz)*q.zyx);}
vec4 h14(float p){vec4 q=fract(vec4(p)*vec4(.1031,.1030,.0973,.1099));q+=dot(q,q.wzxy+33.33);return fract((q.xxyz+q.yzzw)*q.zywx);}
float luma(vec3 c){return dot(c,vec3(.2126,.7152,.0722));}
vec2 turn(vec2 p,float a){float c=cos(a),s=sin(a);return vec2(c*p.x-s*p.y,s*p.x+c*p.y);}
vec3 qrot(vec4 q,vec3 v){return v+2.*cross(q.xyz,cross(q.xyz,v)+q.w*v);}
vec4 qinv(vec4 q){return vec4(-q.xyz,q.w);}
vec4 qmul(vec4 a,vec4 b){return vec4(a.w*b.xyz+b.w*a.xyz+cross(a.xyz,b.xyz),a.w*b.w-dot(a.xyz,b.xyz));}
vec4 qaxis(vec3 v,float a){return vec4(v*sin(a*.5),cos(a*.5));}
// Shortest turn that brings +y onto a unit vector.
vec4 qup(vec3 d){
    if(d.y<-.9999)return vec4(1.,0.,0.,0.);
    return normalize(vec4(d.z,0.,-d.x,1.+d.y));
}
float vnoise(vec2 p){
    vec2 n=floor(p),f=fract(p);
    f=f*f*(3.-2.*f);
    return mix(mix(h21(n),h21(n+vec2(1.,0.)),f.x),mix(h21(n+vec2(0.,1.)),h21(n+vec2(1.)),f.x),f.y);
}
float fbm(vec2 p){return .58*vnoise(p)+.28*vnoise(p*2.13+7.3)+.14*vnoise(p*4.37-4.2);}
