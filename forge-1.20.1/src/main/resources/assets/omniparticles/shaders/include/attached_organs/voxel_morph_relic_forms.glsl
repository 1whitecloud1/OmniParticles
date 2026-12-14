// The halos of skill 10 and the claws of skill 11 are grains of light read from the data texture:
// one block of rows a design, 85 places a row, three texels a place. relic_stipple.py writes
// them. A halo is 1368 places of drawing, 2 x 120 of ornament and one header (the ornament's
// ring radius, and whether it stands upright). A claw is 3528 places of arm and 1188 of surge,
// each in the frame of one of the arm's bones. Needs voxel_morph_organ_shapes.h.
const vec2 HALO_BLOCK=vec2(1792.,256.);
const vec2 CLAW_BLOCK_A=vec2(1792.,768.);
const vec2 CLAW_BLOCK_B=vec2(1792.,1280.);
const float RELIC_PER_ROW=85.;

struct Mite {
    vec3 p;                 // halo: x right as seen from the front, y up, z towards the viewer behind
    float size, kind, motion;
    vec3 color;
};
Mite relicRead(vec2 origin, float row, float i) {
    vec2 at=origin+vec2(imod(i,RELIC_PER_ROW)*3.+.5,row+idiv(i,RELIC_PER_ROW)+.5);
    vec3 a=tableBytes(at), b=tableBytes(at+vec2(1.,0.)), c=tableBytes(at+vec2(2.,0.));
    Mite m;
    m.p=vec3(vec2(a.x+256.*imod(a.z,16.),a.y+256.*idiv(a.z,16.))/32.-64.,b.x/8.-16.);
    m.size=b.y/64.;
    m.kind=imod(b.z,16.);
    m.motion=idiv(b.z,16.);
    m.color=c/255.;
    return m;
}
Mite haloEntry(float el, float i) {
    return relicRead(HALO_BLOCK,el*36.,i);
}
// Which of the eight claws: none, steam (frost scythe, lava fist), storm, pulse, lantern, water, amber.
float clawForm(float el, float alt) {
    return el<.5?0.:(el<1.5?(alt<.5?1.:2.):el+1.);
}
Mite clawEntry(float form, float i) {
    return relicRead(form<3.5?CLAW_BLOCK_A:CLAW_BLOCK_B,imod(form,4.)*64.,i);
}
vec2 relicTurn(vec2 q, float a) {
    float c=cos(a), s=sin(a);
    return vec2(c*q.x-s*q.y,s*q.x+c*q.y);
}

// How a halo's parts live. 0 still, 1 twinkle, 2 flame, 3 drift, 4 pulse, 5 electric, 6 drip,
// 7 rise, 8 flow, 9 sway. `i` is the place's number; it only gives each its own phase.
void haloStir(inout Mite d, float i, float time, out float glow) {
    float seed=fract(i*.6180339);
    float motion=d.motion;
    glow=.85;
    if (motion<.5) {
        return;
    } else if (motion<1.5) {
        float g=pow(max(0.,sin(time*2.2+seed*47.)),12.);
        d.size*=1.+g*.9;
        d.color=mix(d.color,vec3(1.),g);
        glow=.95;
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
// How a claw's parts live, in the frame of their bone. 0 still, 1 twinkle, 2 flame, 3 orbit,
// 4 pulse, 5 piston, 6 drip, 7 electric, 8 sway, 9 flow, 10 drift.
void clawStir(inout Mite d, float i, float time, out float glow) {
    float seed=fract(i*.6180339);
    float motion=d.motion;
    glow=.85;
    if (motion<.5) {
        return;
    } else if (motion<1.5) {
        float g=pow(max(0.,sin(time*2.2+seed*47.)),12.);
        d.size*=1.+g*.9;
        d.color=mix(d.color,vec3(1.),g);
        glow=.95;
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
