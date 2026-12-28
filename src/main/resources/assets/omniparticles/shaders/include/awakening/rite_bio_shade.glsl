// 溟胞增殖: deep water, noctiluca green and apricot nuclei.
// Colour of the water in a direction. Shared by the background and by everything that fades out.
vec3 bioAir(vec3 d){
    float up=sat(d.y*.5+.5);
    return mix(vec3(.0006,.0042,.0050),vec3(.0030,.034,.034),up*up*up);
}
#if defined(VM_SOLID)||defined(VM_BODY)
// The box's own axes, rebuilt from the face normal and its first tangent.
void cellAxes(float k,out vec3 X,out vec3 Y,out vec3 Z){
    vec3 N=normalize(vNor.xyz),T=normalize(vTan);
    if(k<.5){X=N*(vLocal.x<0.?-1.:1.);Y=T;Z=cross(X,Y);}
    else if(k<1.5){Y=N*(vLocal.y<0.?-1.:1.);X=T;Z=cross(X,Y);}
    else{Z=N*(vLocal.z<0.?-1.:1.);X=T;Y=cross(Z,X);}
}
#endif
float vmCover;
#ifdef VM_SOLID
vec3 riteSurface(){
    vec3 X,Y,Z,V=normalize(vView.xyz),h=vHalf.xyz;
    cellAxes(floor(vHalf.w+.5),X,Y,Z);
    float split=vPos.w,dist=length(vView.xyz),px=dist*vTint.y;
    vec3 ro=vLocal.xyz*(h+vec3(0.,split,0.)),rd=-vec3(dot(V,X),dot(V,Y),dot(V,Z));
    float small=min(h.x,min(h.y,h.z)),r=small*.62,t=0.,d,best=9.,at=0.;
    vec3 n;
    // Sphere tracing inside the bounding box. Convex shapes need few steps.
    for(int i=0;i<9;i++){
        d=cellMap(ro+rd*t,h,r,split,n);
        if(d<best){best=d;at=t;}
        if(d<px*.25)break;
        t+=d;
    }
    // Rays that pass within a pixel cover part of it: the rim stays smooth under MSAA.
    vmCover=1.-smoothstep(px*.25,px*1.15,best);
    if(vmCover<.02)discard;
    vec3 p=ro+rd*at;
    cellMap(p,h,r,split,n);
    vec3 up=vec3(X.y,Y.y,Z.y);
    float detail=1.-smoothstep(.10,.34,px/small);
    vec3 c=cellShade(p,n,rd,up,h,split,vView.w,vNor.w,vTint.x,vLocal.w,detail,vTint.z);
    float fog=1.-exp(-dist*.030-dist*dist*.0006);
    return mix(c*vTint.w,bioAir(-V)*1.3,fog);
}
#endif
vec3 riteEdge(vec3 n,vec3 V,vec3 p){
    float r=pow(1.-max(0.,dot(n,V)),2.6);
    return vec3(.08,.62,.42)*r*(.35+.65*max(0.,n.y*.8+.2));
}
#ifdef VM_BODY
vec3 riteIon(vec3 skin,vec3 n,vec3 V,float ion,float bevel,float seed,float heat,float surface,vec3 lit){
    // The grain keeps its place in the body and becomes a cell: jelly, nucleus, membrane.
    vec3 X,Y,Z,a=abs(vLocal.xyz);
    cellAxes(a.x>=a.y&&a.x>=a.z?0.:a.y>=a.z?1.:2.,X,Y,Z);
    vec3 h=vHalf.xyz,p=vLocal.xyz*h,g;
    lobe(p,h,min(h.x,h.y)*.62,g);
    vec3 rd=-vec3(dot(V,X),dot(V,Y),dot(V,Z));
    float px=length(vView.xyz)*.0011;
    vec3 c=cellShade(p,normalize(g+.0001),rd,vec3(X.y,Y.y,Z.y),h,0.,heat*.9,.12*step(.8,seed),.55+.45*step(.6,seed),seed,1.-smoothstep(.12,.40,px/h.x),.8);
    return mix(c*.3,c*(1.+.6*lit),surface);
}
#endif
#ifdef VM_SKY
vec3 riteSkyColor(vec3 d,vec3 E,vec4 cue,float open){
    vec3 c=bioAir(d);
    float az=atan(d.x,d.z),el=asin(clamp(d.y,-1.,1.));
    // Daylight that has almost given up on the way down.
    float ray=vnoise(vec2(az*4.+vmMeta.x*.10,3.))*vnoise(vec2(az*9.-vmMeta.x*.07,7.));
    c+=vec3(.006,.060,.052)*ray*smoothstep(-.15,1.1,el);
    // The dark itself is tissue: membranes hundreds of blocks away answer the heartbeat.
    vec2 uv=vec2(az*1.55,el*1.75)+E.xy*.018,k=floor(uv);
    float d1=9.,d2=9.,id=0.;
    for(int y=-1;y<2;y++)for(int x=-1;x<2;x++){
        vec2 b=k+vec2(float(x),float(y));
        vec2 o=b+.5+.36*vec2(sin(vmMeta.x*.35+TAU*h21(b)),cos(vmMeta.x*.31+TAU*h21(b+19.)))-uv;
        float m=length(o);
        if(m<d1){d2=d1;d1=m;id=h21(b+7.);}else if(m<d2)d2=m;
    }
    float wall=exp(-(d2-d1)*13.),reach=length(vec2(az,el-.25));
    float wave=exp(-pow(reach-cue.x*2.3,2.)*7.)*exp(-cue.x*1.1);
    c+=BIO_TEAL*wall*(.007+.13*wave*(.4+.6*id));
    c+=BIO_SEED*exp(-d1*d1*60.)*(.004+.10*wave)*step(.35,id);
    return c;
}
#endif
vec3 contactPrint(vec3 x,vec2 s,float sky){
    // Fluorescence micrograph: first the plate itself, mint and overexposed, then only the stains.
    vec3 plate=vec3(.52,.92,.70),deep=vec3(.0010,.0075,.0068);
    float l=luma(x),flip=step(vmMeta.w,.012);
    vec3 stain=deep+mix(vec3(.004,.30,.20),vec3(.42,1.,.66),smoothstep(.10,.75,x.g))*smoothstep(.015,.45,x.g)*1.1+vec3(1.,.30,.09)*smoothstep(.06,.34,x.r-x.g*.55);
    vec3 bright=mix(plate,deep,smoothstep(.015,.20,l)*(1.-sky));
    return mix(stain,bright,flip);
}
