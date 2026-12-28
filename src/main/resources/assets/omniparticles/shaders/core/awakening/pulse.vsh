#version 150
// One tiny mesh per real ray or confirmed contact. No entities, trails or particle spawning.
in vec3 Position;
in vec2 UV0;
uniform mat4 View,Projection;
uniform vec4 Pulse; // route, seconds, 0 shot / 1 contact / 2 persistent mark, signed power
uniform vec4 Goal;  // ray relative to origin, visibility
out vec2 uv;
out vec3 energy;
#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
#moj_import <omniparticles:awakening/rite_math.glsl>
vec3 ink(float route,float seed){
    if(route==0.)return mix(vec3(1.,.17,.035),vec3(1.,.81,.54),seed);
    if(route==1.)return mix(vec3(.10,.53,1.),vec3(.56,1.,.97),seed);
    if(route==2.)return mix(vec3(.39,.22,1.),vec3(.78,.81,1.),seed);
    if(route==3.)return mix(vec3(1.,.54,.10),vec3(.41,.98,.90),step(.73,seed));
    if(route==4.)return mix(vec3(.08,1.,.61),vec3(1.,.53,.23),step(.78,seed));
    return .64+.36*cos(TAU*(vec3(.1,.45,.73)+seed));
}
void main(){
    gl_Position=vec4(3.,3.,2.,1.);
    float id,face;vec3 corner;decodeParticleVertex(UV0,id,face,corner);
    uv=(face<2.?corner.xz:face<4.?corner.xy:corner.zy)+Position.xy;
    float i=id*6.+face,route=Pulse.x,t=Pulse.y,hand=sign(Pulse.w),power=abs(Pulse.w);
    vec4 h=h14(i+32.*route+6.);
    vec3 p,along,delta=Goal.xyz;
    float size,light;
    if(Pulse.z>1.5){
        float phase=h.w*TAU+t*2.5;
        if(length(delta)<.01){
            // A metal pin, anchored until the server recalls or expires it.
            vec3 spoke=vec3(cos(phase),0.,sin(phase));
            p=spoke*(.09+.04*h.y)+vec3(0.,.32*(h.x-.5),0.);
            along=vec3(0.,.05+.05*h.y,0.);
            size=.012+.009*h.w;
        }else{
            // Ice left along each swept lane of the two-part dash.
            vec3 dir=normalize(delta),side=normalize(cross(dir,abs(dir.y)>.99?vec3(1.,0.,0.):vec3(0.,1.,0.)));
            p=delta*(i+h.y)/96.+side*.4*(h.x-.5)+vec3(0.,.08+.09*h.z,0.);
            along=dir*(.03+.09*h.z)+vec3(0.,.06*h.w,0.);
            size=.015+.02*h.x;
        }
        light=.5+.18*sin(phase);
    }else if(Pulse.z<.5){
        float span=length(delta);
        if(span<.01||t<0.||t>.26)return;
        vec3 d=delta/span,u=normalize(cross(d,abs(d.y)>.99?vec3(1.,0.,0.):vec3(0.,1.,0.))),v=cross(d,u);
        float head=sat(t*8.+.16),k=sat(head-.48*h.z),a=18.*k+PI*mod(i,2.)-t*20.;
        if(k*span<.5)return;
        vec3 radial=cos(a)*u+sin(a)*v;
        p=delta*k+radial*(.025+.06*h.x)*(1.-k);
        along=d*min(.22,.018*span);
        size=.009+.014*h.x;
        light=(1.-smoothstep(.09,.24,t))*(.32+.62*h.z);
        if(route==0.){
            p+=u*hand*(1.-k)*.34+v*(.28*(1.-k))+radial*(.11+.1*k)*power;
            size*=1.45;along*=1.4;
        }else if(route==1.||route==4.){
            float x=2.*fract(i/32.)-1.,lane=floor(i/32.)-1.;
            p+=u*(x*hand*.79)+v*(x*.44+.19*x*x+lane*(route==4.?.16:.045));
            along=(u*hand+v*(.44+.38*x))*.072;
            size*=1.35;
        }else if(route==2.){
            p+=vec3(0.,.62*k*k*t*5.,0.);along=vec3(0.,.09,0.);
        }else if(route==3.){
            p=delta*k+u*.08*sign(radial.x)+v*.08*sign(radial.y);along*=1.55;
        }
    }else{
        if(t<0.||t>.47)return;
        float a=TAU*i/48.,life=t/.47,burst=1.-exp(-8.*t);
        vec3 d=normalize(h.xyz-.5+.0001);
        if(i<48.){
            d=vec3(cos(a),.12*sin(a*2.),sin(a));
            if(route==2.||route==3.)d/=max(abs(d.x),abs(d.z));
            p=d*(.08+.81*burst)*power;
            if(route==2.)p.y+=.7*burst;
            along=vec3(-d.z,0.,d.x)*(.03+.045*burst)*power;
        }else{
            p=d*burst*(.35+h.w*.77)*power-vec3(0.,1.65*t*t,0.);
            along=d*(.045+.14*h.w)*(1.-life)*power;
            if(route==4.){p.y+=life*.48;along*=.26;}
        }
        light=(1.-smoothstep(.06,.47,t))*1.55;
        size=.013+.018*h.x;
    }
    vec3 pos=(View*vec4(p,1.)).xyz;
    if(pos.z>-.22)return;
    vec2 slope=(mat3(View)*along).xy;
    vec2 dir=length(slope)<.0001?vec2(1.,0.):normalize(slope);
    pos.xy+=dir*(length(slope)+size)*uv.x+vec2(-dir.y,dir.x)*uv.y*size;
    gl_Position=Projection*vec4(pos,1.);
    energy=ink(route,h.y)*light*Goal.w*smoothstep(.22,.83,-pos.z);
}
