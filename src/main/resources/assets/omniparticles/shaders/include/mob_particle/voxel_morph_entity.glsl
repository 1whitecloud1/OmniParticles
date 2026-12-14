// Textured surface patches share the proxy's grain IDs across every endpoint.
float entitySlot(float tile) { return mod(tile,VM_ENTITY_SLOTS); }
float entityVariant(float tile) { return floor(mod(tile,VM_BABY_TILE)/VM_ENTITY_SLOTS); }
float entityPoseCode(Motion m) { return mod(floor(m.landingSlide.x+.5),32.); }


vec4 surfaceTexel(vec2 texel, float row) {
#if 1
    // Positions and joint tracks are bytes, not filterable colours.
    return texelFetch(Sampler1,ivec2(texel+vec2(0.,row)),0);
#else
    highp vec2 coord=(texel+vec2(0.,row))/2048.;
    return texture2DLod(Sampler1,coord,0.);
#endif
}
vec3 surfaceBytes(vec2 texel, float row) {
    return floor(surfaceTexel(texel,row).rgb*255.+.5);
}

bool entityAtlasReady() {
#if 1
    if (any(notEqual(textureSize(Sampler1,0),ivec2(2048)))) return false;
#endif
    // The first row holds the high bytes of the pig's coordinates, centred
    // on 128. A blank or missing texture would place the mesh hundreds of
    // model pixels away. Check one fixed texel until the real atlas arrives.
    vec3 hi=surfaceBytes(vec2(.5),0.);
    return all(lessThan(abs(hi-128.),vec3(8.)));
}

bool nativeItem(float tile) {
    return entitySlot(tile)==E_ITEM && mod(entityVariant(tile),2048.)==2047.;
}

vec3 nautilusArmor(float material, Grain g) {
    vec3 color;
    if (material<1.5) color=vec3(.78,.39,.23);
    else if (material<2.5) color=vec3(.68,.73,.76);
    else if (material<3.5) color=vec3(.96,.70,.22);
    else if (material<4.5) color=vec3(.21,.83,.85);
    else color=vec3(.31,.25,.33);
    return mix(color*(.82+.19*g.seed.y),vec3(.95),.24*smoothstep(.86,1.,g.seed.x));
}

vec3 entityDye(float index) {
    if (index<.5) return vec3(.94,.93,.89);
    if (index<1.5) return vec3(.96,.48,.18);
    if (index<2.5) return vec3(.79,.27,.65);
    if (index<3.5) return vec3(.33,.66,.86);
    if (index<4.5) return vec3(.93,.79,.26);
    if (index<5.5) return vec3(.53,.75,.19);
    if (index<6.5) return vec3(.91,.43,.59);
    if (index<7.5) return vec3(.34,.37,.41);
    if (index<8.5) return vec3(.67,.69,.70);
    if (index<9.5) return vec3(.20,.62,.66);
    if (index<10.5) return vec3(.54,.30,.70);
    if (index<11.5) return vec3(.28,.43,.78);
    if (index<12.5) return vec3(.50,.33,.23);
    if (index<13.5) return vec3(.34,.51,.23);
    if (index<14.5) return vec3(.78,.26,.29);
    return vec3(.21,.20,.24);
}

vec3 entityHue(float x) {
    return .52+.36*cos(TAU*(x+vec3(0.,.67,.33)));
}
// Convert a composed joint/face rotation to the Euler representation used
// by the other endpoints. This keeps adjoining patches joined while walking.
vec3 surfaceAngles(mat3 basis) {
    float y=asin(clamp(-basis[0].z,-1.,1.));
    if (abs(basis[0].z)>.999999)
        return vec3(0.,y,atan(-basis[1].x,basis[1].y));
    return vec3(atan(basis[1].z,basis[2].z), y, atan(basis[0].y,basis[0].x));
}

#moj_import <omniparticles:mob_particle/voxel_morph_joints.glsl>
#moj_import <omniparticles:mob_particle/voxel_morph_entity_gear.glsl>

// A throw or bite may have no animation in the vanilla resource controller.
// Rotate the entire rigid part about its socket, including its face normals.
void turnEntityPart(vec3 pivot, vec3 rotation, inout vec3 point, inout vec3 angles) {
    mat3 basis=orientation(rotation);
    point=pivot+basis*(point-pivot);
    angles=surfaceAngles(basis*orientation(angles));
}

void entityGesture(float slot, float pose, float age, float mask, bool head,
                   inout vec3 point, inout vec3 angles) {
    if (pose==E_POSE_REST) {
        if (slot==E_PIG && head) {
            float root=sin(3.14159*clamp(age,0.,1.));
            turnEntityPart(vec3(0.,9.,-3.),vec3(-.96*root,.22*sin(age*16.)*root,0.),point,angles);
            point.y-=1.5*root;
        } else if (slot==E_WITCH) {
            float sip=sin(3.14159*clamp(age/.8,0.,1.));
            if (head || mask==1.)
                turnEntityPart(vec3(0.,17.,0.),vec3((head?.32:1.16)*sip,0.,0.),point,angles);
        }
        return;
    }
    if (pose!=E_POSE_ATTACK) return;
    float throwPhase=sin(3.14159*clamp(age/.5,0.,1.));
    if (slot==E_SNOW_GOLEM && mask>.5) {
        float side=mask==1.?1.:-1.;
        turnEntityPart(vec3(side*3.,16.,0.),vec3(0.,side*throwPhase,side*throwPhase*(side>0.?.56:.2)),point,angles);
    } else if (slot==E_WITCH && (head || mask==1.)) {
        turnEntityPart(vec3(0.,17.,0.),vec3((head?-.26:.58)*throwPhase,0.,0.),point,angles);
        if (!head) point.z-=1.5*throwPhase;
    } else if (head && (slot==E_LLAMA || slot==E_TRADER_LLAMA || slot==E_CHICKEN)) {
        vec3 pivot=slot==E_CHICKEN?vec3(0.,7.6,-1.5):vec3(0.,14.,-3.4);
        turnEntityPart(pivot,vec3((slot==E_CHICKEN?-.52:-.24)*throwPhase,0.,0.),point,angles);
    }
}

Pose droppedItem(float variant, float size, Grain g, Motion m, out vec3 ink) {
    float sprite=mod(variant,2048.), pixel=mod(g.id,256.), part=floor(g.id/256.);
    if (sprite==2047.) {
        ink=vec3(.8);
        return Pose(vec3(0.,3.,0.),vec3(0.),vec3(0.));
    }
    vec2 uv=vec2(mod(pixel,16.),floor(pixel/16.));
    vec2 image=vec2(16.*mod(sprite,108.),VM_ITEM_ICON_Y+16.*floor(sprite/108.));
    vec4 sampleColor=surfaceTexel(image+uv+.5,0.);
    ink=sampleColor.rgb;
    if (variant>=2048.) ink=mix(ink,entityHue(m.clock*.6+g.seed.z),.28);
    vec3 angles=vec3(0.,m.clock,0.);
    vec2 sub=vec2((mod(part,3.)+.5)/3.,(floor(part/3.)+.5)/2.);
    // A ground sprite spans half a block (eight model units), centered over the item box.
    vec3 point=orientation(angles)*vec3(uv.x+sub.x-8.,16.-uv.y-sub.y,0.)*.5;
    point.y+=2.+1.6*(1.+sin(m.clock*2.));
    vec3 extent=(part<6. && sampleColor.a>.05)?vec3(.5/6.,.125,.25):vec3(0.);
    return Pose(point*size,extent*size,angles);
}

float entityRigLook(float tile, Motion m) {
    float slot=entitySlot(tile), variant=entityVariant(tile);
    float lookVariant=slot==E_ENDERMAN ? mod(m.landingSlide.y,8.) : variant;
    if (tile>=VM_BABY_TILE && slot==E_NAUTILUS) lookVariant=1.;
    return entityLook(slot,lookVariant,entityPoseCode(m));
}

Pose surfacePose(vec2 texel, out float mask) {
    vec3 packedSize=surfaceBytes(texel,2.);
    mask=mod(packedSize.z,4.);
    vec3 point=(256.*surfaceBytes(texel,0.)+surfaceBytes(texel,1.)-32768.)/64.;
    vec2 fraction=mod(floor(packedSize.zz/vec2(4.,32.)),8.)/8.;
    vec2 extent=exp2((packedSize.xy+fraction-128.)/24.);
    vec3 halfSize=vec3(extent+.004,clamp(min(extent.x,extent.y)*.14,.012,.09));
    vec3 angles=(surfaceBytes(texel,3.)-128.)*(3.14159265/128.);
    return Pose(point,halfSize,angles);
}

// Both representations attach a bind-space shape to one existing palette and joint entry.
Pose poseRiggedEntity(float tile, float size, Grain g, Motion m, vec2 texel, Pose rest,
                      float mask, out vec3 ink) {
    float slot=entitySlot(tile), variant=entityVariant(tile), pose=entityPoseCode(m);
    bool baby=tile>=VM_BABY_TILE;
    vec3 point=rest.center, halfSize=rest.halfSize, angles=rest.angles;
    vec3 jointId=surfaceBytes(texel,4.);
    ink=surfaceBytes(vec2(texel.x,entityInkRow(slot,variant,texel.y)),0.)/255.;
    if (baby && mask>.5 && (slot==E_GOAT || slot==E_MOOSHROOM))
        return Pose(point*size,vec3(0.),angles);
    vec3 bodyTurn=vec3(0.), offset=vec3(0.);
    float age=max(0.,m.impact);
    bool onWall=pose==E_POSE_WALL || pose==E_POSE_SOUTH || pose==E_POSE_EAST || pose==E_POSE_WEST;
    bool attached=slot==E_SHULKER && (onWall || pose==E_POSE_CEILING);
    bool illusions=slot==E_ILLUSIONER && pose==E_POSE_SPLIT;
    // Firing must preserve the attached face, sheared coat or four decoys.
    bool shooting=(attached || illusions || pose==E_POSE_SHEARED) && mod(floor(m.landingSlide.x/256.),2.)>.5 &&
                  m.impact>=0. && age<.5;
    float clip=shooting?E_POSE_ATTACK:pose;
    float joint=jointId.x+256.*jointId.y;
    entityGear(slot,m,mask,point,halfSize,ink);
    if (slot==E_TURTLE && pose==E_POSE_SHELL && joint>.5) {
        // Only the head and flippers have joints. The rigid shell stays put.
        float tuck=smoothstep(0.,.24,age);
        if (jointId.z>.5) point.z+=5.1*tuck;
        else if (point.z>0.) point.z-=7.6*tuck;
        else point.x-=sign(point.x)*8.2*tuck;
    }
    if (slot==E_GUARDIAN || slot==E_ELDER_GUARDIAN || slot==E_ELDER_GUARDIAN_GHOST) {
        if (pose==E_POSE_SHELL && mask==1.) {
            vec3 center=vec3(0.,6.8,-8.);
            point=mix(point,center,.53*smoothstep(0.,.2,age));
        } else if (pose==E_POSE_CHARGE && mask>.5) {
            float pulse=smoothstep(0.,2.,age)*(.72+.28*sin(22.*age));
            ink=mix(ink,vec3(1.,.32,.09),mask==2.?.6+.4*pulse:.5*pulse);
        }
    }
    followSkeleton(joint,jointId.z,slot,clip,m,baby,size,point,halfSize,angles);
    entityGesture(slot,clip,age,mask,jointId.z>.5,point,angles);
    if (slot>=E_XP_ORB && slot<=E_LINGERING_POTION) {
        float center=billboardCenter(slot);
        if (center>=0.) {
            vec3 right=normalize(vec3(-WORLDVIEWPROJ[0].x,-WORLDVIEWPROJ[1].x,WORLDVIEWPROJ[2].x));
            vec3 up=normalize(vec3(-WORLDVIEWPROJ[0].y,-WORLDVIEWPROJ[1].y,WORLDVIEWPROJ[2].y));
            mat3 facing=mat3(right,up,normalize(cross(right,up)));
            vec3 pivot=vec3(0.,center,0.);
            point=pivot+facing*(point-pivot);
            angles=surfaceAngles(facing*orientation(angles));
        }
    }
    if (slot==E_SHEEP && mask>.5) {
        vec3 dye=entityDye(variant);
        if (mod(floor(m.landingSlide.x/128.),2.)>.5) dye=entityHue(m.clock*.22);
        if (variant>.5 || mod(floor(m.landingSlide.x/128.),2.)>.5) ink*=dye;
    }
    if (!baby && (slot==E_NAUTILUS || slot==E_ZOMBIE_NAUTILUS) && mask>.5 && mod(m.landingSlide.y,8.)>.5)
        ink=nautilusArmor(mod(m.landingSlide.y,8.),g)*(.55+.45*ink.r);
    if (slot==E_TROPICALFISH)
        ink=ink.r*entityDye(mod(variant,16.))+ink.g*entityDye(mod(floor(variant/16.),16.));
    if (slot==E_CREEPER && variant>.5 && mod(g.id,19.)<1.) ink=vec3(.38,.82,1.);
    if ((slot==E_CREEPER || slot==E_TNT || slot==E_TNT_MINECART) && pose==E_POSE_CHARGE) {
        float pulse=.5+.5*sin(age*(10.+3.*age));
        ink=mix(ink,vec3(1.),.72*pulse);
        if (slot!=E_TNT_MINECART) size*=1.+.09*pulse;
    }
    if (slot==E_IRON_GOLEM && mod(floor(m.landingSlide.x/32.),4.)>.5 && g.seed.x>.93) ink*=.4;
    if (slot==E_XP_ORB) ink*=vec3(.60+.27*sin(m.clock*3.),1.,.28);
    if (slot==E_ILLUSIONER) ink*=vec3(.60,.77,1.);
    if (slot==E_ELDER_GUARDIAN_GHOST) ink=mix(ink,vec3(.8,.92,.94),.38);
    if (slot==E_AREA_EFFECT_CLOUD || slot==E_SPLASH_POTION || slot==E_LINGERING_POTION)
        if (variant>.5) ink*=entityHue(variant*.079)*1.35;
    if (slot==E_FIREWORKS_ROCKET && variant>.5) ink=mix(ink,entityDye(mod(variant,16.)),.45);
    if (slot==E_SALMON) size*=variant<.5?1.:variant<1.5?.72:1.22;
    if (slot==E_SLIME || slot==E_MAGMA_CUBE) size*=variant<.5?1.:variant<1.5?.5:2.;
    bool fish=slot==E_COD || slot==E_SALMON || slot==E_TROPICALFISH;
    if (illusions) {
        // Four interleaved, complete 432-patch archers. The caster is hidden.
        float angle=(mod(g.id,4.)+.5)*TAU*.25;
        offset.xz=21.*vec2(cos(angle),sin(angle));
    }
    if (pose==E_POSE_SPLIT && (slot==E_SLIME || slot==E_MAGMA_CUBE)) {
        offset.x=mod(g.id,2.)*14.-7.;
        size*=.65;
    }
    if (slot==E_THROWN_TRIDENT && pose==E_POSE_FLY) {
        bodyTurn=vec3(-1.57,m.clock*20.,0.);
        offset.y=5.;
        ink=mix(ink,vec3(.27,.83,.95),.4);
    }
    float pivotY=0.;
    if (pose==E_POSE_CEILING && slot==E_BAT) offset.y-=.84*size;
    if (attached) {
        // Local up is the opening direction. The anchor already accounts for height.
        pivotY=8.;
        bodyTurn.x=pose==E_POSE_CEILING?TAU*.5:-TAU*.25;
    }
    // At zero actor yaw, the model's -Z faces world +Z.
    if (pose==E_POSE_WALL) bodyTurn.y+=TAU*.5;
    if (pose==E_POSE_EAST) bodyTurn.y-=TAU*.25;
    if (pose==E_POSE_WEST) bodyTurn.y+=TAU*.25;
    if (pose==E_POSE_SHELL && slot==E_SHIELD) {
        float brace=smoothstep(0.,.18,age);
        pivotY=8.6;
        bodyTurn.x=-.2*brace;
        offset.yz+=vec2(2.,-2.4)*brace;
    } else if (pose==E_POSE_SHELL && slot==E_PANDA) {
        pivotY=10.2;
        bodyTurn.z=TAU*smoothstep(0.,.84,age);
        offset.y+=2.9*abs(sin(2.*bodyTurn.z))*size;
    } else if (pose==E_POSE_FLY && (slot==E_NAUTILUS || slot==E_ZOMBIE_NAUTILUS)) {
        pivotY=7.2;
        bodyTurn.z=TAU*smoothstep(0.,.58,age);
    } else if (pose==E_POSE_FLY && (slot==E_PHANTOM || slot==E_ENDER_DRAGON)) {
        pivotY=slot==E_PHANTOM?4.2:22.4;
        bodyTurn.x=-.36*sin(3.14159*clamp(age/1.5,0.,1.));
    } else if (pose==E_POSE_FLY && (slot==E_CAMEL || slot==E_CAMEL_HUSK || slot==E_STRIDER)) {
        // The dash rises, clears the ground and settles onto the forefeet.
        float pitch=sin(TAU*clamp(age/.65,0.,1.));
        bodyTurn.x=.13*pitch;
        offset.y+=1.8*size*abs(pitch);
    } else if (pose==E_POSE_FLY && (fish || slot==E_DOLPHIN || slot==E_TADPOLE ||
                                     slot==E_GHASTLING || slot==E_ELDER_GUARDIAN_GHOST)) {
        float bank=sin(TAU*clamp(age/.65,0.,1.));
        bodyTurn.z=.3*bank;
        bodyTurn.y=.14*bank;
    } else if (pose==E_POSE_CHARGE && slot==E_SILVERFISH) {
        float burrow=smoothstep(0.,.6,age);
        bodyTurn.y=.18*sin(age*48.)*burrow;
        size*=1.-.42*burrow;
    } else if (pose==E_POSE_ATTACK && (slot==E_WOLF || slot==E_FOX || slot==E_OCELOT ||
                                      slot==E_PANDA || slot==E_KILLER_RABBIT)) {
        float leap=clamp(age/.8,0.,1.);
        bodyTurn.x=.36*sin(TAU*leap);
        offset.y+=1.75*size*abs(sin(TAU*leap));
    } else if (pose==E_POSE_ATTACK && slot==E_ENDER_DRAGON) {
        pivotY=22.4;
        bodyTurn.x=-.12*sin(3.14159*clamp(age/.5,0.,1.));
    } else if (pose==E_POSE_CHARGE && (slot==E_BLAZE || slot==E_WITHER)) {
        float recoil=sin(3.14159*clamp(age/.4,0.,1.));
        offset.z+=2.*recoil;
        ink=mix(ink,slot==E_BLAZE?vec3(1.,.7,.16):vec3(.48,.75,1.),.38*recoil);
    } else if (slot==E_STRIDER && pose==E_POSE_ALERT) {
        bodyTurn.z=.025*sin(m.clock*34.);
    }
    if (pose==E_POSE_PHASE && slot!=E_VEX && mod(g.id,5.)<3.) halfSize*=.24;
    if (pose==E_POSE_SHIELD) ink=mix(ink,vec3(.78,.84,.88),.28);
    if (pose==E_POSE_BURST && fish) bodyTurn.y+=.40*sin(m.impact*16.);
    if (pose==E_POSE_BURST && !fish && slot!=E_BAT) offset+=(g.seed-.5)*10.;
    if (slot==E_SLIME || slot==E_MAGMA_CUBE) {
        float jumpAge=max(0.,m.trail.x);
        float flight=floor(m.landingSlide.y/1048576.);
        float squish=flight==1. ? .19*sin(clamp(jumpAge/.46,0.,1.)*3.14159) :
                     -.14*max(0.,1.-jumpAge/.17);
        vec3 stretch=vec3(1./(1.+squish),1.+squish,1./(1.+squish));
        point*=stretch;
        mat3 face=orientation(angles);
        halfSize*=vec3(length(face[0]*stretch),length(face[1]*stretch),length(face[2]*stretch));
    }
    if (any(notEqual(bodyTurn,vec3(0.))))
        turnEntityPart(vec3(0.,pivotY,0.),bodyTurn,point,angles);
    return Pose(point*size+offset,halfSize*size,angles);
}

Pose morphEntity(float tile, float size, Grain g, Motion m, out vec3 ink) {
    if (entitySlot(tile)==E_ITEM) return droppedItem(entityVariant(tile),size,g,m,ink);
    vec2 texel=vec2(g.id+.5,6.*entityRigLook(tile,m)+.5);
    float mask;
    Pose rest=surfacePose(texel,mask);
    return poseRiggedEntity(tile,size,g,m,texel,rest,mask,ink);
}
