// Skills 9 wings, 10 halo, 11 claw. Every borrowed grain is laid out as a thin plate in a
// designed part; ranks give each part a fixed set of grains, so nothing is scattered.
// Model pixels: feet at 0, +x the player's left, +z behind the back.

#ifdef VM_ATTACHMENT
// The body supplies the stream. This mesh indexes the detailed designs independently.
float growOrder=0.;
float wingsRank(Grain g) { return g.localId; }
float haloRank(Grain g) { return g.localId; }
float clawRank(Grain g) { return g.localId; }
float surgeRank(Grain g) { return g.localId; }
bool clawSurgeGrain(vec3 rest, float id) { return id>=1402.; }
#else
// -- claims (go to voxel_morph_grain_claims.h through build_grain_assets.py) -------------------
bool wingsGrain(vec3 rest, float id) {
    if (skeletonGrain(rest,id)) return false;
    bool torsoBack=id>=384. && id<832. && rest.z>0.;
    bool outerArms=id>=832. && id<1216. && abs(rest.x)>5.;
    bool upperLegs=id<384. && abs(rest.x)>1. && rest.y>=6.;
    return torsoBack || outerArms || upperLegs;
}
bool haloGrain(vec3 rest, float id) {
    if (skeletonGrain(rest,id)) return false;
    bool headBack=id>=1216. && rest.z>0.;
    bool torsoShell=id>=384. && id<832. && abs(rest.z)>1.;
    bool shoulderBack=id>=832. && id<1216. && rest.y>=20. && rest.z>0.;
    return headBack || torsoShell || shoulderBack;
}
bool clawBaseGrain(vec3 rest, float id) {
    if (skeletonGrain(rest,id)) return false;
    bool leftArm=id>=832. && id<1024.;
    bool leftTorso=id>=384. && id<832. && rest.x>0.;
    bool leftLeg=id<192. && rest.x>1.;
    return leftArm || leftTorso || leftLeg;
}
bool clawSurgeGrain(vec3 rest, float id) {
    if (skeletonGrain(rest,id)) return false;
    bool rightLeg=id>=192. && id<384. && rest.x<-1.;
    bool rightBack=id>=384. && id<832. && rest.x<-1. && rest.z>0.;
    return rightLeg || rightBack;
}

// -- ranks -------------------------------------------------------------------------------------
float torsoRow(float y) { return y-2.*step(4.5,y)-step(7.5,y)-2.*step(11.5,y); }
float limbRow(float y) { return y-step(3.5,y)-step(6.5,y)-step(9.5,y); }
vec3 torsoCell(float l) { return vec3(mod(l,8.),floor(l/32.),mod(floor(l/8.),4.)); }
vec3 limbCell(float l) { return vec3(mod(l,4.),floor(l/16.),mod(floor(l/4.),4.)); }

float wingsRank(Grain g) {
    if (g.part==1.) {
        vec3 c=torsoCell(g.localId);
        float x=c.x<3.?c.x:c.x-2.;
        return torsoRow(c.y)*12.+x*2.+c.z-2.;
    }
    vec3 c=limbCell(g.localId);
    if (g.part<4.) {
        float arm=g.part==2.?0.:1.;
        float x=arm<.5?c.x-1.:c.x;
        return 106.+arm*108.+limbRow(c.y)*12.+x*4.+c.z;
    }
    float leg=g.part==4.?0.:1.;
    float x=leg<.5?c.x-1.:c.x;
    return 322.+leg*72.+(c.y-6.)*12.+x*4.+c.z;
}
float haloRank(Grain g) {
    if (g.part==0.) {
        float l=g.localId;
        float x=mod(l,8.), y=floor(l/64.), z=mod(floor(l/8.),8.);
        return y*24.+(x<3.?x:x-2.)*4.+z-4.;
    }
    if (g.part==1.) {
        vec3 c=torsoCell(g.localId);
        return 192.+torsoRow(c.y)*12.+(c.x<3.?c.x:c.x-2.)*2.+step(1.5,c.z);
    }
    vec3 c=limbCell(g.localId);
    float row=c.y<9.?0.:c.y-9.;
    return 300.+(g.part==2.?0.:24.)+row*8.+c.x*2.+c.z-2.;
}
// 0..587: the right arm, then what the left half lends.
float clawRank(Grain g) {
    if (g.part==3.) return g.localId;
    if (g.part==2.) return 192.+limbRow(floor(g.localId/16.))*16.+mod(g.localId,16.);
    if (g.part==1.) {
        vec3 c=torsoCell(g.localId);
        return 336.+torsoRow(c.y)*12.+(c.x-5.)*4.+c.z;
    }
    vec3 c=limbCell(g.localId);
    return 444.+c.y*12.+(c.x-1.)*4.+c.z;
}
float surgeRank(Grain g) {
    if (g.part==1.) {
        vec3 c=torsoCell(g.localId);
        return 144.+torsoRow(c.y)*6.+c.x*2.+c.z-2.;
    }
    vec3 c=limbCell(g.localId);
    return c.y*12.+c.x*4.+c.z;
}
#endif

// -- common ------------------------------------------------------------------------------------
float organLot(Grain g, float salt) {
    return fract(g.seed.x*29.7+g.seed.y*13.3+g.seed.z*7.9+salt);
}
// A stage only records its plate; the angles are worked out in one place. GLSL inlines every
// call, so building them at each branch made the program too large to compile.
bool oPlate=false;
vec3 oAlong=vec3(1.,0.,0.), oAcross=vec3(0.,1.,0.);
void organPlate(inout Look look, vec3 at, vec3 along, vec3 across, float len, float wide, float thick) {
    look.center=at;
    look.halfSize=vec3(len,wide,thick)*.5;
    look.stretch=vec3(0.);
    oPlate=true;
    oAlong=along;
    oAcross=across;
}
void organFinish(inout Look look) {
    if (oPlate) slab(oAlong,oAcross,look.angles);
    oPlate=false;
}
void organPaint(inout Look look, vec3 color, float glow, float alpha) {
    look.color=color;
    look.glow=glow;
    look.alpha=alpha;
    look.skin=0.;
    look.surface.w=0.;
    look.flatLight=0.;
}
float organEase(float x) {
    x=1.-clamp(x,0.,1.);
    return 1.-x*x*x;
}

// The halo closes its hollow shell. The claw keeps its hollow half.
void organClose(inout Look look, inout vec3 shift, vec3 grow) {
    look.center+=shift;
    look.halfSize*=grow;
}
void haloClose(inout Look look, Grain g) {
    vec3 shift=vec3(0.), grow=vec3(1.);
    if (g.id>=1216. && g.rest.z<0.) { shift.z=g.rest.z+4.; grow.z=2.; }
    else if (g.id>=384. && g.id<832. && abs(g.rest.z)<1.) { shift.z=g.rest.z*2.; grow.z=3.; }
    else if (g.id>=832. && g.id<1216. && g.rest.y>=20. && g.rest.z<0.) { shift.z=g.rest.z+2.; grow.z=2.; }
    organClose(look,shift,grow);
}

// -- 9: wings ----------------------------------------------------------------------------------
#moj_import <omniparticles:attached_organs/voxel_morph_wing_forms.glsl>
// One texel per logical grain. Its inward faces can fill a missing normal skin cell;
// skeleton, wound ownership and the wing's own grains retain their original IDs.
void wingBodyCell(inout Grain g, float face) {
    vec3 slot=wingBytes(vec2(1984.5+mod(g.id,64.),2012.5+floor(g.id/64.)));
    if (field(slot.z,exp2(face),2.)<.5) return;
    g.id=slot.x+256.*slot.y;
    bodyCell(g.id,g.rest,g.halfSize,g.part,g.localId);
    g.seed=grainSeed(g.id);
}
#moj_import <omniparticles:attached_organs/voxel_morph_wing_motion.glsl>
// Over dive: three stacked pairs. layer 0 upper, 1 middle, 2 lower.
void wingLayer(inout Wing w, float layer) {
    w.lift+=layer<.5?.66:(layer<1.5?0.:-.72);
    w.scale*=layer<.5?.80:(layer<1.5?1.:.68);
}
void organWings(inout Look look, Grain g, Motion m, Frame f) {
    if (f.form>.5) return;
    float phase=field(f.state,1.,4.), tier=field(f.state,256.,4.);
    float el=field(f.state,1024.,8.), over=field(f.state,8192.,2.), loose=field(f.state,16384.,2.);
    float shieldAge=field(f.data.y,1.,32.), bare=field(f.data.y,1024.,64.)/63.;
    float pitch=wingPitch(f);
    float driveCode=wingDriveCode(f);
    float time=f.time;
    float n=6.+2.*min(tier,2.);
    float idx=wingsRank(g);
    vec3 source=look.color;
    look.owned=true;

    float shield=phase>1.5 && phase<2.5 ? organEase(shieldAge/4.)*(1.-smoothstep(15.,18.,shieldAge)*.15) : 0.;
    float air=wingSpread(f);
    Wing w;
    w.side=mod(idx,2.)<.5?1.:-1.;
    float stepRock=w.side*m.speed*sin(m.stride-1.1)*(1.-air)*(1.-shield);
    w.fold=mix(.94,1.,air);
    w.lift=mix(-.10+wingBreath(el,w.side,time),.08+.045*sin(time*5.2)+pitch*.16,air);
    w.lift+=.075*stepRock+air*wingBank(f)*w.side*.12;
#ifdef VM_ATTACHMENT
    // The manta design hangs entirely below its root on an upright body.
    // Turn its fins out from the shoulder as the socket approaches the floor.
    if (el==5.) w.lift+=1.24*max(0.,1.-socket.x/21.4)*(1.-air);
#endif
    w.sweep=mix(.29,.15+.21*max(0.,pitch),air)+.08*stepRock;
    w.shield=shield;
    w.scale=1.;
    w.fold=mix(w.fold,.62,shield);
    w.lift=mix(w.lift,-.24,shield);
    w.root=vec3(w.side*2.4,21.4+.44*stepRock,mix(2.8,-1.6,shield));

    // Each side: 24 grains for what is never shot away, the rest shared out among its n
    // units. Every face of a grain is one particle.
    float k=idiv(idx-imod(idx,2.),2.);
    vec2 uv=faceUV(f.face,f.corner);
    Spark d=Spark(vec2(0.),0.,vec2(0.),.6,.6,vec3(1.),1.,.6);
    bool used=false;
    float index=-1., motion=0., layer=0.;
    if (k<24.) {
        index=k*6.+f.face;
    } else {
        float per=idiv(209.,n);
        float j=idiv(k-24.,per), gi=imod(k-24.,per);
        if (j>=n) { look.gone=true; return; }
        // The server's mask bit is the unit's number: the outermost go first.
        float num=2.*(n-1.-j)+(w.side>0.?0.:1.);
        float present=field(f.data.x,floor(exp2(num)+.5),2.);
        float one=gi*6.+f.face, all=per*6.;
        if (present<.5 || phase>2.5) {
            // Gone from the wing. While it grows back, motes gather in from outside.
            float s=(j+.5)/n;
            if (bare>0. && one<24. && s<bare+.15) {
                vec3 r=spread(one,j);
                float u=fract(time*1.1+r.x);
                d.q=armAt(.06+.9*s)+vec2(0.,-3.-7.*r.z)+vec2(cos(r.y*TAU),sin(r.y*TAU))*9.*(1.-u);
                d.len=d.wide=.2+.8*u;
                d.color=wingTone(el,el>.5 && el<1.5 && w.side<0.?2.:mod(one,2.));
                d.alpha=max(.04,u);
                d.glow=1.;
                used=true;
            }
        } else {
            // The table is in fan order, so a unit is a run of it: one sector of the wing.
            index=144.+floor((j*all+one)*1248./(n*all));
        }
    }
    if (index>-.5) {
        // Ice and fire are two different wings: after the snowflake's 144 places the table
        // holds 624 of ice (+x, the left seen from behind) and then 624 of fire.
        if (el>.5 && el<1.5 && index>143.5)
            index=144.+idiv(index-144.,2.)+(w.side>0.?0.:624.);
        wingParticle(d,el,index,motion,layer);
        wingStir(d,motion,index,time);
        if (driveCode>=0. && driveCode<21.) wingFlash(d,el,w.side,driveCode);
        // Over dive: three stacked pairs, each a third of the particles.
        if (over>.5 && layer<2.5) {
            float pair=imod(index,3.);
            wingLayer(w,pair);
            // The awakening unfolds the existing white fan from its shoulder.
            // Preserve the artist's particle table, wing joints and feather slots.
            float opening=field(f.data.x,1048576.,16.)/15.;
            if (opening>0.) {
                float rise=smoothstep(pair*.13,.72+pair*.13,opening);
                w.scale*=1.+1.55*rise;
                w.root.y+=(1.-pair)*6.*rise;
                w.lift+=(1.-pair)*.145*rise;
                w.sweep+=.16*(1.-rise);
                d.color=mix(d.color,vec3(.92,.98,1.),.32*rise);
                d.glow=1.;
            }
        }
        if (el<.5) {
            vec3 grey=vec3(dot(source,vec3(.3,.59,.11)));
            d.color*=mix(vec3(1.),mix(grey,source,.6)*.55+.55,.30);
        }
        d.depth=layer<2.5?(fract(index*.7548)-.5)*.9:fract(index*.7548)*.05;      // a loose cloud
        used=true;
    }
    if (!used) { look.gone=true; return; }
    // Every particle writes depth, so a faint one would punch a hole in what is drawn after
    // it: they fade by shrinking.
    if (d.alpha<.84) { float keep=sqrt(max(d.alpha,0.)/.84); d.len*=keep; d.wide*=keep; d.alpha=.84; }
    vec3 at, along=vec3(0.);
    if (layer>2.5) {
        // Stays on the back, whatever the wings do: clear of the head, and outside the shoulders
        // leaning back as far as the wings sweep (.29 a pixel), or their roots would cover it.
        at=vec3(w.side*(2.4+d.q.x),21.4+d.q.y,4.5+d.depth+max(d.q.x,0.)*.29);
        along=vec3(w.side*d.axis.x,d.axis.y,d.q.x>0.?d.axis.x*.29:0.);
    } else {
        WingJoint joint;
        wingJoints(w,joint,d.q,el,f.data,air,time);
        at=wingPoint(w,joint,d.q,d.depth);
        if (dot(d.axis,d.axis)>.001) along=wingPoint(w,joint,d.q+d.axis,d.depth)-at;
        if (driveCode>21. && index>=144. && !f.eyes)
            wingSlip(d,at,along,f,el,w.side,index,(driveCode-21.)*.1);
    }
    // Curl low trailing feathers clear of the floor on the weighted step.
    if (at.y<6.) at.y=mix(at.y,36./(12.-at.y),(1.-air)*(1.-shield));
    look.center=at+sparkCorner(along,d.len,d.wide,uv)*w.scale;
#ifdef VM_ATTACHMENT
    growOrder=clamp(length(at-w.root)/31.,0.,1.);
#endif
    look.halfSize=vec3(0.);
    look.stretch=vec3(0.);
    look.angles=vec3(0.);
    vec3 ink=d.color;
    if (loose>.5) ink=mix(ink,vec3(dot(ink,vec3(.3,.59,.11))),.25);
    organPaint(look,ink,d.glow,d.alpha);
    look.flatLight=1.;
}

// -- 10: halo ----------------------------------------------------------------------------------
// 228 grains draw the design, the other 120 are shared out among the n ornaments the halo can
// shoot. Every face of a grain is one particle of the table.
#moj_import <omniparticles:attached_organs/voxel_morph_relic_forms.glsl>
void organHalo(inout Look look, Grain g, Motion m, Frame f) {
    if (f.form>.5) return;
#ifndef VM_ATTACHMENT
    if (!haloGrain(g.rest,g.id)) { haloClose(look,g); return; }
#endif
    float guard=field(f.state,1.,2.), out_=field(f.state,2.,2.);
    float shot=field(f.state,4.,32.), caught=field(f.state,128.,32.);
    float el=field(f.state,4096.,8.), over=field(f.state,32768.,2.), loose=field(f.state,65536.,2.);
    float mask=field(f.data.x,1.,512.), n=field(f.data.x,512.,16.);
    float volley=field(f.data.y,32.,32.);
    float time=f.time;
    if (n<.5) n=6.;
    vec3 centre=vec3(0.,27.6+.3*sin(time*1.7),6.6);
    float flash=max(shot<8.?1.-shot/8.:0.,volley<10.?1.-volley/10.:0.);
    float hit=caught<7.?1.-caught/7.:0.;
    float rank=haloRank(g);
    look.owned=true;
    float scale=over>.5?1.04:.9;
    bool ornament=rank>227.5;
    float k=0., idx=rank*6.+f.face;
    if (ornament) {
        float j=rank-228., per=idiv(120.,n);
        k=idiv(j,per);
        // The mask bit is the ornament's number; a bit that is clear means it is away.
        if (k>=n || field(mask,floor(exp2(k)+.5),2.)<.5) { look.gone=true; return; }
        idx=1368.+imod(k,2.)*120.+imod(j,per)*6.+f.face;
    } else if (out_>.5) { look.gone=true; return; }
    Mite d=haloEntry(el,idx);
    float glow;
    haloStir(d,idx,time,glow);
    vec2 at=d.p.xy;
    float size=d.size*scale;
    if (ornament) {
        // Ornaments ride the rim, the first at the top.
        Mite head=haloEntry(el,1608.);
        float a=1.5708+k*TAU/n+time*.28;
        vec2 radial=vec2(cos(a),sin(a));
        if (head.size<1.5) at=vec2(at.x*radial.y+at.y*radial.x,at.y*radial.y-at.x*radial.x);
        at+=radial*(head.p.x+flash*2.4+.4*sin(time*2.3+k*1.9));
        size*=1.15;
    } else {
        if (d.kind>.5 && d.kind<1.5) at=relicTurn(at,time*.28);
        else if (d.kind>1.5 && d.kind<2.5) at=relicTurn(at,-time*.40);
        else if (d.kind>2.5) at*=1.+.04*sin(time*1.8);
        at*=1.+.1*flash;
        if (guard>.5) { size*=1.2; glow=max(glow,.95); }
    }
    look.center=centre+vec3(at*scale,d.p.z)+sparkCorner(vec3(0.),size,size,faceUV(f.face,f.corner));
#ifdef VM_ATTACHMENT
    // Two fronts meet at the crown. The orbiting prisms lock in last.
    growOrder=ornament ? 1. : .43+.43*at.y/max(length(at),.01);
#endif
    look.halfSize=vec3(0.);
    look.stretch=vec3(0.);
    look.angles=vec3(0.);
    vec3 ink=mix(d.color,vec3(1.),flash*.5);
    ink=mix(ink,vec3(1.,.36,.30),hit*.75);
    if (loose>.5) ink=mix(ink,vec3(dot(ink,vec3(.3,.59,.11))),.3);
    organPaint(look,ink,max(glow,max(flash,hit)),1.);
    look.flatLight=1.;
}

// -- 11: claw ----------------------------------------------------------------------------------
const vec3 CLAW_ROOT=vec3(-6.,21.8,0.);
struct Arm {
    vec3 e, w, h;
    float curl, size, shake;
};
Arm armOf(vec3 e, vec3 w, vec3 h, float curl, float size, float shake) {
    Arm a;
    a.e=e; a.w=w; a.h=h; a.curl=curl; a.size=size; a.shake=shake;
    return a;
}
vec3 flatSwing(float a) { return vec3(sin(a),0.,-cos(a)); }
Arm armBlend(Arm a, Arm b, float k) {
    return armOf(mix(a.e,b.e,k),mix(a.w,b.w,k),mix(a.h,b.h,k),
                 mix(a.curl,b.curl,k),mix(a.size,b.size,k),mix(a.shake,b.shake,k));
}
#moj_import <omniparticles:attached_organs/voxel_morph_claw_sweep.glsl>
float slamDrop(float t) {
    float k=clamp((t-1.5)/6.5,0.,1.);
    return k*k-.075*armPulse(t,1.7,1.7);
}
float hookReach(float t) {
    return smoothstep(1.,6.,t)*(1.-smoothstep(9.,16.,t));
}
// Stretch through acceleration, squash at contact and let the extremities ring down.
float clawFlex(float phase, float t) {
    if (phase<.5) return 0.;
    if (phase<1.5) return -.16*armPulse(t,1.6,1.6)+.11*armPulse(t,5.,2.);
    if (phase<3.5) return .10*armPulse(t,4.,2.5)-.06*armPulse(t,8.,2.);
    if (phase<4.5) return .23*armPulse(t,6.4,1.7)-.32*armBounce(t-8.);
    if (phase<5.5) return -.27*armBounce(t);
    return -.15*armPulse(t,1.2,1.2)+.24*armPulse(t,4.7,1.7)-.22*armBounce(t-6.);
}
vec3 elasticHand(vec3 p, float flex) {
    return p*vec3(1.+flex,1.-.5*flex,1.-.5*flex);
}
Arm clawPose(float phase, float ticks, float windup, float charge, vec3 aim, float time, vec3 gait) {
    float idle=sin(time*2.1);
    Arm ready=armOf(vec3(-14.6,17.6,1.6),vec3(-19.4,10.+.35*idle,-3.6),vec3(-21.6,6.8+.35*idle,-7.6),
                    .62+.12*idle,1.,0.);
    // Keep the shoulder socket fixed. Swing the long arm past the hip and lift the
    // knuckles over the ground. Only the ready pose inherits the walk during a strike.
    ready.e+=vec3(-.85*gait.z,.7*gait.z,3.7*gait.x);
    ready.w+=vec3(-1.15*gait.z,1.7*gait.z-.76*gait.y,5.7*gait.y+1.1*gait.x);
    ready.h+=vec3(-1.4*gait.z,1.95*gait.z-.84*gait.y,8.3*gait.y-.45*gait.x);
    ready.curl+=.25*gait.y-.12*gait.x;
    if (phase<.5) return ready;
    float load=phase>1.5 && phase<2.5?windup/18.:charge;
    Arm raised=armOf(vec3(-14.6,26.5,3.2),vec3(-14.2,39.,1.4),vec3(-13.2,43.4,-3.),
                     .22+.18*sin(time*9.)*load,1.+.38*load,.25+.55*load);
    if (phase<2.5) {
        float t=phase<1.5?ticks:windup;
        float lift=smoothstep(.5,6.,t)+.105*armPulse(t,6.7,2.)-.045*armPulse(t,9.,2.);
        Arm start=armBlend(ready,raised,lift);
        if (phase<1.5) return start;
        return swipeArm(start,ready,ticks);
    }
    Arm low=armOf(vec3(-11.5,21.,-9.),vec3(-8.6,10.4,-17.),vec3(-7.6,6.6,-21.5),.85,1.18,0.);
    if (phase<3.5) {
        float back=smoothstep(0.,7.,ticks)+.13*armPulse(ticks,7.5,2.)-.05*armPulse(ticks,10.,1.8);
        return armBlend(low,ready,back);
    }
    if (phase<4.5) {
        Arm slam=armBlend(raised,low,slamDrop(ticks));
        float bounce=armBounce(ticks-8.);
        slam.e.y+=2.8*bounce;
        slam.w.y-=3.7*bounce;
        slam.h.y-=2.2*bounce;
        slam.shake+=1.25*armPulse(ticks,8.6,1.5);
        return slam;
    }
    if (phase<5.5) {
        Arm prop=armOf(vec3(-12.6,13.,5.),vec3(-12.4,5.4,4.2),vec3(-12.2,2.6,.6),.95,1.,0.);
        prop.e.z+=4.*armBounce(ticks);
        return armBlend(ready,prop,1.-smoothstep(6.,15.,ticks));
    }
    vec3 d=normalize(aim+vec3(0.,0.,-.001));
    float k=hookReach(ticks);
    float snap=armBounce(ticks-6.);
    Arm hook=armOf(CLAW_ROOT+d*mix(9.,13.,k),CLAW_ROOT+d*(18.+16.*k+3.*snap),
                   CLAW_ROOT+d*(23.+17.*k+4.*snap),.78-.62*k+.62*smoothstep(6.,8.,ticks),1.,0.);
    return armBlend(ready,hook,smoothstep(0.,3.,ticks)*(1.-smoothstep(10.,18.,ticks)));
}
void armBasis(vec3 d, out vec3 u, out vec3 v) {
    vec3 up=abs(d.y)<.93?vec3(0.,1.,0.):vec3(0.,0.,1.);
    u=normalize(up-d*dot(up,d));
    v=cross(d,u);
}
#moj_import <omniparticles:attached_organs/voxel_morph_claw_skin.glsl>
// Each of the eight claws is a design in the data texture, drawn in the frames of the arm's three
// bones: shoulder to elbow, elbow to wrist, and the hand. Fingers curl and a jaw opens in the
// hand's frame, and the frost scythe grows long in the sweep.
void organClaw(inout Look look, Grain g, Motion m, Frame f, inout vec4 held) {
    float phase=field(f.state,1.,8.), half_=field(f.state,8.,256.), charge=field(f.state,2048.,64.)/63.;
    float surging=field(f.state,131072.,2.), el=field(f.state,262144.,8.);
    float loose=field(f.state,4194304.,2.);
    float alt=field(f.data.y,1.,2.), hitAge=field(f.data.y,2.,32.);
    float swing=field(f.data.z,1.,256.)/255.;
    vec3 aim=unpackDirection(f.data.x);
    float ticks=half_*.5, time=f.time;
    if (f.form>.5) return;
    vec3 gait=armGait(m,el==3. || el==6.?1.:.45);
#ifdef VM_ATTACHMENT
    bool arm=false, extra=clawSurgeGrain(g.rest,g.id);
#else
    bool arm=g.part==3.;
    bool base=!arm && clawBaseGrain(g.rest,g.id);
    bool extra=surging>.5 && clawSurgeGrain(g.rest,g.id);
    if (!arm && !base && !extra) {
        if (g.part==2.) {
            // What is left of the other arm closes up into a withered bone: three kept rows, end to end.
            float u=((9.-floor(g.localId/16.))/3.+mod(g.localId,16.)/16.)/3.;
            vec3 at=vec3(4.9+.45*sin(u*3.14159)+(mod(g.localId,4.)-1.5)*.30,22.8-u*10.4,
                         (mod(floor(g.localId/4.),4.)-1.5)*.30-1.4*u*u);
            look.center=at;
            look.halfSize=vec3(.38,.44,.38)*(abs(u-.5)<.07?1.35:1.);
            look.angles=vec3(0.);
            pitchAbout(look,vec3(5.,22.8,0.),.58*gait.x);
        } else if (g.part==1. && g.rest.x>1.) {
            // The emptied side keeps thin ribs, drawn in toward their ends.
            look.halfSize.y*=.55;
            look.center.z*=1.-.07*g.rest.x;
        }
        return;
    }
#endif
    vec3 source=look.color;
    look.owned=true;
    bool sweep=phase>1.5 && phase<2.5;
    if (sweep) ticks=swipeClock(ticks,swing);
    Arm a=clawPose(phase,ticks,f.data.w,charge,aim,time,gait);
    if (el>.5 && el<1.5 && alt>.5) a.curl=max(a.curl,1.75);
    float form=clawForm(el,alt);
    float r=extra?surgeRank(g):clawRank(g);
    float order=r/(extra?198.:588.);
    float idx=(extra?3528.:0.)+r*6.+f.face;
    Mite d=clawEntry(form,idx);
    if (!f.eyes) clawSample=clawSwatch(d,el,extra,hitAge);
    float glow;
    clawStir(d,idx,time,glow);
    vec3 root=CLAW_ROOT;
#ifdef VM_ATTACHMENT
    // Lower the elbow to the socket. Keep the knuckles and the impact at ground
    // level; the forearm pivots upward on very flat bodies.
    vec3 fit=vec3(-socket.z,socket.x,0.)-root;
    root+=fit;
    a.e+=fit*vec3(1.,.49,1.);
    a.w+=fit*vec3(1.,.55*smoothstep(12.,35.,a.w.y),1.);
    a.h+=fit*vec3(1.,.55*smoothstep(12.,35.,a.h.y),1.);
#endif
    vec3 d1=normalize(a.e-root), d2=normalize(a.w-a.e), d3=normalize(a.h-a.w);
    vec3 u1, v1, u2, v2, u3, v3;
    armBasis(d1,u1,v1); armBasis(d2,u2,v2); armBasis(d3,u3,v3);
    float bone=imod(d.kind,4.), part=idiv(d.kind,4.);
    vec3 p=d.p;
    vec3 at;
    if (bone<.5) at=root+(a.e-root)*(p.x/10.)+u1*p.y+v1*p.z;
    else if (bone<1.5) at=a.e+(a.w-a.e)*(p.x/11.)+u2*p.y+v2*p.z;
    else {
        if (part>1.5) {
            // A jaw that opens about its hinge.
            float open=.22+.2*sin(time*2.3)+.35*charge;
            float c=cos(open), s=sin(open);
            vec2 q=p.xy-vec2(4.,-.8);
            p.xy=vec2(4.,-.8)+vec2(c*q.x+s*q.y,-s*q.x+c*q.y);
        } else if (part>.5 && p.x>6.) {
            // Fingers that close as the claw does.
            float k=max(a.curl*.095,.01), ang=k*(p.x-6.);
            p.xy=vec2(6.+sin(ang)/k,-(1.-cos(ang))/k)+p.y*vec2(sin(ang),cos(ang));
        }
        float stretch=0.;
        if (sweep && form>.5 && form<1.5) {
            // The scythe grows long, its hook trailing behind the turn.
            stretch=smoothstep(0.,.18,swing)*(1.-smoothstep(.82,1.,swing));
            float w=sweepAngle(ticks);
            vec3 trail=vec3(cos(w),0.,sin(w));
            u3=normalize(mix(u3,normalize(trail-d3*dot(trail,d3)),min(1.,stretch*3.)));
            v3=cross(d3,u3);
            p.x*=1.+.7*stretch;
            p.yz*=1.-.3*stretch;
        }
        p=sweep ? swipeHand(p,ticks,f.data.w) : elasticHand(p,clawFlex(phase,ticks));
        at=a.w+d3*p.x+u3*p.y+v3*p.z;
    }
    float size=d.size*a.size;
    at=root+(at-root)*a.size;
    // The impact and the charge make the whole arm tremble.
    at+=vec3(sin(time*53.+order*9.),cos(time*47.+order*7.),sin(time*59.))*a.shake*.35;
    vec3 ink=d.color;
    if (loose>.5) ink=mix(ink,vec3(dot(ink,vec3(.3,.59,.11))),.3);
    if (hitAge<6.) { ink=mix(ink,vec3(1.),(1.-hitAge/6.)*.6); glow=max(glow,1.-hitAge/6.); }
    // In the sweep each particle smears back along the turn.
    vec3 along=vec3(0.);
    float len=size;
    if (sweep && swing<.97) {
        float q=sweepAngle(ticks);
        float reach=length(at-root)/46.;
        float smear=reach*reach*4.2*armPulse(ticks,3.35,1.85);
        along=vec3(cos(q),0.,sin(q));
        len=size+smear;
        at-=along*smear*.5;
    }
    look.center=at+sparkCorner(along,len,size,faceUV(f.face,f.corner));
#ifdef VM_ATTACHMENT
    growOrder=clamp((bone+clamp(p.x/11.,0.,1.))/3.,0.,1.);
#endif
    look.halfSize=vec3(0.);
    look.stretch=vec3(0.);
    look.angles=vec3(0.);
    organPaint(look,ink,glow,1.);
    look.flatLight=1.;
    // Streams between the body and the arm: equipping, the surge pouring in, the surge going back.
    float travel=1.;
    if (extra) travel=clamp(charge*1.75-order*.7,0.,1.);
    if (extra && phase>2.5 && phase<3.5) travel=1.-clamp(ticks/12.*1.7-(1.-order)*.7,0.,1.);
    else if (extra && phase>3.5) travel=1.;
#ifndef VM_ATTACHMENT
    if (!arm && phase<.5 && ticks<12.) travel=clamp(ticks/6.*1.7-order*.7,0.,1.);
#endif
    if (travel<.999) {
        float k=travel*travel*(3.-2.*travel);
        vec3 chest=vec3(1.5,20.,-4.8), shoulder=vec3(-5.,25.5,-3.4);
#ifdef VM_ATTACHMENT
        chest=vec3(0.,socket.x,-2.);
        shoulder=root+vec3(0.,3.,-1.);
#endif
        vec3 goal=look.center;
        vec3 here=mix(mix(mix(g.rest,chest,k),mix(chest,shoulder,k),k),
                      mix(mix(chest,shoulder,k),mix(shoulder,goal,k),k),k);
        float moving=sin(3.14159*k);
        look.center=here;
        look.halfSize=g.halfSize*.92*(1.-smoothstep(.55,1.,k));
        look.stretch=normalize(goal-g.rest+vec3(.001))*moving*2.4;
        look.color=mix(source,mix(look.color,vec3(.9,.94,1.),moving*.5),smoothstep(0.,.5,k));
        look.glow=max(look.glow*k,moving*.35);
        look.skin=0.;
        look.alpha=1.;
        look.flatLight=step(.3,k);
    }
}

// -- first person ------------------------------------------------------------------------------
// A flat piece in screen space: centre in clip space, long axis, half sizes in half heights.
vec4 organQuad(Frame f, vec2 at, vec2 axis, float len, float wide, float layer) {
    if (f.face!=2.) return vec4(3.,3.,1.,1.);
    float asp=abs(PROJ[0][0]/PROJ[1][1]);
    axis=normalize(axis+vec2(.00001,0.));
    vec2 offset=axis*f.corner.x*len+vec2(-axis.y,axis.x)*f.corner.y*wide;
    offset.x*=asp;
    return vec4(at+offset,-.9+layer,1.);
}
// Height units from the lower right corner of the view.
vec2 cornerSpot(vec2 q) {
    return vec2(1.+q.x*abs(PROJ[0][0]/PROJ[1][1]),-1.+q.y);
}
// One particle of a design as a diamond in the view: `size` is its half diagonal in half heights.
vec4 organDot(Frame f, vec2 at, float size, float layer) {
    vec2 c=faceUV(f.face,f.corner);
    vec2 offset=vec2(c.x-c.y,c.x+c.y)*size*.5;
    offset.x*=abs(PROJ[0][0]/PROJ[1][1]);
    return vec4(cornerSpot(at)+offset,-.9+layer,1.);
}
vec4 clawEyes(inout Look look, Grain g, Frame f, Motion m) {
    vec4 nothing=vec4(3.,3.,1.,1.);
    float phase=field(f.state,1.,8.), ticks=field(f.state,8.,256.)*.5;
    float charge=field(f.state,2048.,64.)/63., el=field(f.state,262144.,8.);
    float alt=field(f.data.y,1.,2.), hitAge=field(f.data.y,2.,32.);
    float swing=field(f.data.z,1.,256.)/255.;
    float time=f.time;
    bool extra=clawSurgeGrain(g.rest,g.id);
    if (extra && (phase<.5 || charge<.05)) return nothing;
    float form=clawForm(el,alt);
    bool scythe=form>.5 && form<1.5;
    bool sweep=phase>1.5 && phase<2.5;
    if (sweep) ticks=swipeClock(ticks,swing);
    float r=extra?surgeRank(g):clawRank(g);
    float idx=(extra?3528.:0.)+r*6.+f.face;
    Mite d=clawEntry(form,idx);
    float bone=imod(d.kind,4.), part=idiv(d.kind,4.);
    // The upper arm is out of sight; the forearm and the hand grow from the corner.
    if (bone<.5) return nothing;
    clawSample=clawSwatch(d,el,extra,hitAge);
    float glow;
    clawStir(d,idx,time,glow);
    vec3 gait=armGait(m,el==3. || el==6.?1.:.45);
    Arm a=clawPose(phase,ticks,f.data.w,charge,vec3(0.,0.,-1.),time,gait);
    if (el>.5 && el<1.5 && alt>.5) a.curl=max(a.curl,1.75);
    vec2 elbow=vec2(.10,-.18), wrist=vec2(-.36,.24);
    vec2 dir=normalize(wrist-elbow), n=vec2(-dir.y,dir.x);
    vec3 p=d.p;
    float ks=bone<1.5?length(wrist-elbow)/11.:.030;
    if (bone>1.5) {
        if (part>1.5) {
            float open=.22+.2*sin(time*2.3)+.35*charge;
            float c=cos(open), s=sin(open);
            vec2 q=p.xy-vec2(4.,-.8);
            p.xy=vec2(4.,-.8)+vec2(c*q.x+s*q.y,-s*q.x+c*q.y);
        } else if (part>.5 && p.x>6.) {
            float k=max(a.curl*.095,.01), ang=k*(p.x-6.);
            p.xy=vec2(6.+sin(ang)/k,-(1.-cos(ang))/k)+p.y*vec2(sin(ang),cos(ang));
        }
        // The long frost blade gains extra reach from the new spring too.
        // Foreshorten just its screen projection to keep the reticle clear.
        if (sweep && scythe)
            p.x*=1.+.32*smoothstep(0.,.18,swing)*(1.-smoothstep(.82,1.,swing));
        p=sweep ? swipeHand(p,ticks,f.data.w) : elasticHand(p,clawFlex(phase,ticks));
    }
    vec2 at=bone<1.5?mix(elbow,wrist,p.x/11.):wrist+dir*p.x*ks;
    at+=n*(p.z*.85-p.y*.45)*ks*1.15+dir*p.y*.2*ks;
    float layer=-(p.y*.75+p.z*.2)*.0006;
    // Motion of the whole hand, about the corner it grows from.
    vec2 pivot=vec2(.14,-.2);
    float turned=0., size=1.+.30*charge;
    vec2 shift=vec2(.02,-.012)*vec2(sin(time*1.9),cos(time*2.3));
    if (phase>.5 && phase<1.5) shift=vec2(sin(time*41.),cos(time*37.))*.008*charge+vec2(.04,.04)*charge;
    if (sweep) swipeView(ticks,f.data.w,turned,size,shift);
    if (phase>2.5 && phase<3.5) {
        float back=1.-smoothstep(0.,7.,ticks)-.13*armPulse(ticks,7.5,2.);
        shift=vec2(-.26,-.10)*back;
        size=1.+.20*back;
    }
    if (phase>3.5 && phase<4.5) {
        float k=slamDrop(ticks);
        shift=mix(vec2(.04,.04),vec2(-.26,-.10),k); size=1.30-.10*k;
        shift.y-=.12*armBounce(ticks-8.);
    }
    if (phase>4.5 && phase<5.5) shift.y-=.12*armBounce(ticks);
    if (phase>5.5) {
        float k=hookReach(ticks)+.16*armBounce(ticks-6.);
        size=1.+.22*k; shift=vec2(-.24,.10)*k;
    }
    float walk=phase<.5?1.:0.;
    if (phase>.5 && phase<1.5) walk=1.-smoothstep(.5,6.,ticks);
    if (sweep) walk=(1.-smoothstep(.5,6.,f.data.w))*(1.-smoothstep(0.,2.,ticks))
                    +smoothstep(6.,10.,ticks);
    if (phase>2.5 && phase<3.5) walk=smoothstep(0.,7.,ticks);
    if (phase>5.5) walk=smoothstep(10.,18.,ticks);
    turned+=.085*gait.y*walk;
    shift+=vec2(.065*gait.x,.065*gait.z-.032*gait.y)*walk;
    at=pivot+relicTurn(at-pivot,turned)*size+shift;
#ifdef VM_ATTACHMENT
    growOrder=clamp((bone+clamp(p.x/11.,0.,1.))/3.,0.,1.);
#else
    float arrive=!extra && phase<.5 ? clamp(ticks/6.,0.,1.):1.;
    at+=vec2(.2,-.45)*(1.-arrive);
#endif
    vec3 ink=d.color;
    if (hitAge<6.) { ink=mix(ink,vec3(1.),1.-hitAge/6.); glow=1.; }
    look.color=ink;
    look.glow=glow*.8;
    look.alpha=1.;
    look.skin=0.;
    look.surface.w=0.;
    // Fit the full motion about the lower right, including shake and diamond radii.
    // Reserve the central quarter for aiming. The scythe extends during its sweep.
    float aspect=abs(PROJ[1][1]/PROJ[0][0]);
    float fit=min(min(1.,aspect),.22+aspect*(scythe?.28:.37));
    return organDot(f,at*fit,d.size*ks*size*.8*fit,layer);
}
vec4 haloEyes(inout Look look, Grain g, Frame f) {
    vec4 nothing=vec4(3.,3.,1.,1.);
    float el=field(f.state,4096.,8.), caught=field(f.state,128.,32.);
    float mask=field(f.data.x,1.,512.), n=field(f.data.x,512.,16.);
    float alert=field(f.data.y,1024.,16.);
    float time=f.time;
    if (n<.5) n=6.;
    float rank=haloRank(g);
    look.skin=0.;
    look.surface.w=0.;
    if (rank>227.5) {
        // One small mark per ornament along the top: bright when it is home.
        float pi_=rank-228., per=idiv(120.,n);
        float k=idiv(pi_,per), j=imod(pi_,per);
        if (k>=n || j>5.) return nothing;
        bool here=field(mask,floor(exp2(k)+.5),2.)>.5;
        vec2 home=vec2((k-(n-1.)*.5)*.058,.915-.004*abs(k-(n-1.)*.5));
        float asp=abs(PROJ[0][0]/PROJ[1][1]);
        vec2 point_=j<.5?vec2(0.,.034):(j<1.5?vec2(.017,0.):(j<2.5?vec2(0.,-.034):vec2(-.017,0.)));
        vec2 next=j<.5?vec2(.017,0.):(j<1.5?vec2(0.,-.034):(j<2.5?vec2(-.017,0.):vec2(0.,.034)));
        vec2 at=home, axis=vec2(0.,1.);
        float len=.008, wide=.006;
        if (j<3.5) { at+=(point_+next)*.5*vec2(asp,1.); axis=next-point_; len=.021; wide=.0038; }
        else if (j<4.5 && here) { len=.015; wide=.008; }
        else return nothing;
        float pulse=.85+.15*sin(time*3.+k);
        look.color=here?organTone(el,j<3.5?2.:1.)*pulse:vec3(.55,.58,.66);
        look.glow=here?1.:0.;
        look.alpha=here?.96:.42;
        return organQuad(f,at,axis,len,wide,0.);
    }
    float i=rank;
    if (alert>.5 && i<26.) {
        // A bracket of crystal light on the side the threat is coming from.
        float angle=(alert-1.)*.785398;
        float spread=(i/25.-.5)*.62;
        vec2 dir=vec2(sin(angle+spread),cos(angle+spread));
        vec2 at=dir/max(abs(dir.x),abs(dir.y))*(.955-.012*mod(i,2.));
        float pulse=.55+.45*sin(time*11.);
        look.color=mix(vec3(.74,.46,1.),vec3(1.,.82,.36),mod(i,2.));
        look.glow=1.;
        look.alpha=.5+.45*pulse;
        return organQuad(f,at,vec2(dir.y,-dir.x),.022,.006+.004*pulse,0.);
    }
    if (caught<7. && i>=30. && i<70.) {
        float s=(i-30.)/39.-.5;
        vec2 at=vec2(s*1.15,.82-s*s*.5);
        look.color=organTone(el,2.);
        look.glow=1.;
        look.alpha=(1.-caught/7.)*.8;
        return organQuad(f,at,vec2(1.,-s*1.),.018,.004,0.);
    }
    return nothing;
}
vec4 wingEyes(inout Look look, Grain g, Frame f) {
    vec4 nothing=vec4(3.,3.,1.,1.);
    float phase=field(f.state,1.,4.);
    float el=field(f.state,1024.,8.), shieldAge=field(f.data.y,1.,32.);
    float time=f.time;
    if (!gShowBorder) return nothing;
    float idx=wingsRank(g);
    look.skin=0.;
    look.surface.w=0.;
    if (phase>1.5 && phase<2.5) {
        // The shield: four quills closing in from each side.
        float i=idx-96.;
        if (i<0. || i>=96.) return nothing;
        float side=mod(i,2.)<.5?1.:-1.;
        float k=idiv(imod(floor(i*.5),48.),12.), q=imod(floor(i*.5),12.);
        float r=idiv(q,3.), c=imod(q,3.)-1.;
        float t=(r+.5)/4.;
        float k_=organEase(shieldAge/4.);
        vec2 root=vec2(side*(1.22-.12*k_),-.92+k*.34);
        vec2 dir=normalize(vec2(-side*.38,1.));
        float wide=.25+.75*sin(3.14159*(t*.85+.08));
        vec2 at=root+dir*t*(.62+.05*k)*vec2(.62,1.)+vec2(dir.y,-dir.x)*c*.026*wide*side;
        look.color=mix(wingTone(el,0.),wingTone(el,mod(k,2.)<.5?1.:2.),abs(c)*.6+t*.3);
        look.glow=.4;
        look.alpha=.55*(1.-smoothstep(15.,18.,shieldAge));
        return organQuad(f,at,vec2(dir.x*.62,dir.y),.085,.017*wide+.003,.001*k);
    }
    float driveCode=wingDriveCode(f);
    if (driveCode>=0. && idx<48.) {
        // Only the outer edges of the first-person view carry rushing air.
        float side=imod(idx,2.)<.5?1.:-1.;
        bool cruise=driveCode>=21.;
        float t=cruise?fract(time*(1.9+.7*g.seed.z)+g.seed.y):(driveCode-g.seed.y*4.)/9.;
        if (t<=0. || t>=1.) return nothing;
        float k=organEase(t);
        vec2 dir=vec2(side,(g.seed.x-.5)*1.85);
        float flash=sin(TAU*.5*t);
        if (cruise) flash*=.055*(driveCode-21.);
        float len=(.07+.12*g.seed.z)*flash;
        look.color=wingTone(el,el==1.?(side>0.?1.:2.):imod(idx,3.));
        look.glow=1.;
        look.alpha=.72*flash;
        return organQuad(f,dir*(cruise?.72+.36*k:.56+.53*k),dir,len,.0025+.0025*g.seed.z,.002);
    }
    if (field(f.data.z,1.,2.)>.5 && wingBeating(f.data)) {
        // Project a sample of the already articulated quads onto the outer edge of each eye.
        // Positions, colours and missing feathers follow exactly the same stroke as the owner body.
        if (look.gone || organLot(g,.2)>=.19) return nothing;
        float side=mod(idx,2.)<.5?1.:-1.;
        float x=side*look.center.x-2.4, depth=look.center.z-2.8;
        float strength=abs(wingAngle(f.data.w,1.,256.))+abs(wingAngle(f.data.w,256.,256.))
                      +.6*abs(wingAngle(f.data.w,65536.,256.));
        vec2 at=vec2(side*max(.70,1.075-.010*x+.003*depth),(look.center.y-21.4)*.024-.12);
        look.alpha*=.8*smoothstep(0.,.28,strength);
        return vec4(at,-.05,1.);
    }
    if (phase>.5 && phase<1.5) {
        if (organLot(g,.2)>=.085) return nothing;
        // Down drifting quill slivers at the very edges.
        float side=g.seed.x<.5?-1.:1.;
        float run=fract(time*.7+g.seed.y*3.);
        vec2 at=vec2(side*(.975-.085*g.seed.z-.02*sin(run*6.+g.seed.x*9.)),1.05-run*2.1);
        look.color=wingTone(el,floor(g.seed.z*3.));
        look.glow=.5;
        look.alpha=.6*sin(3.14159*run);
        return organQuad(f,at,vec2(-side*.12,1.),.032+.028*g.seed.y,.0055,0.);
    }
    return nothing;
}
vec4 organEyes(inout Look look, Grain g, Frame f, Motion m) {
    if (f.skill<9.5) return wingEyes(look,g,f);
    if (f.skill<10.5) return haloEyes(look,g,f);
    return clawEyes(look,g,f,m);
}
