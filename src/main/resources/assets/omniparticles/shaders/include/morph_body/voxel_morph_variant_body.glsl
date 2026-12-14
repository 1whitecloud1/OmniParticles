// Coats, silhouettes and idle motion of the 54 infused bodies. Both body proxies apply the
// same unscaled deformation before their own skill poses. Needs voxel_morph_recipe.h.
const float VPI=3.14159265;

float cellHash(vec2 c) {
    return fract(sin(dot(c,vec2(12.9898,78.233)))*43758.5453);
}
vec3 goldenDirection(float k, float count) {
    float h=1.-2.*(k+.5)/count, w=k*2.39996;
    return vec3(cos(w)*sqrt(max(0.,1.-h*h)),h,sin(w)*sqrt(max(0.,1.-h*h)));
}
// Stone, ice, obsidian, magma, wood and metal plates; the shell's core (10) is not one of them.
bool shellTile(float tile) {
    return tile==5. || (tile>=12. && tile<=14.) || tile==19. || tile==20.;
}
bool paperTile(float tile) {
    return tile==3. || tile==7. || tile==8. || tile==11.;
}

// 0 body grain, 1 free mote, 2 part of the silhouette. Pose and ink read the same answer.
float variantRole(float coat, float form, float tile, Grain g) {
    if (coat<.5 || coat>6.5 || (form==2. && tile==7.)) return 0.;
    vec3 r=moteSeed(g.id);
    if (form==2.) {
        if (tile==0. || tile==18.) {
            vec3 c=gridCenter(g.id);
            if ((coat==2. && r.y<.13) || (coat==3. && min(abs(c.x),abs(c.z))>5.) ||
                (coat==4. && c.y>12.) || (coat==6. && r.y<.2)) return 2.;
        } else if (tile==1. || tile==15.) {
            if ((coat==2. && r.y<.17) || (coat==4. && r.y<.24) || (coat==5. && r.y<.2) ||
                (coat==6. && r.y<.1)) return 2.;
        } else if (tile==2.) {
            if (coat==4. && abs(fract(ribbonAlong(g)*4.)-.5)<.2 && r.y<.6) return 2.;
        } else if (tile==4. || tile==9.) {
            if ((coat==2. && r.y<.26) || (coat==4. && r.y<.12)) return 2.;
        } else if (tile==16.) {
            if (coat==6. && r.y<.17) return 2.;
        } else if (tile==17.) {
            if (coat==5. && r.y<.18) return 2.;
        } else if (shellTile(tile)) {
            // Every element reaches out of the armour, the lantern's vines included; the plates
            // stay plates and the face stays whole, so the element never leaves a hole in either.
            if (shellPlate(g.id) || g.part<.5) return 0.;
            if (r.y<.12) return 2.;
        }
    }
    if (form==3. && coat==4. && r.y<.28) return 1.;
    if (form==3. && coat==5.) return 0.;
    float share=coat==1.?.06:coat==2.?.045:coat==3.?0.:coat==4.?.06:coat==5.?.05:.06;
    return r.x<share ? 1. : 0.;
}

// Steam rises, static crackles, fireflies wander, water drops and honey drips.
void variantMote(inout Pose p, float coat, Grain g, Motion m) {
    vec3 r=moteSeed(g.id);
    float t=m.clock, a=r.y*TAU;
    if (coat==1.) {
        float q=fract(t*.55+r.z);
        p.center.y+=10.*q;
        p.center.xz+=vec2(cos(a+q*5.),sin(a+q*5.))*(.8+3.2*q);
        p.halfSize*=(.55+.6*sin(q*VPI))*(1.-.8*q*q);
    } else if (coat==2.) {
        float tick=floor(t*9.+r.z*5.);
        vec3 jump=vec3(cellHash(vec2(tick,r.x*91.)),cellHash(vec2(tick,r.y*57.)),
                       cellHash(vec2(tick,r.z*33.)))-.5;
        p.center+=jump*vec3(10.,7.,10.);
        p.halfSize*=vec3(.4,2.2,.4)*step(.2,fract(t*9.+r.z*5.));
        p.angles=jump*3.;
    } else if (coat==4.) {
        p.center+=vec3(cos(t*1.3+a)*(3.+4.*r.z),sin(t*1.9+r.z*TAU)*4.+1.5,sin(t*1.1+a*2.)*(3.+4.*r.z));
        p.halfSize=vec3(.24+.18*max(0.,sin(t*3.+a)));
        p.angles+=vec3(t,t*1.3,0.);
    } else if (coat==5.) {
        float q=fract(t*.75+r.z);
        p.center.xz*=1.+.45*q;
        p.center.y=mix(p.center.y+1.,.4,q*q);
        p.halfSize*=vec3(.45,.75+q*.9,.45)*(1.-.6*step(.93,q));
    } else if (coat==6.) {
        // A drop stretches out slowly, then snaps back like elastic.
        float q=fract(t*.42+r.z);
        float stretch=q<.72 ? (q/.72)*(q/.72) : 1.-easeBack((q-.72)/.28);
        p.center.y=max(.4,p.center.y-4.6*stretch);
        float drawn=max(0.,stretch);
        p.halfSize*=vec3(1.-.35*drawn,1.+2.6*drawn,1.-.35*drawn);
    }
}

void variantCube(inout Pose p, float coat, float level, float role, Grain g, Motion m) {
    vec3 s=g.seed, r=moteSeed(g.id), c=p.center;
    float t=m.clock;
    if (coat==1.) {
        // Boiler: the lid jumps off whenever the pressure peaks.
        float lift=(1.7+level)*pow(max(0.,sin(t*(2.6+level*.6))),6.);
        if (c.y>12.) { p.center.y+=lift; p.center.xz*=1.04; }
    } else if (coat==2. && role==2.) {
        float axis=floor(r.z*3.), w=r.x*TAU+t*(1.5+axis*.5);
        vec3 coil=vec3(cos(w),sin(w),0.)*(11.4+.4*zigzag(w*2.2+floor(t*9.)*.37));
        p.center=(axis<.5?coil.xzy:axis<1.5?coil.xyz:coil.zxy)+vec3(0.,8.,0.);
        p.halfSize=vec3(.33); p.angles=vec3(w);
    } else if (coat==3. && role==2.) {
        float w=c.y*1.9+g.id*.4;
        p.center.xz=sign(c.xz)*7.5+vec2(cos(w),sin(w))*1.5;
        p.halfSize*=.72;
    } else if (coat==4. && role==2.) {
        // The upper layers become a leafy dome that sits on the trunk.
        float rim=length(c.xz)/11.4;
        p.center.xz*=1.3;
        p.center.y=12.4+(c.y-12.)*.55+5.4*sqrt(max(0.,1.-rim*rim))+.45*sin(t*1.8+c.x*.4+c.z*.3);
        p.halfSize*=1.1; p.angles=(s-.5)*.7;
    } else if (coat==5.) {
        p.center.y*=.86; p.center.xz*=1.07;
    } else if (coat==6.) {
        if (role==2.) {
            vec3 d=goldenDirection(floor(r.z*288.),288.);
            d/=abs(d.x)+abs(d.y)+abs(d.z);
            d.xz=turn(t*1.4)*d.xz;
            p.center=vec3(0.,8.,0.)+d*6.;
            p.halfSize=vec3(.55); p.angles=vec3(0.,t*1.4,0.);
        } else {
            // Keep the edges whole and open the faces so the crystal shows through.
            vec3 edge=step(vec3(5.8),abs(c-vec3(0.,8.,0.)));
            if (edge.x+edge.y+edge.z<1.5) p.halfSize*=.08;
        }
    }
}

void variantBall(inout Pose p, float coat, float tile, float role, Grain g, Motion m) {
    vec3 s=g.seed, r=moteSeed(g.id);
    float t=m.clock;
    vec3 centre=vec3(0.,6.2,0.)*(tile==15.?1.15:1.);
    vec3 d=normalize(p.center-centre+vec3(.0001));
    if (coat==1.) {
        p.center.x+=sign(p.center.x)*(.35+.35*sin(t*5.));
    } else if (coat==2. && role==2.) {
        float side=r.z<.5?1.:-1., w=r.x*TAU+t*4.*side;
        vec3 hoop=vec3(cos(w),0.,sin(w))*(9.2+.6*zigzag(w*2.5+floor(t*10.)*.29));
        hoop.xy=turn(.62*side)*hoop.xy;
        p.center=centre+hoop;
        p.halfSize=vec3(.3); p.angles=vec3(w);
    } else if (coat==4. && role==2.) {
        float k=floor(r.x*34.), q=r.z;
        vec3 fil=goldenDirection(k,34.);
        fil.xz=turn(t*.7)*fil.xz;
        p.center=centre+fil*(5.8+4.8*q)+vec3(0.,.45*sin(t*3.+k),0.);
        p.halfSize=vec3(q>.78?.4:.19); p.angles=vec3(0.);
    } else if (coat==5.) {
        if (role==2.) { p.center=centre+(s-.5)*4.8*(1.+.18*sin(t*6.)); p.halfSize=vec3(.55); }
        else p.halfSize*=.8;
    } else if (coat==6.) {
        if (role==2.) {
            float k=floor(r.x*11.), q=r.z;
            vec3 strand=goldenDirection(k,11.);
            p.center=centre+strand*(5.8+4.2*q)+vec3(0.,-2.2*q*q*(.7+.3*sin(t*3.+k)),0.);
            p.halfSize=vec3(.24+.34*step(.85,q));
        } else {
            vec3 local=goldenDirection(g.id,1728.);
            float bump=smoothstep(.3,.8,abs(sin(local.x*4.7)*sin(local.y*4.7)*sin(local.z*4.7))*1.7);
            p.center=centre+(p.center-centre)*(1.+.26*bump);
        }
    }
}

void variantRibbon(inout Pose p, float coat, float role, Grain g, Motion m, inout RibbonSection section) {
    vec3 s=g.seed, r=moteSeed(g.id);
    float t=m.clock, along=ribbonAlong(g);
    if (coat==2.) {
        vec2 bend=vec2(2.4*zigzag(along*4.-t*2.2),.9*zigzag(along*5.7+t*3.1));
        p.center+=ribbonAxes(section.heading)*vec3(bend,0.);
    } else if (coat==3.) {
        float bead=abs(sin(along*VPI*6.-t*5.));
        p.halfSize*=.5+1.15*bead;
        p.center.y+=1.2*bead*bead;
    } else if (coat==4. && role==2.) {
        float bloom=floor(along*4.), petal=floor(r.x*5.);
        float w=petal/5.*TAU+t*.8+bloom, q=sqrt(r.z)*3.8;
        float at=(bloom+.5)/4.;
        section=ribbonSection(at,m);
        vec2 offset=vec2(cos(w),sin(w))*q+(s.xy-.5)*.9;
        p.center=section.origin+ribbonSway(at,m)+ribbonAxes(section.heading)*vec3(offset,(s.z-.5)*1.4);
        p.halfSize=vec3(.55);
    } else if (coat==5.) {
        float w=along*26.-t*7.;
        vec2 spiral=vec2(cos(w),sin(w))*1.8*(.35+along);
        p.center+=ribbonAxes(section.heading)*vec3(spiral,0.);
    }
}

void variantSand(inout Pose p, float coat, float tile, float role, Grain g, Motion m) {
    vec3 s=g.seed, r=moteSeed(g.id);
    float t=m.clock, u=(g.id+.5)/1728.;
    if (tile==16.) {
        if (coat!=6.) return;
        // Hourglass: two cones meet at the waist while amethyst pours through.
        float w=s.x*TAU+t*.8;
        if (role==2.) {
            float q=fract(r.z+t*1.1);
            p.center=vec3((s.y-.5)*1.2,17.-q*q*14.-q*2.,(s.z-.5)*1.2);
            p.halfSize=vec3(.4,.4+q*.7,.4);
        } else if (r.x<.5) {
            float h=sqrt(u);
            p.center=vec3(cos(w)*h*7.5,12.+h*10.,sin(w)*h*7.5);
            p.halfSize=vec3(.5);
        } else {
            float h=1.-sqrt(u);
            p.center=vec3(cos(w)*(1.-h)*8.8,.5+h*9.,sin(w)*(1.-h)*8.8);
            p.halfSize=vec3(.5);
        }
        p.angles=vec3(0.);
        return;
    }
    float rad=length(p.center.xz);
    if (coat==2. && role==2.) {
        float k=floor(r.x*7.), w=k/7.*TAU+t*.35;
        float q=r.z, rise=.65+.35*sin(t*7.+k*2.4);
        p.center=vec3(cos(w),0.,sin(w))*(6.8-q*.9)+vec3(0.,1.+q*9.5*rise,0.)+(s-.5)*1.7*(1.-q);
        p.halfSize=vec3(.55*(1.-.6*q)); p.angles=vec3(0.);
    } else if (coat==3.) {
        p.center.y+=2.2*bell(rad-fract(t*.9)*11.,1.3);
    } else if (coat==4. && role==2.) {
        float k=floor(r.x*5.), w=k/5.*TAU+.6, q=r.z;
        vec3 stem=vec3(cos(w),0.,sin(w))*4.6;
        p.center=stem+vec3(sin(t*1.7+k)*q*1.5,2.+q*7.5,cos(t*1.3+k)*q*1.5);
        if (q>.78) p.center+=(s-.5)*vec3(3.,1.3,3.);
        p.halfSize=vec3(q>.78?.55:.28); p.angles=vec3(0.);
    } else if (coat==5.) {
        p.center.xz=turn(t*3./(1.+rad*.35))*p.center.xz;
    }
}

// Six places on the armour an element breaks out of, mirrored left and right: k 0-1 the upper
// back, 2-3 the shoulders, 4-5 the hips. The face looks along -z, so the back is +z.
vec3 shellVent(float k, out vec3 dir) {
    float side=mod(k,2.)<.5 ? 1. : -1.;
    if (k<1.5) { dir=normalize(vec3(side*.35,.75,1.)); return vec3(side*1.25,13.4,1.95); }
    if (k<3.5) { dir=normalize(vec3(side*.45,1.,.2)); return vec3(side*SHELL_ARM_X,15.5,.2); }
    dir=normalize(vec3(side,.4,.35)); return vec3(side*3.1,7.2,.7);
}

// A few grains of the cloth leave the armour, each element its own way: steam vents, arcs and
// springs that hold the five shards, vines climbing the plates, a bubble round the figure and
// crystals grown out of it.
void variantTether(inout Pose p, float coat, Grain g, Motion m) {
    vec3 s=g.seed, r=moteSeed(g.id);
    float t=m.clock, q=r.z;
    p.angles=vec3(0.); p.halfSize=vec3(.28);
    if (coat==2. || coat==3.) {
        // From the cuirass to a shard, the root right under it.
        float k=floor(r.x*5.);
        vec3 shard=shellShard(k,m).center;
        vec2 out_=normalize(shard.xz);
        vec3 root=vec3(out_.x*3.,clamp(shard.y,8.6,13.6),out_.y*1.9);
        vec3 along=shard-root, side=normalize(cross(along,vec3(0.,1.,0.))+vec3(.0001));
        vec3 lift=normalize(cross(side,along));
        if (coat==2.) {
            // A magnetic arc pinned at both ends: it jags in all three axes and re-strikes about
            // nine times a second, each arc going dark between strikes.
            float strike=floor(t*9.)*.41+k*.3, pin=sin(q*VPI);
            p.center=root+along*q+(lift*zigzag(q*3.+strike)+side*zigzag(q*3.7+strike*1.3+.5))*.9*pin;
            p.halfSize=vec3(.2)*step(.18,fract(t*9.+k*.37));
        } else {
            // A coil spring, wound wider by every heartbeat.
            float beat=thump(t), turn_=q*22.-t*3.;
            p.center=root+along*q+(lift*cos(turn_)+side*sin(turn_))*(.45+.35*beat)*sin(q*VPI);
            p.halfSize=vec3(.17);
        }
        return;
    }
    if (coat==4.) {
        // Five vines climb the armour, two up the shins in front, two up the back, one over the
        // chest, swaying more the higher they reach, each ending in a glowing bud.
        float k=floor(r.x*5.), bud=step(.9,q);
        float front=k<1.5 || k>3.5 ? -1. : 1.;
        float x=(k>3.5 ? 0. : mod(k,2.)<.5 ? 1.5 : -1.5)+1.1*sin(q*7.+k*2.1)+.35*q*sin(t*1.6+k);
        float y=k>3.5 ? 6.8+q*8.6 : 1.+q*13.5, depth;
        if (y<7.6 && k<3.5) depth=1.75;
        else depth=1.7*sqrt(max(0.,1.-min(x*x/7.84,1.)))+.32;
        p.center=vec3(x,y,front*depth);
        p.halfSize=vec3(.2+.32*bud);
        p.angles=vec3(t,t*1.3,0.)*bud;
        return;
    }
    if (coat==5.) {
        // Two thin bubbles wrap the armour close, each trembling a little out of step.
        float h=2.*s.y-1., v=s.x*TAU+t*.6, layer=step(.5,s.z);
        float swell=1.+.04*sin(t*4.+h*6.+layer*2.)+.05*layer;
        vec3 round_=vec3(cos(v)*sqrt(1.-h*h),h,sin(v)*sqrt(1.-h*h));
        p.center=vec3(0.,10.2,0.)+round_*vec3(7.3,10.6,4.4)*swell;
        p.halfSize=vec3(.22);
        return;
    }
    vec3 dir;
    float k=floor(r.x*6.);
    vec3 vent=shellVent(k,dir);
    if (coat==1.) {
        // Steam leaves the vents in puffs that climb and swell, then thin out.
        float puff=fract(q+t*1.1);
        vec3 drift=vec3(s.x-.5,0.,s.y-.5)*1.6*puff;
        p.center=vent+dir*(.4+1.4*puff)+vec3(0.,4.5*puff*puff,0.)+drift;
        p.halfSize=vec3(.18+.55*sin(puff*VPI)*(1.-.4*puff));
    } else {
        // Amber crystals grow out of the armour: wide at the root, a point at the end, each a
        // prism along its own axis.
        float reach=k>1.5 && k<3.5 ? 4.2 : 3.4;
        p.center=vent+dir*reach*q;
        p.halfSize=vec3(.12+.5*(1.-q),.4,.12+.5*(1.-q));
        p.angles=vec3(acos(clamp(dir.y,-1.,1.)),atan(dir.x,dir.z),0.);
    }
}

// The plates of a shell take their shape from the element they carry. Only the plates move
// here: role 2 grains keep what variantTether gave them, and the five shards keep their ring,
// which the storm's arcs and the pulse's springs are pinned to. Each plate moves about the limb
// its row goes round, and a row moves as one, so a row stays a row.
void variantShell(inout Pose p, float coat, float role, Grain g, Motion m) {
    if (role>.5 || !shellPlate(g.id) || shellLoose(g.id)) return;
    float t=m.clock;
    vec2 axis=vec2(shellAxisX(g.id),0.), out_=p.center.xz-axis;
    if (coat==1.) {
        // Steam: the plates breathe out whenever the pressure peaks, a wave from the feet up.
        float vent=pow(max(0.,sin(t*3.2-p.center.y*.22)),4.);
        p.center.xz=axis+out_*(1.+.12*vent);
        p.center.y+=.5*vent;
    } else if (coat==2.) {
        // Storm: the plates stand off on a magnetic cushion, every row slowly circling its limb.
        p.center.xz=axis+turn(t*.45)*(out_*1.18);
        p.center.y+=.35*sin(t*1.9+p.center.y*.6);
        p.angles.y-=t*.45;
    } else if (coat==3.) {
        // Pulse: the rows bounce one after another up the body, harder while the body moves.
        float beat=thump(t-p.center.y*.022+.08*g.seed.x);
        p.center.y+=beat*(1.6+1.6*m.speed);
        p.halfSize*=1.+.12*beat;
    } else if (coat==4.) {
        // Lantern: thick bark shields drawn in close, like a guard of the grove.
        p.center.xz=axis+out_*.94;
        p.halfSize*=vec3(1.12,1.12,1.4);
    } else if (coat==5.) {
        // Water: the plates lie close and pitch gently, as if in a slow current.
        float swell=sin(t*2.1+p.center.y*.45+g.seed.z*.6);
        p.center.xz=axis+out_*.96;
        p.center.y+=.4*swell;
        p.angles.x+=.22*swell;
    } else if (coat==6.) {
        // Amber: the plates cant a little further out onto the facets of a crystal, longer and
        // narrower, like blades of quartz.
        p.angles.x-=.14;
        p.halfSize*=vec3(.82,1.16,1.);
    }
}

void variantFlock(inout Pose p, float coat, Grain g, Motion m) {
    vec3 s=g.seed, r=moteSeed(g.id);
    float t=m.clock, u=(g.id+.5)/1728.;
    if (coat==1.) {
        float w=u*TAU*2.2+t*2.4+step(.5,r.y)*VPI;
        p.center=vec3(cos(w)*7.,1.+u*22.,sin(w)*7.)+(s-.5)*2.4;
        p.center.xz+=m.trail*(6.*s.z);
    } else if (coat==2.) {
        p.center.y=14.+(p.center.y-10.)*.42+2.3*sin(p.center.x*.35+t*2.)*sin(p.center.z*.35-t*1.6);
        p.center.xz*=1.22;
    } else if (coat==3.) {
        float hop=abs(sin(t*4.4+floor(r.y*6.)*1.07));
        p.center.y=p.center.y*.55+hop*8.;
        p.halfSize*=vec3(1.4-.4*hop,.7+.65*hop,1.4-.4*hop);
    } else if (coat==4.) {
        p.center.xz*=1.14;
        p.center.y+=1.8*sin(t*1.1+s.y*TAU);
        p.halfSize*=r.y<.28?1.25:.9;
    } else if (coat==5.) {
        // Five small fish circle the player, tails wagging.
        float fish=mod(g.id,5.), w=t*1.35+fish*TAU/5.;
        vec3 head=vec3(-sin(w),0.,cos(w)), side=vec3(cos(w),0.,sin(w));
        float l=s.x*2.-1., v=s.y*TAU, d=(l-.22)/.8;
        bool tail=l<-.55;
        float girth=tail ? (-.55-l)*2. : sqrt(max(0.,1.-d*d));
        float wag=sin(t*11.+fish*2.-l*2.5)*(1.-l)*.8;
        p.center=side*8.8+vec3(0.,9.+3.2*sin(t*1.7+fish*2.1),0.)+head*(l*4.6)
                +side*(wag+cos(v)*girth*(tail?.12:1.35))+vec3(0.,sin(v)*girth*(tail?2.5:1.9),0.);
        p.center.xz+=m.trail*(3.*s.z);
        p.halfSize=vec3(.46); p.angles=vec3(0.,-w,0.);
    } else if (coat==6.) {
        // Seven hexagonal comb cells.
        float cell=mod(g.id,7.);
        vec3 hub=cell<.5?vec3(0.):vec3(cos(cell*TAU/6.),0.,sin(cell*TAU/6.))*8.4;
        hub.y=10.+(cell<.5?0.:mod(cell,2.)<.5?-3.4:3.4);
        hub.xz=turn(t*.35)*hub.xz;
        float edge=floor(s.x*6.);
        float w0=edge*TAU/6., w1=(edge+1.)*TAU/6.;
        vec2 rim=mix(vec2(cos(w0),sin(w0)),vec2(cos(w1),sin(w1)),s.y)*3.5;
        vec3 comb=vec3(rim,(s.z-.5)*2.6);
        comb.xz=turn(t*.6)*comb.xz;
        p.center=hub+comb;
        p.center.xz+=m.trail*(3.*r.z);
        p.halfSize=vec3(.4); p.angles=vec3(0.,t*.6,0.);
    }
}

void variantPose(inout Pose p, float form, float tile, float coat, float level, Grain g, Motion m, inout RibbonSection section) {
    if (coat<.5 || coat>6.5 || form<1. || form>3. || (form==2. && tile==7.)) return;
    float role=variantRole(coat,form,tile,g);
    vec3 s=g.seed;
    float t=m.clock, tall=32.;
    bool lying=false;
    if (form==2.) {
        if (tile==0. || tile==18.) { variantCube(p,coat,level,role,g,m); tall=16.; }
        else if (tile==1. || tile==15.) { variantBall(p,coat,tile,role,g,m); tall=12.; }
        else if (tile==2.) { variantRibbon(p,coat,role,g,m,section); lying=true; }
        else if (tile==4. || tile==9. || tile==16.) { variantSand(p,coat,tile,role,g,m); lying=true; }
        else if (tile==6.) {
            lying=true;
            if (coat==3. || coat==5.) p.center.y+=.8*bell(sin(length(p.center.xz)*.8-t*4.),.5);
        }
        else if (tile==17.) {
            if (role==2.) {
                // V shaped foam wake behind the paper boat.
                vec3 r=moteSeed(g.id);
                float q=fract(r.z+t*.65), side=r.x<.5?-1.:1.;
                p.center=vec3(side*(3.+q*9.)+(s.x-.5)*1.6,.5+.5*sin(q*14.-t*6.)*(1.-q),4.+q*18.);
                p.halfSize=vec3(1.1,.3,1.1)*(1.-.65*q); p.angles=vec3(0.,side*.4,0.);
            }
            return;
        }
        else if (paperTile(tile)) { if (coat==1.) p.center.y+=.9*sin(t*2.2); }
        else {
            if (role==2.) variantTether(p,coat,g,m);
            else if (shellTile(tile)) variantShell(p,coat,role,g,m);
            tall=20.;
        }
    } else if (form==3.) {
        variantFlock(p,coat,g,m); tall=22.;
    } else if (coat==2. && g.part==1. && g.rest.y>20.) {
        p.center.x*=1.18; p.center.z*=1.12;
    } else if (coat==2. && (g.part==2. || g.part==3.) && g.rest.y>20.) {
        p.halfSize*=1.25;
    }

    // A ribbon section has its own emission point and floor for drops and drips.
    p.center-=section.origin;
    if (coat==1.) {
        p.center.xz+=.14*sin(t*17.+s.x*TAU)*vec2(s.y-.5,s.z-.5)*2.;
    } else if (coat==2.) {
        // A horizontal slice glitches sideways now and then.
        if (cellHash(vec2(floor(t*9.),floor(p.center.y/4.)))>.91) p.center+=.7*ribbonAxes(section.heading)[0];
    } else if (coat==3.) {
        // Double heartbeat squash with a bulge that travels up the body.
        float beat=thump(t), strength=.075+.1*m.speed;
        float ring=bell(p.center.y/tall-(fract(t*.9)*1.5-.2),.09);
        if (!lying) {
            p.center.y*=1.-beat*strength;
            p.center.xz*=1.+beat*strength*.9+.15*ring;
        }
        p.halfSize*=vec3(1.+beat*strength+.2*ring,1.-beat*strength*.6,1.+beat*strength+.2*ring);
    } else if (coat==4.) {
        p.center.x+=.7*sin(t*1.5+p.center.y*.13)*clamp(p.center.y/tall,0.,1.);
    } else if (coat==5. && !lying && form!=3.) {
        p.center.xz*=1.+.06*sin(p.center.y*.55-t*4.2);
        p.center.y+=.32*sin(p.center.x*.5+t*3.1);
    }
    if (role==1.) variantMote(p,coat,g,m);
    p.center+=section.origin;
}

// How strongly the player's own skin still shades the pigment.
float variantIdentity(float form, float tile, float coat) {
    if (form==1.) return .8;
    if (form==3.) return .12;
    if (paperTile(tile)) return coat==2. || coat==6. ? .1 : .5;
    if (tile==0. || tile==18. || tile==10. || shellTile(tile)) return .4;
    return .14;
}

// Brush strokes of the talisman, in the flattened player's rest coordinates.
float talismanGlyph(vec2 rest) {
    float x=abs(rest.x), y=rest.y;
    bool ink=(abs(y-30.)<.9 && x<3.2) || (abs(y-26.6)<.9 && abs(x-2.2)<.9) ||
             (x<.9 && y>5. && y<27.) || (abs(y-21.5)<.9 && x<6.5) || (abs(y-16.5)<.9 && x<3.5) ||
             (abs(y-(8.5+x*.9))<1. && x<4.) || (abs(x-3.4)<.7 && y>2. && y<7.);
    return ink ? 1. : 0.;
}

// Pigment of one grain. point is the unscaled pose centre; glow says how self lit it is.
vec3 variantInk(float coat, float form, float tile, float level, Grain g, Motion m, vec3 point, out float glow) {
    glow=0.;
    vec3 s=g.seed, r=moteSeed(g.id);
    float t=m.clock;
    bool compact=form==2.;
    bool ball=compact && (tile==1. || tile==15.);
    bool cube=compact && (tile==0. || tile==18.);
    bool paper=compact && paperTile(tile);
    bool sand=compact && (tile==4. || tile==9. || tile==16.);
    bool puddle=compact && tile==6.;

    float role=variantRole(coat,form,tile,g);
    if (role==1.) {
        if (coat==1.) { glow=.6; return recipeTone(1.,2.); }
        if (coat==2.) { glow=1.; return recipeTone(2.,3.); }
        if (coat==4.) { glow=.65+.35*sin(t*3.+r.y*TAU); return mix(recipeTone(4.,2.),recipeTone(4.,3.),glow); }
        if (coat==5.) { glow=.45; return recipeTone(5.,3.); }
        if (coat==6.) { glow=.35; return recipeTone(6.,2.); }
    } else if (role==2.) {
        if (coat==1.) { glow=.75; return mix(recipeTone(1.,2.),recipeTone(1.,1.),r.z); }
        if (coat==2.) { glow=1.; return mix(recipeTone(2.,2.),recipeTone(2.,3.),step(.45,fract(t*6.+r.z*3.))); }
        if (coat==3.) { glow=.35; return recipeTone(3.,3.); }
        if (coat==4.) {
            if (cube) {
                float lamp=step(.9,r.z)*(.65+.35*sin(t*2.5+r.y*TAU));
                glow=lamp;
                return mix(recipeRamp(4.,.35+.65*cellHash(floor(vec2(g.id/7.,g.id/31.)))),recipeTone(4.,3.),lamp);
            }
            float tip=step(ball?.78:compact && shellTile(tile)?.9:.55,r.z);
            glow=.35+.5*tip;
            return mix(recipeTone(4.,2.),recipeTone(4.,3.),tip);
        }
        if (coat==5.) {
            glow=tile==17.?.4:.8;
            return mix(recipeTone(5.,2.),recipeTone(5.,3.),tile==17.?1.:r.z);
        }
        glow=.55;
        return mix(recipeTone(6.,3.),vec3(.93,.82,1.),step(.78,r.z));
    }

    bool ribbon=compact && tile==2.;
    if (ribbon) {
        RibbonSection section=ribbonSection(ribbonAlong(g),m);
        point-=section.origin;
        point.x=dot(point,ribbonAxes(section.heading)[0]);
    }
    if (coat>6.5) {
        float shimmer=.5+.5*sin(point.y*.3-t*2.+s.x*2.);
        glow=.15*shimmer;
        return mix(recipeTone(7.,1.),recipeTone(7.,2.),shimmer);
    }
    // Surface coordinates: q runs over the skin in pixels, h from the base to the crown.
    vec2 q=vec2(point.x+point.z*.7,point.y);
    float h=clamp(point.y/(form==3.?20.:compact?(cube?16.:20.):32.),0.,1.);
    if (ball) {
        vec3 local=goldenDirection(g.id,1728.);
        q=vec2(atan(local.z,local.x)*5.6,local.y*5.6);
        h=local.y*.5+.5;
    } else if (ribbon) {
        q=vec2(point.x,g.rest.y*1.3);
        h=clamp(g.rest.y/30.,0.,1.);
    } else if (paper) {
        q=g.rest.xy;
        h=clamp(g.rest.y/32.,0.,1.);
    } else if (sand || puddle) {
        float rad=length(point.xz);
        q=vec2(atan(point.z,point.x+.0001)*5.,rad*2.4);
        h=puddle ? clamp(rad/7.,0.,1.) : clamp(point.y/(tile==16.?22.:6.5),0.,1.);
    } else if (compact && tile==17.) {
        q=point.xz;
        h=clamp(point.y/7.,0.,1.);
    }

    if (coat==1.) {
        // Frost above, living ember below, a bright steam seam between them.
        float edge=(puddle?.68:.47)+.075*sin(q.x*.45+t*2.1)+.045*sin(q.x*1.15-t*3.3);
        float cold=smoothstep(edge-.05,edge+.05,h), seam=bell(h-edge,.05);
        float heat=clamp(h/max(edge,.1),0.,1.);
        if (ball) { cold=step(point.x,0.); seam=bell(point.x,1.3); heat=clamp(h*1.4,0.,1.); }
        if (form==3.) { cold=1.-step(.5,r.y); seam=0.; heat=h; }
        if (paper) {
            float lamp=bell(length((q-vec2(0.,11.))*vec2(1.2,.75)),8.);
            glow=lamp*.9;
            vec3 skyline=mix(recipeTone(1.,1.),recipeTone(1.,2.),h);
            return mix(skyline,mix(recipeTone(1.,3.),vec3(1.,.86,.52),lamp),clamp(lamp*1.5,0.,1.));
        }
        float vein=1.-smoothstep(.12,.42,abs(sin(q.x*.75+1.7*sin(q.y*.42-t*1.6))));
        if (sand) {
            glow=vein*(.45+.45*sin(t*3.-q.y));
            vec3 basalt=mix(vec3(.13,.11,.15),vec3(.27,.23,.27),cellHash(floor(q/2.2)));
            return mix(basalt,mix(recipeTone(1.,3.),vec3(1.,.84,.4),h),clamp(vein*.9+step(.86,h),0.,1.));
        }
        vec3 frost=mix(recipeTone(1.,1.),recipeTone(1.,2.),smoothstep(edge,1.,h));
        vec3 ember=mix(vec3(.36,.09,.10),recipeTone(1.,3.),smoothstep(0.,1.,heat));
        ember=mix(ember,vec3(1.,.82,.42),vein);
        glow=(1.-cold)*(.2+.7*vein)+seam*.8;
        return mix(mix(ember,frost,cold),vec3(1.,.97,.92),seam*.85);
    }
    if (coat==2.) {
        if (paper) {
            // Thunder talisman: night paper, charged border, strokes lit by a running pulse.
            float stroke=talismanGlyph(g.rest.xy);
            float rim=step(5.8,abs(g.rest.x))+step(30.8,g.rest.y)+step(g.rest.y,1.2);
            float charge=bell(fract(g.rest.y/32.+t*.7)-.5,.16);
            vec3 sheet=mix(recipeTone(2.,0.),recipeTone(2.,1.),h);
            sheet=mix(sheet,recipeTone(2.,2.),clamp(rim,0.,1.)*.8);
            glow=stroke*(.55+.45*charge);
            return mix(sheet,mix(vec3(.50,.86,1.),vec3(1.),charge),stroke);
        }
        // Obsidian facets crossed by jagged bolts that restrike several times a second.
        float facet=cellHash(floor(q/2.6));
        vec3 ink=mix(recipeTone(2.,0.),recipeTone(2.,1.),smoothstep(.15,.75,facet));
        if (facet>.8) ink=mix(ink,recipeTone(2.,2.),.45+.45*sin(t*2.4+facet*40.));
        float tick=floor(t*7.5), bolt=0., halo=0.;
        for (int i=0;i<3;i++) {
            float k=float(i);
            if (k<2.+step(.5,level)) {
                float lane=(cellHash(vec2(mod(tick,97.),k+3.))-.5)*12.;
                float d=abs(q.x-lane-1.9*zigzag(q.y*.16+k*.37+tick*.31));
                bolt=max(bolt,1.-smoothstep(.45,.95,d));
                halo=max(halo,1.-smoothstep(.9,2.5,d));
            }
        }
        float strike=step(fract(t*7.5),.68);
        ink=mix(ink,recipeTone(2.,2.),halo*.75*strike);
        ink=mix(ink,recipeTone(2.,3.),bolt*strike);
        glow=max(bolt,halo*.5)*strike;
        return ink;
    }
    if (coat==3.) {
        // Mint jelly, a coral heartbeat band with a white leading edge.
        float run=fract(t*.9)*1.4-.2, next=fract(t*.9+.5)*1.4-.2;
        float band=bell(h-run,.085), echo=bell(h-next,.065);
        float lead=max(bell(h-run-.095,.028),.7*bell(h-next-.075,.024));
        vec3 ink=recipeRamp(3.,.2+.6*h+.12*sin(q.x*.5+t));
        ink=mix(ink,recipeTone(3.,3.),clamp(max(band,echo*.85)*1.2,0.,1.));
        ink=mix(ink,vec3(1.),lead);
        glow=max(lead,band*.45);
        return ink;
    }
    if (coat==4.) {
        float vein=1.-smoothstep(.06,.13,abs(fract((q.y-abs(q.x)*.8)/5.5)-.5));
        if (paper) vein=max(vein,1.-smoothstep(.5,1.,abs(q.x)));
        vec3 ink=recipeRamp(4.,.12+.68*h+.14*sin(q.x*.8+q.y*.3));
        if (sand) ink=mix(vec3(.30,.19,.11),ink,smoothstep(.15,.75,h+.25*cellHash(floor(q/2.))));
        ink=mix(ink,recipeTone(4.,2.),vein*(sand?.25:.8));
        float lamp=cellHash(floor(q/2.7)+11.);
        float spark=step(.88,lamp)*pow(.5+.5*sin(t*2.2+lamp*80.),3.);
        glow=spark+vein*.12;
        return mix(ink,recipeTone(4.,3.),spark);
    }
    if (coat==5.) {
        vec3 ink=recipeRamp(5.,h*.82+.04);
        if (form==3.) {
            // Pale belly, dark back and a bright eye on each side.
            float l=s.x*2.-1., v=s.y*TAU;
            ink=recipeRamp(5.,.75-.5*sin(v));
            if (sin(v)<-.5) ink=recipeTone(5.,3.);
            if (l>.55 && abs(cos(v))>.82 && sin(v)>.05 && sin(v)<.55) { glow=1.; return vec3(1.,.92,.35); }
        }
        float c1=sin(q.x*.85+t*2.1+1.6*sin(q.y*.65+t*1.2));
        float c2=sin(q.y*.8-t*1.7+1.4*sin(q.x*.6-t));
        float caustic=clamp(1.-abs(c1+c2)*1.15,0.,1.);
        caustic*=caustic;
        ink=mix(ink,recipeTone(5.,2.),caustic*.9);
        float crest=smoothstep(-.02,.03,h-(.925+.035*sin(q.x*.9+t*3.)));
        if (form==3.) crest=0.;
        ink=mix(ink,mix(recipeTone(5.,2.),recipeTone(5.,3.),.6),crest);
        glow=caustic*.35+crest*.55;
        return ink;
    }
    if (paper) {
        // Sealing talisman: honey parchment with crimson-violet strokes.
        float stroke=talismanGlyph(g.rest.xy);
        float rim=step(5.8,abs(g.rest.x))+step(30.8,g.rest.y)+step(g.rest.y,1.2);
        vec3 sheet=mix(vec3(1.,.74,.26),vec3(1.,.91,.58),h);
        sheet=mix(sheet,recipeTone(6.,0.),clamp(rim,0.,1.));
        float charge=bell(fract(g.rest.y/32.+t*.55)-.5,.12);
        glow=.2+.5*charge*stroke;
        return mix(sheet,mix(vec3(.55,.08,.36),vec3(.78,.35,.95),charge),stroke);
    }
    // Honey with a sweeping highlight and amethyst clusters.
    vec3 ink=recipeRamp(6.,.2+.55*h+.18*sin(q.x*.34+q.y*.21));
    float sweep=bell(fract((q.x+q.y*.8)/30.-t*.38)-.5,.055);
    vec2 cell=floor(q/3.4);
    float gem=step(.8,cellHash(cell+3.));
    ink=mix(ink,mix(recipeTone(6.,3.),vec3(.46,.22,.80),step(.5,cellHash(cell*1.7))),gem);
    ink=mix(ink,vec3(1.,.96,.78),sweep);
    glow=sweep*.7+gem*.2;
    return ink;
}
