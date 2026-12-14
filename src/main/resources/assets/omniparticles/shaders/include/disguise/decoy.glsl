// Trait 10: even grains stay with the body, odd grains stand in as the decoy.
// body state:  claimed(1) | split(8) | swap(8) | ending(5)   data.xyz: offset to the decoy
// proxy state: pose(2) 0 rock 1 work 2 shiver 3 watch | split(8) | swap(8) | ending(5)
float oddRow(Grain g) {
    return mod(floor(g.rest.y)+floor(g.rest.z+32.),2.);
}
float zipProgress(Grain g, float split) {
    return clamp(split*1.55-(1.-g.rest.y/32.)*.55,0.,1.);
}
void decoyBody(inout Look look, Grain g, Frame f) {
    bool claimed=field(f.state,1.,2.)>.5;
    float split=field(f.state,2.,256.)/255.;
    float swap=field(f.state,512.,256.)/255.;
    float time=f.time;
    vec3 offset=f.data.xyz;
    if (claimed && decoyGrain(g.id)) {
        // A zipper opens from the head down and the odd grains walk across.
        look.owned=true;
        float zip=zipProgress(g,split);
        if (zip>=1.) { look.gone=true; return; }
        float lift=sin(3.14159*zip);
        look.center=mix(look.center,g.rest+offset,zip);
        look.center+=vec3(lift*(mod(floor(g.rest.y),2.)<.5?-2.2:2.2),lift*2.4,0.);
        look.color=mix(look.color,vec3(.86,.78,1.),lift*.8);
        look.skin*=1.-lift*.8;
        look.glow=max(look.glow,lift);
        return;
    }
    if (claimed) {
        // The remaining half interleaves into a checkerboard instead of leaving bars.
        look.center.x+=oddRow(g)*(g.halfSize.x/.455);
        look.halfSize*=vec3(1.34,1.13,1.13);
        look.center.y+=.14*sin(time*2.+g.seed.x*TAU);
        float seam=pulseAt(fract(g.rest.y*.07-time*.35),.5,.05);
        look.color=mix(look.color,vec3(.8,.86,1.),seam*.55);
        look.glow=max(look.glow,seam*.4);
    }
    if (swap>0.) {
        float pull=clamp(swap*1.45-g.seed.x*.45,0.,1.);
        float coil=pull*10.+g.seed.y*TAU+time*6.;
        vec3 goal=offset+vec3(0.,16.,0.)+vec3(cos(coil),0.,sin(coil))*(1.-pull)*6.;
        vec3 away=goal-look.center;
        look.center=mix(look.center,goal,pull*pull);
        look.stretch=away/max(1.,length(away))*sin(3.14159*pull)*1.4;
        look.halfSize*=1.-.45*pull;
        look.color=mix(look.color,vec3(.58,.95,1.),pull);
        look.skin*=1.-pull;
        look.glow=max(look.glow,pull);
    }
}
void decoyFigure(inout Look look, Grain g, Frame f) {
    float pose=field(f.state,1.,4.);
    float split=field(f.state,4.,256.)/255.;
    float swap=field(f.state,1024.,256.)/255.;
    float ending=field(f.state,262144.,32.)/31.;
    float time=f.time;
    if (!decoyGrain(g.id) || zipProgress(g,split)<1.) { look.gone=true; return; }
    look.center.x-=oddRow(g)*(g.halfSize.x/.455);
    look.halfSize*=vec3(1.34,1.13,1.13);
    if (pose<.5) {
        // Rocking: a low crouch that sways.
        float sway=.3+.16*sin(time*3.1);
        if (g.rest.y>12.) pitchAbout(look,vec3(0.,12.,0.),sway);
        look.center.y-=g.rest.y>6. ? 1.8+.7*sin(time*6.2) : 0.;
    } else if (pose<1.5) {
        // Working: the tool arm keeps swinging, head bowed.
        if (g.part==3.) pitchAbout(look,vec3(-6.,22.,0.),1.05+.75*sin(time*8.5));
        if (g.part==0.) pitchAbout(look,vec3(0.,24.,0.),.28);
    } else if (pose<2.5) {
        if (g.part==2. || g.part==3.) pitchAbout(look,vec3(g.part==2.?6.:-6.,22.,0.),.85);
        look.center+=vec3(sin(time*47.+g.rest.y),0.,sin(time*41.+g.rest.x))*.32;
    } else if (g.part==0.) {
        float angle=sin(time*.9)*.75+sin(time*2.3)*.12;
        look.center.xz=turn(angle)*look.center.xz;
        look.angles.y-=angle;
    }
    if (ending>0.) {
        look.center.x+=sin(g.rest.y*.8-time*10.)*ending*.95;
        float flicker=step(fract(g.seed.x*91.+floor(time*11.)*.37),.24*ending);
        look.color=mix(look.color,vec3(.82,.72,1.),flicker);
        look.alpha*=1.-.7*flicker;
        look.glow=max(look.glow,flicker);
    }
    if (swap>0. && g.seed.z>.78) {
        // An inward spiral halo announces the swap.
        float radius=11.*(1.-swap)+2.5;
        float around=g.seed.x*TAU+time*8.+swap*6.;
        vec3 halo=vec3(cos(around)*radius,15.+sin(around*2.)*1.6+(g.seed.y-.5)*3.,sin(around)*radius);
        float k=min(1.,swap*3.);
        look.center=mix(look.center,halo,k);
        look.color=mix(look.color,vec3(.55,.94,1.),k);
        look.skin*=1.-k;
        look.glow=max(look.glow,k);
        look.halfSize*=1.-.4*k;
    }
}
