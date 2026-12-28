// Last pass of the caster's own view for the last three awakenings. Same inputs and the same
// packed constants as the shipped composite; bloom levels 1..5 are the shipped ones.
// The world outside the effect keeps the exact colour the game gave it.
#moj_import <omniparticles:awakening/rite_hdr.glsl>
#moj_import <omniparticles:awakening/rite_math.glsl>
#moj_import <omniparticles:awakening/rite_nacre.glsl>
#moj_import <omniparticles:awakening/stage_tap.glsl>
#moj_import <omniparticles:awakening/stage_edge.glsl>
#ifdef VM_IDLE
#moj_import <omniparticles:awakening/idle_glow.glsl>
#endif
vec2 res;
vec3 rgb24(float code){return mod(floor(code/vec3(1.,256.,65536.)),256.)/255.;}
vec3 film(vec3 x){return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.);}
#ifndef VM_IDLE
float farAt(vec2 at){return min(1.,linearDepth(lookAt(Sampler2,at).r)/120.);}
#endif
// Share of this pixel that belongs to the effect.
float ours(vec4 v){float code=v.a*255.;return 1.-smoothstep(100.,220.,code);}
// Display light of a pixel that holds one encoding only.
vec3 decoded(vec4 v,vec3 bloom,float exposure){
    float code=v.a*255.;
    if(code<25.5)return riteLoad(v.rgb)+film(bloom);
    if(code<140.)return film((riteLoad(v.rgb)+bloom)*exposure);
    vec3 x=pow(v.rgb,vec3(2.2))*exposure;
    return x+film(bloom)*(1.-x);
}
// Display light of another place that is averaged or compared with others: an edge there counts
// with the share of ours over a mean sky, without looking for its two sides. The bloom, which is too
// soft to change along a short trail, comes with the pixel; veil is what it adds to the game's picture.
vec3 glance(vec2 at,float exposure,vec3 bloom,vec3 veil){
    vec4 v=lookAt(Sampler1,(floor(at*res)+.5)/res);
    if(v.a>.98){
        vec3 x=roughLight(v.rgb)*exposure;
        return x+veil*(1.-x);
    }
    float code=v.a*255.,own=min(1.,(255.-code)/223.);
    vec3 light=riteLoad((v.rgb-.6*(1.-own))/own);
    return own*(code<25.5?light+veil:film((light+bloom)*exposure))+(1.-own)*.325;
}
vec3 shown(vec2 at,float exposure,vec3 bloom){
    // Always read whole texels: a filtered alpha code means nothing.
    vec2 px=1./res;
    at=(floor(at*res)+.5)*px;
    vec4 v=lookAt(Sampler1,at);
    float code=v.a*255.;
    if(code<35.||code>250.)return decoded(v,bloom,exposure);
    // An edge: its share is known, its two colours come from the clean neighbours.
    vec4 a,b;
    edgeSides(at,px,v,a,b);
    return mix(decoded(a,bloom,exposure),decoded(b,bloom,exposure),sat((v.a-a.a)/max(.01,b.a-a.a)));
}
#ifndef VM_IDLE
#moj_import <omniparticles:awakening/rite_impact.glsl>
#endif
void main(){
    res=sizeOf(Sampler1);
    vec3 grade=rgb24(Score.w);
#ifdef VM_IDLE
    const vec3 lens=vec3(0.),impulse=vec3(0.);
#else
    vec3 lens=rgb24(Score.z),impulse=rgb24(Strike.y);
#endif
    if(min(uv.y,1.-uv.y)<lens.z*.115){fragColor=vec4(0.,0.,0.,Opacity);return;}
    float exposure=mod(Strike.x,4096.)/2047.5,gain=grade.x*2.,aspect=res.x/res.y;
    vec2 centre=vec2(mod(Strike.z,4096.),floor(Strike.z/4096.))/4095.,st=uv;
    // Shock wave: a thin lens that runs outward from the strike.
    vec3 burst=rgb24(Lighting.y),ring=vec3(0.);
#ifndef VM_IDLE
    if(Lighting.y>0.){
        vec2 p=(st-burst.xy)*vec2(aspect,1.);
        float r=Score.x<4.5?max(abs(p.x),abs(p.y)):length(p),t=burst.z,x=r-.08-1.3*(1.-pow(1.-t,1.7));
        float wave=exp(-x*x*260.)*(1.-t)*(1.-t);
        st-=p/max(length(p),.0001)/vec2(aspect,1.)*wave*x*.30;
        ring=rgb24(Lighting.z)*wave;
    }
    vec3 bloom=readGlow(lookAt(Sampler0,st).rgb)*gain;
#else
    vec3 bloom=idleGlow(st)*gain;
#endif
    vec3 c=vec3(0.);
    vec2 shift=(st-.5)*lens.x*.0255;
    // A full two-ink contact replaces the regular lens entirely.
    if(impulse.x<1.){
        vec3 veil=film(bloom);
        c=shown(st,exposure,bloom);
        if(lens.x>0.){
            // The channels are compared with each other: an estimate would leave a purple cast.
            c.r=shown(st+shift,exposure,bloom).r;
            c.b=shown(st-shift,exposure,bloom).b;
        }
        if(lens.y>0.){
            // Radial smear towards the strike.
            for(int i=1;i<8;i++)c+=glance(st+(centre-st)*lens.y*.24*float(i)/7.,exposure,bloom,veil);
            c/=8.;
        }
        // The wave brightens what it passes over; an empty sky stays empty.
        c+=c*ring*1.2+rgb24(Lighting.x)*.2;
    }
#ifndef VM_IDLE
    if(impulse.x>0.)c=mix(c,impactPrint(st,centre,impulse.y,Score.x,exposure,bloom),impulse.x);
#endif
    c*=1.-grade.y*smoothstep(.25,.85,length((uv-.5)*vec2(1.,.82)));
    c=pow(max(c,vec3(0.)),vec3(1./2.2));
    c+=(h21(gl_FragCoord.xy+fract(Score.y*.317)*97.)-.5)*(.004+grade.z*.02);
    fragColor=vec4(c,Opacity);
}
