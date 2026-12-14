// Trait 17: each observer's own background colours, four quadrants blended per grain.
// state: stability(6) | wet(1) | phase(2) 0 off 1 blending 2 perfect | pulse age(8) | armed(1)
// data: 0xRRGGBB for screen bottom-left, bottom-right, top-left, top-right
void camouflage(inout Look look, Grain g, Frame f) {
    float stability=field(f.state,1.,64.)/63.;
    bool wet=field(f.state,64.,2.)>.5;
    float phase=field(f.state,128.,4.);
    float age=field(f.state,512.,256.);
    bool armed=field(f.state,131072.,2.)>.5;
    float time=f.time;
    if (phase>.5) {
        // The body draws (-x, 24-y, z). Use its final projected axes so each
        // sample stays on the same side of the screen on every rendering backend.
        if (f.form<.5) look.center=mix(look.center,g.rest,stability);
        vec3 offset=look.center-vec3(0.,16.,0.);
        vec3 right=normalize(vec3(-WORLDVIEWPROJ[0].x,-WORLDVIEWPROJ[1].x,WORLDVIEWPROJ[2].x));
        vec3 up=normalize(vec3(-WORLDVIEWPROJ[0].y,-WORLDVIEWPROJ[1].y,WORLDVIEWPROJ[2].y));
        float u=clamp(.5+dot(offset,right)/8.,0.,1.), v=clamp(.5+dot(offset,up)/16.,0.,1.);
        vec3 behind=mix(mix(unpackColor(f.data.x),unpackColor(f.data.y),u),
                        mix(unpackColor(f.data.z),unpackColor(f.data.w),u),v)*(.93+.14*g.seed.y);
        float blend=smoothstep(0.,.55,stability), calm=1.-stability;
        look.color=mix(look.color,behind,blend);
        look.skin*=1.-blend;
        // Settled grains stop breathing and swell until the gaps close.
        look.angles*=calm;
        look.halfSize=mix(look.halfSize,f.form<.5?g.halfSize*1.08:look.halfSize*1.12,stability);
        look.center+=(g.seed-.5)*calm*calm*.5*sin(time*9.+g.seed.x*TAU);
        look.alpha=mix(1.,.055,smoothstep(.6,1.,stability));
        look.flatLight=max(look.flatLight,stability);
        if (stability<.9) {
            float ripple=pow(max(0.,sin(g.rest.y*.55+time*6.5)),10.)*calm;
            look.center.x+=ripple*.4;
            look.color=mix(look.color,vec3(.72,.95,1.),ripple*.55);
            look.alpha=max(look.alpha,ripple);
            look.rim=calm;
        }
        if (wet) {
            float silver=pow(max(0.,sin(g.rest.y*1.35+time*9.+sin(g.rest.x*.8)*2.)),12.);
            look.color=mix(look.color,vec3(.83,.87,.92),silver);
            look.alpha=max(look.alpha,.58*silver);
            look.glow=max(look.glow,.35*silver);
        }
        if (armed) {
            float glint=pow(max(0.,sin(g.rest.x*.7+g.rest.y*.42-time*3.4)),40.);
            look.color=mix(look.color,vec3(.92,1.,1.),glint);
            look.alpha=max(look.alpha,glint*.10);
        }
    }
    if (age<7.) {
        // Broken: a rainbow ring sweeps up while the grains jolt.
        float fade=1.-age/7.;
        float ring=pulseAt(g.rest.y,age*5.4,1.8)*fade;
        look.color=mix(look.color,spectrum(g.rest.y*.05+g.rest.x*.03+time),clamp(ring*1.4,0.,1.));
        look.skin*=1.-ring;
        look.glow=max(look.glow,ring);
        look.alpha=max(look.alpha,max(ring,.8*fade));
        look.center+=(g.seed-.5)*1.8*fade*sin(time*80.+g.seed.x*30.);
    }
}
