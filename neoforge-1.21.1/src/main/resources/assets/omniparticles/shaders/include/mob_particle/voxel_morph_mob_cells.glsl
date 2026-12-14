// Only the combat proxy binds this texture. Coordinates are in bind space;
// palette, masks and joint tracks still come from the corresponding surface.


vec3 mobCellBytes(vec2 at) {
#if 1
    return floor(texelFetch(Sampler0,ivec2(at),0).rgb*255.+.5);
#else
    return floor(texture2DLod(Sampler0,(at+.5)/vec2(2048.,512.),0.).rgb*255.+.5);
#endif
}

float mobModelScale(float look) {
#if 1
    if (any(notEqual(textureSize(Sampler0,0),ivec2(2048,512)))) return 0.;
#endif
    vec3 entry=mobCellBytes(vec2(look,511.));
    return all(equal(entry.xy,vec2(77.,66.))) ? entry.z/64. : 0.;
}

Pose mobPose(float tile, float size, Grain g, Motion m, out vec3 ink, out float mask, out bool cells) {
    float look=entityRigLook(tile,m);
    float index=1728.*look+g.id;
    vec2 at=vec2(mod(index,2048.),floor(index/2048.)*3.);
    vec3 info=mobCellBytes(at+vec2(0.,2.));
    float factor=mobModelScale(look);
    cells=info.z>0. && factor>0.;
    vec2 texel=vec2(g.id+.5,6.*look+.5);
    Pose rest;
    if (cells) {
        texel.x=info.x+256.*info.y+.5;
        mask=mod(surfaceBytes(texel,2.).z,4.);
        vec3 point=(256.*mobCellBytes(at)+mobCellBytes(at+vec2(0.,1.))-32768.)/64.;
        float pitch=exp2((info.z-128.)/32.);
        rest=Pose(point,vec3(.455*pitch*(.91+.06*g.seed.y)),vec3(0.));
    } else {
        // The shared surface stays visible while the combat texture streams in.
        rest=surfacePose(texel,mask);
    }
    Pose p=poseRiggedEntity(tile,size,g,m,texel,rest,mask,ink);
    if (cells) {
        p.center*=factor;
        p.halfSize*=factor;
    }
    return p;
}

// One of each pair of opposite faces can be visible from the eye. Choose it
// after all joint and impact rotations, keeping the original winding and UVs.
vec3 mobFace(Pose p, float face, inout vec3 corner, out vec3 normal) {
    mat3 axes=orientation(p.angles);
    vec3 axis=face<2. ? axes[1] : (face<4. ? axes[2] : axes[0]);
    vec3 viewPos=(WORLDVIEW*vec4(-p.center.x,24.-p.center.y,p.center.z,1.)).xyz;
    vec3 eye=PROJ[3].w>.5 ? vec3(0.,0.,1.) : -viewPos;
    vec3 direction=(eye*mat3(WORLDVIEW))*vec3(-1.,-1.,1.);
    float side=dot(axis,direction)<0. ? -1. : 1.;
    float flip=side*(mod(face,2.)*2.-1.);
    if (face<2.) corner.yz*=flip;
    else corner.xz*=flip;
    normal=side*axis;
    return p.center+axes*(corner*p.halfSize);
}

// Match humanPose's breathing, grain separation and slight independent rotation.
// Motion scales with cell size, so a small chick keeps its silhouette.
void mobCellMotion(inout Pose p, Grain g, Motion m) {
    float pitch=p.halfSize.x/(.455*(.91+.06*g.seed.y));
    float ripple=sin(m.clock*4.5+g.seed.x*TAU+p.center.y*.17);
    float breath=sin(m.clock*2.6)*smoothstep(10.,25.,p.center.y/max(.01,pitch));
    p.center+=pitch*vec3(.17*ripple,.29*breath+.17*ripple,.21*sin(g.seed.z*TAU+m.clock*3.));
    p.angles+=(g.seed-.5)*(.16+.17*m.speed);
}
