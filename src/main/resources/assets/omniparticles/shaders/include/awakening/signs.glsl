// Each path's body, light and accent inks: soft, so they sit on any body material.
vec3 stInk(float path, float tone) {
    vec3 body, light, accent;
    if (path<.5) { body=vec3(.70,.78,.90); light=vec3(.92,.95,1.); accent=vec3(1.,.80,.42); }
    else if (path<1.5) { body=vec3(.30,.86,.80); light=vec3(.80,1.,.96); accent=vec3(1.,.96,.76); }
    else if (path<2.5) { body=vec3(.64,.54,1.); light=vec3(.88,.84,1.); accent=vec3(.56,.86,1.); }
    else if (path<3.5) { body=vec3(1.,.67,.32); light=vec3(1.,.90,.72); accent=vec3(.96,.96,.99); }
    else if (path<4.5) { body=vec3(.50,.86,.42); light=vec3(.86,1.,.68); accent=vec3(1.,.92,.46); }
    else { body=vec3(.90,.93,1.); light=vec3(1.); accent=vec3(.62,.80,1.); }
    return tone<.5 ? body : (tone<1.5 ? light : accent);
}
void stPaint(inout Bit bit, vec3 color, float glow, float alpha) {
    bit.color=color;
    bit.glow=glow;
    bit.alpha=alpha;
}
// The swing humanPose gives the limb under a point (voxel_morph_pose.h): the arms at x +-6 turn
// about y 23, the legs at x +-2 about y 12. `side` is the sign of the limb's x.
vec3 stLimb(StBody b, vec3 p, float side, bool leg) {
    if (!b.human) return p;
    float pivot=leg ? 12. : 23.;
    float swing=sin(b.stride)*(leg ? -side : side)*.69*b.speed;
    p.yz=turn(swing)*(p.yz-vec2(pivot,0.))+vec2(pivot,0.);
    return p;
}
// Segment k of `count` along an arc in the plane of two axes, from angle a0 to a1.
void stArc(inout Bit bit, vec3 c, vec3 u, vec3 v, float r, float a0, float a1, float k, float count,
           float width) {
    float t0=mix(a0,a1,k/count), t1=mix(a0,a1,(k+1.)/count);
    stroke(bit,c+(u*cos(t0)+v*sin(t0))*r,c+(u*cos(t1)+v*sin(t1))*r,width);
}
// Dash k of `count` round a flat circle; `fill` of each step is drawn.
void stDash(inout Bit bit, vec3 c, float r, float k, float count, float fill, float turned, float width) {
    float t0=turned+k/count*TAU, t1=t0+fill/count*TAU;
    stroke(bit,c+flatRing(t0,r),c+flatRing(t1,r),width);
}
// Arm k (0, 1) of a chevron with its tip at `at`, pointing along `dir`, opening across `side`.
void stChevron(inout Bit bit, vec3 at, vec3 dir, vec3 side, float len, float k, float width) {
    stroke(bit,at,at-dir*len*.8+side*(k<.5 ? 1. : -1.)*len*.6,width);
}
// ---- rank-five resident structures. age: seconds since the last change this kind reacts to.

// arms, 52 cubes: three lamellae over each elbow and two guard plates beside each forearm.
// b.x: 1 struck on the right, 2 on the left. The struck side closes first, plate by plate,
// then a light runs up that arm.
void stArmsResident(inout Bit bit, Fx f, StBody b) {
    float k=f.id;
    if (k>51.5) { bit.gone=true; return; }
    float s=k<25.5 ? -1. : 1.;
    float j=k<25.5 ? k : k-26.;
    float hit=f.state<.5 ? 0. : (f.state<1.5 ? -1. : 1.);
    float struck=abs(hit-s)<.5 ? 1. : 0.;
    float elbowX=b.side*.83;
    vec3 elbow=vec3(s*elbowX,b.shoulder*.84,0.);
    float outward=s>0. ? 0. : PI;
    if (j<11.5) {
        float plate=floor(j/4.), seg=mod(j,4.);
        float close=struck*smoothstep(.04*plate,.15+.04*plate,f.age)*(1.-smoothstep(.9,1.8,f.age));
        float spread=mix(1.2,2.35,close);
        float r=2.8+.22*plate;
        vec3 c=elbow+vec3(0.,1.45-1.45*plate,0.);
        float t0=outward-spread+2.*spread*seg/4., t1=outward-spread+2.*spread*(seg+1.)/4.;
        stroke(bit,stLimb(b,c+vec3(cos(t0)*r,0.,sin(t0)*r),s,false),
               stLimb(b,c+vec3(cos(t1)*r,0.,sin(t1)*r),s,false),.85);
        stPaint(bit,plate<.5 ? stInk(0.,2.) : mix(stInk(0.,0.),stInk(0.,1.),close),.45+.4*close,.95);
        return;
    }
    if (j<19.5) {
        float g=floor((j-12.)/4.), edge=mod(j-12.,4.);
        float close=struck*smoothstep(.05,.25,f.age)*(1.-smoothstep(.9,1.8,f.age));
        vec3 c=vec3(s*(elbowX+3.3),b.shoulder*(.66+.14*g),-.5+g);
        c.y+=.45*sin(f.time*1.7+g*2.1+s);
        c=stLimb(b,mix(c,elbow+vec3(s*3.,.6-1.2*g,-1.2),close*.7),s,false);
        float tilt=(.35+.9*close)*s;
        frame(bit,c,vec3(s*sin(tilt),0.,cos(tilt))*1.05,vec3(0.,1.55,0.),edge,.6);
        stPaint(bit,stInk(0.,1.),.5+.4*close,.9);
        return;
    }
    float n=j-20.;
    float lit=struck*smoothstep(n/6.-.12,n/6.,(f.age-.15)/.45)*(1.-smoothstep(.7,1.15,f.age));
    if (lit<.03) { bit.gone=true; return; }
    vec3 p=mix(elbow,vec3(elbow.x,b.shoulder+1.,0.),n/5.)+vec3(s*2.4,0.,0.);
    mote(bit,stLimb(b,p,s,false),1.);
    stPaint(bit,mix(stInk(0.,2.),vec3(1.),.4),1.,lit);
}

// motion, 28 cubes: a thin band wound round each calf with two loose ends, and a folding
// joint on the outside of each knee. Changing form (age) folds the bands like a bellows.
vec3 stBand(vec3 axis, float t, float fold, float s) {
    float a=t*1.25*TAU*s+.6;
    float r=2.9-fold*1.2*mod(floor(t*9.+.5),2.);
    return axis+vec3(cos(a)*r,mix(1.,5.6,t)*(1.-.45*fold),sin(a)*r);
}
void stMotionResident(inout Bit bit, Fx f, StBody b) {
    float k=f.id;
    if (k>27.5) { bit.gone=true; return; }
    float s=k<13.5 ? -1. : 1.;
    float j=k<13.5 ? k : k-14.;
    float fold=f.age<.6 ? sin(f.age/.6*PI) : 0.;
    vec3 axis=vec3(s*b.side*.28,0.,0.);
    if (j<8.5) {
        stroke(bit,stLimb(b,stBand(axis,j/9.,fold,s),s,true),stLimb(b,stBand(axis,(j+1.)/9.,fold,s),s,true),.7);
        stPaint(bit,stInk(1.,0.),.5,.92);
        return;
    }
    if (j<10.5) {
        float n=j-9.;
        vec3 top=stBand(axis,1.,fold,s);
        float flap=sin(f.time*7.+n*1.3+s)*(.4+.8*b.speed);
        vec3 a=top+vec3(0.,0.,n*1.6), c=top+vec3(s*.3,-.3+flap*.5,(n+1.)*1.6+.8*b.speed);
        stroke(bit,stLimb(b,a,s,true),stLimb(b,c,s,true),.55);
        stPaint(bit,stInk(1.,1.),.55,.85);
        return;
    }
    float n=j-11.;
    float bend=.55+.45*sin(b.stride)*b.speed;
    vec3 base=vec3(s*(b.side*.28+2.3),6.2,-.6);
    vec3 p0=base+vec3(s*mod(n,2.)*.9*bend,n*.8,0.), p1=base+vec3(s*mod(n+1.,2.)*.9*bend,(n+1.)*.8,0.);
    stroke(bit,stLimb(b,p0,s,true),stLimb(b,p1,s,true),.6);
    stPaint(bit,stInk(1.,2.),.6,.9);
}

// law, 48 cubes: an engraved ring round the waist that turns one way (24 dashes, 4 ticks with
// the one ahead longer, 3 riding chevrons) and two square planes layered behind the shoulders,
// each with an arrow etched on it.
void stLawResident(inout Bit bit, Fx f, StBody b) {
    float k=f.id;
    if (k>47.5) { bit.gone=true; return; }
    vec3 c=vec3(0.,b.shoulder*.6,0.);
    float R=b.side*1.5;
    float spin=f.time*.35;
    if (k<23.5) {
        stDash(bit,c,R,k,24.,.62,spin,.6);
        stPaint(bit,stInk(2.,0.),.5,.85);
        return;
    }
    if (k<27.5) {
        float n=k-24.;
        vec3 d=flatRing(n*PI*.5-PI*.5,1.);
        stroke(bit,c+d*(R-.6),c+d*(R+(n<.5 ? 2.6 : 1.5)),.6);
        stPaint(bit,stInk(2.,2.),.7,.95);
        return;
    }
    if (k<33.5) {
        float n=floor((k-28.)/2.), e=mod(k-28.,2.);
        float a=spin*2.+n*TAU/3.;
        stChevron(bit,c+flatRing(a,R),flatRing(a+PI*.5,1.),flatRing(a,1.),1.4,e,.55);
        stPaint(bit,stInk(2.,1.),.65,.9);
        return;
    }
    float n=floor((k-34.)/7.), e=mod(k-34.,7.);
    vec3 at=vec3((n-.5)*2.2,b.shoulder+1.2-n*1.6+.35*sin(f.time*1.3+n*2.),b.back+2.2+n*1.5);
    float tilt=n<.5 ? .28 : -.28;
    vec3 right=vec3(cos(tilt),sin(tilt),0.)*1.5, top=vec3(-sin(tilt),cos(tilt),0.)*1.5;
    if (e<3.5) frame(bit,at,right,top,e,.55);
    else if (e<4.5) stroke(bit,at-top*.55,at+top*.55,.45);
    else stChevron(bit,at+top*.6,normalize(top),normalize(right),.9,e-5.,.45);
    stPaint(bit,e<3.5 ? stInk(2.,1.) : stInk(2.,2.),.55,.9);
}

// craft, 36 cubes: five tool plates on an arc behind the waist, each with its own mark, on a
// thin belt. b.x 1 while a device is out: the plates tip over flat, the outer ones lift.
void stCraftResident(inout Bit bit, Fx f, StBody b) {
    float k=f.id;
    if (k>35.5) { bit.gone=true; return; }
    float u=f.state>.5 ? smoothstep(0.,.6,f.age) : 1.-smoothstep(0.,.45,f.age);
    float y=b.shoulder*.58;
    float R=b.back+3.4+2.6*u;
    float fan=mix(.5,.72,u);
    if (k<29.5) {
        float n=floor(k/6.), e=mod(k,6.);
        float a=PI*.5+(n-2.)*fan;
        vec3 radial=flatRing(a,1.), tangent=flatRing(a+PI*.5,1.);
        vec3 at=vec3(0.,y,0.)+radial*R;
        at.y+=u*(abs(n-2.)>1.5 ? 3.2 : (abs(n-2.)>.5 ? 1.2 : 0.))+.25*sin(f.time*1.5+n);
        vec3 top=normalize(mix(vec3(0.,1.,0.),radial,u*.85))*1.5;
        vec3 right=tangent*1.05;
        if (e<3.5) {
            frame(bit,at,right,top,e,.45);
            stPaint(bit,stInk(3.,0.),.45+.3*u,.9);
            return;
        }
        float m=e-4.;
        vec3 p0=at-top*.6, p1=at+top*.6;
        if (n<.5) { if (m>.5) { bit.gone=true; return; } }
        else if (n<1.5) { if (m>.5) { p0=at-right*.6; p1=at+right*.6; } }
        else if (n<2.5) { p0=at+right*(m<.5 ? -.55 : .55)-top*.35; p1=at+top*.5; }
        else if (n<3.5) {
            if (m>.5) { mote(bit,at+top*.55,.7); stPaint(bit,stInk(3.,2.),.6,.95); return; }
            p0=at-right*.6; p1=at+right*.6;
        } else {
            p0=at-right*.55+top*(m<.5 ? -.55 : .55);
            p1=at+right*.55+top*(m<.5 ? .55 : -.55);
        }
        stroke(bit,p0,p1,.45);
        stPaint(bit,stInk(3.,2.),.6,.95);
        return;
    }
    stArc(bit,vec3(0.,y-1.6,0.),vec3(1.,0.,0.),vec3(0.,0.,1.),R-.6,PI*.5-2.3*fan,PI*.5+2.3*fan,k-30.,6.,.45);
    stPaint(bit,stInk(3.,1.),.35,.75);
}

// bio, up to 30 cubes: two feelers from the brow always; then by b.x (1 glide, 2 swim, 3 leap)
// a thread streaming from each wrist, a dorsal fin and forearm fins, or a spring round each
// calf. age: seconds since that set took over, so a new set unfolds. A membrane is left out:
// decorative wing art comes from the user.
void stBioResident(inout Bit bit, Fx f, StBody b) {
    float k=f.id;
    float trait=f.state;
    float grow=smoothstep(0.,.5,f.age);
    if (k<13.5) {
        float s=k<6.5 ? -1. : 1., j=k<6.5 ? k : k-7.;
        vec3 base=vec3(s*1.5,b.top+2.,-3.5);
        vec3 sway=vec3(s*.4*sin(f.time*2.2+s),.3*sin(f.time*3.1),0.);
        vec3 mid=base+vec3(s*1.2,4.2,.6), tip=base+vec3(s*2.9,5.8,3.4)+sway;
        if (j<5.5) {
            stroke(bit,arc(base,mid,tip,j/6.),arc(base,mid,tip,(j+1.)/6.),.5);
            stPaint(bit,stInk(4.,0.),.5,.92);
        } else {
            mote(bit,tip,1.1);
            stPaint(bit,stInk(4.,2.),.9,1.);
        }
        return;
    }
    float j=k-14.;
    if (trait<.5 || trait>3.5) { bit.gone=true; return; }
    if (trait<1.5) {
        if (j>7.5) { bit.gone=true; return; }
        float s=j<3.5 ? -1. : 1., n=mod(j,4.);
        vec3 wrist=vec3(s*(b.side*.83+.6),b.shoulder*.6,0.);
        vec3 mid=wrist+vec3(s*1.8,.6,4.4*grow), end=wrist+vec3(s*2.6,-.6+.5*sin(f.time*4.+s),8.4*grow);
        stroke(bit,stLimb(b,arc(wrist,mid,end,n/4.),s,false),stLimb(b,arc(wrist,mid,end,(n+1.)/4.),s,false),.45);
        stPaint(bit,stInk(4.,1.),.55,.85);
        return;
    }
    if (trait<2.5) {
        if (j>8.5) { bit.gone=true; return; }
        if (j<4.5) {
            vec3 low=vec3(0.,13.5,b.back+.2), high=vec3(0.,23.,b.back+.4);
            vec3 peak=vec3(0.,20.5,b.back+.4+3.8*grow);
            if (j<.5) stroke(bit,low,peak,.55);
            else if (j<1.5) stroke(bit,peak,high,.55);
            else {
                float t=(j-1.)/4.;
                vec3 root=mix(low,high,t);
                vec3 edge=t<.7 ? mix(low,peak,t/.7) : mix(peak,high,(t-.7)/.3);
                stroke(bit,root,mix(root,edge,.85)+vec3(.35*sin(f.time*3.+j),0.,0.),.4);
            }
            stPaint(bit,j<1.5 ? stInk(4.,0.) : stInk(4.,1.),.5,.9);
            return;
        }
        float s=j<6.5 ? -1. : 1., n=mod(j-5.,2.);
        vec3 a=vec3(s*(b.side*.83+2.),b.shoulder*.72,0.);
        vec3 tip=a+vec3(s*1.8,-1.5,1.6*grow), end=vec3(s*(b.side*.83+2.),b.shoulder*.58,.4);
        stroke(bit,stLimb(b,n<.5 ? a : tip,s,false),stLimb(b,n<.5 ? tip : end,s,false),.5);
        stPaint(bit,stInk(4.,0.),.5,.9);
        return;
    }
    if (j>15.5) { bit.gone=true; return; }
    float s=j<7.5 ? -1. : 1., n=mod(j,8.);
    float press=(.78+.22*sin(b.stride*2.)*b.speed)*grow;
    vec3 axis=vec3(s*b.side*.28,0.,0.);
    float t0=n/8., t1=(n+1.)/8.;
    vec3 p0=axis+vec3(cos(t0*1.75*TAU)*2.9,mix(.5,5.2*press,t0),sin(t0*1.75*TAU)*2.9);
    vec3 p1=axis+vec3(cos(t1*1.75*TAU)*2.9,mix(.5,5.2*press,t1),sin(t1*1.75*TAU)*2.9);
    stroke(bit,stLimb(b,p0,s,true),stLimb(b,p1,s,true),.55);
    stPaint(bit,stInk(4.,2.),.55,.9);
}

// echo, 27 cubes: three small detached chips circling at the shoulders, each tied back to the
// chest by a thin dotted line.
void stEchoResident(inout Bit bit, Fx f, StBody b) {
    float k=f.id;
    if (k>26.5) { bit.gone=true; return; }
    float n=k<11.5 ? floor(k/4.) : floor((k-12.)/5.);
    float a=f.time*.45+n*TAU/3.;
    vec3 chip=vec3(0.,b.shoulder*.95+1.1*sin(f.time*1.1+n*2.),0.)+flatRing(a,b.side*1.35);
    if (k<11.5) {
        vec3 tangent=flatRing(a+PI*.5,1.);
        frame(bit,chip,normalize(tangent+vec3(0.,1.,0.))*1.25,normalize(vec3(0.,1.,0.)-tangent)*1.25,mod(k,4.),.45);
        stPaint(bit,stInk(5.,0.),.6,.95);
        return;
    }
    float d=mod(k-12.,5.);
    vec3 chest=vec3(0.,b.shoulder*.86,0.)+flatRing(a,2.2);
    mote(bit,mix(chest,chip,(d+.5)/5.5),.55);
    stPaint(bit,stInk(5.,2.),.5,.75);
}
