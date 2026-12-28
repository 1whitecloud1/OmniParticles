// 全息离散: prisms, still water and the zone plate of a point: the hologram of a sun.
float echoNow(){
#ifdef VM_ARENA
    return vmMeta.y;
#else
    return echoDay(vmMeta.x);
#endif
}
// Share of light a calm surface returns at this steepness.
float mirrorShare(float up){return mix(.20,.92,pow(1.-sat(up),4.4));}
#ifdef VM_SOLID
vec3 riteSurface(){
    vec3 V=normalize(vView.xyz),n=normalize(vNor.xyz),t=normalize(vTan),X,Y,Z,own;
    float k=floor(vNor.w+.5),day=echoNow();
    if(k<.5){own=vec3(1.,0.,0.);X=n*(vLocal.x<0.?-1.:1.);Y=t;Z=cross(X,Y);}
    else if(k<1.5){own=vec3(0.,1.,0.);Y=n*(vLocal.y<0.?-1.:1.);X=t;Z=cross(X,Y);}
    else{own=vec3(0.,0.,1.);Z=n*(vLocal.z<0.?-1.:1.);X=t;Y=cross(Z,X);}
    vec3 h=vHalf.xyz,o=vLocal.xyz*h,far=(1.-abs(vLocal.xyz))*h+own*9.;
    float thin=min(h.x+own.x*9.,min(h.y+own.y*9.,h.z+own.z*9.)),px=length(vView.xyz)*vPos.w;
    float e=min(far.x,min(far.y,far.z)),w=max(px*1.3,thin*.16),bevel=(1.-smoothstep(w*.35,w,e))*sat(1.6-px/thin);
    vec3 side=far.x<=e?X*sign(o.x):far.y<=e?Y*sign(o.y):Z*sign(o.z),n1=normalize(n+side*bevel*.8);
    float facing=sat(dot(n1,V)),F=.045+.955*pow(1.-facing,5.);
    vec3 film=nacre(facing*.75+vHalf.w+vLocal.w*.05+vmMeta.x*.10);
    vec3 c=prism(-V,n,X,Y,Z,o,h,day)*mix(vec3(1.),film*1.18,vTint.x);
    vec3 r=echoAir(reflect(-V,n1),day);
    c=c*(1.-F)+r*F+(r+.05*day)*bevel*film*.85;
    c+=film*vView.w*(.30+.9*bevel)*(.35+.65*day);
    return c;
}
#endif
vec3 riteEdge(vec3 n,vec3 V,vec3 p){
    float r=pow(1.-max(0.,dot(n,V)),2.1);
    return mix(ECHO_PEARL,ECHO_GOLD,.4)*r*(.10+1.15*max(0.,n.z*.72+n.y*.30))*echoNow();
}
#ifdef VM_BODY
// Against the low sun the player starts as a figure of shade and turns into the light.
#define RITE_KEY echoKey()
float echoKey(){
#ifdef VM_ARENA
    return 1.;
#else
    return mix(.30,1.,ease(.62,1.30,vmMeta.x))*mix(1.,.62,ease(2.8,3.2,vmMeta.x));
#endif
}
vec3 riteIon(vec3 skin,vec3 n,vec3 V,float ion,float bevel,float seed,float heat,float surface,vec3 lit){
    float day=echoNow(),facing=sat(dot(n,V));
    vec3 film=nacre(facing*.8+seed*.22+vPos.y*.26+vmMeta.x*.12);
    vec3 r=echoAir(reflect(-V,n),day),through=echoAir(refract(-V,n,.72),day);
    float key=max(0.,dot(n,normalize(vec3(-.36,.62,-.70)))*.7+.3);
    vec3 c=film*(through*.75+vec3(.11,.105,.10)*(.6+day)+key*.30*(.3+.7*day)+lit*.65)+r*(.10+.9*pow(1.-facing,4.));
    c+=film*bevel*(.18+.55*heat);
    return mix(c*.32,c,surface);
}
#endif
#if defined(VM_SOLID)||defined(VM_BODY)
// Seen in the water, everything loses a little light to the depth.
vec3 echoMirror(vec3 c){
    if(vmFlip<.5)return c;
    float s=mirrorShare(vmDrop);
    return c*s+ECHO_SLATE*(1.-s)*echoNow();
}
#endif
#ifdef VM_SKY
vec3 skyDetail(vec3 d,float day){
    vec3 c=echoAir(vec3(d.x,abs(d.y),d.z),day);
    // Zone plate: rings of equal area, the interference pattern of a single point of light.
    float z=(1.-dot(vec3(d.x,abs(d.y),d.z),ECHO_SUN))/.0232,disc=1.-smoothstep(.96,1.02,z);
    float ring=.5+.5*cos(TAU*(z*6.5-vmMeta.x*.8));
    c*=1.-.24*disc*ring*smoothstep(.03,.5,z);
    c+=nacre(z*.46+.10)*ring*ring*exp(-(z-1.)*.36)*(1.-disc)*.060*day;
    float az=atan(d.x,d.z),streak=fbm(vec2(az*2.4+vmMeta.x*.012,abs(d.y)*24.));
    streak=smoothstep(.47,.78,streak)*exp(-abs(d.y)*3.6)*smoothstep(0.,.035,abs(d.y));
    c+=mix(vec3(.055,.055,.070),vec3(.36,.22,.16),pow(.5+.5*d.z,4.))*streak*.55*day*(1.-.7*disc);
    return c;
}
// A ring of waves on the surface. Returns the slope.
vec2 rippleAt(vec2 p,vec2 at,float age,float speed,float width,float count){
    if(age<=0.)return vec2(0.);
    vec2 v=p-at;
    float r=length(v)+.0001,x=(r-age*speed)/width;
    return v/r*sin(x*count)*exp(-x*x)/(1.+r*.6);
}
vec3 riteSkyColor(vec3 d,vec3 E,vec4 cue,float water){
    float day=echoDay(vmMeta.x);
    if(d.y>=0.)return skyDetail(d,day);
    if(water<.5)return mix(ECHO_SLATE*.20,skyDetail(vec3(d.x,.0,d.z),day),exp(9.*d.y));
    float reach=E.y/max(.0008,-d.y);
    vec2 p=E.xz+d.xz*reach;
    // Nearly still: long swells that only the horizon can show, then the two events.
    float calm=exp(-reach*.045);
    vec2 slope=.010*calm*vec2(sin(p.x*1.3+p.y*.7+vmMeta.x*1.1),sin(p.y*1.7-p.x*.5-vmMeta.x*.9));
    slope+=rippleAt(p,cue.xy,cue.z,2.1,.42,8.)*.11*exp(-cue.z*1.7);
    slope+=rippleAt(p,vMark.xz,cue.w,7.4,1.15,17.)*.24*exp(-cue.w*1.6);
    vec3 r=normalize(vec3(d.x-slope.x*2.,-d.y+.0005,d.z-slope.y*2.));
    r.y=abs(r.y);
    float s=mirrorShare(-d.y);
    vec3 c=skyDetail(r,day)*s+ECHO_SLATE*(1.-s)*(.25+.75*day);
    // Newton's rings around the place of touch.
    if(cue.w>0.){
        float q2=dot(p-vMark.xz,p-vMark.xz),front=1.-smoothstep(cue.w*8.6-.8,cue.w*8.6,sqrt(q2));
        float ring=pow(.5+.5*cos(q2*3.36-1.2),3.)*front*exp(-cue.w*2.1)*exp(-reach*.03);
        c+=nacre(q2*.19+.62)*ring*.55;
    }
    // The point lights the water under it before it arrives.
    vec2 v=p-vMark.xz;
    c+=mix(ECHO_GOLD,ECHO_PEARL,.4)*vMark.w*vMark.w*(cue.w<0.?1.:exp(-cue.w*7.))*.10/(dot(v,v)+vMark.y*vMark.y*1.5+.10);
    return c;
}
#endif
vec3 contactPrint(vec3 x,vec2 s,float sky){
    // Printed in two inks with Newton's rings for a screen: pearl plate first, then the slate one.
    vec3 ink=vec3(.0045,.0075,.0135),plate=vec3(.88,.76,.62);
    float l=luma(x),flip=step(vmMeta.w,.012);
    if(Layer==1.)
    // First plate: a paper cut, only the awakened grains catch light. Second plate: the portrait.
    l=mix(sat(l*1.9+.07),l*step(.34,vTint.w),flip);
    vec2 p=s*vec2(vmClip.w,1.)-vec2(-.30,-.12);
    float q2=dot(p,p),ring=.5+.5*cos(q2*34.),fine=smoothstep(.25,.75,ring);
    vec3 ground=mix(plate*mix(vec3(1.),nacre(q2*.9)*1.15,.45),plate*.70,fine*.75);
    vec3 a=mix(mix(ink,plate*.55,smoothstep(.16,.62,l)),ground,sky);
    vec3 b=mix(ink,nacre(q2*.9+.3)*.95,sky*fine*exp(-q2*.35)*.8+(1.-sky)*smoothstep(.06,.5,l));
    return mix(b,a,flip);
}
