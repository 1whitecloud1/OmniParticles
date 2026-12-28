// Light grains. Colours are display values and the material blends with OneMinusDestColor/One,
// so any number of overlapping grains approaches white instead of clipping.
#ifdef VM_SHADE
// Shadow of the giant structures. The material multiplies the ground with it.
vec3 shadeCast(){
    vec2 p=abs(vQuad.xy);
    float m=vQuad.z<.5?max(p.x,p.y):length(p);
    float a=(1.-smoothstep(1.-vQuad.w,1.,m))*vRGB.w;
    return mix(vec3(1.),vRGB.rgb,a);
}
#endif
#ifdef VM_LIGHT
vec3 spriteLight(){
    vec2 p=vQuad.xy;
    float kind=vQuad.z,a;
    if(kind<.5){
        float r=dot(p,p);
        a=max(0.,exp(-r*4.2)-.015);
    }else if(kind<1.5){
        float m=max(abs(p.x),abs(p.y));
        a=(1.-smoothstep(.62,1.,m))*(.62+.38*(1.-m));
    }else if(kind<2.5){
        float w=1.-p.y*p.y,x=p.x*.5+.5;
        a=w*w*(.08+.92*x*x)*(1.-smoothstep(.9,1.,p.x));
    }else if(kind>7.5){
        // Light that spills over the edge of a round pool.
        float r=length(p);
        a=smoothstep(.60,.88,r)*exp(-max(0.,r-.88)*22.)*(1.-smoothstep(.95,1.,r))*(.35+.65*smoothstep(.80,.88,r));
    }else if(kind>6.5){
        // A ring on the ground.
        float r=length(p);
        a=(exp(-abs(r-.88)*24.)+.18*smoothstep(.2,.88,r))*(1.-smoothstep(.95,1.,r));
    }else if(kind>5.5){
        // A cell of light: membrane and nucleus.
        float r=length(p);
        a=(exp(-abs(r-.74)*17.)*.9+exp(-r*r*34.)+.10*(1.-smoothstep(.60,.78,r)))*(1.-smoothstep(.92,1.,r));
    }else if(kind>4.5){
        // A tube of light, even along its length.
        float w=1.-p.y*p.y;
        a=w*w*w*(1.-smoothstep(.88,1.,abs(p.x)));
    }else if(kind>3.5){
        // Square light, for patches on the ground: a frame of width w around an even floor.
        float m=max(abs(p.x),abs(p.y)),w=vQuad.w;
        a=(1.-smoothstep(.55,1.,m))*(1.-w)+w*exp(-abs(m-.90)*26.);
    }else{
        // A star: round heart, four rays that taper to nothing.
        vec2 b=abs(p),r=(1.-b)*(1.-b);
        a=exp(-dot(p,p)*30.)+.85*(r.x*exp(-b.y*(34.+90.*b.x))+r.y*exp(-b.x*(34.+90.*b.y)));
    }
#ifndef VM_ARENA
    vec2 s=screenAt();
    a*=frameMask(s)*vignette(s);
#endif
    return clamp(vRGB.rgb*a,0.,1.);
}
#endif
