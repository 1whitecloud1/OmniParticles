// The player. Skin keeps its own colours; the scene only adds light around it.
#ifndef RITE_KEY
#define RITE_KEY 1.
#endif
vec3 bodySurface(){
    vec3 n=normalize(vNor.xyz),V=normalize(vView.xyz),a=abs(vLocal.xyz);
    float surface=vNor.w,shell=vHalf.w,seed=vLocal.w,ion=vTint.w;
    float hi=max(a.x,max(a.y,a.z)),lo=min(a.x,min(a.y,a.z)),mid=a.x+a.y+a.z-hi-lo;
    float px=min(.5,length(vView.xyz)*.0011/max(.001,min(vHalf.x,vHalf.y)));
    float bevel=smoothstep(1.-min(.42,.10+px),1.,mid);
    vec3 n1=normalize(n+vLocal.xyz*bevel*.35);
    float key=max(0.,dot(n1,normalize(vec3(-.36,.62,-.70)))*.72+.28);
    float shade=mix(mix(.10,.34,shell),1.,surface);
    vec3 c=vTint.rgb*(.90+.2*seed)*(vec3(.30,.33,.36)+vec3(.80,.77,.72)*key+vLit*1.25)*shade;
    c*=(1.+bevel*.16)*RITE_KEY;
    c=mix(c,riteIon(vTint.rgb,n1,V,ion,bevel,seed,vView.w,shade,vLit),smoothstep(.12,.62,ion));
    c+=riteEdge(n1,V,vPos.xyz)*surface*1.15;
    return c;
}
