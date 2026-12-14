// The wings of skill 9 are grains of light read from a table in the data texture: one block of
// 67 rows an element, 21 places a row, three texels a place. wing_stipple.py writes it.
// Every face of a grain draws one place. Needs voxel_morph_organ_shapes.h.
const vec2 WING_BLOCK=vec2(1984.,1536.);
const float WING_PER_ROW=21., WING_ROWS=67.;

vec3 wingBytes(vec2 texel) {
    return tableBytes(texel);
}
// The arch the regrowing motes gather along.
vec2 armAt(float s) {
    float u=1.-s;
    return vec2(5.5,9.)*3.*u*u*s+vec2(13.,19.5)*3.*u*s*s+vec2(30.,19.)*s*s*s;
}
// Particle i of an element: its place, streak and paint. layer 3 lies flat on the back.
void wingParticle(inout Spark d, float el, float i, out float motion, out float layer) {
    vec2 at=WING_BLOCK+vec2(imod(i,WING_PER_ROW)*3.+.5, el*WING_ROWS+idiv(i,WING_PER_ROW)+.5);
    vec3 a=wingBytes(at), b=wingBytes(at+vec2(1.,0.)), c=wingBytes(at+vec2(2.,0.));
    d.q=vec2(a.x+256.*imod(a.z,16.), a.y+256.*idiv(a.z,16.))/32.-vec2(16.,64.);
    float turned=imod(b.x,64.);
    layer=idiv(b.x,64.);
    motion=imod(b.z,8.);
    d.len=b.y/64.;
    d.wide=turned>62.5?d.len:idiv(b.z,8.)/16.;
    d.axis=turned>62.5?vec2(0.):vec2(cos(turned*3.14159265/63.), sin(turned*3.14159265/63.));
    d.color=c/255.;
    d.alpha=1.;
    d.glow=.85;        // mostly self-lit, so the painted colours hold at night
}
// A pulse runs from the shoulder into the primaries. A dimmer one rolls back as they open.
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
// 0 breathe, 1 flame, 2 twinkle, 3 drift, 4 wave, 5 spark, 6 beat, 7 rising mote.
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
