// The shell's suit of plates (tiles 5, 12, 13, 14, 19 and 20; the core, 10, wears none): thin
// lamellae of the block it was built from, laid in overlapping rows over a dark under-figure that
// keeps the player's face. One grain in six below the head is a plate, so every region keeps most
// of its grains and the face keeps all of them; a plate's slot follows from its id, so the rows
// come out exact, and each plate is made from a grain of the limb it covers.
//   legs   a greave of four rows round each shin, and that side's half of the skirt
//   chest  a cuirass of six rows, a flared collar and a ring of five shards circling the body
//   arms   a pauldron of two rings and a bracer of four rows
// Greaves leave the inner third of a shin bare and bracers the inner quarter of an arm, where it
// faces the other leg or the chest. Model pixels, up from the feet, at the small figure's 63%
// scale. Needs voxel_morph_grain.h.

bool shellPlate(float id) {
    return id<1216. && abs(mod(id,6.)-3.)<.5;
}
// The five shards circling the chest (chest slots 70-74).
bool shellLoose(float id) {
    float slot=floor(id/6.);
    return shellPlate(id) && slot>=134. && slot<139.;
}

// The arms of the figure stand this far off the chest, to make room for the cuirass, and the
// legs this far apart, so the two greaves read as two.
const float SHELL_ARM_GAP=.55;
const float SHELL_LEG_GAP=.35;
const float SHELL_ARM_X=3.78+SHELL_ARM_GAP;
const float SHELL_LEG_X=1.26+SHELL_LEG_GAP;

// Where the vertical axis a plate is laid round crosses x: a shin, an arm, or the body's own
// (the chest, the skirt and the shards).
float shellAxisX(float id) {
    float slot=floor(id/6.);
    if (slot<64.) return mod(slot,32.)<24. ? (slot<32. ? SHELL_LEG_X : -SHELL_LEG_X) : 0.;
    if (slot<139.) return 0.;
    return slot<171. ? SHELL_ARM_X : -SHELL_ARM_X;
}

// The plates lift off the figure and settle back in a slow wave that runs up the body.
float shellBreath(float row, float time) {
    return .1+.08*sin(time*2.2-row*.7);
}

// How far round an ellipse of radii r a step of angle covers at angle a, so plates on the broad
// front of the chest come out wider than the ones on its narrow sides.
float shellArc(vec2 r, float a) {
    return length(vec2(r.x*sin(a),r.y*cos(a)));
}

// A lamella at angle a on an ellipse of radii r round a vertical axis through `axis`, at height y.
// Thin along its own z, which faces out; tilt leans its lower edge out (a negative one, its upper).
Pose shellLamella(vec3 axis, vec2 r, float a, float y, vec2 half_, float tilt, float breathe) {
    vec2 at=vec2(cos(a)*r.x,sin(a)*r.y);
    vec2 n=normalize(vec2(cos(a)/r.x,sin(a)/r.y));
    vec3 centre=axis+vec3(at.x,y,at.y)+vec3(n.x,0.,n.y)*breathe;
    return Pose(centre,vec3(half_,.13),vec3(-tilt,TAU*.25-atan(n.y,n.x),0.));
}

// A row of n plates round the outer part of a limb, `span` of a turn wide, every other row half
// a plate on.
Pose shellBand(float side, float axisX, float radius, float span, float row, float col, float n,
               float y, float tall, float time) {
    float a=(side>0. ? 0. : TAU*.5)+((col+.5+.5*mod(row,2.)-.25)/n-.5)*span;
    float wide=.56*radius*span/n;
    return shellLamella(vec3(side*axisX,0.,0.),vec2(radius),a,y,vec2(wide,tall),.2,shellBreath(row,time));
}

// The five shards keep a tilted ring clear of the arms, turning slowly, each a diamond facing out.
Pose shellShard(float k, Motion m) {
    float a=k/5.*TAU+m.clock*.35;
    float y=11.8+2.2*sin(a-.7)+.25*sin(m.clock*1.7+k*1.3);
    return Pose(vec3(cos(a)*7.7,y,sin(a)*7.7),vec3(.62,.62,.13),
                vec3(.25*sin(m.clock*.9+k),TAU*.25-a,.7854));
}

Pose shellPlatePose(Grain g, Motion m) {
    float slot=floor(g.id/6.), t=m.clock;
    if (slot<64.) {
        // legs: grains 0-383, the left leg first
        float side=slot<32. ? 1. : -1., j=mod(slot,32.);
        if (j<24.) {
            float row=floor(j/6.);
            return shellBand(side,SHELL_LEG_X,1.6,TAU*2./3.,row,mod(j,6.),6.,1.25+row*1.2,.64,t);
        }
        // the skirt: eight tassets on this side, flaring out over the hips
        vec2 r=vec2(3.2,2.1);
        float a=(side>0. ? -.25 : .25)*TAU+(j-23.5)/8.*TAU*.5;
        return shellLamella(vec3(0.),r,a,6.4,vec2(.5*shellArc(r,a)*TAU*.0625+.06,1.),.38,shellBreath(4.,t));
    }
    if (slot<139.) {
        // the chest: grains 384-831
        float j=slot-64.;
        if (j<60.) {
            vec2 r=vec2(2.8,1.7);
            float row=floor(j/10.), col=mod(j,10.);
            float a=(col+.5*mod(row,2.))/10.*TAU+TAU*.05;
            return shellLamella(vec3(0.),r,a,8.2+row*1.12,vec2(.5*shellArc(r,a)*TAU*.1+.08,.62),.2,
                                shellBreath(row+5.,t));
        }
        if (j<70.) {
            vec2 r=vec2(2.4,1.65);
            float a=(j-59.5)/10.*TAU;
            return shellLamella(vec3(0.),r,a,15.,vec2(.5*shellArc(r,a)*TAU*.1+.06,.42),-.45,shellBreath(11.,t));
        }
        return shellShard(j-70.,m);
    }
    // the arms: grains 832-1215, the left arm first
    float side=slot<171. ? 1. : -1., j=mod(slot-139.,32.);
    if (j<12.) {
        // the pauldron: a small ring on top of the shoulder and a wider one round it
        float row=floor(j/6.), a=(mod(j,6.)+.5*row)/6.*TAU;
        float radius=row<.5 ? .95 : 2.;
        return shellLamella(vec3(side*SHELL_ARM_X,0.,0.),vec2(radius),a,row<.5 ? 15.25 : 13.95,
                            vec2(.56*radius*TAU/6.+.06,row<.5 ? .6 : .75),row<.5 ? 1.15 : .42,shellBreath(10.,t));
    }
    float row=floor((j-12.)/5.);
    return shellBand(side,SHELL_ARM_X,1.75,TAU*.75,row,mod(j-12.,5.),5.,8.3+row*1.2,.64,t);
}

// The block each plate is made of; anything else reads as stone.
vec3 shellPlateInk(float tile) {
    return tile==12. ? vec3(.44,.81,.98) : tile==13. ? vec3(.20,.12,.32) :
           tile==14. ? vec3(.91,.33,.07) : tile==19. ? vec3(.56,.38,.20) :
           tile==20. ? vec3(.76,.81,.87) : vec3(.48,.48,.46);
}
