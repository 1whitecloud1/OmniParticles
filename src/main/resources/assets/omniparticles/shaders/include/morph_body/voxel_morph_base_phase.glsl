// Each trail anchor stores three half-pixel coordinates in one exact float integer.
vec3 ribbonAnchor(float code) {
    code-=1.;
    return (mod(floor(code/vec3(1.,256.,65536.)),256.)-128.)*.5;
}

float ribbonAlong(Grain g) {
    return clamp((30.-g.rest.y)/30.,0.,1.);
}

// Origin follows the recorded foot path; sway and cross-section offsets are local to it.
struct RibbonSection { vec3 origin, heading; };
RibbonSection ribbonSection(float t, Motion m) {
    if (m.impact>1.) {
        float u=t*3., segment=min(floor(u),2.);
        vec3 start=segment==0. ? vec3(0.) : ribbonAnchor(segment==1. ? m.landingSlide.x : m.landingSlide.y);
        vec3 end=ribbonAnchor(segment==0. ? m.landingSlide.x : segment==1. ? m.landingSlide.y : m.impact);
        return RibbonSection(mix(start,end,u-segment),end-start);
    }
    vec3 origin=vec3(0.,0.,(t-.12)*44.), heading=vec3(0.,0.,44.);
    origin.xz+=m.trail*(5.*t*t);
    heading.xz+=m.trail*(10.*t);
    return RibbonSection(origin,heading);
}

vec3 ribbonSway(float t, Motion m) {
    float bob=sin(t*8.-m.clock*3.);
    if (m.impact>1.) return vec3(.8*sin(t*12.-m.clock*5.),2.+.45*bob,0.);
    return vec3(sin(t*11.-m.clock*5.)*(.6+2.3*t),2.1+.65*bob,0.);
}

mat3 ribbonAxes(vec3 heading) {
    vec3 axis=dot(heading,heading)>.0001 ? normalize(heading) : vec3(0.,0.,1.);
    vec3 ref=abs(axis.y)>.999 ? vec3(0.,0.,1.) : vec3(0.,1.,0.);
    vec3 side=normalize(cross(ref,axis));
    return mat3(side,cross(axis,side),axis);
}

// Intrinsic bodies share the compact-form channel. Dimensions are in model pixels.
Pose phasePose(float tile, Grain g, Motion m, inout RibbonSection section) {
    float u = (g.id+.5)/1728.;
    float angle = g.seed.x*TAU;
    vec2 radial = vec2(cos(angle),sin(angle))*sqrt(g.seed.y);
    vec3 center, extent, spin=vec3(0.);
    if (tile==18.) return cubePose(g,m,true);
    if (tile==17.) {
        float along=2.*u-1., side=2.*g.seed.y-1.;
        float beam=(1.-abs(along))*(.30+.70*abs(side));
        center=vec3(sign(side)*beam*7.2,1.+abs(side)*3.4+along*along*2.2,along*12.);
        extent=vec3(.38,.20,.46); spin.z=sign(side)*.43;
    } else if (tile==1. || tile==15.) {
        float h=2.*u-1., a=g.id*2.39996;
        vec3 shell=vec3(cos(a)*sqrt(max(0.,1.-h*h)),h,sin(a)*sqrt(max(0.,1.-h*h)));
        shell.yz=turn(m.clock*(2.+10.*m.speed))*shell.yz;
        center=vec3(0.,6.2,0.)+shell*(5.6+.55*g.seed.z);
        if (abs(h)<.16) {
            float teeth=.65+.8*pow(abs(cos(a*9.)),3.);
            center+=vec3(cos(a)*teeth,0.,sin(a)*teeth);
        }
        if (tile==15.) center*=1.15;
        extent=vec3(.48); spin=vec3(a,h,a);
    } else if (tile==2.) {
        float t=ribbonAlong(g);
        section=ribbonSection(t,m);
        center=section.origin+ribbonSway(t,m);
        center.xy+=radial*(1.45+.55*(1.-t));
        extent=vec3(.38,.36,.64);
    } else if (tile==3. || tile==7. || tile==8. || tile==11.) {
        center=g.rest*vec3(.94,.80,.06); extent=g.halfSize*vec3(.95,.80,.09);
        if (tile==7.) { center.z=0.; extent.z=.0625; }
        if (tile==8.) { center.xz=turn(1.5708)*center.xz; spin.y=1.5708; }
        if (tile==11.) {
            float along=clamp(g.rest.y/32.,0.,1.), side=clamp(g.rest.x/8.,-1.,1.);
            float span=1.-along, crease=abs(side);
            center=vec3(side*span*12.,2.1+span*(crease*3.+max(0.,1.-crease*3.)*3.4),
                        (span-.62)*23.+.12*g.rest.z);
            extent=vec3(.48,.16,.51); spin.z=sign(side)*.34;
        }
    } else if (tile==4. || tile==9. || tile==16.) {
        float radius=(1.-pow(u,.5))*9.;
        center=vec3(cos(angle)*radius,u*6.,sin(angle)*radius);
        if (tile==9.) {
            center.y=center.y*.62-.9;
            center.xz+=m.trail*(4.+12.*g.seed.y);
            center.y+=sin(3.*angle+m.clock*6.)*.6;
            if (g.seed.z>.84) center=vec3(radial.x*.8,1.+3.6*(1.-abs(radial.y)),radial.y*4.);
        }
        if (tile==16.) {
            float height=fract(u+m.clock*.68);
            center=vec3(radial.x*(2.+2.*height),1.+height*24.,radial.y*(2.+2.*height));
        }
        extent=vec3(.43+.14*g.seed.z);
    } else if (tile==6.) {
        center=vec3(radial.x*6.,.45+1.5*(1.-length(radial)),radial.y*6.);
        center.xz+=m.trail*(2.+28.*u*u);
        center.y+=.27*sin(4.*angle+m.clock*4.);
        extent=vec3(.56,.15,.60);
    } else {
        // The small figure; on a shell, one grain in six below the head is a plate of its armour,
        // and the arms stand a little off the chest to make room for the cuirass.
        center=g.rest*.63; extent=g.halfSize*.64;
        if (tile!=10.) {
            if (shellPlate(g.id)) return shellPlatePose(g,m);
            if (g.part==2. || g.part==3.) center.x+=sign(center.x)*SHELL_ARM_GAP;
            if (g.part>=4.) center.x+=sign(center.x)*SHELL_LEG_GAP;
        }
    }
    return Pose(center,extent,spin);
}

Pose bodyPose(float form, float tile, float size, Grain g, Motion m, out RibbonSection section) {
    section=RibbonSection(vec3(0.),vec3(0.,0.,1.));
    if (form<1.5) return humanPose(g,m,form==0.,size);
    if (form==2. && tile>=1.) return phasePose(tile,g,m,section);
    if (form==3.) return swarmPose(g,m);
    return cubePose(g,m,form==6.);
}
