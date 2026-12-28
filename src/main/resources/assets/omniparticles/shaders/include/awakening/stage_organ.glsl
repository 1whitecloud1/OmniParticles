// voxel_morph_organ_shapes.h
float beatPulse(float time) {
    float x=fract(time*.9);
    return exp(-(x-.10)*(x-.10)/.003)+.6*exp(-(x-.28)*(x-.28)/.0042);
}
float flick(float x) {
    return fract(sin(x*91.37+3.1)*437.58);
}
struct Spark {
    vec2 q;           // place in the wing's plane (or a quill's own plane)
    float depth;
    vec2 axis;        // direction of a streak in that plane; none for a point
    float len, wide;
    vec3 color;
    float alpha, glow;
};
float idiv(float x, float n) { return floor((x+.5)/n); }
vec3 spread(float k, float seed) {
    return fract(vec3(.6180339,.7548777,.5698403)*k+vec3(.371,.149,.713)*seed+.5);
}
vec3 sparkCorner(vec3 along, float len, float wide, vec2 uv) {
    vec3 right=eyeRight(), up=eyeUp();
    vec3 a=dot(along,along)>.00001?normalize(along):normalize(right+up);
    vec3 b=normalize(cross(cross(right,up),a)+up*.0001);
    return (a*uv.x*len+b*uv.y*wide)*.5;
}
vec3 wingTone(float el, float k) {
    if (el<.5) return k<.5?vec3(1.):(k<1.5?vec3(.82,.85,.92):vec3(.56,.59,.70));
    if (el<1.5) return k<.5?vec3(.92,1.,1.):(k<1.5?vec3(.40,.80,1.):vec3(1.,.50,.08));
    if (el<2.5) return k<.5?vec3(.95,.90,1.):(k<1.5?vec3(.66,.44,1.):vec3(.34,.20,.66));
    if (el<3.5) return k<.5?vec3(.78,1.,.70):(k<1.5?vec3(.12,.88,.56):vec3(1.,.20,.28));
    if (el<4.5) return k<.5?vec3(1.,.95,.76):(k<1.5?vec3(.97,.84,.48):vec3(.46,.68,.46));
    if (el<5.5) return k<.5?vec3(.90,1.,1.):(k<1.5?vec3(.12,.74,.98):vec3(.06,.34,.88));
    return k<.5?vec3(1.,.88,.42):(k<1.5?vec3(.72,.44,1.):vec3(1.,.62,.06));
}
// voxel_morph_arm_motion.h
float armPulse(float t, float peak, float width) {
    return 1.-smoothstep(0.,width,abs(t-peak));
}
// voxel_morph_organ_shapes.h
float clawPass(float tick) {
    return smoothstep(1.15,5.05,tick);
}
// voxel_morph_claw_sweep.h
float sweepAngle(float t) {
    return -1.27-.49*armPulse(t,1.15,1.15)+2.60*clawPass(t)
          +.22*armPulse(t,5.24,.94)-.24*armPulse(t,6.35,1.12)
          -2.23*smoothstep(6.38,9.65,t);
}
float swipeSpring(float t) {
    return armPulse(t,5.45,1.05)-.61*armPulse(t,6.94,1.18)
          +.31*armPulse(t,8.30,.98)-.12*armPulse(t,9.36,.64);
}
// voxel_morph_relic_forms.h
struct Mite {
    vec3 p;                 // halo: x right as seen from the front, y up, z towards the viewer behind
    float size, kind, motion;
    vec3 color;
};
vec2 relicTurn(vec2 q, float a) {
    float c=cos(a), s=sin(a);
    return vec2(c*q.x-s*q.y,s*q.x+c*q.y);
}
void relicTwinkle(inout Mite d, float seed, float time, out float glow) {
    glow=.85;
    if (d.motion>=.5) {
        float g=pow(max(0.,sin(time*2.2+seed*47.)),12.);
        d.size*=1.+g*.9;
        d.color=mix(d.color,vec3(1.),g);
        glow=.95;
    }
}
void haloStir(inout Mite d, float i, float time, out float glow) {
    float seed=fract(i*.6180339);
    float motion=d.motion;
    glow=.85;
    if (motion<1.5) {
        relicTwinkle(d,seed,time,glow);
    } else if (motion<2.5) {
        float u=sin(time*7.+length(d.p.xy)*.7+seed*5.);
        d.p.xy*=1.+.018*u;
        d.size*=1.+.25*u;
        d.color=mix(d.color,vec3(1.,.92,.55),max(0.,u)*.2);
        glow=1.;
    } else if (motion<3.5) {
        d.p.xy+=vec2(sin(time*(.6+seed)+seed*20.),cos(time*(.8+seed*.7)+seed*33.))*1.1;
        glow=1.;
    } else if (motion<4.5) {
        float p=beatPulse(time-length(d.p.xy)*.02);
        d.color=mix(d.color,vec3(1.,.86,.80),p*.45);
        d.size*=1.+.35*p;
        glow=.6+.4*p;
    } else if (motion<5.5) {
        float on=step(.5,flick(floor(time*12.)+idiv(i,9.)*7.3));
        d.color=mix(d.color,vec3(1.),on*.55);
        d.p.xy+=vec2(flick(i+floor(time*14.))-.5,flick(i*1.7+floor(time*14.))-.5)*.55*on;
        glow=.5+.5*on;
    } else if (motion<6.5) {
        float u=fract(time*.5+seed*3.7);
        d.p.y-=u*4.;
        d.size*=1.-.85*u;
        glow=.95;
    } else if (motion<7.5) {
        float u=fract(time*(.25+.2*seed)+seed*7.31);
        d.p.y+=u*5.;
        d.size*=1.-.8*u;
        glow=1.;
    } else if (motion<8.5) {
        float w=.5+.5*sin(atan(d.p.y,d.p.x)*3.-time*2.4+length(d.p.xy)*.25);
        d.color=mix(d.color,vec3(1.),w*.22);
        d.p.y+=sin(d.p.x*.4-time*2.)*.22;
        glow=.7+.3*w;
    } else {
        d.p.x+=sin(time*1.9+d.p.y*.08)*.5*clamp(-d.p.y*.1,0.,1.);
    }
}
void clawStir(inout Mite d, float i, float time, out float glow) {
    float seed=fract(i*.6180339);
    float motion=d.motion;
    glow=.85;
    if (motion<1.5) {
        relicTwinkle(d,seed,time,glow);
    } else if (motion<2.5) {
        float u=sin(time*8.+seed*6.+d.p.y*.6);
        d.p.xz+=vec2(u,cos(time*6.+seed*9.))*.32;
        d.size*=1.+.25*u;
        d.color=mix(d.color,vec3(1.,.92,.55),max(0.,u)*.2);
        glow=1.;
    } else if (motion<3.5) {
        d.p.yz=relicTurn(d.p.yz,time*3.2+seed*.4);
        glow=1.;
    } else if (motion<4.5) {
        float p=beatPulse(time-d.p.x*.03);
        d.color=mix(d.color,vec3(1.,.86,.80),p*.5);
        d.size*=1.+.3*p;
        glow=.7+.3*p;
    } else if (motion<5.5) {
        d.p.x+=beatPulse(time)*1.7;
    } else if (motion<6.5) {
        float u=fract(time*.6+seed*3.1);
        d.p.y-=u*4.5;
        d.size*=1.-.85*u;
        glow=1.;
    } else if (motion<7.5) {
        float on=step(.5,flick(floor(time*12.)+idiv(i,9.)*7.3));
        d.color=mix(d.color,vec3(1.),on*.6);
        d.p+=vec3(flick(i+floor(time*14.))-.5,flick(i*1.7+floor(time*14.))-.5,flick(i*2.3+floor(time*14.))-.5)*.6*on;
        glow=.6+.4*on;
    } else if (motion<8.5) {
        d.p.x+=sin(time*2.1+d.p.y*.1)*clamp(-d.p.y*.12,0.,1.)*1.3;
    } else if (motion<9.5) {
        float w=.5+.5*sin(d.p.x*.5-time*4.+d.p.z*.3);
        d.color=mix(d.color,vec3(1.),w*.26);
        glow=.8+.2*w;
    } else {
        d.p+=vec3(sin(time*(.6+seed)+seed*20.),cos(time*(.8+seed*.7)+seed*33.),sin(time*(.7+seed)+seed*11.))*1.1;
        glow=1.;
    }
}
// voxel_morph_wing_forms.h
void wingFlash(inout Spark d, float el, float side, float age) {
    float r=clamp(length(d.q)/38.,0.,1.);
    float drive=1.-smoothstep(0.,2.7,abs(age-r*5.));
    float echo=1.-smoothstep(0.,3.2,abs(age-7.-(1.-r)*4.));
    float v=max(drive,.58*echo);
    vec3 tone=wingTone(el,el==1. && side<0.?2.:1.);
    d.color=mix(d.color,mix(tone,vec3(1.),.48*drive),v*.68);
    d.glow=mix(d.glow,1.,v);
    d.len*=1.+.65*v;
    d.wide*=1.+.20*v;
}
void wingStir(inout Spark d, float motion, float i, float time) {
    float seed=fract(i*.6180339);
    if (motion<.5) {
        d.q.y+=.10*sin(time*1.6+d.q.x*.2);
    } else if (motion<1.5) {
        float u=sin(time*7.+d.q.x*.55-d.q.y*.35+seed*2.);
        d.q+=vec2(-d.axis.y,d.axis.x)*u*.40*clamp(length(d.q)/12.,0.,1.);
        d.len*=1.+.30*u;
        d.color=mix(d.color,vec3(1.,.92,.55),max(0.,u)*.18);
        d.glow=1.;
    } else if (motion<2.5) {
        float g=pow(max(0.,sin(time*2.2+seed*47.)),12.);
        d.len*=1.+g*.9;
        d.wide*=1.+g*.9;
        d.color=mix(d.color,vec3(1.),g);
        d.glow=.8;
    } else if (motion<3.5) {
        d.q+=vec2(sin(time*(.6+seed)+seed*20.), cos(time*(.8+seed*.7)+seed*33.))*1.2;
        d.glow=1.;
    } else if (motion<4.5) {
        d.q.y+=sin(d.q.x*.38+d.q.y*.2-time*2.6)*.55*clamp(length(d.q)/14.,0.,1.);
    } else if (motion<5.5) {
        float on=step(.45,flick(floor(time*12.)+idiv(i,9.)*7.3));
        d.color=mix(d.color,vec3(1.),on*.5);
        d.q+=vec2(flick(i+floor(time*14.))-.5, flick(i*1.7+floor(time*14.))-.5)*.5*on;
        d.glow=.5+.5*on;
    } else if (motion<6.5) {
        float p=beatPulse(time-length(d.q)*.018);
        d.color=mix(d.color,vec3(1.,.86,.80),p*.4);
        d.len*=1.+.35*p;
        d.glow=.6+.4*p;
    } else {
        float u=fract(time*(.25+.2*seed)+seed*7.31);
        d.q+=vec2(sin(u*6.+seed*9.)*1.1, u*9.);
        d.len*=1.-.8*u;
        d.wide*=1.-.8*u;
        d.glow=1.;
    }
}
