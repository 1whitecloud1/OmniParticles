// Kinds and field widths match client/body_force.py. Positions use unscaled model pixels.
struct BodyForce { float kind, t, power, reach; vec3 dir; };
BodyForce readForce(float word, float reach) {
    float az=mod(floor(word/32768.),64.)*TAU/64.;
    float el=(floor(word/2097152.)-3.)*TAU/12.;
    return BodyForce(mod(word,32.),mod(floor(word/32.),64.)/63.,
                     mod(floor(word/2048.),16.)/15.,reach,
                     vec3(cos(az)*cos(el),sin(el),sin(az)*cos(el)));
}
float forcePulse(float t) { return smoothstep(0.,.14,t)*(1.-smoothstep(.37,1.,t)); }
vec3 forceRadial(Grain g) { return vec3(cos(g.seed.x*TAU),0.,sin(g.seed.x*TAU)); }

void footForce(inout vec3 p, inout vec3 offset, inout vec4 dust, Grain g, BodyForce f) {
    float k=f.kind, t=f.t, pulse=forcePulse(t)*f.power;
    float kick=sin(t*3.14159);
    p.y*=1.-.24*pulse*(1.-smoothstep(.16,.42,t));
    if (k==30.) {
        float toe=(1.-smoothstep(1.,4.5,g.rest.y))*step(.88,g.seed.z);
        float pull=toe*pulse*(1.-smoothstep(.48,.64,t));
        p.y-=pull*min(13.,f.reach)*.65;
        offset.xz*=1.-.70*pull;
        offset.y*=1.+4.5*pull;
        dust=vec4(.93,.57,.14,.52*pull);
        return;
    }
    if (g.rest.y>5. || g.seed.z<.34) return;
    float radius=(4.+13.*g.seed.y)*smoothstep(0.,.66,t);
    float hop=(k==7.?5.:k==6.?2.:3.)*kick;
    vec3 target=forceRadial(g)*radius+vec3(0.,.5+hop-f.reach,0.);
    p=mix(p,target,pulse);
    offset*=1.-.52*pulse;
    vec3 ink=k==6. ? vec3(.57,.41,.24) : k==7. ? vec3(.84,.93,1.) :
             k==8. ? vec3(.44,.77,.99) : vec3(.45,.39,.31);
    dust=vec4(ink,(k==5.?.32:.87)*pulse);
}

void contactForce(inout vec3 p, inout vec3 offset, Grain g, Motion m, BodyForce f) {
    vec3 n=f.dir;
    float d=dot(p,n), side=smoothstep(-4.,4.,d);
    if (n.y>.8) side=smoothstep(4.,13.,d);
    if (f.kind==4.) {
        float wave=forcePulse(f.t)*f.power;
        float flatten=wave*(.60+.40*side);
        p+=n*(f.reach-.85-d)*flatten;
        offset-=n*dot(offset,n)*flatten*.91;
        vec3 tangent=vec3(g.seed.x-.5,g.seed.y-.5,g.seed.z-.5);
        tangent-=n*dot(tangent,n);
        p+=tangent*(6.+18.*g.seed.z)*wave*smoothstep(0.,.36,f.t);
        p.y=max(.65,p.y);
    } else if (f.kind==9.) {
        float press=side*f.power;
        p-=n*(max(0.,d-f.reach+.75)+.62)*press;
        offset-=n*dot(offset,n)*press*.8;
        if (g.seed.z>.84) {
            float drop=fract(m.clock*2.+g.seed.y);
            vec3 rub=vec3(-m.trail.x,0.,m.trail.y);
            p+=rub*(3.+4.*drop)*press;
            p.y=max(.6,p.y-3.*drop*press);
            offset*=1.-drop*press*.55;
        }
    } else {
        p+=n*sin(f.t*TAU)*pow(1.-f.t,2.)*3.4*f.power*side;
    }
}

void mediumForce(inout vec3 p, inout vec3 offset, inout vec4 dust, Grain g, Motion m, BodyForce f) {
    float k=f.kind, h=clamp(g.rest.y/32.,0.,1.), skin=g.seed.y*g.seed.y;
    float wave=sin(m.clock*5.+g.seed.x*TAU);
    if (k==15.) {
        float free=forcePulse(f.t)*f.power;
        p+=vec3(0.,(4.+13.*h)*(.3+skin),0.)*free;
        if (g.rest.y<5. && g.seed.y>.55) {
            p.xz+=forceRadial(g).xz*(4.+18.*g.seed.x)*free;
            p.y+=free*(f.reach+4.*sin(f.t*3.14159));
            dust=vec4(.57,.83,1.,free);
        } else if (g.seed.z>.88) {
            p.y+=f.t*20.*free; offset*=1.-.66*free;
            dust=vec4(.80,.94,1.,free);
        }
    } else if (k>=16. && k<=18.) {
        float flow=f.power*skin;
        if (k==16.) p+=f.dir*(3.+4.*h+wave)*flow;
        else {
            float sign_=k==17.?1.:-1.;
            p.xz=turn(sign_*flow*(.45+.18*wave))*p.xz;
            p.y=max(.45,p.y+sign_*flow*(5.+4.*wave));
            offset.y*=1.+flow*1.8;
        }
    } else if (k==20.) {
        float bounce=sin(f.t*TAU*1.45)*(1.-f.t)*f.power;
        p.y*=1.-.52*bounce; p.xz*=1.+.27*bounce;
        offset*=vec3(1.+.22*bounce,1.-.4*bounce,1.+.22*bounce);
    } else if (k==19. || k==21. || k==22.) {
        float foot=(1.-smoothstep(2.,11.,g.rest.y))*f.power;
        float step_=abs(sin(m.stride))*m.speed;
        if (k==19.) {
            p.y=mix(p.y,max(.4,p.y-6.*step_),foot);
            if (g.seed.z>.87) {
                offset.xz*=1.-.55*step_*foot;
                offset.y*=1.+3.5*step_*foot;
            }
        } else {
            p.y-=foot*(1.+2.1*step_); p.xz+=vec2(-m.trail.x,m.trail.y)*foot*2.;
            if (k==22. && g.seed.z>.68) {
                p.xz+=forceRadial(g).xz*foot*(1.5+wave);
                p.y=max(.35,p.y-foot*fract(m.clock*.7+g.seed.y)*2.);
                dust=vec4(.80,.89,.96,foot*.82);
            }
        }
    } else if (k==23.) {
        float roof=smoothstep(20.,28.,g.rest.y)+.60*step(2.,g.part)*step(g.part,3.)*smoothstep(19.,24.,g.rest.y);
        float tap=max(0.,1.-fract(m.clock*(2.+g.seed.z)+g.seed.x)*7.);
        p.y-=1.7*roof*tap;
        if (g.seed.y>.76) {
            p+=vec3(f.dir.x,1.3,f.dir.z)*tap*roof*2.;
            dust=vec4(.63,.83,1.,tap*min(1.,roof));
        }
    } else { // breeze across the miniature shell or exposed high ground
        p+=f.dir*(k==11.?8.:3.)*skin*f.power*(.8+.2*wave);
        offset+=f.dir*dot(offset,f.dir)*skin*f.power;
    }
}

void bodyForce(inout vec3 p, inout vec3 offset, inout vec4 dust, Grain g, Motion m, BodyForce f) {
    float k=f.kind;
    if (k<.5 || k==31.) return;
    float pulse=forcePulse(f.t)*f.power;
    float h=clamp(g.rest.y/32.,0.,1.), outer=.22+.78*g.seed.y*g.seed.y;
    if (k<=3.) {
        float slip=(k==3.?20.:k==2.?15.:10.)*pulse;
        p+=f.dir*slip*(.25+.75*h)*outer;
        offset+=f.dir*dot(offset,f.dir)*pulse*outer;
        if (k>1. && h<.14 && g.seed.z>.64) {
            p+=f.dir*slip*g.seed.x; p.y=mix(p.y,.65,pulse);
            dust=vec4(.65,.87,1.,pulse);
        }
    } else if (k==4. || k==9. || k==10.) contactForce(p,offset,g,m,f);
    else if ((k>=5. && k<=8.) || k==12. || k==30.) footForce(p,offset,dust,g,f);
    else if (k==13. || k==14.) {
        vec3 rel=p-vec3(0.,15.,0.);
        float front=.16+.84*(1.-smoothstep(-4.,4.,dot(rel,f.dir)));
        float torn=pulse*front*outer;
        p+=f.dir*(16.+26.*g.seed.z)*torn;
        offset+=f.dir*dot(offset,f.dir)*torn*3.4;
        if (k==14.) {
            vec3 radial=rel-f.dir*dot(rel,f.dir);
            float a=torn*(1.+f.t*5.);
            p+=(cos(a)-1.)*radial+sin(a)*cross(f.dir,radial);
        }
    } else if (k==28.) {
        vec3 hit=vec3(0.,18.,0.)-f.dir*7.;
        float wave=max(0.,1.-abs(length(p-hit)-f.t*34.)/4.)*(1.-f.t)*f.power;
        p+=f.dir*wave*3.5;
        offset*=1.-.22*wave;
    } else if (k==29.) {
        vec3 rel=p-vec3(0.,15.,0.);
        float swing=sin(f.t*TAU*1.5)*pow(1.-f.t,2.)*f.power;
        p-=rel*.52*swing;
        p+=f.dir*4.*swing*outer;
    } else if (k<25.) mediumForce(p,offset,dust,g,m,f);
}

// Only the peripheral pieces are replaced by these screen-space streaks.
vec4 forceEye(vec4 clip, Grain g, vec3 corner, float camera) {
    if (camera<.5 || g.seed.z<.86 || g.part<2.) return clip;
    vec2 lag=(vec2(mod(camera-1.,8.),floor((camera-1.)/8.))-3.)/3.;
    float side=g.seed.x<.5?-1.:1.;
    float lane=fract(g.seed.x+.73*g.seed.y);
    vec2 at=vec2(side*(.80+.18*g.seed.y),lane*1.88-.94);
    at+=lag*(.035+.10*g.seed.y);
    at.x=side*max(.73,abs(at.x));
    vec2 stamp=corner.xy*(.006+.013*lane)+lag*dot(corner.xy,lag)*(.016+.036*g.seed.y);
    return vec4(at+stamp,-.87+.002*corner.z,1.);
}
