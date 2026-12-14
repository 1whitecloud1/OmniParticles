// Every surface patch on one vanilla bone shares this rigid transform.
struct BonePose { vec4 rotation; vec3 shift; vec3 scale; };
BonePose restBone() { return BonePose(vec4(0.,0.,0.,1.),vec3(0.),vec3(1.)); }

BonePose jointFrame(float track, float frame) {
    vec2 uv=vec2(1728.5+4.*frame,383.5+track);
    vec3 small=(surfaceBytes(uv,0.)-128.)/179.;
    vec3 meta=surfaceBytes(uv+vec2(3.,0.),0.);
    float major=sqrt(max(0.,1.-dot(small,small)));
    vec4 q;
    if (meta.x<.5) q=vec4(major,small);
    else if (meta.x<1.5) q=vec4(small.x,major,small.yz);
    else if (meta.x<2.5) q=vec4(small.xy,major,small.z);
    else q=vec4(small,major);
    vec3 shift=(surfaceBytes(uv+vec2(1.,0.),0.)-128.)*exp2(meta.y-128.);
    return BonePose(q,shift,surfaceBytes(uv+vec2(2.,0.),0.)/64.);
}

BonePose blendJoints(BonePose a, BonePose b, float t) {
    vec4 end=dot(a.rotation,b.rotation)<0. ? -b.rotation : b.rotation;
    return BonePose(normalize(mix(a.rotation,end,t)),mix(a.shift,b.shift,t),mix(a.scale,b.scale,t));
}

BonePose jointClip(vec2 directory, float lane, float clock, float stride) {
    vec3 info=surfaceBytes(directory+vec2(lane,0.),0.);
    float track=info.x+256.*mod(info.y,32.);
    if (track<.5) return restBone();
    if (mod(floor(info.y/64.),2.)>.5) return jointFrame(track,0.);
    bool loop=info.y>=128.;
    bool gait=mod(floor(info.y/32.),2.)>.5;
    float cycle=stride>=0. && gait ? stride/TAU : clock*info.z/32.;
    float frame=loop ? fract(cycle)*16. : clamp(cycle,0.,1.)*15.;
    float next=loop ? mod(floor(frame)+1.,16.) : min(15.,floor(frame)+1.);
    return blendJoints(jointFrame(track,floor(frame)),jointFrame(track,next),fract(frame));
}

mat3 jointBasis(vec4 q) {
    vec3 a=q.xyz;
    mat3 crossQ=mat3(0.,a.z,-a.y,-a.z,0.,a.x,a.y,-a.x,0.);
    return mat3(1.)+2.*(q.w*crossQ+crossQ*crossQ);
}

BonePose animatedBone(vec2 directory, float slot, float pose, Motion m, bool resting) {
    float flags=m.landingSlide.y;
    bool wet=mod(floor(flags/8.),2.)>.5;
    float medium=floor(flags/1048576.);
    float time=m.clock, stride=m.stride;
    float action=-1.;
    if (resting) action=3.;
    else if (slot==E_WARDEN && pose==E_POSE_CHARGE) action=5.;
    else if ((slot==E_NAUTILUS || slot==E_ZOMBIE_NAUTILUS) && pose==E_POSE_FLY) action=4.;
    else if (pose==E_POSE_ATTACK || pose==E_POSE_CHARGE || (slot==E_VEX && pose==E_POSE_PHASE)) action=4.;
    else if (pose==E_POSE_DANCE) action=5.;
    if (action==4. && m.speed>.001 &&
        all(equal(surfaceBytes(directory,0.).xy,surfaceBytes(directory+vec2(4.,0.),0.).xy))) action=-1.;
    BonePose p;
    if (action>=0.) {
        float elapsed=max(0.,m.impact);
        // Fit the complete native clips into the server's action windows.
        if (action==4. && slot==E_SHEEP) elapsed*=2./.7;
        if (action==4. && slot==E_SNIFFER) elapsed*=4.;
        p=jointClip(directory,action,elapsed,-1.);
        // The dig clip holds its last frame below ground. Stand before release.
        if (slot==E_SNIFFER && action==4. && elapsed>8.)
            p=blendJoints(p,jointClip(directory,0.,time,-1.),smoothstep(8.,9.,elapsed));
    } else {
        float speed=clamp(m.speed,0.,1.);
        vec2 lanes=vec2(0.,1.);
        if (medium==1.) lanes=vec2(6.,7.);
        else if (medium==3.) lanes=vec2(9.,10.);
        else if (wet) lanes=vec2(8.,2.);
        else if (medium==4.) lanes=vec2(11.,12.);
        else if (medium==5.) lanes.y=13.;
        if (medium==1. && (slot==E_RABBIT || slot==E_KILLER_RABBIT || slot==E_FROG || slot==E_MAGMA_CUBE))
            time=clamp(m.trail.x,0.,.46);
        if (speed<.001) p=jointClip(directory,lanes.x,time,-1.);
        else if (speed>.999) p=jointClip(directory,lanes.y,time,stride);
        else p=blendJoints(jointClip(directory,lanes.x,time,-1.),jointClip(directory,lanes.y,time,stride),speed);
    }
    return p;
}

vec2 jointDirectory(float id) {
    return vec2(1728.5+16.*mod(id,4.),floor(id/4.)+.5);
}

void followSkeleton(float id, float head, float slot, float pose, Motion m, bool baby, float size,
                    inout vec3 point, inout vec3 halfSize, inout vec3 angles) {
    if (id<.5) return;
    vec2 adult=jointDirectory(id), directory=adult;
    float growth=0.;
    if (baby) {
        vec2 child=surfaceBytes(adult+vec2(15.,0.),0.).xy;
        float childId=child.x+256.*child.y;
        if (childId>.5) {
            directory=jointDirectory(childId);
            if (slot==E_HORSE || slot==E_DONKEY || slot==E_MULE || slot==E_SKELETON_HORSE)
                growth=clamp(2.*size-1.,0.,1.);
        }
    }
    bool resting=pose==E_POSE_REST || pose==E_POSE_CEILING ||
                 ((slot==E_ARMADILLO || slot==E_TURTLE) && pose==E_POSE_SHELL);
    BonePose p=animatedBone(directory,slot,pose,m,resting);
    if (growth>0.) p=blendJoints(p,animatedBone(adult,slot,pose,m,resting),growth);
    mat3 basis=jointBasis(p.rotation);
    bool headBusy=pose==E_POSE_ATTACK && (slot==E_SHEEP || slot==E_SNIFFER);
    if (head>.5 && !resting && !headBusy) {
        float flags=m.landingSlide.y;
        float pitch=mod(floor(flags/16.)+128.,256.)-128.;
        float yaw=mod(floor(flags/4096.)+128.,256.)-128.;
        if (abs(pitch)+abs(yaw)>.1) {
            vec3 pivot=(surfaceBytes(directory+vec2(14.,0.),0.)-128.)*.5;
            mat3 look=orientation(radians(vec3(-pitch,-yaw,0.)));
            point=pivot+look*(point-pivot);
            angles=surfaceAngles(look*orientation(angles));
        }
    }
    point=basis*(point*p.scale)+p.shift;
    mat3 face=orientation(angles);
    halfSize*=vec3(length(face[0]*p.scale),length(face[1]*p.scale),length(face[2]*p.scale));
    angles=surfaceAngles(basis*face);
}
