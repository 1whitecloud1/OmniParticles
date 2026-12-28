// 临界湮灭, main world. Grains drawn from the body run in two counter-rotating collider rings.
// The beam peels grains off its prey, the second key drives them back in as needles, and in the
// finale both rings close on the target, whose shell collapses into a hole with an accretion disc.
// Flakes of the common batches:
//      0 rings 5760 | 5760 their cores 1728 | 7488 comets 288
//   7776 beam: helix 1440, ring at its end 120, two wires
//   7776 finale, closing in: rotors 576, arcs 88, shots 460
//   7776 finale, collapse: shell 4200, hole 1560, photon ring 900, disc 1440, tracks 1200,
//        splinters 178, loops 728, inflow 79, last sparks 60
// A target draw holds what circles, pierces and leaves one mob.
const vec3 EMBER=vec3(1.,.1011,.0329),MOLTEN=vec3(1.,.5480,.3636),SILVER=vec3(.5924,.6253,.68);
const vec3 SCORCH=vec3(1.,.0846,.0152),GOLD=vec3(1.,.673,.3686),GUNMETAL=vec3(.0189,.022,.029);
void openRoute(){}
vec3 centreAt(){return vec3(goal.x,max(goal.y,1.3),goal.z);}
// The server aims at the eyes. The effects turn about the chest.
vec3 preyAt(){return mark3-vec3(0.,.52,0.);}
vec2 aimAt(){
    vec2 v=centreAt().xz;
    float l=length(v);
    return l>.8?v/l:vec2(0.,1.);
}
vec4 across(){vec2 v=aimAt();return ry(atan(v.x,v.y));}
float formed(){return min(ramp(0.,1.1,vmT),folded());}
float returning(){return inOutCubic(ramp(2.,2.9,finaleAge()));}
void ringFrame(float b,out vec3 c,out vec4 q,out float R,out float phi,out float power){
    vec3 home=vec3(0.,.95,0.);
    vec4 rest=b<.5?vec4(0.,0.,0.,1.):rz(.3141593);
    float fg=finaleAge(),rush=0.;
    c=home;
    q=rest;
    R=b<.5?2.2:2.65;
    power=1.+1.6*step(0.,primaryAge())*exp(-2.5*max(0.,primaryAge()));
    if(fg>=0.){
        float u=inOutCubic(ramp(.1,b<.5?.5:.58,fg)),back=returning(),d=max(0.,fg-2.);
        vec2 v=aimAt();
        c=mix(mix(home,centreAt()+vec3(v.x,0.,v.y)*(b<.5?-2.1:2.1),u),home,back);
        c.y+=3.4*sin(u*PI)*(1.-back)*b-.12*sin(back*PI);
        q=qlerp(qlerp(rest,qmul(across(),rx(PI*.5)),u),rest,back);
        R=mix(mix(R,1.45,u),R,back);
        rush=fg<.9?8.*fg*fg*fg/2.43:2.4+8.*(fg-.9)-3.5*d*d;
        power=1.03+1.24*sat(fg/.9)*(1.-sat((fg-1.)/.6));
    }
    phi=(b<.5?1.35:-1.05)*(vmT+rush);
}
vec3 onRing(vec3 c,vec4 q,float R,float a){return c+qrot(q,vec3(R*cos(a),0.,R*sin(a)));}
bool ringsAway(){float fg=finaleAge();return fg>1.1&&fg<2.19;}
float cometAngle(float b,float phi,float n,float m){return phi*4.2+n*TAU/3.-m*.035*(b<.5?1.:-1.);}
// Beam from the hand to the end of the ray.
void beamFrame(out vec3 a,out vec3 b,out float fade,out float reach){
    float t=primaryAge(),u=ramp(1.,1.35,t);
    a=handAt(0.,0.);
    vec3 d=goal-a;
    float l=max(.01,length(d));
    reach=outExpo(t/.12);
    fade=t<0.?0.:1.-u*u;
    b=a+d*(l-min(.28,l*.2))/l*reach;
}
#ifdef VM_FLAKE
void ringFlake(float s,vec2 dg){
    if(ringsAway())return;
    vec3 c;
    vec4 q;
    float R,phi,power,b=step(2880.,s),k=s-2880.*b,g=floor(k/6.),n=floor(g/12.),j=g-12.*n,sg=b<.5?1.:-1.;
    ringFrame(b,c,q,R,phi,power);
    vec4 h=h14(g+4000.*b);
    float even=1.-mod(n,2.),tj=mod(j,3.)-1.,rj=mod(floor(j/3.),2.)-.5,aj=floor(j/6.)-.5;
    float form=formed(),u=form<1.?outCubic(sat((form-n/40.*.52-h.x*.05)/.42)):1.;
    if(u<=0.)return;
    float rho=mix(.14,R+rj*.094,u),a=(n+tj*.27)/40.*TAU+phi+(1.-u)*2.4*sg,y=mix((h.y-.5)*.3,aj*.094,u);
    vec3 p=c+qrot(q,vec3(rho*cos(a),y,rho*sin(a)));
    if(p.y<.06)return;
    float size=.0272*nearBy(p,.6,2.4),keep=1.;
    if(ownEyes()){
        // In the player's own view the arc ahead grows finer, the aim stays clear by itself.
        float front=smoothstep(.45,.85,p.z/(length(p.xz)+.0001));
        size*=1.-.58*front;
        keep=1.-.45*front;
    }
    vec3 lit=b<.5?EMBER:MOLTEN;
    mote(s,p,vec3(0.),size,HALO,.094,0.,mix(lit,SILVER,.41*(1.-even)),mix(.49,.97,even)*(rj<0.?1.:.59)*power*keep+(1.-u)*.64,u,dg);
}
void coreFlake(float s,vec2 dg){
    float form=ramp(.55,1.,formed());
    if(form<=0.||ringsAway())return;
    vec3 c;
    vec4 q;
    float R,phi,power;
    if(s>=1728.){
        // Three comets on every ring.
        float g=floor((s-1728.)/6.),b=step(24.,g),n=floor((g-24.*b)/8.),m=g-24.*b-8.*n;
        ringFrame(b,c,q,R,phi,power);
        vec3 p=onRing(c,q,R,cometAngle(b,phi,n,m));
        mote(s,p,vec3(0.),.085*(1.-m*.09)*nearBy(p,.6,2.4),HALO,.035,0.,MOLTEN,(3.6-m*.36)*power*form,1.,dg);
        return;
    }
    float g=floor(s/6.),b=step(144.,g),k=g-144.*b;
    ringFrame(b,c,q,R,phi,power);
    float a=(k+.5)/144.*TAU;
    vec3 p=onRing(c,q,R,a),d=qrot(q,vec3(-sin(a),0.,cos(a)))*R*TAU/144.;
    if(p.y<.06)return;
    mote(s,p,d,.014,DUST,.024,0.,b<.5?EMBER:MOLTEN,(b<.5?.95:.65)*power,form,dg);
}
void beamFlake(float s,vec2 dg){
    float t=primaryAge(),fade,reach;
    if(t<0.||t>=1.35)return;
    vec3 a,b;
    beamFrame(a,b,fade,reach);
    vec3 d=b-a;
    float L=length(d);
    if(L<.02)return;
    d/=L;
    vec3 n1=normalize(cross(d,abs(d.y)>.9?vec3(1.,0.,0.):vec3(0.,1.,0.))),n2=cross(d,n1);
    if(s<1440.){
        float g=floor(s/6.),k=floor(g/2.),st=g-2.*k,ds=max(.075,L/120.),x=k*ds+mod(vmT*3.,ds);
        if(x>L)return;
        float w=x*7.5-vmT*16.+st*PI,r=.17*fade*(.75+.25*sin(x*3.-vmT*9.));
        vec3 p=a+d*x+n1*cos(w)*r+n2*sin(w)*r;
        mote(s,p,d,.022*nearBy(p,.8,3.),CLAW,.061,.03,st<.5?EMBER:SILVER,st<.5?1.7:.95,fade,dg);
    }else if(s<1560.){
        if(reach<.95)return;
        float k=floor((s-1440.)/6.),w=k/20.*TAU+vmT*9.,r=.32+.06*sin(vmT*20.+k);
        mote(s,b+n1*cos(w)*r+n2*sin(w)*r,vec3(0.),.075,HALO,.03,0.,MOLTEN,2.4*fade,1.,dg);
    }else if(s<1561.)wire(a,b,.05*fade,MOLTEN*3.4,dg);
}
// The grains of one mob, first round the bubble tracks of a chamber, then floating about it.
vec3 shed(float id,float a){
    vec4 h=h14(id*1.7+11.),g=h14(id*2.3+57.);
    float sg=h.y<.5?1.:-1.,k=1.-exp(-a*2.6),R=mix(.3,.8+.9*h.w,k),th=h.x*TAU+(1.6+h.z*1.4)*sg*a;
    float curl=.32*exp(-a*2.2),w=g.z*TAU+a*15.*sg;
    return vec3(R*cos(th)+curl*cos(w),mix((g.y-.5)*1.3,(g.x-.3)*1.5,k)+curl*sin(w)*.6+.06*sin(a*1.9+id),R*sin(th)+curl*sin(w));
}
void preyFlake(float s,vec2 dg){
    vec3 c=preyAt();
    float one=primaryAge()-.04*markIndex,two=secondaryAge()-.03*markIndex;
    if(actionId()==1.&&one<0.||actionId()==2.&&two<0.||actionId()==0.||actionId()==3.)return;
    bool second=actionId()==2.;
    if(s<504.){
        float k=floor(s/6.),a=one-.12-.0101*k;
        if(second||a<0.)return;
        mote(s+markIndex*504.,c+shed(k+markIndex*131.,a),vec3(0.),.046,HALO,.089,0.,mod(k,4.)<.5?MOLTEN:EMBER,.75+2.*exp(-a*1.5),1.-ramp(1.22,1.4,one),dg);
    }else if(s<1008.){
        // Their trails, for a second.
        float i=s-504.,k=floor(i/6.),j=i-6.*k+1.,a=one-.12-.0101*k,back=a-.03*j;
        if(second||back<0.||a>1.1)return;
        vec3 o=shed(k+markIndex*131.,back),v=o-shed(k+markIndex*131.,back-.02);
        streak(c+o,v,.10,.012,EMBER*(1.9-j*.24)*(1.-a/1.1),dg);
    }else if(s<2016.){
        // Two orbits that keep the prey; the second key pulls them in.
        float g=floor((s-1008.)/6.),j=step(84.,g),k=g-84.*j;
        float r=second?1.3*(1.-.84*smoothstep(.04,.32,two)):.51+.79*smoothstep(.11,.84,one);
        float on=second?1.-smoothstep(.42,.94,two):ramp(0.,.19,one)*(1.-ramp(1.22,1.4,one));
        if(on<.002)return;
        float a=vmT*(j<.5?-2.1:2.1)+4.75*k/84.;
        vec3 p=c+qrot(qmul(rz(j<.5?-.628:.628),rx(.838)),vec3(cos(a),sin(a),0.)*r*(j<.5?.84:1.));
        if(p.y<.1)return;
        mote(s,p,vec3(0.),.032*(mod(k,7.)<.5?1.44:1.),HALO,.077,0.,j<.5?GOLD:SCORCH,.95*on,sat(1.6*on),dg);
    }else if(!second)return;
    else if(s<2100.){
        // Every loose grain draws back a hand's breadth, then drives home.
        float k=s-2016.;
        if(two>.32)return;
        vec3 o=shed(k+markIndex*131.,.45+.4*h11(k+3.)),d=-normalize(o);
        float u=two<.12?outCubic(two/.12):0.,v=inExpo((two-.12)/.2),L=two<.12?mix(.066,.55,u):mix(.55,.3,v);
        streak(c+(two<.12?o-d*.2*u:mix(o-d*.2,vec3(0.),v)),d,L,.035,MOLTEN*2.8,dg);
    }else if(s<2118.){
        float u=1.-smoothstep(.04,.32,two);
        if(two>.33)return;
        vec3 d=fib((s-2100.)*13.,240.);
        wire(c+d*u*3.26,c+d*u*2.54,.033,GOLD*1.42,dg);
    }else if(s<2142.){
        float t=two-.30;
        if(t<0.||t>.45)return;
        vec3 d=fib(mod((s-2118.)*13.+markIndex*7.,240.),240.);
        streak(c+d*1.3*outCubic(t/.45),d,.12,.05,MOLTEN*1.8*(1.-t/.45),dg);
    }else if(s<2274.)debris(s+markIndex*37.,c,two-.31,8.04,7.1,GOLD,dg);
}
vec3 boltAt(float i,float seed,vec3 x,vec3 y){
    float u=i/22.,f=length(y-x)*sin(PI*u)*.11;
    return mix(x,y,u)+(h14(i*3.1+seed*35.+floor(vmT*18.)*9.37).xyz-.5)*f;
}
void closingFlake(float s,vec2 dg){
    float fg=finaleAge();
    vec3 X=centreAt();
    vec2 v=aimAt();
    vec3 way=vec3(v.x,0.,v.y);
    if(s<576.){
        // Toothed wheels turn up on both sides of the target.
        float j=step(288.,s),i=s-288.*j,sg=j<.5?-1.:1.,on=smoothstep(.09,.57,fg),r=1.75;
        if(on<.004)return;
        vec3 p=X+way*sg*2.1,hot=j<.5?SCORCH:GOLD;
        vec4 q=qmul(across(),rz(fg*.7156));
        if(i<144.){
            float n=floor(i/3.),a=n*TAU/48.+fg*sg*2.4,big=step(mod(n,4.),.5),z=.2;
            block(p+qrot(q,vec3(cos(a),sin(a),0.)*r),qmul(q,rz(a)),vec3(z*mix(.62,1.55,big),z*.85,z)*.5,i-3.*n,GUNMETAL,hot*mix(.07,.72,big)*on,1.6,dg);
        }else if(i<160.){
            float n=(i-144.)*3.,a=n*TAU/48.+fg*sg*2.4;
            vec3 u=qrot(q,vec3(cos(a),sin(a),0.)),w=qrot(q,vec3(-sin(a),cos(a),0.));
            streak(p+u*1.16*r,w,r*.17,.023,hot*on*(.47+.38*cos(n+fg*6.)),dg);
        }else{
            float k=i-160.,outer=step(64.,k),n=k-64.*outer,a=n*TAU/64.,b=a+TAU/64.,R=r*(1.+.13*outer);
            wire(p+qrot(q,vec3(cos(a),sin(a),0.)*R),p+qrot(q,vec3(cos(b),sin(b),0.)*R),mix(.028,.014,outer),(outer>.5?SCORCH:hot)*on*mix(1.13,1.,outer),dg);
        }
        return;
    }
    s-=576.;
    if(s<88.){
        if(fg<.54)return;
        float j=floor(s/22.),i=s-22.*j,on=bump(.48,.97,fg);
        vec3 a=X+way*(mod(j,2.)<.5?-2.1:2.1);
        wire(boltAt(i,j,a,X),boltAt(i+1.,j,a,X),j<1.5?.030:.016,GOLD*1.6*on,dg);
        return;
    }
    s-=88.;
    float u=ramp(.52,.9,fg);
    u*=u;
    if(u<=0.)return;
    float j=mod(s,2.),sg=j<.5?1.:-1.,n=floor(s/2.);
    vec3 from=X-way*sg*2.1,head=mix(from,X,u),d=head-from;
    if(n<1.)wire(from,head,.06,(j<.5?EMBER:SILVER)*2.2,dg);
    else if(n<157.){
        // A bunch of particles on its way in.
        float id=floor((n-1.)/6.);
        vec3 r=h13(id*3.1+j*50.+21.)-.5;
        mote(s,head+r*.3*(1.-u*.6),vec3(0.),.075,HALO,.04,0.,MOLTEN,2.6,1.,dg);
    }else if(n<229.){
        float id=floor((n-157.)/6.),x=id*.18+mod(fg*9.,.18),a=x*6.+fg*30.*sg;
        if(x>length(d))return;
        mote(s,from+way*sg*x+vec3(cos(a)*.13,sin(a)*.13,0.),vec3(0.),.06,HALO,.03,0.,j<.5?EMBER:SILVER,1.9,1.,dg);
    }
}
// Bubble-chamber tracks: spirals that tighten the longer they run.
vec3 trackAt(float x,float turn0,float R,float hand2,float rise){
    const float b=.36;
    float most=R*2.952,w=min(x/most,.985),a=-log(1.-w)/b,r=R*(1.-w);
    vec2 o=vec2(cos(turn0),sin(turn0))*R,p=vec2(cos(turn0+a*hand2),sin(turn0+a*hand2))*r;
    return vec3(p.x-o.x,rise*(1.-exp(-x*.5)),p.y-o.y);
}
void collapseFlake(float s,vec2 dg){
    float fg=finaleAge(),k;
    vec3 X=centreAt();
    if(s<4200.){
        if(fg>=1.45)return;
        // The shell swells for a sixth of a second and falls back into its middle.
        k=floor(s/3.);
        float rho=2.5*outExpo(ramp(.9,1.07,fg))-1.35*back2(ramp(1.07,1.42,fg)),hot=1.-ramp(.95,1.35,fg),pale=step(mod(k,3.),.5);
        vec3 p=X+floor(fib(k,1400.)*rho/.13+.5)*.13;
        if(p.y<.05)return;
        block(p,vec4(0.,0.,0.,1.),vec3(.05),s-3.*k,GUNMETAL*.5,mix(EMBER*(.30+1.2*hot),MOLTEN*(.42+1.9*hot),pale),1.5,dg);
        return;
    }
    s-=4200.;
    float rb=1.26*outBack(ramp(1.25,1.45,fg))*(1.-back2(ramp(2.3,2.8,fg)));
    bool hole=fg>1.25&&fg<2.85&&rb>.02;
    if(s<1560.){
        if(!hole)return;
        k=floor(s/3.);
        vec3 p=X+floor(fib(k,520.)*rb/.1+.5)*.1;
        block(p,vec4(0.,0.,0.,1.),vec3(.0475),s-3.*k,vec3(.0008,.0005,.0005),EMBER*.0035,9.,dg);
        return;
    }
    s-=1560.;
    if(s<900.){
        if(!hole)return;
        k=floor(s/6.);
        float a=k/150.*TAU+fg*7.,r=rb*1.42+.04*sin(k*1.7);
        mote(s,X+qrot(rx(PI*.5-.25),vec3(cos(a),0.,sin(a))*r),vec3(0.),.075,HALO,.045,0.,mod(k,4.)<.5?MOLTEN:EMBER,.8+2.6*(.55+.45*sin(a)),1.,dg);
        return;
    }
    s-=900.;
    if(s<1440.){
        k=floor(s/6.);
        vec4 h=h14(k*7.+3.);
        float age=fg-1.2-h.x*.3,r=(1.6+h.y*3.2)*exp(-age*1.1)+rb*1.05;
        if(!hole||age<0.||r<rb*1.08)return;
        float a=h.z*TAU+age*2.6/pow(max(.35,r),1.2);
        vec3 p=X+vec3(r*cos(a),(h.w-.5)*.17*r,r*sin(a));
        if(p.y<.06)return;
        mote(s,p,vec3(-sin(a),0.,cos(a)),.07,WING,.08,1.6,mix(EMBER,MOLTEN,.3*step(.7,h.x)),1.8*sat(1.5/r),1.,dg);
        return;
    }
    s-=1440.;
    if(s<1200.){
        k=floor(s/40.);
        vec4 h=h14(k*5.+51.);
        float age=fg-.92,i=s-40.*k,R=.75+1.9*h.y,head=min(age*(7.+h.z*6.),R*2.9),hand2=h.w<.5?1.:-1.;
        if(age<0.||fg>2.6)return;
        float a=i/40.*head,b=(i+1.)/40.*head,rise=((h.x-.5)*2.2),f=exp(-(head-b)*.16),kind=mod(k,3.);
        vec3 p=X+trackAt(a,h.x*TAU*3.,R,hand2,rise),q=X+trackAt(b,h.x*TAU*3.,R,hand2,rise);
        if(min(p.y,q.y)<.05)return;
        wire(p,q,.030*(.55+.45*f),(kind<.5?EMBER:kind<1.5?SILVER:MOLTEN)*(kind>.5&&kind<1.5?.7:1.5)*f*(1.-ramp(1.9,2.6,fg)),dg);
        return;
    }
    s-=1200.;
    if(s<178.){debris(s,X,fg-.91,10.,7.8,GOLD,dg);return;}
    s-=178.;
    float z=smoothstep(1.17,1.46,fg)*(1.-smoothstep(2.31,2.87,fg)),r=1.31*z;
    vec4 q=qmul(rz(-.2793),rx(1.2566));
    if(s<728.){
        if(z<=.005)return;
        if(s<480.){
            // Partial loops of the disc.
            float j=floor(s/40.),i=s-40.*j,lo=fg*(1.5+j*.16)+j*2.4,da=(3.6+j*.05)/40.,R=r*(1.17+.094*j);
            float a=lo+i*da,b=a+da;
            wire(X+qrot(q,vec3(cos(a),sin(a),0.)*R),X+qrot(q,vec3(cos(b),sin(b),0.)*R),.015+r*.012,(mod(j,4.)<.5?GOLD:SCORCH)*z*(.82-.045*j)*1.15,dg);
        }else if(s<528.){
            float a=(s-480.)*TAU/48.,b=a+TAU/48.;
            wire(X+qrot(across(),vec3(cos(a),sin(a),0.)*r*1.025),X+qrot(across(),vec3(cos(b),sin(b),0.)*r*1.025),.049,GOLD*z*1.45,dg);
        }else{
            float j=s-528.,a=j*2.39+fg*1.91;
            vec2 h=h14(j+330.).xy;
            float R=r*(1.21+h.x*1.64);
            vec3 p=X+qrot(q,vec3(cos(a)*R,sin(a)*R,(h.y-.5)*.37));
            streak(p,qrot(q,vec3(-sin(a),cos(a),0.)),r*.24,.019,(mod(j,8.)<.5?GOLD:SCORCH)*z*.75,dg);
        }
        return;
    }
    s-=728.;
    if(s<79.){
        if(z<=.005)return;
        float u=fract(fg*.89+h11(s*3.7+26.)),R=1.46+(1.-u)*4.19,a=s*2.399+u*2.51;
        vec3 p=X+vec3(cos(a)*R,(h11(s*2.9+42.)-.23)*3.37*(1.-u),sin(a)*R);
        if(p.y<.05)return;
        streak(p,X-p,.36*u+.06,.036,(mod(s,4.)<.5?GOLD:SCORCH)*z*.95,dg);
        return;
    }
    s-=79.;
    if(s<60.&&fg>2.6&&fg<3.1){
        float u=ramp(2.6,3.1,fg);
        vec3 d=fib(s*4.,240.);
        if((X+d*(.3+u*5.)).y>.05)streak(X+d*(.3+u*5.),d,.14,.045,MOLTEN*2.5*(1.-u),dg);
    }
}
void riteFlake(float s,vec2 dg){
    if(forTarget()){preyFlake(s,dg);return;}
    if(vmBatch>1.5)return;
    if(s<5760.){ringFlake(s,dg);return;}
    if(s<7776.){coreFlake(s-5760.,dg);return;}
    s-=7776.;
    if(actionId()==1.)beamFlake(s,dg);
    else if(actionId()==3.){
        if(hold<.9)closingFlake(s,dg);
        else collapseFlake(s,dg);
    }
}
#endif
#ifdef VM_LIGHT
void riteLight(float s,vec2 dg){
    const vec3 warm=vec3(1.,.42,.22),pale=vec3(1.,.74,.54);
    float fg=finaleAge();
    if(forTarget()){
        vec3 c=preyAt();
        float one=primaryAge()-.04*markIndex,two=secondaryAge()-.03*markIndex-.31,v=0.;
        if(actionId()==1.&&one>=0.&&one<1.35)v=.75*bump(0.,1.26,one);
        if(actionId()==2.&&two>=0.&&two<.86)v=1.-smoothstep(.02,.79,two);
        if(v<=.003)return;
        if(s<1.)glow(c,1.15,pale,.8*v,3.,dg);
        else if(s<2.)flare(c,3.1,.035,pale,.85*v,dg);
        else if(s<3.)glow(c,1.5,warm,.55*v,0.,dg);
        else if(s<4.)glow(c,.42,pale,.9*v,0.,dg);
        return;
    }
    if(s<24.){
        float form=ramp(.55,1.,formed());
        if(form<=0.||ringsAway())return;
        vec3 c;
        vec4 q;
        float R,phi,power,b=step(12.,s),k=s-12.*b,n=floor(k/4.),m=k-4.*n;
        ringFrame(b,c,q,R,phi,power);
        vec3 p=onRing(c,q,R,cometAngle(b,phi,n,m*2.6));
        glow(p,(.46-.075*m)*(ownEyes()?.45:1.),mix(warm,pale,.35+.25*b),(.62-.14*m)*form*min(1.5,power)*wideShare(),0.,dg);
        return;
    }
    s-=24.;
    if(s<48.){
        // The rings glow along their whole length, a warm haze between the grains.
        float form=ramp(.55,1.,formed());
        if(form<=0.||ringsAway())return;
        vec3 c;
        vec4 q;
        float R,phi,power,b=step(24.,s),k=s-24.*b;
        ringFrame(b,c,q,R,phi,power);
        glow(onRing(c,q,R,(k+.5)*TAU/24.+phi),.52,mix(warm,pale,.5*b),.085*form*min(1.8,power)*(ownEyes()?.4:1.),0.,dg);
        return;
    }
    s-=48.;
    if(s<8.){
        float t=primaryAge(),fade,reach;
        if(t<0.||t>=1.35)return;
        vec3 a,b;
        beamFrame(a,b,fade,reach);
        float k=bump(0.,1.26,t);
        if(s<1.)tube(a,b,.085*fade,pale,.85*fade,5.,dg);
        else if(s<2.)tube(a,b,.24*fade,warm,.36*fade*wideShare(),5.,dg);
        else if(s<3.)glow(a,.40,pale,.6*k,3.,dg);
        else if(s<4.)glow(b,.75,warm,.7*k,0.,dg);
        else if(s<5.)glow(b,.85,pale,.75*k,3.,dg);
        else if(s<6.)flare(b,1.9,.03,pale,.6*k,dg);
        return;
    }
    s-=8.;
    if(fg<0.)return;
    vec3 X=centreAt();
    vec2 v=aimAt();
    float into=ramp(.52,.9,fg);
    into*=into;
    if(fg<.9){
        if(into<=0.||s>=4.)return;
        float sg=mod(s,2.)<.5?-1.:1.;
        glow(X+vec3(v.x,0.,v.y)*sg*2.1*(1.-into),s<2.?.55:.22,mix(warm,pale,step(2.,s)),.5+.5*into,0.,dg);
        return;
    }
    float flash=1.-ramp(.95,1.5,fg),z=smoothstep(1.17,1.46,fg)*(1.-smoothstep(2.31,2.87,fg)),out2=bump(2.55,3.08,fg);
    if(s<1.)glow(X,3.4,warm,.85*flash+.42*z,0.,dg);
    else if(s<2.)glow(X,1.5,pale,.9*flash,0.,dg);
    else if(s<3.)flare(X,5.5,.05,pale,.8*flash+.35*z,dg);
    else if(s<4.)glow(X,2.4,pale,out2,3.,dg);
    else if(s<5.)flare(X,3.2,.04,pale,out2,dg);
    else if(s<21.){
        // The heat of the disc, only behind the hole, so that the hole stays dark.
        float a=(s-5.)*TAU/16.+fg*1.6;
        vec3 p=X+qrot(qmul(rz(-.2793),rx(1.2566)),vec3(cos(a),sin(a),0.)*2.05*z);
        glow(p,.85,warm,.17*z*smoothstep(-.3,.6,length(p-eye)-length(X-eye)),0.,dg);
    }else if(s<30.){
        // White-hot matter on its last turns.
        float k=s-21.,r=mix(1.12,1.75,h11(k+3.))*1.31*z,a=k*2.4+fg*(3.4-.5*r);
        vec4 q=qmul(rz(-.2793),rx(1.2566));
        vec3 d=qrot(q,vec3(-sin(a),cos(a),0.))*.42*z,p=X+qrot(q,vec3(cos(a),sin(a),0.)*r);
        tube(p-d,p+d,.11,pale,.95*z,0.,dg);
    }
}
#endif
