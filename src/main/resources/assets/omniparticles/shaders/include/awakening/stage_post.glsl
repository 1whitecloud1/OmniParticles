#moj_import <omniparticles:awakening/stage_hdr.glsl>
#moj_import <omniparticles:awakening/stage_time.glsl>
float exposure;
vec3 uInk,uPaper,uAcc;
float uImpStyle,uImpPhase,uImpR;
vec2 uRes,uImpC;
float h11(float p){p=fract(p*0.1031);p*=p+33.33;p*=p+p;return fract(p);}
#moj_import <omniparticles:awakening/stage_ink.glsl>
#moj_import <omniparticles:awakening/stage_burst.glsl>
float h21(vec2 p){vec3 q=fract(vec3(p.xyx)*0.1031);q+=dot(q,q.yzx+33.33);return fract((q.x+q.y)*q.z);}
float luma(vec3 c){return dot(c,vec3(0.2126,0.7152,0.0722));}

// In front of the branch: the engine expands a header only once per program.
#moj_import <omniparticles:awakening/stage_tap.glsl>
#ifdef VM_IDLE
#moj_import <omniparticles:awakening/idle_glow.glsl>
#endif
#ifdef VM_FIELD
// The main world in one pass: no picture of its own between the light and this composite.
#moj_import <omniparticles:awakening/stage_field.glsl>
#endif
vec4 scene(vec2 at){
#ifdef VM_DIRECT
    return lookAt(Sampler0,at);
#else
    return lookAt(Sampler1,at);
#endif
}
vec3 film(vec3 c){
    vec3 x=c*exposure;
    return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.);
}
// tm: the pixel itself. peek: another place of the picture.
#ifdef VM_FIELD
// Whole pixels only: a filtered alpha code means nothing.
vec3 tm(vec2 at){return film(litScene((floor(at*uRes)+.5)/uRes));}
vec3 peek(vec2 at){return film(litGlance((floor(at*uRes)+.5)/uRes));}
#else
#ifdef VM_DIRECT
vec3 tm(vec2 at){return film(stageLinear(scene(at)));}
#else
vec3 tm(vec2 at){return film(4.*readLight(lookAt(Sampler0,at).rgb));}
#endif
#define peek tm
#endif
// Bedrock supplies perspective depth. The reference stores linear z / 120.
float dep(vec2 at){
    float z=lookAt(Sampler2,at).r;
    return min(1.,linearDepth(z)/120.);
}
vec2 vor(vec2 p){vec2 n=floor(p),f=fract(p);float d1=8.0,d2=8.0;for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){vec2 g=vec2(i,j);vec2 r=g+vec2(h21(n+g),h21(n+g+19.1))-f;float d=dot(r,r);if(d<d1){d2=d1;d1=d;}else if(d<d2)d2=d;}return vec2(sqrt(d1),sqrt(d2));}
vec3 impactFrame(vec2 uv,vec3 c,float edge){
  float asp=uRes.x/uRes.y;
  float l=luma(c);float d0=dep(uv);
  vec2 d=(uv-uImpC)*vec2(asp,1.0);float r=length(d);float ang=atan(d.y,d.x);
  float sky=step(0.995,d0);
  float flick=step(uImpPhase,0.3);
  vec3 col;
  if(uImpStyle<0.5){ /* 武装 · 湮灭底片 */
    float fig=max((1.0-sky)*smoothstep(0.62,0.85,l),edge*(1.0-sky*0.7));
    col=mix(uInk,uPaper,fig);
    float lines=step(0.86,h11(floor(ang*57.3*0.9)+floor(uImpPhase*3.0)*7.0))*smoothstep(uImpR*2.2,uImpR*6.0,r)*smoothstep(1.3,0.35,r);
    col=mix(col,uPaper,lines*0.85);
    float disc=1.0-smoothstep(uImpR*0.96,uImpR,r);float ring=smoothstep(uImpR*0.9,uImpR,r)*(1.0-smoothstep(uImpR*1.05,uImpR*1.3,r));
    col=mix(col,uInk,disc);col=mix(col,uAcc,ring);
    col=mix(col,vec3(1.0)-col+uAcc*0.0,flick*0.92);
  } else if(uImpStyle<1.5){ /* 极变 · 冰裂负片 */
    float fig=max((1.0-sky)*smoothstep(0.5,0.78,l),edge*(1.0-sky*0.6));
    col=mix(uInk,uPaper,fig*0.92);
    vec2 v=vor(vec2(ang*3.2,log(r+0.02)*5.0));
    float crack=1.0-smoothstep(0.0,0.05,v.y-v.x);crack*=smoothstep(uImpR*1.2,uImpR*3.0,r)*(1.0-fig*0.75);
    col=mix(col,uAcc,crack*0.9);
    float core=1.0-smoothstep(uImpR*0.45,uImpR*0.8,r);float halo=smoothstep(uImpR*0.75,uImpR*0.85,r)*(1.0-smoothstep(uImpR*0.9,uImpR*1.15,r));
    col=mix(col,uPaper,core);col=mix(col,uAcc,halo*0.9);
    col=mix(col,vec3(1.0)-col,flick*0.85);
  } else if(uImpStyle<2.5){ /* 法则 · 二维平面 */
    float q=l<0.16?0.0:(l<0.42?0.5:1.0);q*=1.0-sky;q=max(q,edge>0.45?1.0:0.0);
    col=q<0.25?uInk:(q<0.75?uAcc*0.55:uPaper);
    vec2 g=abs(fract((uv-uImpC)*vec2(asp,1.0)*14.0)-0.5);float grid=1.0-smoothstep(0.46,0.5,max(g.x,g.y));
    col=mix(col,uAcc,(1.0-grid)*(q<0.25?0.5:0.15));
    float band=abs(uv.y-uImpC.y);col=mix(col,uAcc,(1.0-smoothstep(0.004,0.05,band))*0.3);col=mix(col,uPaper,1.0-smoothstep(0.0,0.004,band));
    col=mix(col,uPaper-col+uInk,flick*0.7);
  } else col=c;
  return col;
}
// Each packed value uses 24 integral bits, representable by highp float.
vec3 rgb24(float code){
    return mod(floor(code/vec3(1.,256.,65536.)),256.)/255.;
}
void main(){
#ifdef VM_DIRECT
    uRes=sizeOf(Sampler0);
#else
    uRes=sizeOf(Sampler1);
#endif
    float route=Score.x;
    float row=Score.y;
#ifdef VM_IDLE
    const vec3 lens=vec3(0.);
#else
    vec3 lens=rgb24(Score.z);
#endif
    if(min(uv.y,1.-uv.y)<lens.z*.115){fragColor=vec4(0.,0.,0.,Opacity);return;}
    float uCA=lens.x*.0255;
    vec3 uStreak=vec3(lens.y*(255./8192.),0.,0.);
    vec3 grade=rgb24(Score.w);
    vec3 flash=rgb24(Lighting.x)*(255./1280.);
#ifdef VM_IDLE
    const vec4 uBurst=vec4(0.);
#else
    vec4 uBurst=vec4(rgb24(Lighting.y),Lighting.y>0.?.74:0.);
#endif
    vec3 uRim=rgb24(Lighting.z);
#ifdef VM_DIRECT
    // Without the light pass, which otherwise tints the game's own picture.
    vec3 tint=scene(uv).a<.998||Lighting.w==0.?vec3(1.):rgb24(Lighting.w);
#else
    const vec3 tint=vec3(1.);
#endif
    exposure=mod(Strike.x,4096.)/4095.;
    uImpStyle=mod(floor(Strike.x/4096.),16.);
#ifdef VM_IDLE
    const vec3 impulse=vec3(0.);
#else
    vec3 impulse=rgb24(Strike.y);
#endif
    uImpPhase=impulse.y;
    uImpR=impulse.z*.125;
    float center=Strike.z;
    uImpC=vec2(mod(center,4096.),floor(center/4096.))/4095.;
    vec2 st=uv;
    vec3 shock=burstLight(st,uBurst,uRim,uRes.x/uRes.y);
    vec2 shift=(st-.5)*uCA;
#ifdef VM_FIELD
    openField();
#endif
#ifdef VM_FIELD
    vec2 snapped=(floor(st*uRes)+.5)/uRes;
    vec4 raw=scene(snapped);
    vec3 c=film(sceneLight(raw,snapped)+fieldBloom);
#else
    vec3 c=tm(st);
#endif
    if(uCA>0.){
        // The channels are compared with each other: an estimate would leave a cast of colour.
        c.r=tm(st+shift).r;
        c.b=tm(st-shift).b;
    }
    if(uStreak.x>0.){
        // sc.virt is false in the arena. Keep all ten taps even for short trails.
        vec2 sd=dot(uStreak.yz,uStreak.yz)<1e-6?(0.5-st)*2.0:uStreak.yz;
        for(int i=1;i<10;i++)c+=peek(st+sd*uStreak.x*float(i)/9.);
        c*=.1;
    }
    float z=dep(st);
#if !defined(VM_FIELD) || defined(VM_IDLE)
#ifdef VM_IDLE
    // Recorded idle uses the neutral tint word. Preserve its depth rim.
    if(Lighting.w==16777215.&&z<.001){
#else
    if(z<.001){
#endif
        vec2 r=vec2(max(1.,.0025*uRes.y))/uRes;
        float band=smoothstep(.0014,.006,max(dep(st+r),dep(st+vec2(-r.x,r.y)))-z);
        float silk=smoothstep(.002,.009,dep(st+vec2(-r.x,r.y)*2.)-z);
        c+=uRim*(.42*band+.12*silk)*(1.-.63*smoothstep(.043,.074,z));
    }
#endif
    c=c*tint+shock+flash;
    c=mix(vec3(luma(c)),c,1.07);
    if(impulse.x>0.){
        vec2 e=1.5/uRes,t=1./uRes;
        vec2 slope=vec2(luma(peek(st+vec2(t.x,0.))-peek(st-vec2(t.x,0.))),luma(peek(st+vec2(0.,t.y))-peek(st-vec2(0.,t.y))));
        float edge=clamp(length(slope)*3.+length(vec2(dep(st+vec2(e.x,0.))-dep(st-vec2(e.x,0.)),dep(st+vec2(0.,e.y))-dep(st-vec2(0.,e.y))))*40.,0.,1.);
        if(uImpStyle>5.5){
            vec3 ink=contactInk(st,uImpC,4.*uImpPhase,c,route,uRes.x/uRes.y,edge,step(.995,z));
            c=mix(c,ink,impulse.x);
        }else{
            uInk=route==1.?vec3(6.,5.,5.):route==2.?vec3(6.,18.,35.):vec3(11.,10.,31.);
            uPaper=route==1.?vec3(238.,231.,220.):route==2.?vec3(233.,246.,250.):vec3(220.,216.,255.);
            uAcc=route==1.?vec3(255.,74.,42.):route==2.?vec3(54.,207.,255.):vec3(107.,102.,224.);
            uAcc=pow(uAcc/255.,vec3(2.2));
            uPaper=pow(uPaper/255.,vec3(2.2));
            uInk=pow(uInk/255.,vec3(2.2));
            c=mix(c,impactFrame(st,c,edge),impulse.x);
        }
    }
    c*=1.-grade.y*smoothstep(.25,.85,length((uv-.5)*vec2(1.,.82)));
    c+=(h21(gl_FragCoord.xy+fract(arenaSeconds(route,row)*7.31)*100.)-.5)*grade.z*.02;
#ifdef VM_FIELD
    vec4 body=uBurst.w>0.?scene(st):raw;
#else
    vec4 body=scene(st);
#endif
    float cover=skinWeight(body.a);
    if(cover>0.)c=mix(c,stageLinear(body),cover);
    fragColor=vec4(pow(max(c,vec3(0.)),vec3(1./2.2)),Opacity);
}
