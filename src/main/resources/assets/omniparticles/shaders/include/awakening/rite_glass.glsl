// A glass grain. The background of this route is a function, so a prism can really bend it:
// one refraction in, an inner reflection where the angle asks for it, one refraction out,
// each for three wavelengths. Everything a cube shows is a small turned image of the sky.
#ifdef VM_ARENA
// Main world: only daylight and heading are known. Sky above, a warm rim, dark ground below.
vec3 echoAir(vec3 d,float day){
    vec3 low=mix(vec3(.075,.085,.14),vec3(.92,.84,.76),day),top=mix(vec3(.010,.015,.036),vec3(.20,.33,.56),day);
    vec3 ground=mix(vec3(.004,.006,.009),vec3(.060,.075,.050),day);
    return d.y>0.?mix(low,top,sqrt(sat(d.y))):mix(low*.55,ground,smoothstep(0.,.22,-d.y));
}
#else
const vec3 ECHO_SUN=vec3(0.,.012,.99993);
const float SUN_SIZE=.215;
// How much of the dusk is left. The fall into one point takes the light with it.
// The wheel takes half of it while it opens, the fall into one point nearly all the rest.
float echoDay(float t){return 1.-.60*ease(1.55,2.16,t)-.34*ease(2.74,3.24,t)+.34*ease(3.50,3.98,t);}
vec3 echoAir(vec3 d,float day){
    float up=abs(d.y),side=.5+.5*d.z;
    vec3 low=mix(vec3(.034,.044,.070),vec3(.40,.222,.178),side*side*side);
    vec3 mid=mix(vec3(.020,.030,.052),vec3(.104,.098,.140),side*side);
    vec3 c=mix(low,mid,smoothstep(0.,.27,up));
    c=mix(c,vec3(.009,.016,.032),smoothstep(.12,.80,up));
    float a=1.-dot(vec3(d.x,up,d.z),ECHO_SUN);
    c+=mix(vec3(1.02,.40,.25),vec3(1.24,.66,.34),smoothstep(-.02,.17,up))*(1.-smoothstep(.0222,.0242,a))+vec3(.26,.125,.085)*exp(-a*15.);
    return c*day*(d.y<0.?.58:1.);
}
#endif
vec3 boxExit(vec3 l,vec3 o,vec3 h,out float s){
    vec3 g=vec3(l.x<0.?-1.:1.,l.y<0.?-1.:1.,l.z<0.?-1.:1.),f=(g*h-o)/(g*max(abs(l),vec3(.0004)));
    s=min(f.x,min(f.y,f.z));
    return f.x<=s?vec3(-g.x,0.,0.):f.y<=s?vec3(0.,-g.y,0.):vec3(0.,0.,-g.z);
}
// rd: view ray, n: face normal, X Y Z: axes of the grain, o: place in it, h: half extents.
vec3 prism(vec3 rd,vec3 n,vec3 X,vec3 Y,vec3 Z,vec3 o,vec3 h,float day){
    vec3 c=vec3(0.);
    for(int i=0;i<3;i++){
        float eta=.745-.022*float(i),s;
        vec3 t=refract(rd,n,eta),l=vec3(dot(t,X),dot(t,Y),dot(t,Z)),e=boxExit(l,o,h,s),q=refract(l,e,1./eta);
        if(dot(q,q)<.01){
            vec3 p=o+l*s;
            l=reflect(l,e);
            e=boxExit(l,p,h,s);
            q=refract(l,e,1./eta);
            if(dot(q,q)<.01)q=reflect(l,e);
        }
        vec3 v=echoAir(normalize(X*q.x+Y*q.y+Z*q.z),day);
        c+=i==0?vec3(v.x,0.,0.):i==1?vec3(0.,v.y,0.):vec3(0.,0.,v.z);
    }
    return c;
}
