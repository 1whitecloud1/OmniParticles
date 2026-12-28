void cubes(float j,float stride,float id,vec3 corner,vec3 normal){
    vec3 pos;vec4 q;
    vLocal=corner*.5;
#ifdef VM_ARENA
    uIon=vmPath==1.?vec3(1.,.0846,.0152):vmPath==2.?vec3(.03423,.425905,1.):vec3(.284452,.170138,1.);
    uEmber=vmPath==1.?vec3(1.,.673,.369):vmPath==2.?vec3(.465,.957,.957):vec3(.744,.694,1.);
    uEdgeCol=energy3(base+15.);
    vmField=vec4(unpack3(base+20.,48.),fetch3(base+22.).x*2.55);
#else
    uIon=energy3(base+23.);uEmber=energy3(base+24.);uEdgeCol=energy3(base+25.);
#endif
    if(Layer==1.){
        pos=vector3(j,stride,48.);q=rotation3(j+2.*stride);
        vec3 props=fetch3(j+3.*stride)*255.;
        float part=floor(props.z+.5);
        vSize=(props.x/3050.)*vec3(1.,part==1.?.857142857:1.,1.);
        vMisc=vec2(1.+props.y/255.,-2.-part);
#ifdef VM_ARENA
        float swatch=j+4.*stride,next=swatch+stride;
        bool snap=true;
#else
        float swatch=8192.+id*2.,next=swatch+1.;
        bool snap=vmPath==1.;
#endif
        vec3 rest=fetch3(swatch)*(255./7.)-vec3(9.,0.,5.);
        if(snap){
            vec3 cell=floor(rest)+.5;
            if(part==1.)cell.y=rest.y;
            rest=cell;
        }
        vec3 pigment=fetch3(next);
        vCol=playerColor(part,rest,normal,pigment*pigment);
        vec3 center=vec3(part<2.?0.:part==2.?6.:part==3.?-6.:part==4.?2.:-2.,part==0.?28.:part<4.?18.:6.,0.);
        vec3 box=vec3(part<2.?4.:2.,part==0.?4.:6.,part==0.?4.:2.);
        vec3 inset=box-abs(rest-center);
        float shell=1.-step(1.,min(inset.x,min(inset.y,inset.z)));
        float surface=step(dot(box,abs(normal))-.6,dot(rest-center,normal));
        vGlow=vec3(shell,surface,fract(dot(rest,vec3(.617,.757,.571))));
    }else if(Layer==2.){
        pos=vector3(j,stride,160.);q=rotation3(j+3.*stride);
        vSize=exp2(20.*fetch3(j+2.*stride)-12.);
        vec3 props=fetch3(j+6.*stride)*255.;
        vMisc=vec2(1.,(floor(props.x+.5)-20.)*.1);
#ifdef VM_ARENA
        vMisc.x=fetch3(base+22.).y*8.5;
#endif
        vec3 color=fetch3(j+4.*stride);
        vCol=color*color*2.;vGlow=energy3(j+5.*stride);
        if(vMisc.y>.5&&vMisc.y<.8)vGlow.yz=(props.yz-vec2(100.,0.))/vec2(55.,48.);
    }else{
        pos=vector3(j,stride,48.);
        vSize=exp2(fetch3(j+2.*stride)*19.-14.);
        vec3 props=floor(fetch3(j+6.*stride)*255.+.5);
        q=boxRotation(vector3(j+3.*stride,stride,2.),props.y);
        vGlow=energy3(j+5.*stride);vCol=vec3(0.);vMisc=vec2(1.,props.x);
    }
    vWorld=pos+qrot(q,vLocal*vSize);vNor=qrot(q,normal);
    gl_Position=project3(vWorld);
}
