// 溟胞增殖, main world. The player becomes the heart of a medusa. Nothing here is straight and
// nothing stands still: cells swim, sway, beat with one heart and multiply by two.
// Flakes of the common batches:
//      0 bell 1536        |  1536 ribbons 1024     |  2560 hunting streams / stamens 1536
//   4096 glide road 1024  |  5120 petals 10752     | 15872 filaments 1024
//  16896 roots 1536       | 18432 small medusae 768 | 19200 plankton 1536
// Until the flower rises, the petal grains thicken the streams, the ribbons and the road.
// A target draw grows one colony of 2,048 flakes on the mob it belongs to.
const float GOLDEN=2.39996323;
void openRoute(){}
float riteRow(vec3 rest,vec4 h){return vmRow;}
float ruin(){return max(0.,after);}
vec3 rootAt(float back){return score3(max(336.,vmRow-back),60.,32.);}
vec3 heartAt(){return rootAt(0.)+vec3(0.,.44,0.);}
// Lub-dub, seventy to the minute. The finale takes the pulse over.
float heartbeat(float t){
    t=fract(t/.84)*.84;
    float a=(t-.10)*15.,b=(t-.33)*13.;
    return exp(-a*a)+.55*exp(-b*b);
}
// How much the colony has fed: the medusa fills out with every stage.
float fed(){return .58+.06*min(6.,charge())+.16*ease(.1,.5,tEnd);}
float leaving(){return ramp(.10,.75,tOut);}
bool blooming(){return tEnd>.03;}
// Opening of the great flower: grows out of the meadow, spreads, then closes for good.
float flowerGrow(){return outCubic(ramp(.04,.48,hold));}
float flowerOpen(){
    float shut=ramp(.56,.885,hold);
    return ease(.12,.50,hold)*(1.-shut*shut*shut);
}
// Sixteen petals, eight outside and eight inside. Open, a petal is an arc that leans out from
// the root and stands up at the lip. Shut, all of them wind into one bud with a drawn-out tip.
void petalAt(float k,float s,float w,out vec3 p,out vec3 n,out float R){
    float inner=step(7.5,k),j=k-8.*inner,open=flowerOpen(),grow=flowerGrow();
    float L=mix(7.3,5.9,inner),a0=mix(1.27,.95,inner),a1=mix(.20,-.16,inner)+.07*sin(vmT*2.1+k*1.9);
    float b=a1-a0,a=a0+b*s;
    vec2 A=vec2(2.5+L/b*(cos(a0)-cos(a)),L/b*(sin(a)-sin(a0))),tA=vec2(sin(a),cos(a))*L;
    float x=ramp(.36,1.,s),u=min(1.,s/.36);
    vec2 B=s<.36?vec2(mix(1.75,3.0,sin(u*PI*.5)),6.4*s):vec2(3.0*pow(max(0.,1.-x*x),1.45),6.4*s);
    vec2 tB=vec2(s<.36?5.45*cos(u*PI*.5):-13.6*x*sqrt(max(0.,1.-x*x)),6.4);
    B*=mix(1.,.88,inner);
    vec2 c=mix(B,A,open)*grow,t2=normalize(mix(tB,tA,open)+.0001);
    // Two last beats while it swallows, then the skin lets go.
    float drained=ease(.06,.34,ruin()),squeeze=(1.-.13*heartbeat(ruin()*1.15+.02)*step(.0001,after)*sin(PI*sat(s*1.1)))*(1.-.20*drained);
    c.y*=1.-.42*drained;
    R=max(.015,c.x*squeeze);
    float wide=(1.22*pow(max(.0001,sin(PI*pow(max(.0001,s),.62))),.72)*(1.-.12*s)+.04)*(.30+.70*grow);
    float wind=(1.-open)*(1.15*s+.55*ease(.56,.90,hold)*s*s);
    float phi=(j+.5*inner)*TAU/8.+.20+wind+w*wide/max(R,.62)+.09*sin(vmT*1.3+k)*s*open;
    vec3 d=vec3(cos(phi),0.,sin(phi));
    n=d*t2.y-vec3(0.,t2.x,0.);
    p=goal+d*R+vec3(0.,max(0.,c.y)+.03,0.)+n*(.13*w*w*wide*open+.040*sin(s*21.-vmT*4.+k)*abs(w));
}
vec3 riteLamp(vec3 p,vec3 n){
    // The bell above is a lamp of its own; the flower lights the front.
    float beat3=heartbeat(vmT);
    vec3 l=goal+vec3(0.,2.,0.)-p;
    float far=max(0.,dot(normalize(l),n)*.7+.3)*smoothstep(.1,.5,tEnd)*(1.-leaving())/(1.+dot(l,l)*.05);
    return vec3(.62,1.,.88)*(.85+.45*beat3)*(.42+.58*n.y*n.y*step(0.,n.y))*smoothstep(.0,.4,tLive)*(1.-leaving())+vec3(.42,1.,.80)*far*(.35+.45*beat3);
}
// Limbs turn into living tissue: grains swell with the heartbeat and lean with the current.
void riteGrain(float part,vec3 rest,vec4 h,float shell,float ion,vec3 away,inout vec3 pos,inout vec4 q,inout float fill,inout float heat){
    float k=smoothstep(.12,.62,ion)*shell;
    float wave=heartbeat(vmT-abs(rest.y-18.)*.012-h.x*.04);
    float sway=sin(vmT*3.4-rest.y*.42+h.y*1.3);
    pos+=qrot(q,away)*k*(.008+.024*wave+.008*sway)+vec3(sway,0.,cos(vmT*2.7+rest.y*.5))*.004*k;
    fill=mix(fill,.99+.14*wave,k);
    heat=k*wave;
}
// The hunting streams. Each leaves a hand, swims to its prey and stays until the cells divide.
float leapOf(float j){return j<.5?.12:j<1.5?.40:.58;}
void streamAt(float j,float s,out vec3 p,out float reach,out float fade){
    float t0=leapOf(j),side=j<.5?0.:j<1.5?1.:0.;
    float code=pointWord(j);
    vec3 to=(code>0.&&actionId()==1.?unpackPoint(code):goal)+vec3(0.,1.10,0.);
    vec3 from=handAt(side,s*5.),mid=mix(from,to,s);
    float t=tOne-t0,lift=sin(PI*s);
    reach=outCubic(ramp(0.,.26,t));
    fade=1.-ramp(.04,.40,tTwo-.08-.12*s);
    vec3 dir=normalize(to-from),x=normalize(cross(vec3(0.,1.,0.),dir)),y=cross(dir,x);
    float w=s*7.5-vmT*5.2+j*2.1,calm=1.-.45*ramp(.2,.6,t);
    p=mid+y*lift*(j<.5?.30:j<1.5?.62:.50)+(x*sin(w)+y*cos(w*.83)*.7)*lift*.36*calm+x*lift*(j<.5?.35:j<1.5?1.25:-1.25);
}
// Six young medusae of 128 cells: two after the first meal, four after the division, then all.
void youngAt(float k,out vec3 at,out vec3 v,out float R,out float phase,out float on){
    vec4 g=h14(k*7.7+401.);
    on=(k<1.5?ramp(.62,.95,tOne-.10*k):k<3.5?ramp(.16,.50,tTwo-.08*(k-2.)):ramp(.10,.45,tEnd-.04*(k-4.)))*(1.-leaving());
    float dir=mod(k,2.)<.5?1.:-1.,w=vmT*(.50+.25*g.x)*dir+k*2.39,r=1.45+.60*g.y;
    phase=vmT*1.25+g.z*3.;
    R=(.17+.09*g.x)*outBack(on);
    at=rootAt(6.+5.*g.w)+vec3(cos(w)*r*1.1,.30+1.0*(g.w-.4)+.16*sin(vmT*1.4+k),sin(w)*r*.8+.75);
    v=vec3(-sin(w),0.,cos(w))*dir;
}
#ifdef VM_FLAKE
// Abyss, deep teal, noctiluca, mint, foam.
vec3 seaInk(float t){
    t=clamp(t,0.,1.)*4.;
    return t<1.?mix(vec3(.012,.060,.105),vec3(.016,.225,.265),t):t<2.?mix(vec3(.016,.225,.265),vec3(.036,.555,.455),t-1.)
          :t<3.?mix(vec3(.036,.555,.455),vec3(.38,.91,.70),t-2.):mix(vec3(.38,.91,.70),vec3(.90,1.,.95),t-3.);
}
// Apricot, from amber shadow to a blush: nuclei, veins and everything that flows home.
vec3 seedInk(float t){
    t=clamp(t,0.,1.)*3.;
    return t<1.?mix(vec3(.40,.19,.12),vec3(.86,.52,.32),t):t<2.?mix(vec3(.86,.52,.32),vec3(1.,.78,.56),t-1.)
          :mix(vec3(1.,.78,.56),vec3(1.,.95,.86),t-2.);
}
vec4 hs;
// One cell. kind: 0 green, 1 apricot. alive: 0 at rest, 1 flashing.
void cell(vec3 p,float size,vec3 along,float tone,float kind,float alive,vec2 dg){
    float g=glint(hs.w,.62,.30),hot=sat(alive),t=tone+(hs.y-.5)*.50;
    vec3 ink=kind<.5?seaInk(t):seedInk(t);
    ink=mix(ink,kind>.5?vec3(1.,.86,.70):vec3(.66,1.,.86),hot*.62);
    ink=mix(ink,vec3(.95,1.,.97),g*.8);
    float power=1.+.9*hot*hot+2.*g;
    // Living grains are never quite the same size twice.
    size*=1.+.16*sin(vmT*(2.+3.*hs.x)+hs.y*TAU)+.45*g;
    flake(p,size,.95,along,ink,power,kind<.5&&hs.z>.72?1.:0.,dg);
}
// Place across a band: big bright grains on the spine, dark dust on the fringe.
float spine(inout float size,inout float tone){
    float a=hs.x*2.-1.,w=abs(a);
    size*=mix(1.30,.40,w)*(.60+.90*hs.z*hs.z);
    tone+=.20-.44*w;
    return a*(.45+.55*w);
}
// Frame of the medusa over the player. It swims bell first, so the axis leans into the movement.
void bellFrame(out vec3 c,out vec3 X,out vec3 Y,out vec3 Z){
    vec3 at=rootAt(4.),v=(rootAt(0.)-rootAt(8.))*7.5;
    Y=normalize(vec3(0.,1.,0.)+v*.16+vec3(.05*sin(vmT*1.3),0.,-.10+.04*cos(vmT*1.1)));
    X=normalize(cross(Y,vec3(.02,.01,1.)));
    Z=cross(X,Y);
    c=at+vec3(0.,.42,0.)+Y*.93;
}
// A bell of unit radius. s runs from the crown to the lip, `beat` pulls the lip together.
vec3 bellAt(float s,float phi,float beat3,out float r){
    float th=s*1.78;
    r=sin(th)*(1.-.20*beat3*s*s);
    float frill=.055*cos(phi*16.)*smoothstep(.72,1.,s);
    return vec3(cos(phi)*r,.62*cos(th)*(1.+.20*beat3)-frill,sin(phi)*r);
}
void bellFlake(float i,vec2 dg){
    float full=fed(),on=ramp(.04,.42,tLive-.18*fract(i*.618))*(1.-leaving());
    if(on<=0.)return;
    vec3 c,X,Y,Z,o;
    bellFrame(c,X,Y,Z);
    float R=.98*full,s,phi,r,size,tone,kind=0.,alive,turn3=vmT*.22;
    if(i<384.){
        // Sixteen canals. Light runs from the crown to the lip with each beat.
        float k=floor(i/24.),e=(i-24.*k+.3+.6*hs.y)/24.,long4=step(mod(k,2.),.5);
        s=mix(.10,.98,e);
        phi=k*TAU/16.+turn3+.05*(hs.x-.5)+.10*sin(e*5.+k);
        size=mix(.013,.021,long4)*(1.-.25*e);
        tone=.50+.26*e+.10*long4;
    }else if(i<624.){
        // Four horseshoes on the crown, the mark of a moon jelly.
        float m=i-384.,k=floor(m/60.),e=(m-60.*k+hs.y)/60.*2.-1.,a=e*2.35;
        vec2 h2=vec2(.40,0.)+vec2(-cos(a),sin(a))*vec2(.155,.175)*(1.+.24*(hs.x-.5));
        h2=turn(h2,k*TAU/4.+turn3+.39);
        s=asin(min(.99,length(h2)))/1.78;
        phi=atan(h2.y,h2.x+.00001);
        size=.020*(.7+.7*hs.z);
        tone=.42+.34*(1.-abs(e));
        kind=1.;
    }else if(i<912.){
        // The lip, in scallops.
        float m=i-624.,row=mod(m,3.);
        s=1.-.045*row;
        phi=(m+hs.x*.8)*TAU/288.+turn3;
        size=(.020-.004*row)*(.65+.8*hs.z);
        tone=.80-.17*row;
    }else if(i<1280.){
        // Jelly between the canals: small and dark.
        float m=i-912.,q=(m+.5)/368.;
        s=acos(1.-1.18*q)/1.78;
        phi=m*GOLDEN+turn3;
        size=.012*(.6+.9*hs.z);
        tone=.16+.22*s;
    }else{
        // Sixteen threads trail from the lip along the path of the body.
        float m=i-1280.,k=floor(m/16.),e=(m-16.*k+.5)/16.,L=(.50+.42*h11(k*3.1))*full;
        o=bellAt(1.,k*TAU/16.+turn3,heartbeat(vmT-.30),r);
        vec3 drag=rootAt(4.+e*9.)-rootAt(4.),d=normalize(X*o.x+Z*o.z);
        vec3 p=c+(X*o.x+Y*o.y+Z*o.z)*R+drag*.85+vec3(0.,-L*e,0.)+d*(.10*sin(vmT*2.6-e*4.+k)*e+.10*e)+cross(d,Y)*.07*sin(vmT*2.1-e*5.+k*2.)*e;
        float tip=step(.93,e);
        cell(p,(.0095+.012*tip)*(1.-.35*e*(1.-tip))*on,vec3(0.),.62-.20*e,tip,.35*tip*heartbeat(vmT-.34),dg);
        return;
    }
    float beat3=heartbeat(vmT-.05-.26*s);
    o=bellAt(s,phi,heartbeat(vmT-.12*s),r);
    vec3 p=c+(X*o.x+Y*o.y+Z*o.z)*R;
    // Born as a swarm that settles into the bell.
    p+=(hs.xyz-.5)*(1.-outCubic(on))*vec3(1.6,.9,1.6);
    alive=beat3*(i<384.?.85:i<624.?.45:i<912.?.60:.20);
    // The near side of the bell hides less when its jelly stays dim.
    cell(p,size*full*on*(1.+.22*beat3),vec3(0.),tone+.20*beat3,kind,alive,dg);
}
// Eight frilled ribbons fall from the lip of the bell, four on each side, and leave the back free.
// They trail along the path of the body and turn slowly, so they show now the face, now the edge.
void ribbonFlake(float i,float per,float more,vec2 dg){
    float j=floor(i/per),m=i-per*j,s=(m+hs.y)/per,left=j<3.5?-1.:1.,r=mod(j,4.),full=fed();
    float L=(1.75+.75*h11(j*5.+2.))*full*ramp(.10,.70,tLive-.03*r)*(1.-leaving());
    if(L<=.02||ownEyes())return;
    vec3 c,X,Y,Z;
    bellFrame(c,X,Y,Z);
    float a=left*(.72+.52*r),beat3=heartbeat(vmT-.30),R=.98*full*(.80-.10*beat3);
    vec3 d=normalize(X*sin(a)-Z*cos(a)),side=cross(d,Y);
    float w=vmT*2.2-s*5.4+j*1.7,sway=.05+s*(.30+.45*s);
    vec3 p=c+d*R-Y*(.02+.05*beat3)+rootAt(4.+s*15.)-rootAt(4.);
    p+=vec3(0.,-L*s*(1.-.16*s),0.)+d*(.16*sin(PI*s)+sway*.24*cos(w*.8+j))+side*sway*(.30*sin(w)+.09*sin(w*2.3+j));
    float size=.0185*mix(1.35,1.,more),tone=.36,wide=(.050+.150*sin(PI*pow(max(.0001,s*.96+.02),.62)))*(1.-.35*s)*(.6+.4*full);
    float off=spine(size,tone),turn3=.9*sin(s*4.6-vmT*1.3+j*2.1);
    vec3 flat3=side*cos(turn3)+d*sin(turn3),face3=d*cos(turn3)-side*sin(turn3);
    // The edge of a band is longer than its spine, so it folds into a frill.
    p+=flat3*off*wide+(face3*.8+vec3(0.,.5,0.))*sin(s*38.-vmT*5.+sign(off)*1.1)*off*off*wide*.62;
    p.y=max(.04,p.y);
    float wave=heartbeat(vmT-.34-.36*s),core=step(abs(off),.07);
    tone+=.22*(1.-s)-.04+.14*abs(sin(s*38.-vmT*5.))*abs(off);
    cell(p,size*(1.-.45*s)*(1.+.3*wave),vec3(0.),mix(tone,.58,core),core*step(hs.z,.50),wave*.55*(1.-.4*core)*(1.-abs(off)),dg);
}
void medusaFlake(float i,vec2 dg){
    float k=floor(i/128.),m=i-128.*k,R,phase,on,e,rr;
    vec3 at,v,o,p;
    youngAt(k,at,v,R,phase,on);
    if(on<=0.||length(at-eye)<1.8)return;
    vec3 Y=normalize(vec3(0.,1.15,0.)+v*.75),X=normalize(cross(Y,vec3(.03,.02,1.))),Z=cross(X,Y);
    float beat3=heartbeat(phase);
    if(m<76.){
        // Eight canals from the crown to the lip, the lip itself, a warm heart under the crown.
        float s,phi,size=.012,tone,warm=0.;
        if(m<48.){
            float k2=floor(m/6.);
            s=(m-6.*k2+1.)/6.5;
            phi=k2*TAU/8.;
            tone=.34+.40*s;
        }else if(m<68.){
            s=1.;
            phi=(m-48.)*TAU/20.+.16;
            size=.015;
            tone=.78;
        }else{
            s=.16+.10*hs.x;
            phi=(m-68.)*TAU/8.;
            size=.019;
            tone=.52;
            warm=1.;
        }
        o=bellAt(s,phi,beat3,rr);
        p=at+(X*o.x+Y*(o.y*1.25-.30*warm)+Z*o.z)*R;
        cell(p,size*(.8+.4*hs.z)*on,vec3(0.),tone,warm,beat3*(.25+.45*step(48.,m)),dg);
        return;
    }
    m-=76.;
    float j=floor(m/13.);
    e=(m-13.*j+.5)/13.;
    float phi=j*TAU/4.+.4;
    p=at+(X*cos(phi)+Z*sin(phi))*R*(.70-.30*e)-Y*R*(.1+2.7*e)+X*.06*sin(vmT*3.-e*5.+j)*(.3+e)-v*.16*e;
    cell(p,.0125*(1.-.55*e)*on,vec3(0.),.62-.3*e,0.,.2*beat3,dg);
}
// A double strand wound round a swimming line, with a flower for a head that shuts on the prey.
void huntFlake(float i,float per,vec2 dg){
    float j=floor(i/per),m=i-per*j,reach,fade,s,neck=floor(per*.76);
    vec3 p,q;
    if(tOne<.10)return;
    if(m<neck){
        float lane=mod(m,2.);
        s=(floor(m*.5)+hs.y)/(neck*.5);
        streamAt(j,s,p,reach,fade);
        if(s>reach||fade<=0.)return;
        float x2,y2;
        streamAt(j,min(1.,s+.012),q,x2,y2);
        vec3 dir=normalize(q-p+vec3(.00001)),x=normalize(cross(vec3(.02,1.,.03),dir)),y=cross(dir,x);
        float size=.030,tone=.34+.12*lane,off=spine(size,tone);
        float phi=s*21.-vmT*6.4+lane*PI,r=(.150+.06*sin(s*15.-vmT*6.))*(.40+.60*sin(PI*min(1.,s*1.05)));
        // The band follows its own helix, so it shows its width.
        vec3 out3=x*cos(phi)+y*sin(phi),along=normalize(dir*.9+(y*cos(phi)-x*sin(phi))*.6),across=normalize(cross(along,out3));
        p+=out3*r+across*off*.085+out3*abs(off)*.05*sin(s*60.-vmT*9.);
        // Nuclei run home along the spine.
        float home=step(abs(off),.16)*step(.25,hs.z),run=comet(s*3.+vmT*1.5+j*.3,5.),front=exp(-(reach-s)*16.)*step(reach,.999);
        vec3 loose=(h13(i+5.)-.5)*(1.-fade)*vec3(1.8,1.3,1.8)+vec3(0.,.5*(1.-fade),0.);
        cell(p+loose,size*(.55+.45*fade)*fade*(1.+.6*run*home),dir*(.075*front+.014),tone+.22*run,home,max(front,run*.9*home),dg);
        return;
    }
    m-=neck;
    float t=tOne-leapOf(j),x3,y3;
    if(t<=0.)return;
    streamAt(j,1.,p,reach,fade);
    streamAt(j,reach,p,x3,fade);
    streamAt(j,max(0.,reach-.05),q,x3,y3);
    if(fade<=0.)return;
    vec3 dir=normalize(p-q+vec3(.00001)),x=normalize(cross(vec3(.02,1.,.03),dir)),y=cross(dir,x);
    // Eight petals spread on the way, fold round the prey and keep drinking.
    float count=floor((per-neck)/8.),k=floor(m/count),e=(m-count*k+hs.y)/count,w=hs.x*2.-1.,shut=ramp(.22,.36,t);
    if(k>7.5)return;
    float beat3=heartbeat(vmT-.1*j),open=mix(.35+1.0*bump(.02,.34,t),-.62+.20*beat3,shut);
    float L=mix(.30,.88,ramp(.04,.22,t))*(1.-.18*shut),a=.55+open*(.35+1.1*e),r=.07+L*e*sin(clamp(a,-.4,2.4))*mix(1.,.62,shut);
    float wide=.20*sin(PI*pow(max(.0001,e),.7))*(1.-.3*shut),phi=k*TAU/8.+t*1.7*(1.-shut)+w*wide/max(.12,r);
    p+=(x*cos(phi)+y*sin(phi))*r+dir*(L*e*cos(clamp(a,-.4,2.4))-.16);
    float rim=smoothstep(.6,.95,abs(w));
    cell(p,(.036-.014*e)*(.6+.8*hs.z)*fade,vec3(0.),.30+.40*e+.20*rim,step(abs(w),.16)*step(e,.7),.25*beat3+.75*exp(-abs(t-.33)*10.),dg);
}
// The road of the leap: a frilled ribbon laid along the whole way of the feet, a moment ahead of
// them, from where the player stood to where the server has put them.
vec3 roadAt(float row){return score3(row,60.,32.)-travel(row)+mark3*leapLeft(row);}
void roadFlake(float i,float count,vec2 dg){
    float rows=count/8.,u=(floor(i/8.)+hs.y)/rows,w=(mod(i,8.)+.5+(hs.x-.5)*.9)/4.-1.;
    float t0=.03,t1=.61;
    if(actionId()!=2.||tTwo>1.6)return;
    float at=mix(t0,t1,u),age=tTwo-at,late=step(1500.,count);
    float laid=ramp(-.16,-.04,age-.05*abs(w)),gone=ramp(.30+.20*hs.z,.62+.22*hs.z,age+.10*late);
    if(laid<=0.||gone>=1.)return;
    float row=510.+at*60.,size=.021,tone=.34;
    vec3 a=roadAt(row),b=roadAt(row+2.),dir=normalize(b-a+vec3(.0001,0.,.0001));
    vec3 side=normalize(cross(dir,vec3(0.,1.,0.)));
    float edge2=smoothstep(.55,.95,abs(w)),half2=.46+.05*sin(u*31.-vmT*4.);
    vec3 p=a+vec3(0.,-.72,0.)+side*w*half2;
    p.y+=.10*w*w+.085*sin(u*46.-vmT*7.+w*1.4)*w*w+.30*(1.-laid)*(hs.z-.5)+.55*gone*gone*(hs.x-.25);
    p+=side*gone*gone*(hs.y-.5)*1.5+dir*gone*.4*(hs.w-.5);
    float foot=exp(-age*age*50.),run=comet(u*2.6-vmT*1.7+hs.w*.1,4.),lane=step(abs(w),.13);
    size*=(.55+.95*hs.z*hs.z)*(1.+.5*edge2)+.6*foot;
    cell(p,size*laid*(1.-gone),dir*(.020+.05*run*(1.-edge2))*(1.-gone),tone+.36*edge2+.30*foot+.22*run,lane*step(.30,hs.x),max(foot*.8,max(run*.55*(1.-edge2),.5*(1.-ramp(-.10,.12,age)))),dg);
}
// The drained bud lets go of all its cells at once, like a dandelion: a sphere of spores that
// slows down in the air and then sinks as rain.
bool shed(float s,vec3 out3,inout vec3 p,inout float size,inout vec3 along,inout float alive){
    float t=after-.34-.10*hs.z*hs.z-.07*(1.-s);
    if(t<=0.)return true;
    float life=1.05+.75*hs.x;
    if(t>life)return false;
    vec3 v=p-goal-vec3(0.,1.9,0.);
    v=normalize(v+(hs.wxy-.5)*2.4+.0001);
    float w=hs.w*TAU+t*(2.2+2.*hs.x),far=(1.3+4.6*hs.y*hs.y+1.3*hs.z)*(1.-exp(-t*3.4));
    p+=v*vec3(1.,.90,1.)*far+vec3(cos(w),0.,sin(w))*.22*t-vec3(0.,.62*t*t,0.);
    p.y=max(.05,p.y);
    float u=t/life;
    size*=(1.-u*u*u)*(1.+.8*exp(-t*5.));
    along=v*.16*exp(-t*9.);
    alive=max(alive,.85*exp(-t*3.));
    return true;
}
void petalFlake(float i,vec2 dg){
    if(after>2.3)return;
    float k=floor(i/672.),m=i-672.*k,row=floor(m/16.),c=m-16.*row,inner=step(7.5,k);
    float s=(row+.5+(hs.x-.5)*.7)/42.,w=(c+.5+.5*mod(row,2.)+(hs.y-.5)*.7)/16.5*2.-1.,R;
    w=sign(w)*(1.-pow(1.-abs(w),1.45));
    vec3 p,n;
    petalAt(k,s,w,p,n,R);
    float grow=flowerGrow(),b=ruin(),edge2=smoothstep(.80,.97,abs(w)),rib=1.-smoothstep(.04,.10,abs(w)),open=flowerOpen();
    // Side veins leave the rib at an angle, as in a leaf.
    float v=fract(s*8.-abs(w)*2.1),vein=1.-smoothstep(.08,.24,abs(v-.5));
    float size=(.026+.034*hs.z*hs.z+.024*vein+.024*rib+.026*edge2)*(.35+.65*grow);
    float front=dot(n,normalize(eye-p)),outer=smoothstep(-.25,.45,front);
    // Inside the bowl the light of the heart, outside the depth of the sea.
    float tone=-.02+.22*s*s+.62*edge2+.29*vein+mix(.17,-.04,outer)*(1.-.6*edge2)+inner*.04,kind=rib*step(hs.z,.80);
    float beat3=heartbeat(vmT*1.25-.60*s-.02*k),snap=exp(-abs(hold-.90)*17.)*(1.-ramp(0.,.45,b));
    float line=max(vein,edge2),alive=beat3*(.05+.60*line)+snap*(.08+.72*line)+.7*exp(-(grow-s)*14.)*step(grow,.98)*line;
    tone+=.20*beat3*(.25+.75*line)+.16*snap;
    // Shut, the lips meet and draw the winding of the bud; everything between them goes dark.
    float shut=(1.-open)*grow*(1.-line);
    tone-=(.15+.10*inner)*shut;
    size*=1.-.24*shut;
    tone=mix(tone,.42+.34*s+.25*beat3,kind)-(hs.y-.5)*.18;
    vec3 along=vec3(0.),out3=normalize(vec3(p.x-goal.x,.35,p.z-goal.z)+.001);
    if(!shed(s,out3,p,size,along,alive))return;
    cell(p,size,along,tone,kind,alive,dg);
}
// Filaments wave from the lips of the petals; their ends carry lamps.
void filamentFlake(float i,vec2 dg){
    if(tEnd<.10||after>2.0)return;
    float k=floor(i/64.),m=i-64.*k,f=floor(m/16.),e=(m-16.*f+.5)/16.,w=(f-1.5)*.42,R;
    vec3 p,n;
    petalAt(k,1.-.10*abs(w),w,p,n,R);
    float open=flowerOpen(),grow=ramp(.30,.62,hold),L=(1.3+.8*h11(k*3.+f))*grow*mix(.55,1.,open),g=vmT*2.7-e*4.2+k+f*1.7;
    vec3 out3=normalize(vec3(p.x-goal.x,0.,p.z-goal.z)+.001);
    // While the bud winds itself shut the filaments lie along its tip.
    vec3 a=vec3(cos(k*2.4+f),0.,sin(k*2.4+f));
    out3=normalize(mix(a,out3,smoothstep(.0,.35,open))+.0001);
    vec3 side=vec3(-out3.z,0.,out3.x);
    p+=(out3*mix(.30,.60,open)+vec3(0.,mix(.75,.55,open),0.))*L*e+(side*sin(g)+out3*cos(g*.8)*.6)*L*.20*e;
    float tip=step(.93,e),size=(.018+.040*tip)*(1.-.4*e*(1.-tip))*grow,alive=tip*(.35+.4*sin(vmT*3.+k*2.+f))+.5*exp(-abs(hold-.90)*15.);
    vec3 along=vec3(0.);
    if(!shed(1.,out3,p,size,along,alive))return;
    cell(p,size,along,.45+.35*e,tip,alive,dg);
}
// The heart of the flower: ninety-six stamens round the prey. They lean in when the bud shuts.
void stamenFlake(float i,vec2 dg){
    if(after>.9)return;
    float k=floor(i/16.),e=(i-16.*k+.5)/16.,g1=h11(k*3.7+1.),g2=h11(k*5.3+9.),grow=outCubic(ramp(.16+.12*g1,.52+.12*g1,hold)),shut=ease(.60,.90,hold);
    if(grow<=0.)return;
    float phi=k*GOLDEN,r0=.75+1.55*sqrt((k+.5)/96.),H=(1.55+1.15*g2)*grow,w=vmT*(1.8+g1)-e*2.4+k;
    vec3 d=vec3(cos(phi),0.,sin(phi)),side=vec3(-d.z,0.,d.x);
    float lean=mix(.55,-.75*r0*.6,shut);
    vec3 p=goal+d*(r0+lean*e*e)+vec3(0.,H*e*(1.+.6*shut),0.)+(side*sin(w)+d*cos(w*.7))*.13*e;
    float tip=step(.80,e),b=ruin();
    p+=(d*(1.+2.*hs.x)+vec3(0.,1.6*hs.y,0.))*outCubic(ramp(.1,.9,b));
    cell(p,(.015+.030*tip*sin(PI*ramp(.78,1.02,e)))*(.75+.5*hs.z)*(1.-ramp(.25,.9,b)),vec3(0.),.36+.40*e,step(.30,e)*step(hs.y,.35+.65*tip),.55*tip*heartbeat(vmT*1.25-.2*g1)+.6*exp(-abs(hold-.90)*14.),dg);
}
// Roots of light run out under the grass in sixteen spirals and drink; the bite sends them away
// as rings on water.
void rootFlake(float i,vec2 dg){
    float j=floor(i/96.),u=(i-96.*j+hs.y)/96.,b=ruin();
    float grown=outCubic(ramp(.0,.42,hold)),r=2.3+5.4*u*u;
    if(tEnd<=0.||u>grown||b>1.3)return;
    float phi=j*TAU/16.+1.35*log(r)+.10*sin(u*19.+j*2.)+.05*sin(vmT*1.7+u*8.)+.06*(hs.x-.5)*(1.-u);
    float run=comet(u*1.6+vmT*1.1+j*.37,5.),size=(.016+.020*hs.z*hs.z)*(1.15-.6*u),tone=.26+.30*(1.-u),y=.05;
    vec3 along=vec3(0.);
    if(b>0.){
        float ring=floor(hs.x*4.),t=max(0.,b-.09*ring);
        r=mix(r,3.2+7.*(1.-exp(-t*2.6)),smoothstep(0.,.12,t));
        y+=(.25+.6*hs.w)*sin(PI*ramp(0.,.8,t));
        size*=1.5*(1.-ramp(.45,1.25,b));
        run=exp(-t*3.);
        phi+=hs.y*.4;
    }else{
        float q=phi+.05;
        along=(vec3(cos(q),0.,sin(q))*(r-.12)-vec3(cos(phi),0.,sin(phi))*r)*(.10+.35*run);
    }
    cell(vec3(goal.x+r*cos(phi),y,goal.z+r*sin(phi)),size,along,tone+.34*run,step(.90,hs.z),run*.8,dg);
}
// Plankton. A few lights drift with the player; in the finale the meadow swims to the flower;
// afterwards it streams home to the caster and the rest comes down as healing rain.
void planktonFlake(float i,vec2 dg){
    vec4 g=h14(i*1.7+913.);
    vec3 p,along=vec3(0.);
    float b=ruin(),size,kind=step(.88,hs.z);
    if(b>0.){
        if(i<700.){
            // Home: a double strand from the bud to the chest.
            float t=b-.10-.62*g.x;
            if(t<=0.||t>.62)return;
            float s=t/.62;
            s=s*s*(3.-2.*s);
            vec3 from=goal+vec3(0.,4.2*g.y+.6,0.)+vec3(g.z-.5,0.,g.w-.5)*2.4,to=heartAt();
            vec3 dir=normalize(to-from),x=normalize(cross(vec3(0.,1.,0.),dir)),y=cross(dir,x);
            float phi=s*11.+step(.5,hs.x)*PI-vmT*3.,r=.62*sin(PI*pow(s,.7))+.02;
            p=mix(from,to,s)+vec3(0.,1.5*sin(PI*s)*(1.-.5*g.y),0.)+(x*cos(phi)+y*sin(phi))*r;
            along=dir*.12*sin(PI*s);
            cell(p,(.020+.032*hs.y*hs.y)*(1.-.5*s),along,.52+.3*s,step(.45,hs.z),.35+.45*s,dg);
            return;
        }
        float t=b-.35-.95*hs.x;
        if(t<=0.||t>1.8)return;
        float u=t/1.8,w=vmT*(1.2+g.w)+hs.w*TAU;
        p=vec3(goal.x+(g.x-.5)*19.,.06+6.6*(1.-u)*(.35+.65*g.z),goal.z*.52+(g.y-.5)*22.)+vec3(sin(w),0.,cos(w*.8))*.28;
        cell(p,(.014+.032*hs.y*hs.y)*sin(PI*sqrt(u)),vec3(0.),.52+.3*g.w,kind,.45*step(.75,g.z),dg);
        return;
    }
    if(tEnd<=0.){
        if(i>640.)return;
        float on=smoothstep(.1,.6,tLive-.3*hs.w)*(1.-leaving()),life=fract(g.x+vmT*(.10+.12*g.y)),near=step(i,220.);
        vec3 area=mix(vec3(13.,3.4,15.),vec3(3.2,2.4,3.2),near),mid=mix(vec3(0.,.7,goal.z*.62),rootAt(0.),near);
        p=mid+(vec3(g.z,life,g.w)-vec3(.5,.35,.5))*area;
        p.xz+=vec2(sin(vmT*1.1+hs.x*TAU+life*5.),cos(vmT*.9+hs.y*TAU))*.18;
        p.y=max(.06,p.y);
        cell(p,(.008+.018*hs.x*hs.x)*on*sin(PI*life),vec3(0.),.50,kind,.35*step(.86,hs.y),dg);
        return;
    }
    // Schools that spiral in over the meadow and climb the petals.
    float life=hold*1.5+g.x,u=fract(life),cycle=floor(life);
    if(hold>.88||(cycle<.5&&u<g.x))return;
    vec4 e=h14(i*2.3+cycle*131.);
    float school=floor(e.x*7.),r=mix(8.6,2.6,u*u*(3.-2.*u)),phi=school*TAU/7.+2.6*u+.26*(e.y-.5)+.54*log(r);
    float y=.25+1.5*e.z*sin(PI*u)+.30*sin(u*14.+school-vmT*3.);
    p=goal+vec3(cos(phi)*r,y,sin(phi)*r)+(e.wyz-.5)*.75*(1.-.5*u);
    float w2=phi+.07;
    along=(vec3(cos(w2),0.,sin(w2))*(r-.10)-vec3(cos(phi),0.,sin(phi))*r)*.32;
    size=(.010+.022*g.z*g.z)*smoothstep(0.,.12,u)*(1.-smoothstep(.92,1.,u));
    cell(p,size,along,.40+.35*u,kind,.20+.5*u*u*step(.5,e.y),dg);
}
// On a mob: five polyps that open and close with the beat, a strand that carries what they drink
// home, the leap of the infection from the middle of the group, and the burst when all divide.
void colonyFlake(float i,vec2 dg){
    if(tOne<.30||i>=2048.||after>.7)return;
    float id=markIndex,seeded=tOne-.38-.055*id,split=tTwo-.14,b=ruin();
    vec3 body=mark3+vec3(0.,1.12,0.);
    if(i<1000.){
        // Polyps: a cushion of cells and eight arms each. They double in size at every beat.
        float k=floor(i/200.),m=i-200.*k,stage=ramp(0.,.14,seeded-.13*k)*.55+.27*ramp(.45,.60,seeded)+.32*ramp(.02,.16,split)+.55*ramp(.05,.35,tEnd);
        if(stage<=0.)return;
        float a=k*2.4+id*1.3-1.57,y=k<.5?.18:k<1.5?-.35:k<2.5?.52:k<3.5?-.10:-.62;
        vec3 n=normalize(vec3(cos(a),.22+.3*sin(k*2.),sin(a))),at=body+vec3(cos(a)*.27,y,sin(a)*.27);
        vec3 x=normalize(cross(vec3(.03,1.,.02),n)),v=cross(n,x),p;
        float beat3=heartbeat(vmT-.08*k),size,tone,kind,R=.44*stage*(1.+.18*beat3);
        if(m<40.){
            float c=(m+.5)/40.,phi=m*GOLDEN,r=sqrt(c)*.34*R;
            p=at+(x*cos(phi)+v*sin(phi))*r+n*(.12*R*(1.-c));
            size=.020+.016*hs.x;
            tone=.40+.40*(1.-c);
            kind=1.;
        }else{
            m-=40.;
            float arm=floor(m/20.),e=(m-20.*arm+hs.y)/20.,phi=arm*TAU/8.+.5*sin(vmT*1.6+arm),curl=(1.05+.55*sin(vmT*2.2-e*2.+arm))*(.75+.45*beat3);
            float r=R*(.30+.95*e*cos(curl*e*.55)),h=R*(.95*sin(curl*e)+.05);
            vec3 o=x*cos(phi+e*.7)+v*sin(phi+e*.7);
            p=at+o*r+n*h;
            size=(.028-.014*e)*(.7+.6*hs.x)+.018*step(.94,e);
            tone=.26+.50*e;
            kind=step(.94,e);
        }
        float loose=ramp(0.,.6,b);
        p+=n*loose*2.2*hs.y+vec3(0.,loose*.8*hs.x,0.);
        cell(p,size*sat(stage*2.2)*(1.-loose),vec3(0.),tone+.2*beat3,kind,max(.45*beat3,exp(-abs(split-.04)*12.)),dg);
        return;
    }
    if(i<1384.){
        // The strand home. Apricot nuclei travel to the caster, green ones hold the line.
        float s=(i-1000.+hs.y)/384.,on=ramp(.10,.45,seeded-.35*(1.-s))*(1.-ramp(.0,.30,tEnd-.12*s));
        if(on<=0.)return;
        vec3 to=heartAt(),mid=mix(to,body,s);
        float w=s*6.-vmT*2.6+id*1.9,lift=sin(PI*s);
        vec3 p=mid+vec3(sin(w)*.30,-.55*lift+.16*cos(w*1.3),.12*cos(w))*lift;
        float home=step(.55,hs.z),run=comet(s*2.2+vmT*1.15+id*.21,4.);
        p+=(hs.xwz-.5)*.07;
        cell(p,(.0105+.016*home*run+.006*hs.x)*on,vec3(0.),.38+.4*run*home,home,run*home*.9,dg);
        return;
    }
    if(i<1640.){
        // The infection hops over from the middle of the group: one cell, two, four, eight.
        float m=i-1384.,t=split+.02-.04*id,u=ramp(0.,.30,t),lane=mod(m,8.),e=floor(m/8.)/32.;
        if(t<=0.||t>.62)return;
        float s=clamp(u*1.25-e*.30,0.,1.),step4=floor(s*3.99),spread=step4/3.;
        vec3 from=goal+vec3(0.,1.3,0.),p=mix(from,body,s);
        float phi=floor(lane/exp2(3.-step4))*TAU/exp2(step4)+s*4.;
        p+=vec3(cos(phi)*.22*spread,1.25*sin(PI*s)+.22*spread*sin(phi),sin(phi)*.22*spread);
        cell(p,.036*(1.-e*.75)*(1.-ramp(.36,.62,t)),vec3(0.),.75-.35*e,step(e,.10),1.-e,dg);
        return;
    }
    if(i<1792.){
        // Stunned: a ring of cells turns over the head.
        float m=i-1640.,phi=m*TAU/152.+vmT*1.5,on=ramp(.12,.35,split-.05*id)*(1.-ramp(.0,.25,tEnd));
        if(on<=0.)return;
        float big=step(mod(m,19.),1.5);
        vec3 p=mark3+vec3(cos(phi)*.46,2.20+.05*sin(phi*3.+vmT*3.),sin(phi)*.46);
        cell(p,(.012+.028*big)*on,vec3(0.),.50,big,big*.4,dg);
        return;
    }
    // Division: a sphere of daughters leaves the body and slows down in the air as in water.
    float t=split-.02,c=1.-2.*hs.x,phi=hs.y*TAU,s=sqrt(max(0.,1.-c*c));
    if(t<=0.||t>.95)return;
    float r=(.45+1.25*hs.z)*(1.-exp(-t*5.));
    vec3 n=vec3(s*cos(phi),c*.7+.15,s*sin(phi));
    cell(body+n*r+vec3(sin(vmT*2.+hs.w*9.)*.08*t,.35*t,0.),(.020+.026*hs.w*hs.w)*(1.-ramp(.45,.95,t)),n*.10*exp(-t*9.),.55,step(.70,hs.w),exp(-t*4.),dg);
}
void riteFlake(float s,vec2 dg){
    hs=h14(s+3.);
    if(forTarget()){colonyFlake(s,dg);return;}
    if(s<1536.)bellFlake(s,dg);
    else if(s<2560.)ribbonFlake(s-1536.,128.,0.,dg);
    else if(s<4096.){
        if(blooming())stamenFlake(s-2560.,dg);
        else huntFlake(s-2560.,512.,dg);
    }else if(s<5120.)roadFlake(s-4096.,1024.,dg);
    else if(s<15872.){
        s-=5120.;
        if(blooming())petalFlake(s,dg);
        else if(s<4608.)huntFlake(s,1536.,dg);
        else if(s<7680.)ribbonFlake(s-4608.,384.,1.,dg);
        else roadFlake(s-7680.,3072.,dg);
    }else if(s<16896.)filamentFlake(s-15872.,dg);
    else if(s<18432.)rootFlake(s-16896.,dg);
    else if(s<19200.)medusaFlake(s-18432.,dg);
    else planktonFlake(s-19200.,dg);
}
#endif
#ifdef VM_SHADE
// The flower takes the light from the meadow under it.
void riteShade(float slot,vec2 dg){
    if(slot>.5||tEnd<.05)return;
    float a=.50*ramp(.05,.45,hold)*(1.-ease(.25,.9,after)),R=mix(7.8,3.9,ramp(.58,.90,hold));
    if(a<.004)return;
    groundQuad(vec3(goal.x,.035,goal.z),vec2(R),0.,dg);
    vQuad=vec4(dg,1.,.75);
    vRGB=vec4(vec3(.05,.13,.14),a);
}
#endif
#ifdef VM_LIGHT
const vec3 GLOW_SEA=vec3(.10,.86,.62),GLOW_FOAM=vec3(.62,1.,.86),GLOW_DEEP=vec3(.02,.36,.42),GLOW_SEED=vec3(1.,.62,.36);
void beam(vec3 a,vec3 b,float w,vec3 color,float power,vec2 dg){
    tube(a,b,w,color,power*wideShare()*clearOf(a,b,3.2),5.,dg);
}
void riteLight(float s,vec2 dg){
    float beat3=heartbeat(vmT),b=ruin();
    if(forTarget()){
        float seeded=tOne-.38-.055*markIndex,on=ramp(0.,.3,seeded)*(1.-ramp(0.,.3,after)),flash=exp(-abs(tTwo-.18)*8.);
        if(seeded<=0.)return;
        if(s<1.)pool(mark3+vec3(0.,.04,0.),1.7,GLOW_SEA,on*(.14+.12*beat3+.35*flash),0.,dg);
        else if(s<2.)glow(behind(mark3+vec3(0.,1.1,0.),.8),1.8,GLOW_SEA,on*(.20+.14*beat3+.45*flash),0.,dg);
        else if(s<3.)glow(behind(mark3+vec3(0.,1.2,0.),.6),1.2+1.5*ramp(0.,.3,tTwo-.14),GLOW_FOAM,step(.14,tTwo)*.8*exp(-max(0.,tTwo-.14)*8.),0.,dg);
        return;
    }
    vec4 h=h14(s+71.),g=h14(s*1.7+913.);
    float S=hold,up=step(.0001,tEnd),live3=smoothstep(.05,.5,tLive)*(1.-leaving());
    if(s<1.){if(!ownEyes())glow(behind(heartAt()+vec3(0.,.9,0.),1.2),1.9*fed(),GLOW_SEA,live3*(.16+.12*beat3),0.,dg);return;}
    if(s<2.){pool(rootAt(0.)*vec3(1.,0.,1.)+vec3(0.,.04,0.),2.6,GLOW_SEA,live3*(.09+.06*beat3)*(1.-ramp(.2,1.6,rootAt(0.).y-.6)),0.,dg);return;}
    if(s<5.){
        // The heart of the flower and the light that fills it.
        float i=s-2.,grow=flowerGrow()*up*(1.-ramp(.10,.75,b)),snap=exp(-abs(S-.90)*13.)*(1.-ramp(0.,.35,b));
        vec3 at=goal+vec3(0.,1.7+1.0*(1.-flowerOpen()),0.);
        glow(at,i<.5?8.5:i<1.5?4.:2.0,i<.5?GLOW_DEEP:i<1.5?GLOW_SEA:GLOW_SEED,grow*(i<.5?.24:i<1.5?.18:.34)*(1.+.6*heartbeat(vmT*1.25))+up*snap*(i<.5?.45:.60),0.,dg);
        return;
    }
    if(s<9.){
        // Rings on the ground: one for every beat, then the ring of the bite.
        float i=s-5.,x=i<2.5?fract(vmT/.84):ramp(0.,.9,b);
        if(i<2.5){
            float r=(1.2+(i+x)*2.4),on=up*flowerGrow()*(1.-ramp(0.,.1,b));
            pool(vec3(goal.x,.045,goal.z),r/.88,GLOW_SEA,on*.22*(1.-(i+x)/3.),7.,dg);
        }else if(b>0.&&x<1.)pool(vec3(goal.x,.05,goal.z),(3.2+7.*outCubic(x))/.88,GLOW_SEA,(1.-x)*(1.-x)*.34,7.,dg);
        return;
    }
    s-=9.;
    if(s<96.){
        // A soft tube along the rib of every petal.
        float k=floor(s/6.),e=s-6.*k,R;
        vec3 a,c,n;
        if(tEnd<.06||after>.9)return;
        petalAt(k,e/6.,0.,a,n,R);
        petalAt(k,(e+1.)/6.,0.,c,n,R);
        float wave=heartbeat(vmT*1.25-.60*(e+.5)/6.-.02*k),snap=exp(-abs(S-.90)*13.);
        beam(a+n*.1,c+n*.1,mix(.75,.35,e/6.)*(.3+.7*flowerGrow()),e>3.5?GLOW_FOAM:GLOW_SEA,(.07+.17*wave+.30*snap)*(1.-ramp(.15,.8,b)),dg);
        return;
    }
    s-=96.;
    if(s<36.){
        // The hunting streams give light on their way.
        float j=floor(s/12.),e=s-12.*j,reach,fade;
        vec3 a,c;
        if(tOne<.1)return;
        streamAt(j,e/12.,a,reach,fade);
        if(e/12.>reach)return;
        streamAt(j,min(reach,(e+1.)/12.),c,reach,fade);
        beam(a,c,.42,GLOW_SEA,.22*fade*(1.+.9*exp(-(reach-e/12.)*7.)*step(reach,.99)),dg);
        return;
    }
    s-=36.;
    if(s<6.){
        // The bite: a soft burst and a star.
        float j=mod(s,3.),t=tOne-leapOf(j)-.27,reach,fade;
        if(t<=0.||t>.6)return;
        vec3 p;
        streamAt(j,1.,p,reach,fade);
        if(s<3.)glow(behind(p,.4),1.2+1.2*ramp(0.,.4,t),GLOW_FOAM,1.1*exp(-t*7.),0.,dg);
        else glow(p-normalize(p-eye)*.7,.9,GLOW_FOAM,exp(-t*11.),3.,dg);
        return;
    }
    s-=6.;
    if(s<8.){
        // The way home after the bite.
        float a=s/8.,c=(s+1.)/8.,on=bump(.08,1.15,b);
        vec3 from=goal+vec3(0.,2.8,0.),to=heartAt();
        beam(mix(from,to,a)+vec3(0.,1.2*sin(PI*a),0.),mix(from,to,c)+vec3(0.,1.2*sin(PI*c),0.),.75*(1.-.5*a),GLOW_SEA,on*.34,dg);
        return;
    }
    s-=8.;
    if(s<2.){
        if(b<=0.)return;
        if(s<1.)glow(goal+vec3(0.,2.4,0.),6.5+8.*b,GLOW_FOAM,.80*exp(-b*7.),0.,dg);
        else glow(behind(heartAt(),1.),2.6,GLOW_FOAM,.50*bump(.2,1.5,b),0.,dg);
        return;
    }
    s-=2.;
    if(s<6.){
        vec3 at,v;
        float R,phase,on;
        youngAt(s,at,v,R,phase,on);
        if(on>0.&&length(at-eye)>1.8)glow(at,R*2.3,GLOW_SEA,on*(.20+.22*heartbeat(phase)),0.,dg);
        return;
    }
    s-=6.;
    if(s<300.){
        // Points of light in the water, a few large ones out of focus.
        float life=fract(g.x+vmT*(.07+.10*g.y)),near=step(s,110.);
        vec3 area=near>.5?vec3(3.4,2.6,3.4):vec3(15.,4.2,17.),mid=near>.5?rootAt(0.):vec3(0.,.9,goal.z*.58);
        vec3 p=mid+(vec3(g.z,life,g.w)-vec3(.5,.35,.5))*area;
        p.xz+=vec2(sin(vmT*1.3+h.x*TAU+life*5.),cos(vmT*1.1+h.y*TAU))*.22;
        if(length(p-eye)<.9)return;
        float big=step(.90,h.z)*(1.-near),pulse=.55+.45*sin(vmT*(1.5+2.*h.w)+h.x*TAU);
        glow(p,big>.5?.05+.07*h.w:.013+.020*h.w,h.y>.86?GLOW_SEED:mix(GLOW_SEA,GLOW_FOAM,h.w),live3*sin(PI*life)*pulse*(big>.5?.30:.60),0.,dg);
    }
}
#endif
