// 超流星河, main world. 1728 places of light run through a trefoil river about the player. The
// river stretches into two arms behind a dash, turns to mist over the head of its prey, and in the
// finale winds up into a dome that freezes to a lattice, bursts and flows home.
// Common batches: 0 is the river in all its states, 1728 places of six flakes or one crystal.
// Batch 1:  dash: slipstream 852, streaks 247 | mist: orbits 1350
//           finale: meridians 6480, parallels 2760, star 9, splinters of ice 675
// A target draw holds the crystals that ring in one mob, the cut and its shell of ice.
const vec3 ICE=vec3(.2158,.7969,1.),CERULEAN=vec3(.0189,.3440,.6055),MERCURY=vec3(.4313,.4878,.5605),CRYSTAL=vec3(.7969,.9574,1.);
const vec3 WINGBLUE=vec3(.0399,.3440,.7593),FROST=vec3(.5063,.8772,1.),FROSTB=vec3(.6324,.7461,.8022);
const vec3 WATER=vec3(.0342,.4259,1.),SPRAY=vec3(.4647,.9574,.9574),ROSE=vec3(1.,.7012,.8913),MINT=vec3(.6941,1.,.82);
void openRoute(){}
// Dash: the way it went. Mist: where it rises, passes over and comes down. It leaves from `leap`,
// so the cloud stays with the caster's own camera, which the server has moved already.
vec3 dashWay(){
    float l=length(mark3.xz);
    return l>.3?vec3(-mark3.x,0.,-mark3.z)/l:vec3(0.,0.,1.);
}
vec3 mistWay(){
    vec3 d=vec3(goal.x-leap.x,0.,goal.z-leap.z);
    float l=length(d);
    return l>.3?d/l:vec3(0.,0.,1.);
}
vec3 mistAt(float v){
    vec3 top=goal-mistWay()*min(2.3,.5*length(goal-leap));
    float u=1.-v;
    return u*u*(leap+vec3(0.,1.,0.))+2.*u*v*vec3(top.x,2.7+goal.y,top.z)+v*v*(goal+vec3(0.,1.,0.));
}
float overcool(){return sat((finaleAge()-.45)/.45);}
vec3 knot(float phi){
    float c3=cos(3.*phi),r=1.65+.45*c3;
    return vec3(r*cos(2.*phi),.98+.45*sin(3.*phi),r*sin(2.*phi));
}
#ifdef VM_FLAKE
// Place i of the river: 288 stations of six lanes. Three vortices drift along it, and round them
// the lanes wind about the stream.
vec3 river(float i,float seed,float t,out vec3 stream){
    float st=floor(i/6.),lane=i-6.*st,row=mod(lane,3.)-1.,phi=(st+seed*.6)/288.*TAU+.55*(1.+.08*row)*t;
    vec3 a=knot(phi);
    stream=normalize(knot(phi+.02)-a);
    vec3 n=normalize(vec3(-stream.z,0.,stream.x)),b=vec3(-n.z*stream.y,n.z*stream.x-n.x*stream.z,n.x*stream.y);
    vec2 o=vec2(row*.12,(floor(lane/3.)-.5)*.1);
    for(float v=0.;v<2.5;v++){
        float d=abs(mod(phi-v*TAU/3.-.9*t+PI,TAU)-PI),k=1.-d/.32;
        if(k>0.)o=turn(o,k*k*5.+t*8.)*(1.+1.3*k);
    }
    return a+n*o.x+b*o.y+vec3((mod(i,2.)*2.-1.)*.81*Field.w,0.,0.);
}
// How a place looks: one lane of ice, one dark current, quicksilver, and once in a while a prism.
void lookOf(float i,out float size,out float power,out vec3 tone){
    float lane=mod(i,6.);
    size=.07;
    power=.14;
    tone=mod(i,2.)>.5?FROSTB:WINGBLUE;
    if(lane==1.){power=.05;tone=CERULEAN;}
    else if(lane==4.){size=.045;power=.85;tone=ICE;}
    if(h21(vec2(i,floor(vmT*3.)+50.))>.99){size=.05;power=1.2;tone=mod(i,2.)>.5?ROSE:MINT;}
}
void flow(float idx,float i,vec3 p,vec3 axis,float shrink,float ticks,float amount,float boost,vec2 dg){
    if(p.y<.12)return;
    float size,power;
    vec3 tone;
    lookOf(i,size,power,tone);
    if(ownEyes())shrink*=1.-.65*smoothstep(.35,.85,p.z/(length(p.xz)+.0001));
    power=(.32+.73*power+boost)*(mod(i,6.)==1.?.71:1.);
    mote(idx,(floor(i/6.)+.5)/288.,ticks,p,axis,size*.31*shrink*nearBy(p,.5,1.8),WING,.064+boost*.112,1.05+5.*boost,tone,power,amount,dg);
}
// The dome: a pair of spiral arms wound over a half sphere, with a core at its top.
vec3 domeAt(float i,float t,vec4 h){
    float th,ph,R=5.5+(h.z-.5)*.3;
    if(mod(i,11.)<1.5){th=.34*sqrt(h.w);ph=h.x*TAU+.8*t;}
    else{
        th=min(1.55,acos(1.-h.x)+(h.y-.5)*.13);
        ph=mod(i,2.)*PI+4.8*th+.55*t/(.45+sin(th));
    }
    return vec3(goal.x+R*sin(th)*cos(ph),goal.y+.32+R*cos(th)*.78,goal.z+R*sin(th)*sin(ph));
}
void finaleRiver(float idx,float i,vec4 h,vec4 g,vec2 dg){
    float fg=finaleAge(),cool=overcool(),slow=min(fg,.9),f=idx-6.*i;
    vec3 axis,p,dome=domeAt(i,slow<.45?slow:slow-(slow-.45)*(slow-.45)/.9,h);
    if(fg<.9){
        vec3 from=river(i,g.x,vmT+fg,axis);
        float u=sat((fg-.28*g.y)/.6),w=inOutCubic(u);
        vec2 a=from.xz-goal.xz,b=dome.xz-goal.xz;
        float at=atan(a.y,a.x),to=atan(b.y,b.x),r=mix(length(a),length(b),w);
        at+=(mod(to-at+3.*PI,TAU)-PI)*w+.9*sin(w*PI);
        p=u>0.?vec3(goal.x+r*cos(at),mix(from.y,dome.y,inOutCubic(sat(u*1.35-.35))),goal.z+r*sin(at)):from;
        flow(idx,i,p,axis,smoothstep(.1,.34,p.y),fg*30.,1.,cool*.18+.25*sin(PI*w),dg);
        return;
    }
    float open=outBack(ramp(.9,1.3,fg)),t=clamp(fg-1.45,0.,.8),back=inOutCubic(ramp(2.25,3.15,fg)),size=mix(.07,.11,open);
    vec3 set=goal+floor((dome-goal)/.3+.5)*.3+vec3(0.,.05,0.),d=normalize(set-goal+vec3(0.,.5,0.));
    p=mix(dome,set,open);
    vec4 q=vec4(0.,0.,0.,1.);
    vec3 tint=g.z<.7?ICE:FROST;
    float glow=.154;
    if(fg>=1.45){
        float v=1.2+2.4*g.w,fade=sat(t/.8);
        p=set+d*v*t+vec3(0.,.6*t-4.2*t*t,0.);
        p.y=max(goal.y+.04,p.y);
        size=.11*(1.-.45*fade);
        glow=.187*(1.-.4*fade);
        if(h.w>.86)tint=mod(i,2.)>.5?ROSE:MINT;
        q=qaxis(normalize(h.xyz-.5),t*7.*(1.+g.x));
    }
    if(back>0.){
        vec3 home=river(i,g.x,vmT,axis);
        p=mix(p,home,back);
        if(back>.35){flow(idx,i,p,axis,1.,-1.,1.,.33*sin(PI*back),dg);return;}
        size*=1.-back;
    }
    if(f<2.5)block(p,q,vec3(size*.5)*smoothstep(.1,.34,p.y)*nearBy(p,.5,1.8),f,vec3(0.),tint*glow*2.2,3.6,dg);
}
void riverFlake(float idx,vec2 dg){
    float i=floor(idx/6.),one=primaryAge(),two=secondaryAge();
    vec4 h=h14(i+11.),g=h14(i+5003.);
    if(finaleAge()>=0.){finaleRiver(idx,i,h,g,dg);return;}
    vec3 axis,at=travel(vmRow),p;
    if(two>=0.&&two<1.87){
        if(two<.6){
            vec3 d=fib(mod(i*7.,1400.),1400.)*vec3(1.,.6,1.)*(.4+1.1*h.x)*(1.+.2*sin(vmT*6.+i));
            p=mistAt(inOutSine(ramp(.25,.6,two)))+d;
            if(two<.25)p=mix(leap+river(i,g.x,vmT,axis),p,outCubic(two/.25));
            float hi=step(mod(i,3.),.5);
            if(p.y>.17)mote(idx,i/1728.,two*30.,p,mistWay(),mix(.022,.033,hi)*nearBy(p,.5,1.8),WING,.095,1.47,mix(MERCURY,ICE,hi),mix(.46,.85,hi),1.,dg);
        }else if(two<.95){
            // The mist closes on the player again.
            float w=outExpo((two-.6)/.35);
            if(i>239.5)return;
            vec3 d=fib(i,240.);
            p=goal+vec3(0.,1.,0.)+d*(1.4-1.05*w);
            if(p.y>.14)mote(idx,i/240.,(two-.6)*30.,p,d,.032*nearBy(p,.5,1.8),WING,.071,.87,ICE,1.1,w,dg);
        }else if(two>1.32){
            float w=smoothstep(0.,1.,sat((ramp(1.32,1.86,two)-g.y*.31)/.69));
            p=mix(at+vec3(0.,1.,0.),at+river(i,g.x,vmT,axis),w);
            flow(idx,i,p,axis,1.,-1.,w,.21*(1.-w),dg);
        }
        return;
    }
    p=river(i,g.x,vmT,axis);
    if(one>=0.&&one<.75){
        // Two arms drawn out behind the body, each grain on its own thread, then every one back to
        // its place.
        vec3 d=dashWay();
        float gather=smoothstep(0.,.085,one)*(1.-smoothstep(.32,.75,one)),flight=smoothstep(.066,.21,one)*(1.-smoothstep(.32,.65,one));
        float side=mod(i,2.)>.5?1.:-1.,u=(floor(i/6.)+h.y)/288.,th=u*5.6+side*.42-one*7.5;
        float lat=side*(.39+u*.62+.38*sin(th)+(h.z-.5)*(.08+.34*u)),z=.37-u*(1.82+4.25*flight);
        p=mix(p,d*z+vec3(d.z,0.,-d.x)*lat+vec3(0.,1.04+.33*cos(th)+.53*u+(h.w-.5)*(.09+.39*u),0.),gather);
        flow(idx,i,at+p,gather>.14?d:axis,1.-gather*(.28+.32*u),one*30.,1.,gather*(.11+.33*u),dg);
        return;
    }
    // It pours out of the chest at first and returns there in the end.
    float u=smoothstep(0.,.72,vmT-.36*g.y)*folded(),side=mod(i,2.)>.5?1.:-1.;
    if(u<.005)return;
    p=mix(vec3(0.,.83,0.),p,u)+vec3(side*.76,.29,0.)*sin(PI*u);
    flow(idx,i,at+p,axis,1.,-1.,u,.21*(1.-u),dg);
}
void actionFlake(float s,vec2 dg){
    float one=primaryAge(),two=secondaryAge(),fg=finaleAge();
    vec3 at=travel(vmRow);
    if(one>=0.&&one<.75){
        vec3 d=dashWay(),r=vec3(d.z,0.,-d.x);
        if(s<852.){
            // Points of speed that rush past on both sides.
            float g=floor(s/6.),side=g<71.?-1.:1.,u=smoothstep(.028,.135,one)*(1.-smoothstep(.32,.68,one));
            vec4 h=h14(g+881.);
            float x=fract(h.x-one*(1.06+h.y*.72));
            vec3 p=at+d*(.37+4.82*x)+r*side*(.51+.67*h.y+x*(.4+h.x))+vec3(0.,.77+1.4*h.z+.28*sin(x*4.+side),0.);
            mote(s,x,one*30.,p,d,.015+.012*h.y,WING,.062,2.1+h.x*8.,mod(g,7.)<.5?SPRAY:WATER,.72+h.x,u*(1.-x)*smoothstep(0.,.11,x),dg);
        }else if(s<1099.){
            float i=(s-852.)*7.,flight=smoothstep(.066,.21,one)*(1.-smoothstep(.32,.65,one)),side=mod(i,2.)>.5?1.:-1.;
            vec4 h=h14(i+11.);
            float u=(floor(i/6.)+h.y)/288.,th=u*5.6+side*.42-one*7.5,lat=side*(.39+u*.62+.38*sin(th)+(h.z-.5)*(.08+.34*u));
            vec3 p=at+d*(.37-u*(1.82+4.25*flight))+r*lat+vec3(0.,1.04+.33*cos(th)+.53*u+(h.w-.5)*(.09+.39*u),0.);
            if(flight>.02)streak(p,d,.06+.32*flight,.02,ICE*flight*.9,dg);
        }
    }else if(two>=0.&&two<1.87){
        float g=floor(s/6.),j=g<48.?0.:g<123.?1.:2.,k=g-(j<.5?0.:j<1.5?48.:123.),n=j<.5?48.:j<1.5?75.:102.;
        if(g>224.5)return;
        float r=.74+.41*j+.23*sin(vmT*7.),a=j*2.+vmT*4.+4.52*k/n,on=(1.-smoothstep(1.13,1.86,two))*smoothstep(0.,.12,two);
        vec3 p=at+vec3(0.,.98,0.)+qrot(qmul(rz((28.-28.*j)*PI/180.),rx(1.2566)),vec3(cos(a),sin(a),0.)*r);
        if(p.y>.26)mote(s,k/n,two*30.,p,vec3(0.),.026*(mod(k,7.)<.5?1.44:1.),HALO,.0624,0.,WATER,.68*on,sat(1.6*on),dg);
    }else if(fg>=0.){
        vec3 base=goal+vec3(0.,.32,0.);
        float open=smoothstep(.05,.72,fg),v=open*(1.-smoothstep(1.42,1.91,fg)),R=5.51*open;
        if(s<6480.){
            // Twelve meridians. The six grains of a place lie along the line.
            float g=floor(s/6.),j=floor(g/90.),a=(g-90.*j+.5)*PI/90.;
            vec4 q=ry(j*PI/12.);
            vec3 p=base+qrot(q,vec3(cos(a),sin(a),0.)*R),d=qrot(q,vec3(-sin(a),cos(a),0.))*R*PI/90.;
            if(v>.005&&p.y>goal.y+.26)mote(s,a/PI,fg*30.,p,d,.038,DUST,.085,0.,mod(j,2.)>.5?WATER:SPRAY,.60*v,sat(1.6*v),dg);
        }else if(s<9240.){
            float g=floor((s-6480.)/6.),j=1.,n=113.;
            for(float i=1.;i<5.5;i++)if(g>=n&&j==i){g-=n;j=i+1.;n=j<2.5?104.:j<3.5?91.:j<4.5?73.:j<5.5?51.:28.;}
            float b=R*cos(j*.222),a=g/n*TAU+fg*(mod(j,2.)>.5?.19:-.34);
            vec3 p=base+vec3(cos(a)*b,R*sin(j*.222),sin(a)*b),d=vec3(-sin(a),0.,cos(a))*b*TAU/n;
            if(v>.005&&g<n)mote(s,g/n,fg*30.,p,d,.038,DUST,.075,0.,WATER,.62*v,sat(1.6*v),dg);
        }else if(s<9249.)spark(s-9240.,base+vec3(0.,R,0.),1.97,SPRAY*v,dg);
        else if(s<9924.&&fg>1.41&&fg<2.61){
            float j=floor((s-9249.)/3.),u=fg-1.41;
            vec4 h=h14(j+511.);
            float a=h.x*TAU,b=h.z*PI*.39,r=5.1+u*(1.+h.y*3.85),long2=(1.-ramp(1.6,2.61,fg))*(.3+h.w*.43);
            vec3 p=base+vec3(r*cos(b)*cos(a),r*sin(b)+1.81*u-4.35*u*u,r*cos(b)*sin(a));
            if(p.y>goal.y+.22)block(p,qaxis(normalize(h.xyz-.5),fg*2.+j),vec3(.0325,.0325,.5*long2),s-9249.-3.*j,vec3(0.),(mod(j,3.)>.5?WATER:SPRAY)*.62,2.6,dg);
        }
    }
}
void preyFlake(float s,vec2 dg){
    // Eyes come in, the ice rings about the chest.
    vec3 c=mark3-vec3(0.,.55,0.);
    float one=primaryAge()-.10-.025*markIndex,two=secondaryAge(),fg=finaleAge(),cool=overcool();
    bool cut=two>=0.&&markIndex<.5;
    float k=actionId()==1.?sat(one/.2):1.,amp=1.+1.5*cool;
    if(k<=0.||tOut>0.)return;
    if(s<24.){
        if(fg>=1.45)return;
        float j=floor(s/3.);
        vec3 h=h13(j+markIndex*17.+41.)-.5;
        block(c+vec3(h.x*.55,h.y*1.5,h.z<0.?-.15:.15),vec4(0.,0.,0.,1.),vec3(.035)*k*(1.+.35*sin(vmT*38.*amp+j)),s-3.*j,vec3(0.),ICE*amp,.8,dg);
    }else if(s<192.){
        if(fg>=1.45)return;
        float g=floor((s-24.)/6.),ph=fract(vmT*1.25+markIndex*.37),r=.45+1.1*ph,a=g/28.*TAU;
        mote(s,g/28.,-1.,c+vec3(cos(a)*r,.05,sin(a)*r),vec3(0.),.030,HALO,.048,0.,ICE,.95*amp,(1.-ph)*k,dg);
    }else if(s<300.){
        float i=s-192.;
        if(actionId()==1.){if(i<57.&&one<1.78)debris(i+markIndex*61.,c,one,5.74,6.1,SPRAY,dg);}
        else if(cut)debris(i,c,two-1.02,8.04,7.1,SPRAY,dg);
    }else if(s<456.){
        // The cut, laid from the shoulder down.
        float g=floor((s-300.)/6.),q=g/25.,f=1.-ramp(1.12,1.40,two);
        if(!cut||two<.98||two>1.4||q>ramp(.98,1.12,two))return;
        vec3 d=c-goal;
        d.y=0.;
        d=d/max(.01,length(d));
        vec3 r=vec3(-d.z,0.,d.x),p=c+r*(q*2.-1.)*.55-d*.42+vec3(0.,.15-(q*2.-1.)*.45+.12*sin(q*PI),0.);
        mote(s,q,(two-.98)*26.,p,vec3(r.x,-.75,r.z),.055,CLAW,.055,.23,FROST,2.1,f,dg);
    }else if(s<648.){
        // Threads that pull the player in behind the prey.
        if(cut)strand(s-456.,goal+vec3(0.,.98,0.),c,.34,WATER,SPRAY,1.6*bump(.72,1.28,two),dg);
    }else if(s<828.&&fg>=.9&&fg<1.45){
        float j=floor((s-648.)/3.),u=outBack(ramp(.9,1.3,fg));
        block(c+fib(mod(j*4.+markIndex*11.,240.),240.)*vec3(.48,1.1,.38)*u,vec4(0.,0.,0.,1.),vec3(.045)*u,s-648.-3.*j,vec3(0.),(mod(j,3.)>.5?ICE:FROST)*.30,3.2,dg);
    }else if(s<786.&&fg>=1.45&&fg<2.65){
        float j=floor((s-648.)/3.),t=fg-1.45,v=1.2+2.2*h11(j+markIndex*50.+81.),f=1.-sat((t-.7)/.5);
        vec3 d=fib(mod(j*5.+markIndex*7.,240.),240.);
        vec3 p=c+vec3(d.x*(.45+v*t),d.y*.9+(.8+d.y*1.6)*t-3.6*t*t,d.z*(.4+v*t));
        if(p.y>.2)block(p,qaxis(d.yzx,t*8.+j),vec3(.055)*f,s-648.-3.*j,vec3(0.),(mod(j,3.)>.5?ICE:CRYSTAL)*.40,2.6,dg);
    }
}
void riteFlake(float s,vec2 dg){
    if(forTarget())preyFlake(s,dg);
    else if(s<10368.)riverFlake(s,dg);
    else if(vmBatch<1.5)actionFlake(s-10368.,dg);
}
#endif
#ifdef VM_LIGHT
void riteLight(float s,vec2 dg){
    const vec3 cold=vec3(.22,.66,1.),pale=vec3(.72,.95,1.);
    float one=primaryAge(),two=secondaryAge(),fg=finaleAge();
    vec3 at=travel(vmRow);
    if(forTarget()){
        vec3 c=mark3-vec3(0.,.55,0.);
        float v=0.;
        if(actionId()==1.)v=step(0.,one-.10-.025*markIndex)*(1.-smoothstep(.02,.5,one-.10-.025*markIndex));
        else if(two>1.02&&markIndex<.5)v=1.-smoothstep(1.04,1.81,two);
        if(v>.003){
            if(s<1.)glow(c,1.15,pale,.8*v,3.,dg);
            else if(s<2.)flare(c,2.6,.03,pale,.8*v,dg);
            else if(s<3.)glow(c,1.5,cold,.6*v,0.,dg);
        }
        if(s==3.&&two>.98&&two<1.4&&markIndex<.5){
            vec3 d=c-goal;
            d.y=0.;
            d/=max(.01,length(d));
            vec3 r=vec3(-d.z,0.,d.x)*.62;
            tube(c-d*.42-r+vec3(0.,.60,0.),c-d*.42+r-vec3(0.,.30,0.),.16,pale,.9*ramp(.98,1.08,two)*(1.-ramp(1.12,1.40,two)),0.,dg);
        }
        return;
    }
    float whole=smoothstep(.2,.8,vmT)*folded();
    if(fg>=0.)whole*=1.-smoothstep(0.,.5,fg)+smoothstep(2.6,3.1,fg);
    if(two>=0.)whole*=1.-smoothstep(0.,.2,two)+smoothstep(1.4,1.8,two);
    if(one>=0.)whole*=1.-.8*smoothstep(0.,.09,one)*(1.-smoothstep(.4,.75,one));
    if(s<48.){
        // Mist along the river, and the hearts of the three vortices.
        if(whole<.01)return;
        float v=s-45.;
        whole*=(ownEyes()?.3:1.)*wideShare();
        vec3 p=at+knot(s<45.?s/45.*TAU+.55*vmT:v*TAU/3.+.9*vmT);
        glow(p,s<45.?.42:.30,s<45.?cold:pale,(s<45.?.12:.34)*whole*nearBy(p,1.5,4.),0.,dg);
        return;
    }
    s-=48.;
    if(one>=0.&&one<.75){
        float flight=smoothstep(.066,.21,one)*(1.-smoothstep(.32,.65,one)),side=mod(s,2.)>.5?1.:-1.;
        // Bloom draws these out of the grains. Only a plain picture needs them painted.
        float soft=wideShare()*wideShare();
        vec3 d=dashWay(),r=vec3(d.z,0.,-d.x);
        if(s<2.)tube(at+d*.4+r*side*.42+vec3(0.,1.05,0.),at-d*(1.+4.6*flight)+r*side*1.0+vec3(0.,1.45,0.),.34,cold,.55*flight*soft,5.,dg);
        else if(s<4.)tube(at+d*.5+r*side*.40+vec3(0.,1.05,0.),at-d*(.6+2.6*flight)+r*side*.72+vec3(0.,1.3,0.),.07,pale,.8*flight*soft,0.,dg);
        return;
    }
    if(two>=0.&&two<.95){
        float on=ramp(.0,.2,two)*(1.-ramp(.6,.95,two));
        if(s<3.)glow(mistAt(inOutSine(ramp(.25+.04*s,.6+.04*s,two))),1.7-.4*s,mix(cold,pale,.2*s),.38*on*wideShare(),0.,dg);
        else if(s<4.)glow(goal+vec3(0.,1.,0.),1.3,pale,.8*bump(.55,.95,two)*wideShare(),3.,dg);
        return;
    }
    if(fg<0.)return;
    float open=smoothstep(.05,.72,fg),v=open*(1.-smoothstep(1.42,1.91,fg)),flash=step(.9,fg)*(1.-ramp(.95,1.5,fg)),R=5.51*open;
    vec3 base=goal+vec3(0.,.32,0.);
    if(s<1.)glow(base+vec3(0.,R*.96,0.),1.4,cold,.35*v*wideShare(),0.,dg);
    else if(s<2.)glow(goal+vec3(0.,2.6,0.),4.2,cold,.6*flash,0.,dg);
    else if(s<3.)glow(goal+vec3(0.,2.6,0.),2.2,pale,.6*flash,0.,dg);
    else if(s<51.){
        // Cold air over the skin of the dome.
        vec3 d=fib(s-3.,96.);
        glow(base+vec3(d.x,abs(d.y)*.78+.08,d.z)*R,1.15,cold,.12*v*wideShare(),0.,dg);
    }
}
#endif
