// What the ground reflects is not this sky. It is the dusk of the still water: rose along the
// horizon ahead, slate overhead, the first stars.
vec3 duskAir(vec3 d,float sun){
    float up=d.y,side=.5+.5*d.z,az=atan(d.x,d.z);
    vec3 low=mix(vec3(.050,.062,.110),vec3(.66,.32,.25),side*side*side);
    vec3 mid=mix(vec3(.028,.038,.074),vec3(.235,.135,.170),side*side);
    vec3 c=mix(low,mid,smoothstep(0.,.17,up));
    c=mix(c,vec3(.036,.042,.090),smoothstep(.15,.42,up));
    c=mix(c,vec3(.006,.011,.027),smoothstep(.36,.80,up));
    // Long thin clouds.
    float cloud=.5+.5*sin(up*44.+1.6*sin(az*3.1+.7)+.8*sin(az*7.3+up*9.));
    c*=1.+.75*(cloud*cloud-.35)*smoothstep(.02,.10,up)*(1.-smoothstep(.22,.42,up));
    float a=1.-dot(d,vec3(0.,.02,.9998));
    return c+vec3(1.,.60,.36)*sun*(.95*exp(-a*70.)+.42*exp(-a*11.));
}
vec4 mirrorCast(){
    vec2 p=vQuad.xy;
    float R=vQuad.z,r=length(p),t=vmMeta.x,fw=max(.004,vmWidth(r));
    float inside=1.-smoothstep(R-fw*1.6,R,r);
    if(inside<.004)discard;
    vec2 e=p/max(r,.001);
    float ring=sin(r*8.-t*6.5)*exp(-r*.42)*.030+sin(r*3.1-t*2.6)*.010;
    vec2 tilt=e*ring+.0085*vec2(sin(p.y*2.7+t*1.3)+sin(p.x*4.1-t*1.7+p.y),cos(p.x*2.3-t*1.1)+cos(p.y*3.7+t*1.5));
    vec3 d=normalize(vRGB.xyz),q=reflect(d,normalize(vec3(tilt.x,1.,tilt.y)));
    q.y=abs(q.y);
    vec3 c=duskAir(q,vQuad.w)*mix(.62,1.35,vmMeta.y);
    // A few stars, small and square like every light of this place.
    vec2 cell=vec2(atan(q.x,q.z)*26.,q.y*26.),id=floor(cell),f=abs(fract(cell)-.5);
    float s=fract(sin(dot(id,vec2(12.989,78.233)))*43758.545),tw=.5+.5*sin(t*(1.+3.*fract(s*7.))+s*40.);
    c+=vec3(1.,.93,.88)*step(.86,s)*(1.-smoothstep(.06,.06+fw*4.+.03,f.x+f.y))*smoothstep(.12,.36,q.y)*tw*1.1;
    // The rim: one bright line, a thin one inside.
    float rim=exp(-abs(r-R*.986)/max(.012,fw))+.35*exp(-abs(r-R*.945)/max(.008,fw));
    c+=mix(vec3(1.,.86,.74),nacre(atan(p.x,p.y)*.32+t*.05),.45)*rim*.95;
    return vec4(pow(film(c),vec3(1./2.2)),inside*.965);
}
