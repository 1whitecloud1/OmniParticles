vec4 viewSpot(vec2 at, Grain g, vec3 corner, float time, float size, float layer) {
    vec3 stamp=orientation(vec3(g.seed.z*TAU,time*.8+g.seed.y*TAU,g.seed.x*4.))*corner;
    at+=stamp.xy*size*vec2(abs(PROJ[0][0]/PROJ[1][1]),1.);
    return vec4(at,-.9+layer+.004*stamp.z,1.);
}
// A spot along the frame of the view; depth is how far it reaches inward.
vec2 rimSpot(Grain g, float depth, float salt) {
    float side=floor(fract(g.seed.x*7.31+salt)*4.);
    float along=fract(g.seed.y*5.17+salt)*2.-1.;
    float inset=fract(g.seed.z*11.93+salt)*depth;
    if (side<1.) return vec2(-.99+inset,along);
    if (side<2.) return vec2(.99-inset,along);
    if (side<3.) return vec2(along,-.99+inset*1.6);
    return vec2(along,.99-inset*1.6);
}
float chance(Grain g, float salt) {
    return fract(g.seed.x*29.7+g.seed.y*13.3+g.seed.z*7.9+salt);
}
// Only the two branches dispatched by this program, from voxel_morph_grain_view.h.
vec4 disguiseEyes(inout Look look, Grain g, Motion m, Frame f, float alert){
    float time=f.time;vec3 corner=f.corner;vec4 nothing=vec4(3.,3.,1.,1.);
    if(f.skill==7.){
        if (gShowBorder && field(f.state,128.,4.)>.5 && chance(g,.11)<.09) {
            look.color=mix(vec3(.3,.9,1.),vec3(.74,.4,1.),g.seed.x);
            look.skin=0.;
            look.surface.w=0.;
            look.glow=.8;
            look.alpha=.36;
            return viewSpot(rimSpot(g,.03,.9),g,corner,time*.4,.022,0.);
        }
        return nothing;

    }
    if (alert>.5 && chance(g,.83)<.04) {
        // A red streak on the side the decoy was broken from.
        float angle=(alert-1.)*.785398;
        vec2 dir=vec2(sin(angle),cos(angle));
        vec2 at=dir/max(abs(dir.x),abs(dir.y))*(.965-g.seed.z*.03)+vec2(-dir.y,dir.x)*(g.seed.y-.5)*.62;
        look.color=vec3(1.,.13,.09);
        look.skin=0.;
        look.glow=1.;
        look.alpha=.85;
        return viewSpot(at,g,corner,time,.016,0.);
    }
    if(look.gone)return nothing;
    return eyeGrain(g,f.face,corner,m,f.form+1.,f.form+1.,1.);
}
