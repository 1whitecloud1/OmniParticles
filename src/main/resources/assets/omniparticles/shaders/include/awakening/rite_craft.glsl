// 创元构界, virtual world. 6,912 grains keep their identity through the whole opening:
// one grain in the palm doubles along x, y and z in turn; the lattice flies out along the
// axes and becomes a nave; the nave folds back into an 18-grain cube between the hands.
// Score cues  aux0: anchor of seed and cube   aux1: growth, print height, gate
//             aux2: fold, cube pitch, seconds since the cube burst
vec3 cueA,cueB,cueC;
const float NAVE_Y=1.55;
void openRoute(){
    cueA=score3(vmRow,16.,128.);
    cueB=score3(vmRow,18.,128.);
    cueC=score3(vmRow,62.,128.);
    cueB.x=max(0.,cueB.x-.002);
    cueC.x=max(0.,cueC.x-.002);
    cueC.z=max(0.,cueC.z-.002);
}
// Light on the player: the gate behind, the seed or cube in the hands, the print sheet.
vec3 riteLamp(vec3 p,vec3 n){
    vec3 l=cueA-p;
    float r2=dot(l,l),near=.02+.35*sat(cueC.y*18.);
    float a=max(0.,dot(normalize(l),n)*.75+.25)*(.055+.17*smoothstep(.7,1.,cueC.x))/(r2+near);
    float s=cueB.y-p.y;
    float sheet=exp(-abs(s)*1.35)*(s>0.?max(0.,n.y)*.7+.3:max(0.,-n.y)*.8+.2);
    return vec3(1.,.62,.24)*min(a,3.2)*smoothstep(0.,.3,cueB.x)+vec3(1.,.71,.33)*sheet*1.5*step(-6.5,cueB.y);
}
// Limbs change into printed blocks: the grain slides out along one axis and squares up.
float riteRow(vec3 rest,vec4 h){return vmRow;}
void riteGrain(float part,vec3 rest,vec4 h,float shell,float ion,vec3 away,inout vec3 pos,inout vec4 q,inout float fill,inout float heat){
    float k=smoothstep(.12,.62,ion)*shell;
    vec3 a=abs(away);
    vec3 dir=a.x>a.y&&a.x>a.z?vec3(sign(away.x),0.,0.):a.y>a.z?vec3(0.,1.,0.):vec3(0.,0.,sign(away.z));
    // Courses, not scatter: every third row stands proud as a gold band, and the bands climb
    // the limb one row at a time.
    float tick=vmT*7.,row=floor(rest.y)-floor(tick);
    float band=step(mod(row,3.),.5),next=step(mod(row-1.,3.),.5);
    float lift=mix(band,next,outQuint(fract(tick)));
    pos+=qrot(q,dir)*k*(.007+.022*lift);
    fill=mix(fill,.93,k);
    heat=k*mix(.15,1.,band);
}
// The n-th grain of the lattice that doubles along one axis at a time.
vec3 seedAt(float n,float grow){
    vec3 id=vec3(mod(n,16.),mod(floor(n/16.),16.),floor(n/256.)),p=vec3(0.);
    float w=1.;
    for(int b=0;b<4;b++){
        vec3 bit=mod(floor(id/w),2.)-.5;
        float g=grow-float(b);
        p+=bit*w*vec3(outBack(ramp(0.,.42,g)),outBack(ramp(.27,.69,g)),outBack(ramp(.55,.97,g)));
        w*=2.;
    }
    return p;
}
// Copies stand further apart as their number grows, so the figure in the middle stays visible.
float seedPitch(float grow){return .058*exp2(.62*min(grow,4.));}
// Portals on the way to the gate. Each side is the same row of blocks turned by 90 degrees.
void naveAt(float n,vec4 h,out vec3 p,out vec3 half3,out float side,out float ring,out float layer){
    ring=floor(n/384.);
    float r=mod(n,384.);
    side=floor(r/96.);
    r=mod(r,96.);
    float a=mod(r,12.),b=mod(floor(r/12.),4.),c=floor(r/48.);
    layer=b;
    float big=1.-step(.5,mod(ring,3.));
    float R=5.75-.95*big+.25*step(1.5,mod(ring,3.));
    float thick=.62;
    float unit3=(2.*R+2.*thick)/12.;
    // Stepped reveal: the outer courses stand proud, the inner two are set back.
    float set=(b<.5||b>2.5?0.:.34)+c*2.*thick*.92;
    float proud=floor(h.x*4.)*.11*(1.-c);
    p=vec3(-R+unit3*(a+.5),-(R+set+thick*.5-proud),(b-1.5)*.62);
    half3=vec3(unit3*.485,thick*.485+proud*.5,.3);
    float turnBy=side*PI*.5;
    p.xy=turn(p.xy,turnBy);
    p.z+=-11.2+ring*2.95;
    p.y+=NAVE_Y;
}
// Stairs and causeway: ring 17 is spent on what the player stands on.
void roadAt(float r,vec4 h,out vec3 p,out vec3 half3){
    if(r<25.){
        p=vec3((mod(r,5.)-2.)*.5,-.11,(floor(r/5.)-2.)*.5);
        half3=vec3(.243,.11,.243);
    }else if(r<41.){
        r-=25.;
        p=vec3((mod(r,4.)-1.5)*.5,-.4,(floor(r/4.)-1.5)*.5);
        half3=vec3(.243,.17,.243);
    }else if(r<50.){
        r-=41.;
        p=vec3((mod(r,3.)-1.)*.44,-.8,(floor(r/3.)-1.)*.44);
        half3=vec3(.21,.22,.21);
    }else{
        r-=50.;
        float lane=mod(r,2.),step2=floor(r/2.);
        p=vec3((lane-.5)*.62,-.17-.1*floor(h.x*3.)*step(.5,h.y),1.62+step2*.41);
        half3=vec3(.297,.075,.193);
    }
}
#ifdef VM_SOLID
void craftBlock(float n,float k,vec2 dg){
    vec4 h=h14(n+3.);
    vec3 nave,big;
    float side=0.,ring=17.,layer=0.;
    if(n<6528.)naveAt(n,h,nave,big,side,ring,layer);
    else roadAt(n-6528.,h,nave,big);
    float grow=cueB.x,front=cueB.y,fold=cueC.x,burst=cueC.z;
    vec4 q=vec4(0.,0.,0.,1.);
    vec3 pos,size;
    float heat=0.,state,tone=h.y;
    float seed=.026;
    if(grow<4.){
        // Copies that have not separated yet sit on top of each other: draw one of them.
        if(n>=4096.)return;
        vec3 id=vec3(mod(n,16.),mod(floor(n/16.),16.),floor(n/256.));
        float alive=exp2(floor(grow)+1.);
        if(max(id.x,max(id.y,id.z))>=alive)return;
        pos=cueA+seedAt(n,grow)*seedPitch(grow);
        size=vec3(seed*(1.+.25*smoothstep(1.,4.,grow)));
        heat=1.;
        state=0.;
    }else{
        // One leg per axis. Which axis goes first depends on the grain.
        float go=ramp(h.w*.35,.62+h.w*.38,grow-4.);
        vec3 leg=vec3(ease(0.,.5,go),ease(.25,.75,go),ease(.5,1.,go));
        if(h.y>.66)leg=leg.zxy;
        else if(h.y>.33)leg=leg.yzx;
        vec3 from=cueA+(n<4096.?seedAt(n,4.)*seedPitch(4.):vec3(0.));
        pos=mix(from,nave,leg);
        // The sheet turns a waiting grain into a full block. The fragment stage cuts the
        // block grain by grain, so its size only has to be right once the sheet arrives.
        if(n>=6528.)front=max(front,mix(-1.4,.3,ramp(-6.4,-3.4,front)));
        float laid=smoothstep(-.25,.35,front-(pos.y-big.y));
        size=mix(vec3(seed+.05*go),big,laid);
        heat=1.-laid;
        state=laid<.03?0.:1.;
        // Clockwork: every portal turns a quarter before the fold.
        float gear=outBack(ramp(ring*.018,ring*.018+.3,fold*3.4))*step(n,6527.5);
        float dir=mod(ring,2.)*2.-1.;
        vec2 xy=turn(vec2(pos.x,pos.y-NAVE_Y),gear*dir*PI*.5);
        pos.xy=xy+vec2(0.,NAVE_Y);
        q=qaxis(vec3(0.,0.,1.),(side+gear*dir)*PI*.5);
        // Every portal keeps its square outline while it shrinks onto the anchor. The far ones
        // leave first and all of them arrive together.
        float late=.30*(1.-ramp(-12.,40.,nave.z));
        float shut=ramp(.30+late,.97,fold);
        vec3 id=vec3(mod(n,18.),mod(floor(n/18.),18.),floor(n/324.));
        vec3 cell=floor(id*.5),sub=mod(cell,3.),sup=mod(floor(cell/3.),3.);
        float hollow=step(1.5,step(abs(sub.x-1.),.1)+step(abs(sub.y-1.),.1)+step(abs(sub.z-1.),.1))
                    +step(1.5,step(abs(sup.x-1.),.1)+step(abs(sup.y-1.),.1)+step(abs(sup.z-1.),.1));
        if(shut>0.){
            float pitch=cueC.y,left=1.-inCubic(shut)*.985,near=ramp(.80,1.,shut);
            vec3 goal=cueA+(id-8.5)*pitch;
            vec3 far3=cueA+(pos-vec3(0.,NAVE_Y,cueA.z))*vec3(left,left,1.-inCubic(ramp(0.,.93,shut)));
            pos=mix(far3,goal,near*near);
            size=mix(size*left,vec3(pitch*.475),near);
            q=normalize(mix(q,vec4(0.,0.,0.,1.),near));
            // Depth below the surface of the cube. Its shafts glow, its skin stays dark gold.
            vec3 in3=8.5-abs(id-8.5);
            float deep=min(in3.x,min(in3.y,in3.z));
            heat=max(heat*(1.-near),near*smoothstep(1.,5.,deep));
            state=1.+near;
            // Gold is laid in where the sponge has an edge: the rim of the cube and of its great shaft.
            vec2 in2=abs((k<.5?id.yz:k<1.5?id.xz:id.xy)-8.5);
            float square=max(in2.x,in2.y);
            tone=mix(h.y,square>8.||abs(square-3.5)<.1?.95:.30,near);
            if(n>=5832.||hollow>.5)size*=1.-near;
            if(burst>0.){
                vec3 a=id-8.5,b=abs(a);
                vec3 dir=b.x>b.y&&b.x>b.z?vec3(sign(a.x),0.,0.):b.y>b.z?vec3(0.,sign(a.y),0.):vec3(0.,0.,sign(a.z));
                float reach=(.9+9.*h.x*h.x)*outQuint(ramp(0.,.95,burst));
                pos+=dir*reach;
                size*=1.-ramp(.12+.5*h.y,.4+.5*h.y,burst);
                heat=max(heat,exp(-burst*5.)*step(.45,h.y));
            }
        }
    }
    // A block that brushes the lens would fill the picture. Let it pass as a small one.
    size*=smoothstep(.25,1.5,length(pos-eye));
    if(size.x<=.0005)return;
    vec3 nor,local;
    boxFace(pos,q,size,k,dg,vPos.xyz,nor,local);
    vPos.w=state;
    vView=vec4(eye-vPos.xyz,heat);
    vLocal=vec4(local,h.z);
    vNor=vec4(nor,front);
    vHalf=vec4(size,h.x);
    vTan=qrot(q,k<.5?vec3(0.,1.,0.):vec3(1.,0.,0.));
    vTint=vec4(tone,ring,layer,cueB.z);
    vLit=vec3(0.);
    gl_Position=clipOf(vPos.xyz);
}
void riteSolid(float n,float k,vec2 dg){if(n<6912.)craftBlock(n,k,dg);}
#endif
#ifdef VM_SKY
void riteSky(){
    vMark=vec4(0.);
    vEye.w=cueB.z;
    vCue=vec4(cueB.y,cueC.x,cueC.z,cueB.x);
}
#endif
#ifdef VM_LIGHT
void craftSprite(vec3 p,float size,vec3 color,float power,float shape,float angle,float aperture,vec2 dg){
    float a=spritePoint(p,size,dg,angle,aperture)*power;
    if(a<.004){gl_Position=vec4(3.,3.,2.,1.);return;}
    vQuad=vec4(dg,shape,0.);
    vRGB=vec4(color*a,0.);
}
void riteLight(float s,vec2 dg){
    vec4 h=h14(s+71.),g=h14(s*1.7+913.);
    vec3 gold=vec3(1.,.70,.30),hot=vec3(1.,.90,.68),amber=vec3(.92,.47,.13);
    float grow=cueB.x,front=cueB.y,open=cueB.z,fold=cueC.x,burst=cueC.z;
    float born=smoothstep(4.1,4.9,grow);
    if(s<2.){
        // The seed: a square core and a wide warm breath around it.
        float beat=.9+.1*sin(vmT*21.)+.55*bump(0.,.35,fract(min(grow,3.99)))*step(.02,grow);
        float size=s<1.?.34+.1*grow:.075+.03*grow;
        float k=smoothstep(0.,.06,grow)*(1.-smoothstep(4.,4.35,grow))+smoothstep(.72,1.,fold)*(burst>0.?exp(-burst*7.):1.);
        if(fold>.5)size=s<1.?1.15+cueC.y*9.:.5;
        craftSprite(cueA,size,s<1.?gold:hot,k*beat*(s<1.?.55:.9),0.,0.,0.,dg);
        return;
    }
    s-=2.;
    if(s<2600.){
        // Dust keeps to the axes: it waits, then steps one notch along x, y or z.
        float beat=vmT*(.55+.5*h.w)+h.z*7.,cycle=floor(beat),part=outQuint(ramp(.0,.45,fract(beat)));
        vec3 home=vec3((h.x-.5)*10.4,(h.y-.5)*10.4+NAVE_Y,h.z*50.-9.);
        vec3 hop=h13(h.w*911.+floor(mod(cycle,3.)))-.5;
        float way=mod(cycle+floor(g.x*3.),3.);
        vec3 dir=way<.5?vec3(1.,0.,0.):way<1.5?vec3(0.,1.,0.):vec3(0.,0.,1.);
        vec3 p=home+dir*(part-.5)*(.35+1.1*g.y)*sign(hop.x+.001);
        p=mix(p,cueA,inCubic(ramp(.35+.3*h.x,1.,fold)));
        float glint=pow(.5+.5*sin(vmT*(2.+5.*g.z)+g.w*TAU),6.);
        float lit=.25+.75*open*exp(-(44.-p.z)*.014);
        craftSprite(p,.010+.026*g.x*g.x,mix(amber,hot,.35*g.y+.6*glint),born*lit*(.32+.9*glint)*(1.-smoothstep(.93,1.,fold)),1.,0.,.018,dg);
        return;
    }
    s-=2600.;
    if(s<4200.){
        // Material for the sheet: grains fall onto the course that is being laid.
        float n=floor(h.x*6528.),side,ring,layer;
        vec3 nave,big;
        naveAt(n,h14(n+3.),nave,big,side,ring,layer);
        nave+=(h13(s+5.)-.5)*2.*big*(mod(side,2.)<.5?vec3(1.,1.,1.):vec3(1.));
        float fall=fract(vmT*(1.6+1.1*h.y)+h.z);
        float y=front+(1.-inCubic(fall))*(1.2+2.6*h.w)-.02;
        if(y<nave.y-1.1||y>nave.y+2.4)return;
        nave.y=y;
        float k=born*smoothstep(0.,.2,fall)*(1.-smoothstep(.93,1.,fall))*(1.-smoothstep(0.,.12,fold));
        vec3 tail=vec3(0.,.05+.42*fall*fall,0.);
        spriteLine(nave+tail,nave,.011+.012*g.x,dg);
        vQuad=vec4(dg,2.,0.);
        vRGB=vec4(mix(gold,hot,fall)*k*.85,0.);
        return;
    }
    s-=4200.;
    if(s<1500.){
        // The fold drags light down the axis of the nave.
        float side=floor(h.x*4.),u=(h.y-.5)*8.8;
        vec3 p=vec3(turn(vec2(u,-(3.5+1.7*h.z)),side*PI*.5)+vec2(0.,NAVE_Y),g.x*46.-6.);
        float t=ramp(.32+.3*h.w,.98,fold);
        float k=bump(.0,1.,t);
        vec3 a=mix(p,cueA,inCubic(t)),b=mix(p,cueA,inCubic(max(0.,t-.09)));
        if(k<.02)return;
        spriteLine(b,a,.012+.02*g.y,dg);
        vQuad=vec4(dg,2.,0.);
        vRGB=vec4(mix(gold,hot,g.z)*k*.8,0.);
        return;
    }
    s-=1500.;
    if(s<1400.&&burst>0.){
        // Contact: light leaves along the six axes and nowhere else.
        float way=floor(h.x*6.),ax=floor(way*.5),sg=mod(way,2.)*2.-1.;
        vec3 dir=ax<.5?vec3(sg,0.,0.):ax<1.5?vec3(0.,sg,0.):vec3(0.,0.,sg);
        vec3 off=(h13(s+77.)-.5)*(.5+1.5*g.x);
        off-=dir*dot(off,dir);
        float r=(1.+13.*h.y*h.y)*outQuint(ramp(0.,.8,burst)),len=.2+1.8*exp(-burst*9.);
        vec3 a=cueA+off+dir*r;
        spriteLine(a-dir*min(len,r),a,.008+.02*g.y,dg);
        vQuad=vec4(dg,2.,0.);
        vRGB=vec4(mix(gold,hot,g.z)*exp(-burst*(3.+5.*g.w)),0.);
    }
}
#endif
