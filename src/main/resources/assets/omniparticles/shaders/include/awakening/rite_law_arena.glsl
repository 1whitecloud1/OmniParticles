// 降维晶格, main world. A lattice of points of light that belongs to the world, not to the player:
// they walk through it while its far sides fade in and out. The first key tips it over, the second
// sends the caught arrows home, and the finale presses it into a plane, a line and a point.
// Common batches: 0 is 1728 nodes of two grains and 48 axes; in the finale 1728 places of six.
// Batch 1:  tilt: face 2880, splinters 155, star 9
//           finale: axes 6912, slab and its lines 143, threads in front 810 | sweep 150, star 9,
//           axes of the point 3, cubes 36, heart 3
// The client puts the actor on a multiple of 13.8 blocks of the world on each axis, 12 cells, and leaves
// its yaw at zero. A finer grid would give every place another slot, and all lights would blink.
// Word 4 holds the feet and, in w, the heading in radians + 8 x (512 + 16 x tilt in degrees).
// Batch 7 carries one arrow home: both its ends. A target draw is a caught arrow, or in the finale
// an enemy.
const vec3 NODE=vec3(.4820,.4647,1.),EDGE=vec3(.1511,.1511,.8751),LOCK=vec3(.7818,.7519,1.),OBSIDIAN=vec3(.0041,.0041,.0199);
const vec3 AXX=vec3(.2047,.2674,1.),AXY=vec3(.5480,.3889,1.),AXZ=vec3(.2158,.5605,1.);
const vec3 VIOLET=vec3(.2845,.1701,1.),LILAC=vec3(.7445,.6941,1.),METAL=vec3(.0179,.0127,.0446);
const float CELL=1.15,REACH=6.9,LEVEL=1.05;
vec3 castAt,castLeft,castFront,boltEnd;
float castYaw,tilt;
void openRoute(){
    castYaw=Field.z;
    tilt=Field.w;
    castFront=vec3(sin(castYaw),0.,cos(castYaw));
    castLeft=vec3(castFront.z,0.,-castFront.x);
    castAt=actionId()==3.?goal-castFront*7.2:mark3;
    if(vmBatch==7.){
        boltEnd=goal;
    }
}
// Blocks to the left, up and ahead of where the key was pressed.
vec3 framed(vec3 v){return castAt+castLeft*v.x+vec3(0.,v.y,0.)+castFront*v.z;}
#ifdef VM_FLAKE
// Everything here moves in steps: it waits, then jumps.
float steps(float u,float n){
    float f=sat(u)*n,k=floor(f);
    return min(1.,(k+smoothstep(.62,1.,f-k))/n);
}
// Tipped about its lower edge like a crate.
vec3 tipped(vec3 p){
    if(abs(tilt)<.0005)return p;
    vec3 v=p-castAt;
    float edge=tilt>0.?-6.625:6.625,x=dot(v,castLeft)-edge,c=cos(tilt),s=sin(tilt);
    return p+castLeft*(x*c-v.y*s-x)+vec3(0.,x*s+v.y*c-v.y,0.);
}
vec3 middle(){return castAt+castFront*5.8+vec3(0.,6.55,0.);}
float within(vec3 p,vec3 c){
    vec3 d=abs(p-c);
    return sat((REACH-max(d.x,max(d.y,d.z)))/.9);
}
// The member of the series i + n Z that lies nearest to c. As the window moves, a place keeps its
// slot until it has faded out.
float nearest(float i,float c,float n){return i+n*floor((c-i)/n+.5);}
float lockNow(){return secondaryAge()>=0.?.6*max(0.,1.-secondaryAge()*2.):finaleAge()>=0.?.6:0.;}
vec3 cellOf(float i,vec3 c){
    return vec3(nearest(mod(i,12.),c.x/CELL,12.),nearest(floor(i/144.),c.y/CELL,12.),nearest(mod(floor(i/12.),12.),c.z/CELL,12.));
}
void nodeFlake(float idx,float i,float amount,vec2 dg){
    vec3 c=middle(),p=cellOf(i,c)*CELL;
    float two=secondaryAge(),near=within(p,c)*amount,wave=0.;
    if(near<=0.)return;
    p=tipped(p);
    vec3 v=p-castAt;
    float size=ownEyes()?.042*smoothstep(2.4,5.2,length(p-eye)):.068*nearBy(p,.5,1.8);
    float depth=dot(v,castFront),d=depth+2.5-mod(5.5*vmT,18.),ge=.45+lockNow()+.3*exp(-d*d/.35);
    near*=smoothstep(.30,.56,v.y);
    if(two>=0.&&two<1.2){
        wave=1.-min(1.,abs(length(v-vec3(0.,1.2,0.))-16.*two)/1.2);
        ge+=.9*wave;
    }
    if(vmT<1.1&&actionId()==0.){
        // The body comes apart and every grain is set down on its node.
        vec3 from=castAt+(h13(i+71.)-.5)*vec3(.7,1.7,.4)+vec3(0.,.9,0.);
        float u=steps((vmT/1.1-.025*length(p-from))*2.,5.);
        p=mix(from,p,u);
        size*=1.18*smoothstep(0.,.62,u);
        ge=.45*u;
    }
    mote(idx,sat((depth+.5)/12.65),-1.,p,vec3(0.,1.,.3),size*.41,wave>.2?CLAW:HALO,.075,.105,wave>.2?AXY:NODE,ge*1.27,near,dg);
}
// 48 axes in three directions, every third cell. 24 places along each.
void axisFlake(float s,float amount,vec2 dg){
    float g=floor(s/6.),l=floor(g/24.),ax=mod(l,3.),pq=floor(l/3.);
    vec3 c=middle(),u=unit3(ax),a=unit3(mod(ax+1.,3.)),b=unit3(mod(ax+2.,3.));
    float A=nearest(mod(pq,4.),dot(c,a)/3.45,4.)*3.45,B=nearest(floor(pq/4.),dot(c,b)/3.45,4.)*3.45,along=dot(c,u);
    float T=nearest(g-24.*l,along/.575,24.)*.575;
    vec3 p=a*A+b*B+u*T;
    float near=within(p,c)*amount,outer=smoothstep(3.4,4.8,min(abs(A-dot(c,a)),abs(B-dot(c,b))));
    near*=smoothstep(.45,.75,p.y-castAt.y);
    if(actionId()==0.)near*=step((T-along)/13.8+.5,inOutCubic(ramp(.45,1.1,vmT)));
    if(near<=0.)return;
    p=tipped(p);
    u=tipped(p+u)-tipped(p);
    vec3 tone=ax<.5?AXX:ax<1.5?AXY:AXZ;
    mote(s,p,u*.575,mix(.0150,.0230,outer)*nearBy(p,.5,1.8),DUST,.016,mix(.018,.030,outer),tone,(mix(.60,1.05,outer)+lockNow())*1.39,near,dg);
}
// Two halves of the lattice become the plane: this is the upper one, slot by slot.
vec2 planeSlot(vec3 rank){
    // Turned by quarters to the heading, so that no grain has to cross the field.
    float q=floor(castYaw/(.5*PI)+.5);
    vec2 r=floor(turn(rank.xz-5.5,q*.5*PI)+6.);
    float l=rank.y-6.;
    return vec2(-6.3+(2.*r.x+mod(l,2.))*.5478261,2.+(3.*r.y+floor(l*.5))*.2971429);
}
void planeFlake(float idx,vec2 dg){
    float i=floor(idx/6.),fg=finaleAge();
    vec3 c=middle(),k=cellOf(i,c),rank=k-floor(c/CELL-6.)-1.,node=k*CELL;
    if(rank.y<5.5){
        // The lower half goes down to the enemies.
        nodeFlake(idx,i,1.-ramp(.05,.4,fg),dg);
        return;
    }
    float gather=inOutCubic(ramp(0.,.5,fg)),foldZ=inOutCubic(ramp(1.45,1.7,fg)),foldX=inOutCubic(ramp(1.7,1.92,fg));
    bool merged=fg>=.9;
    vec2 q=planeSlot(rank);
    vec3 at=vec3(q.x*(1.-foldX),merged?LEVEL:mix(4.6,1.08,inExpo(ramp(.45,.9,fg))),7.2+(q.y-7.2)*(1.-foldZ)),p=mix(node,framed(at),gather);
    float sweep=merged?at.z-mix(2.,12.4,ramp(.92,1.42,fg)):9.,sheen=(fg-.95)*3.2;
    sweep=exp(-1.96*sweep*sweep);
    float hot=merged?.74+1.7*sweep+.51*foldZ+.48*exp(-sheen*sheen):.71;
    float size=.022+.2*min(max(.035,.17*(1.-foldX)),max(.035,.12*(1.-foldZ)));
    mote(idx,i/1728.,(fg-.9)*30.,p,vec3(0.),mix(.03,size,gather)*nearBy(p,.5,1.8),HALO,.068,0.,merged&&sweep<.3?EDGE:AXY,hot,mix(within(node,c),1.,gather),dg);
}
// From the point back into the body, in six jumps.
void homeFlake(float idx,vec2 dg){
    float i=floor(idx/6.);
    vec4 h=h14(i+81.),g=h14(i+7001.);
    float u=steps((ramp(2.1,2.95,finaleAge())-.3*h.x)/.7,6.);
    if(u<=0.||u>=.96)return;
    vec3 body=g.w<.45?vec3(.5*g.x-.25,.75+.75*g.y,.24*g.z-.12):g.w<.70?vec3(.44*g.x-.22,.75*g.y,.24*g.z-.12):
              g.w<.85?vec3(g.x<.5?-.36:.36,.75+.7*g.y,.24*g.z-.12):vec3(.46*g.x-.23,1.5+.45*g.y,.46*g.z-.23);
    vec3 p=mix(goal+vec3(0.,LEVEL,0.),mark3+castLeft*body.x+castFront*body.z+vec3(0.,body.y,0.),u)
        +(h.yzw-vec3(.5,.35,.5))*vec3(2.2,1.4,1.2)*sin(u*PI);
    if(p.y>goal.y+.19)mote(idx,u,(finaleAge()-2.1)*30.,p,-castFront,.031*nearBy(p,.3,1.2),CLAW,.06,.17,AXY,.66,1.-smoothstep(.55,.96,u),dg);
}
// Only the face the enemies are thrown against lights up.
void faceFlake(float s,vec2 dg){
    float one=primaryAge(),x=tilt<0.?6.09:-6.09,w=smoothstep(.01,.28,one)*(1.-smoothstep(1.,1.38,one));
    if(s<2880.){
        float g=floor(s/6.);
        vec3 p,d;
        if(g<320.){
            float j=floor(g/40.);
            p=framed(vec3(x,.59+.56*j,1.4+(g-40.*j+.5)*.29));
            d=castFront*.29;
            mote(s,p,d,j>6.5?.022:.016,DUST,.027,0.,VIOLET,1.15,w,dg);
        }else{
            g-=320.;
            float j=floor(g/20.);
            p=framed(vec3(x,.56+(g-20.*j+.5)*.203,3.08+1.38*j));
            mote(s,p,vec3(0.,.203,0.),.019,DUST,.032,0.,LILAC,1.31,w,dg);
        }
        return;
    }
    s-=2880.;
    if(one<.42||one>1.38)return;
    float j=floor(s/31.);
    if(s<155.)debris(s,framed(vec3(x*.93,1.2,3.4+2.2*j)),one-.42,5.,6.,LILAC,dg);
    else if(s<164.)spark(s-155.,framed(vec3(x,1.23,8.8)),2.21,LILAC*1.72*(1.-smoothstep(.42,.77,one)),dg);
}
void slabFlake(float s,vec2 dg){
    float fg=finaleAge(),close=inExpo(ramp(.45,.9,fg)),y=mix(4.6,1.081,close),k=smoothstep(.03,.48,fg)*.68;
    vec3 c=vec3(0.,y,7.2),h=vec3(6.3,0.,5.19);
    if(s<4.){
        float e=mod(s,2.)*2.-1.;
        vec3 a=s<2.?vec3(-1.,0.,e):vec3(e,0.,-1.),b=s<2.?vec3(1.,0.,e):vec3(e,0.,1.);
        wire(framed(c+a*h),framed(c+b*h),.085,mix(VIOLET,LILAC,.22)*k*2.3,dg);
    }else if(s<34.){
        float n=s-4.,v=(mod(n,15.)-7.)/7.;
        vec3 a=n<15.?vec3(v,0.,-1.):vec3(-1.,0.,v),b=n<15.?vec3(v,0.,1.):vec3(1.,0.,v);
        wire(framed(c+a*h),framed(c+b*h),.011,VIOLET*k*.42,dg);
    }else if(s<124.){
        float n=s-34.,i=floor(n/3.),v=(mod(i,15.)-7.)/7.;
        block(framed(c+vec3(v,0.,i<15.?-1.:1.)*h),ry(castYaw+.25*PI),vec3(.13,.055+.095*h11(i+41.),.105),n-3.*i,METAL,VIOLET*k*(mod(i,3.)>.5?.16:.92),1.2,dg);
    }else if(s<125.){
        float v=fract(fg*1.3)*2.-1.;
        wire(framed(c+vec3(-1.,0.,v)*h),framed(c+vec3(1.,0.,v)*h),.028,LILAC*k*.91,dg);
    }else if(s<143.){
        // The coordinates of the plane that is being formed.
        float n=s-125.,pa=ramp(.3,.5,fg)*.44;
        y=mix(4.6,1.08,close);
        vec3 a,b;
        if(n<8.){a=vec3(-6.3,y,2.+n*1.4857);b=vec3(6.3,y,a.z);}
        else if(n<14.){a=vec3(-6.3+(n-8.)*2.1913,y,2.);b=vec3(a.x,y,12.4);}
        else if(n<16.){a=vec3(-6.3,y,n<15.?2.:12.4);b=vec3(6.3,y,a.z);}
        else{a=vec3(n<17.?-6.3:6.3,y,2.);b=vec3(a.x,y,12.4);}
        wire(framed(a),framed(b),n<14.?.013:.020,VIOLET*pa*(n<14.?1.3:2.6),dg);
    }else if(s<953.&&close<.995){
        float g=floor((s-143.)/6.),i=floor(g/15.),drop=.81*(y-1.08);
        mote(s,framed(vec3((i-4.)*1.54,y-drop*(g-15.*i+.5)/15.,12.51)),vec3(0.,-drop/15.,0.),.021,DUST,.036,0.,VIOLET,1.16,k,dg);
    }
}
void collapseFlake(float s,vec2 dg){
    float fg=finaleAge(),u=ramp(1.92,2.1,fg),v=ramp(1.92,2.85,fg);
    vec3 c=goal+vec3(0.,LEVEL,0.);
    if(s<150.){
        float foldZ=inOutCubic(ramp(1.45,1.7,fg)),g=floor(s/6.);
        if(foldZ<.99)mote(s,framed(vec3((g-12.)*.504,LEVEL,7.2+(mix(2.,12.4,ramp(.92,1.42,fg))-7.2)*(1.-foldZ))),castLeft*.504,.046,DUST,.078,0.,AXY,1.61,1.-foldZ,dg);
    }else if(s<159.){
        if(fg<1.5)spark(s-150.,c,3.34,LILAC*1.26*(1.-ramp(.93,1.48,fg)),dg);
    }else if(s<162.){
        if(u<=0.||u>=1.)return;
        // The point throws out its three axes.
        float ax=s-159.,R=.3+9.*outExpo(u);
        vec3 d=ax<.5?castLeft:ax<1.5?vec3(0.,1.,0.):castFront;
        wire(c-d*min(R,ax<.5?R:ax<1.5?1.03:5.6),c+d*R,.02,(ax<.5?AXX:ax<1.5?AXY:AXZ)*2.4*(1.-u)*(1.-u),dg);
    }else if(s<198.){
        if(v<=0.||v>=1.)return;
        float n=s-162.,j=floor(n/12.);
        cubeEdge(n-12.*j,c,.18+outCubic(v)*(.94+.46*j),qmul(ry(castYaw),rz((45.*j+96.*v)*PI/180.)),.038,VIOLET*1.35*(1.-v),dg);
    }else if(s<201.&&u>0.&&u<1.)block(c,ry(castYaw),vec3(.04+.16*sin(u*PI)),s-198.,vec3(0.),LOCK*2.4*(1.-.5*u),0.,dg);
}
void actionFlake(float s,vec2 dg){
    float fg=finaleAge();
    if(primaryAge()>=0.){faceFlake(s,dg);return;}
    if(fg<0.)return;
    if(s<6912.){
        if(fg<.35)axisFlake(s,1.-fg/.35,dg);
        return;
    }
    if(fg<.9)slabFlake(s-6912.,dg);
    else collapseFlake(s-6912.,dg);
}
// 27 grains that were an arrow.
vec3 crumb(float g){return (vec3(mod(g,3.),mod(floor(g/3.),3.),floor(g/9.))-1.)*.08;}
void arrowFlake(float s,vec2 dg){
    // Held on the nearest node of the lattice. The second key sends them away, see boltFlake.
    if(secondaryAge()>=0.&&secondaryAge()<.8)return;
    vec3 c=floor(mark3/CELL+.5)*CELL;
    float near=nearBy(c,1.,3.);
    if(s<81.){
        float g=floor(s/3.);
        block(c+crumb(g)*near,vec4(0.,0.,0.,1.),vec3(.03*near),s-3.*g,OBSIDIAN,LOCK*.16,1.8,dg);
    }else if(s<85.){
        float n=s-81.,e=(mod(n,2.)*2.-1.)*.2*near,r=.2*near;
        vec3 a=n<2.?axisX*-r+axisY*e:axisX*e-axisY*r,b=n<2.?axisX*r+axisY*e:axisX*e+axisY*r;
        wire(c+a,c+b,.014,LOCK*.6,dg);
    }else if(s<97.)cubeEdge(s-85.,c,.31*near,rz(.25*PI),.022,VIOLET*.94,dg);
}
void boltFlake(float s,vec2 dg){
    vec3 a=floor(mark3/CELL+.5)*CELL,b=boltEnd,d=normalize(b-a);
    float t=secondaryAge()-.2*h11(floor(dot(mark3,vec3(7.,3.,11.))*8.)),u=t/.35,g=floor(s/3.);
    if(secondaryAge()<0.)return;
    if(s<81.){
        if(u>=1.)return;
        // The crumbs line up into an arrow and fly the way they came.
        vec3 p=mix(a+crumb(g),mix(a,b,inCubic(sat(u)))-d*g*.035,sat(t/.08));
        block(p,vec4(0.,0.,0.,1.),vec3(.027),s-3.*g,OBSIDIAN,VIOLET*.75,1.8,dg);
    }else if(s<177.)strand(s-81.,a,b,.35,VIOLET,LILAC,1.29*bump(0.,.46,t),dg);
    else if(s<221.)debris(s-177.,b,t-.35,6.01,7.,LILAC,dg);
    else if(s<230.){if(t>.35&&t<.71)spark(s-221.,b,.98,LILAC*.87,dg);}
    else if(s<231.&&u>0.&&u<1.)wire(a,mix(a,b,inCubic(u)),.012,AXY*1.4*(1.-.5*u),dg);
}
void foeFlake(float s,vec2 dg){
    float fg=finaleAge();
    vec3 c=mark3-vec3(0.,1.62,0.);
    if(s<1038.){
        // The lower half of the lattice climbs their bodies until the plane comes down on them.
        if(fg>=.9)return;
        float g=floor(s/6.),i=g+173.*markIndex,gather=inOutCubic(ramp(0.,.5,fg)),close=inExpo(ramp(.45,.9,fg)),r=.41+.32*h11(i+813.),a=TAU*mod(g,31.)/31.+5.*fg;
        vec3 far=(h13(i+97.)-vec3(.5,0.,.5))*vec3(6.,5.,6.);
        vec3 p=c+mix(far,vec3(cos(a)*r,.54+1.35*h11(i+814.),sin(a)*r),gather);
        p.y=mix(p.y,goal.y+1.02,close);
        if(p.y>c.y+.40)mote(s,g/173.,-1.,p,vec3(0.),.046*nearBy(p,.5,1.8),HALO,.068,0.,AXX,.71,gather,dg);
    }else if(s<1056.&&fg>=.9&&fg<1.7){
        // What is left of them lies in the plane.
        float n=s-1038.,j=floor(n/3.),flat1=1.-inOutCubic(ramp(1.45,1.7,fg));
        vec3 o=j<.5?vec3(0.,0.,.75):j<1.5?vec3(0.,0.,.125):vec3((mod(j,2.)<.5?-1.:1.)*(j<3.5?.375:.125),0.,j<3.5?.125:-.625);
        vec3 h=j<.5?vec3(.25,.007,.25):j<1.5?vec3(.25,.007,.375):vec3(.12,.007,.37);
        vec3 p=vec3(c.x,goal.y+LEVEL+.03,c.z)+o;
        p.z=mix(goal.z,p.z,flat1);
        block(p,vec4(0.,0.,0.,1.),h*vec3(1.,1.,max(.05,flat1)),n-3.*j,vec3(.02,.015,.05),AXY*.10,2.2,dg);
    }
}
void riteFlake(float s,vec2 dg){
    float fg=finaleAge();
    if(forTarget()){if(fg>=0.)foeFlake(s,dg);else arrowFlake(s,dg);}
    else if(vmBatch==7.)boltFlake(s,dg);
    else if(s>=10368.){if(vmBatch<1.5)actionFlake(s-10368.,dg);}
    else if(vmBatch>.5||tOut>0.)return;
    else if(fg>=2.1)homeFlake(s,dg);
    else if(fg>=1.92)return;
    else if(fg>=0.)planeFlake(s,dg);
    else if(s<3456.){float i=floor(s/2.);nodeFlake(6.*i+3.*(s-2.*i),i,1.,dg);}
    else axisFlake(s-3456.,1.,dg);
}
#endif
#ifdef VM_LIGHT
void riteLight(float s,vec2 dg){
    const vec3 cold=vec3(.44,.32,1.),pale=vec3(.86,.82,1.);
    float one=primaryAge(),two=secondaryAge(),fg=finaleAge();
    if(forTarget()){
        if(fg<0.&&s<1.&&(two<0.||two>=.8))glow(floor(mark3/CELL+.5)*CELL,.62,cold,.42*wideShare(),0.,dg);
        return;
    }
    if(vmBatch==7.){
        float t=two-.2*h11(floor(dot(mark3,vec3(7.,3.,11.))*8.)),u=t/.35;
        if(two<0.||t<0.||t>.71)return;
        vec3 a=floor(mark3/CELL+.5)*CELL;
        if(s<1.)glow(mix(a,boltEnd,inCubic(sat(u))),u<1.?.42:1.2*(1.-ramp(.35,.71,t))+.2,pale,.7,0.,dg);
        else if(s<2.&&u<1.)tube(a,mix(a,boltEnd,inCubic(u)),.10,cold,.5*(1.-.5*u),5.,dg);
        return;
    }
    if(vmBatch>1.5)return;
    if(one>=.42&&one<.95){
        vec3 p=framed(vec3(tilt<0.?6.09:-6.09,1.23,8.8));
        float v=1.-smoothstep(.42,.85,one);
        if(s<1.)glow(p,2.6,cold,.7*v,0.,dg);
        else if(s<2.)glow(p,1.1,pale,.8*v,3.,dg);
        return;
    }
    if(fg<0.)return;
    vec3 c=goal+vec3(0.,LEVEL,0.);
    float flash=step(.88,fg)*(1.-ramp(.93,1.48,fg)),small=bump(1.86,2.2,fg);
    if(s<1.)glow(c,2.8,cold,.7*flash,0.,dg);
    else if(s<2.)glow(c,1.5,pale,.9*flash,3.,dg);
    else if(s<3.)glow(c,.8,pale,.9*small,0.,dg);
    else if(s<4.)glow(c,1.6,cold,.7*bump(1.92,2.88,fg),0.,dg);
    else if(s<5.)pool(goal+vec3(0.,.04,0.),6.4,cold,.30*smoothstep(.45,.9,fg)*(1.-ramp(1.4,1.75,fg)),0.,dg);
}
#endif
