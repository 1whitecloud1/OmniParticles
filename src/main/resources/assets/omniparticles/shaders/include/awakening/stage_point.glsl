#ifdef VM_STARS
vec2 grainCoords(vec2 p){
    return vec2(dot(p,vmSpot.xy),dot(p,vec2(-vmSpot.y,vmSpot.x))*vmSpot.z);
}
float grainLobe(vec2 q){
    float edge=max(abs(q.x),abs(q.y));
    float coverage=1.-smoothstep(.77,1.02,edge);
    float core=1.-smoothstep(0.,1.,dot(q,q));
    float glow=(.89+1.89*core)*mix(1.,.54+.46*step(q.x,q.y),vTerms.y);
    return glow*coverage;
}
#else
float grainLobe(vec2 p){
    float cut=max(abs(p.x),abs(p.y));
    float box=(.55+.38*step(p.y,p.x)+.18*step(0.,p.y))*(1.-smoothstep(.86,1.,cut));
    float spark=exp(-dot(p,p)*3.3);
    return mix(1.,mix(spark,box,vTerms.y),vTerms.x);
}
#endif
float pointLobe(vec2 p){
    if(max(abs(p.x),abs(p.y))>1.)return 0.;
#ifdef VM_STARS
    return mix(.84,grainLobe(grainCoords(p)),vmSpot.w);
#else
    return grainLobe(p);
#endif
}
#ifndef VM_ARENA
// Inclusive shutter taps that land inside this projected box.
vec2 windowOf(vec2 p,vec2 delta,float radius){
    p*=mix(vec2(-1.),vec2(1.),step(vec2(0.),delta));
    vec2 slope=1./max(abs(delta),vec2(1.e-7));
    vec2 a=(p-radius)*slope,b=(p+radius)*slope;
    return vec2(ceil(max(a.x,a.y)),floor(min(b.x,b.y)));
}
float blurredLobe(float steps){
    vec2 delta=vmTrail/steps;
    vec2 range=clamp(windowOf(vQuad,delta,1.),vec2(0.,-1.),vec2(steps+1.,steps));
    if(range.x>range.y)return 0.;
#ifdef VM_STARS
    float flatEnergy=.84*(range.y-range.x+1.);
    if(vmSpot.w<=0.)return flatEnergy/(steps+1.);
    vec2 p=grainCoords(vQuad),d=grainCoords(delta);
    vec2 inner=windowOf(p,d,1.02);
    range=vec2(max(range.x,inner.x),min(range.y,inner.y));
#else
    vec2 p=vQuad,d=delta;
#endif
    float n=range.y-range.x+1.;
    float lit=0.;
    if(n>0.){
        vec2 center=p-.5*(range.x+range.y)*d;
        if(n<=1.)lit=grainLobe(center);
        else{
            // Symmetric quadrature of n equally spaced samples. Match the
            // discrete second and fourth moments. Exact at n=2 and n=3.
            float variance=(3.*n*n-7.)*.05;
            float w=(n*n-1.)/(24.*variance);
            vec2 span=d*sqrt(variance);
            lit=n*mix(grainLobe(center),.5*(grainLobe(center-span)+grainLobe(center+span)),2.*w);
        }
    }
#ifdef VM_STARS
    lit=mix(flatEnergy,lit,vmSpot.w);
#endif
    return lit/(steps+1.);
}
#endif
float shutter(){
#ifndef VM_ARENA
    // Retain the ten original shutter positions on the rotating river.
    // The clipped interval and integration keep the work bounded.
    bool shortShutter=vmMeta.z<0.&&abs(vmMeta.x-2.)>.5;
    if(dot(vmTrail,vmTrail)>.000025)return blurredLobe(shortShutter?4.:9.);
#endif
    return pointLobe(vQuad);
}
vec3 pointLight(){
    vec3 energy=vRGB*shutter();
    // Add only the display-space increment. Tone-mapping every small light
    // against zero independently saturates the dense core of a spiral.
    float black=pow(stageTone(vec3(.012)).x,1./2.2);
    return max(vec3(0.),pow(stageTone(.012+energy),vec3(1./2.2))-black);
}
