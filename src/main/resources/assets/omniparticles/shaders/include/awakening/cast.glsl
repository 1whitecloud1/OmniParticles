const float CAST_PI=3.14159265;
struct Cast{
    float row,route;     // pose row, route 0..5
    float past,blend;    // the row it comes from, how far it has left that one
    float arms,legs;     // how far the cast leads the arms and trunk, and the legs
    float amount;        // the awakening itself: crystals, breath, gaze
    float day,hdr,swing;
    vec2 look;           // pitch and yaw of the gaze, radians, relative to the body
};
Cast awake;
// Forge names +X as the left arm. Mirror the source translations and quaternion axes,
// but not the two ion controls, and exchange the right/left score columns below.
vec3 castRead(float row,float k){
    vec2 at=vec2(24.*mod(awake.route,3.)+k,490.*floor(awake.route/3.)+row)+.5;
    vec3 hi=texelFetch(Sampler1,ivec2(at),0).rgb,lo=texelFetch(Sampler1,ivec2(at)+ivec2(1,0),0).rgb;
    vec3 value=(256.*hi+lo)/257.-.5;
    return k==22.?value:k==0.?value*vec3(-1.,1.,1.):value*vec3(1.,-1.,-1.);
}
// Every turn is stored with a positive w, so two rows can be mixed before w is restored.
vec3 castScore(float k,float span){
    vec3 v=castRead(awake.row,k);
    if(awake.blend<1.)v=mix(castRead(awake.past,k),v,awake.blend);
    return v*span;
}
vec4 castJoint(float k){vec3 v=castScore(k,2.);return vec4(v,sqrt(max(0.,1.-dot(v,v))));}
vec3 castRot(vec4 q,vec3 v){return v+2.*cross(q.xyz,cross(q.xyz,v)+q.w*v);}
vec4 castMul(vec4 a,vec4 b){return vec4(a.w*b.xyz+b.w*a.xyz+cross(a.xyz,b.xyz),a.w*b.w-dot(a.xyz,b.xyz));}
vec4 castMix(vec4 a,vec4 b,float w){return normalize(mix(a,dot(a,b)<0.?-b:b,w));}
vec4 castAbout(vec3 v,float a){return vec4(v*sin(a*.5),cos(a*.5));}
// A small turn, radians about each axis at once.
vec4 castLean(vec3 v){return normalize(vec4(v*.5,1.));}
const vec4 CAST_STILL=vec4(0.,0.,0.,1.);
const vec3 CAST_HIP=vec3(0.,12.,0.);

// Moves a point of limb `part` from the living pose to the awakened one. `restY` picks the bone and
// `m` the stride that the living pose has already put into the limb. `turned` is the whole turn.
void castPose(float part,float restY,Motion m,float person,inout vec3 x,out vec4 turned){
    float t=m.clock,calm=awake.amount*person,arms=awake.arms*person,legs=awake.legs*person;
    float breath=sin(t*1.75),run=m.speed;
    vec3 from=x,hip=castScore(0.,32.)*legs;
    // The trunk breathes, shifts its weight and leans into the way it runs.
    vec4 trunk=castMul(castLean(calm*vec3(-.022*breath-.17*run,.052*sin(t*.91),.026*sin(t*.67+1.))),
                       castMix(CAST_STILL,castJoint(2.),arms));
    if(awake.swing!=0.)trunk=castMul(castLean(vec3(-.13*abs(awake.swing),-.26*awake.swing,0.)),trunk);
    vec3 lift=hip+vec3(.20*sin(t*.67+1.),.20*breath,0.)*calm;
    turned=CAST_STILL;
    if(part>=2.){
        bool leg=part>=4.;
        float side=(part==2.||part==4.)?1.:-1.,swing=sin(m.stride)*((part==2.||part==5.)?.69:-.69)*m.speed;
        float k=leg?(side>0.?18.:14.):(side>0.?10.:6.),weight=leg?legs:arms;
        vec3 pivot=vec3(leg?2.*side:6.*side,leg?12.:23.,0.);
        vec4 live=castAbout(vec3(1.,0.,0.),swing),upper=castMix(live,castJoint(k),weight);
        // Hands that hold a force never rest. Floating legs trail behind the way.
        vec3 sway=leg?vec3(-.42*run*legs+.05*legs*sin(t*1.45+side),0.,.02*side*legs*sin(t*1.1))
                     :calm*(1.-.5*run)*vec3(.105*sin(t*1.32+side*1.1),.06*sin(t*1.07+side),side*(.05+.06*sin(t*.93+side*2.)));
        upper=castMul(castLean(sway),upper);
        vec3 l=castRot(vec4(-live.xyz,live.w),x-pivot);
        // Drive the existing shoulder, elbow and wrist without drawing a second hand.
        float punch=leg?0.:max(0.,-awake.swing*side);
        if(punch>0.){
            float arc=(awake.route==1.||awake.route==4.)?.85:.28;
            vec4 reach=castMul(castAbout(vec3(0.,1.,0.),side*arc),
                               castAbout(vec3(1.,0.,0.),1.48-awake.look.x));
            upper=castMix(upper,reach,punch);
        }
        turned=upper;
        if(restY<(leg?6.:18.)){
            vec3 joint=vec3(0.,leg?-6.:-5.,0.);
            vec3 play=leg?vec3(-.10*legs*(1.+sin(t*1.45+side-.8)),0.,0.)
                         :calm*vec3(.10+.13*sin(t*1.9+side*2.),0.,.08*sin(t*1.5+side));
            vec4 lower=castMix(CAST_STILL,castMul(castJoint(k+2.),castLean(play)),weight);
            lower=castMix(lower,CAST_STILL,punch);
            if(awake.route==0. && punch>0.){
                float palm=smoothstep(0.,3.,18.-restY)*punch;
                l.xz*=1.+1.35*palm;
                l.y-=5.*palm;
            }
            l=joint*(leg?1.:1.+.09*arms)+castRot(lower,l-joint);
            turned=castMul(upper,lower);
        }
        x=pivot+castRot(upper,l);
        turned=castMul(turned,vec4(-live.xyz,live.w));
        if(leg){x+=hip;}
        else{x=CAST_HIP+castRot(trunk,x-CAST_HIP)+lift;turned=castMul(trunk,turned);}
    }else if(part<.5){
        // The head looks where the player looks, over whatever the trunk is doing.
        vec3 neck=vec3(0.,24.,0.);
        vec4 gaze=castMul(castAbout(vec3(0.,1.,0.),awake.look.y*calm),castAbout(vec3(1.,0.,0.),-awake.look.x*calm));
        turned=castMul(gaze,castMix(CAST_STILL,castJoint(4.),arms*.6));
        x=CAST_HIP+castRot(trunk,neck-CAST_HIP)+lift+castRot(turned,x-neck);
    }else{
        turned=trunk;
        x=CAST_HIP+castRot(trunk,x-CAST_HIP)+lift;
    }
    if(person<1.){x=mix(from,x,person);turned=castMix(CAST_STILL,turned,person);}
}
// Carries one grain: its centre, its corner and its normal.
void castCarry(float part,float restY,Motion m,float size,float person,inout vec3 center,inout vec3 vertex,inout vec3 n,inout vec4 turned){
    if(person<=0.||awake.arms+awake.legs+awake.amount<=0.)return;
    vec3 offset=vertex-center,x=center/size;
    castPose(part,restY,m,person,x,turned);
    center=x*size;
    vertex=center+castRot(turned,offset);
    n=castRot(turned,n);
}
