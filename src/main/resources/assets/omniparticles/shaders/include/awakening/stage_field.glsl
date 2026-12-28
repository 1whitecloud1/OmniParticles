// The scene of the caster as linear light: ours is decoded, the game's own picture gets the dusk,
// the tint and the lamp of the strike. Needs Sampler1 (scene), Sampler2 (depth) and the constants
// of the composite, and voxel_morph_stage_tap.h. Call openField() once per pixel first.
#moj_import <omniparticles:awakening/stage_edge.glsl>
float fieldDepth;
vec3 fieldLamp,fieldTint,fieldBloom;

// Match the preview's warm dusk on the level without changing world time.
vec3 gameLight(vec3 base){
    float phase=min(1.,floor(Strike.x/65536.)*.01/1.43);
    base*=mix(vec3(1.12,.88,.74),vec3(1.26,.69,.49),phase);
    // The world steps back behind the light. Only the game's own picture carries this tint.
    if(Lighting.w>0.)base*=mod(floor(Lighting.w/vec3(1.,256.,65536.)),256.)/255.;
    return base;
}
// The source cubes carry a light in world space. For vanilla actors reconstruct
// the visible position and normal from the depth buffer in camera coordinates.
void openField(){
    fieldTint=gameLight(vec3(1.));
    // Sampler0 is the last level of the bloom, too soft to change along a short trail.
#ifdef VM_IDLE
    fieldBloom=idleGlow(uv)*(mod(Score.w,256.)/255.);
#else
    fieldBloom=readLight(lookAt(Sampler0,uv).rgb)*(mod(Score.w,256.)/255.);
#endif
    fieldDepth=linearDepth(texture(Sampler2,uv).r);
    fieldLamp=vec3(0.);
    vec3 pos=vec3((uv-.5)*Depth.zw,1.)*min(64.,fieldDepth);
    vec3 axis=cross(dFdy(pos),dFdx(pos));
    vec3 normal=axis*inversesqrt(max(dot(axis,axis),1.e-14));
    float route=Score.x,row=Score.y,power=floor(Strike.x/65536.)*.01;
    float radius=(row>=288.&&row<490.)?8.:5.31;
    vec3 code=mod(floor(Strike.w/vec3(1.,256.,65536.)),256.);
    vec3 delta=(code-vec3(128.,128.,16.))/vec3(16.,16.,8.)-pos;
    float away=length(delta);
    if(fieldDepth>42.||away>radius*1.8)return;
    vec3 color=route<1.5?vec3(1.,.084642,.015175):route<2.5?vec3(.03423,.425905,1.):vec3(.284452,.170138,1.);
    float diffuse=.2+.8*max(0.,dot((delta+vec3(0.,.005,0.))/max(away,.01),normal));
    // Avoid painting the horizontal floor or ceiling underneath a standing actor.
    fieldLamp=color*(exp(-away*3./radius)*power*diffuse*(1.-smoothstep(.68,.96,abs(normal.y))));
}
// Codes from 35 to 252 are edges between a surface of ours and the game's picture. Only the recorded
// stage, which sends no tint, also has a sky of its own there: 160..191.
vec3 sceneLight(vec4 raw,vec2 at){
    float code=raw.a*255.;
    // The private single-sample scene resets world alpha to 255. Codes 160..191
    // always carry the low bits of the recorded sky, including neutral-tint idle rows.
    if(code>159.5&&code<191.5)return stageLinear(raw);
    if(code>35.&&code<252.){
        vec4 a,b;
        edgeSides(at,1./sizeOf(Sampler1),raw,a,b);
        float low=a.a*255.<35.?a.a:32./255.,top=b.a*255.;
        if(Lighting.w>0.||(top>252.&&(a.a*255.<159.5||code<159.5||code>191.5))){
            // Both encodings add up linearly within a pixel: take the game's share s off again.
            float s=(raw.a-low)/(1.-low),part=(raw.a-low)/max(.01,b.a-low);
            vec3 own=b.a-raw.a>.04?(raw.rgb-part*b.rgb)/(1.-part):a.a*255.<35.?a.rgb:(raw.rgb-.6*s)/(1.-s);
            own=clamp(own,0.,.985);
            vec3 game=clamp((raw.rgb-(1.-s)*own)/max(s,.04),0.,1.);
            return mix(stageLinear(vec4(own,low)),pow(game,vec3(2.2))*fieldTint,s);
        }
    }
    // Keep the player's skin and shaded relays at authored exposure.
    vec3 base=stageLinear(raw);
    if(raw.a<.998||fieldDepth<.2)return base;
    base*=fieldTint;
    return base+fieldLamp*(.38+base*.6);
}
// Scene and bloom together.
vec3 litScene(vec2 at){return sceneLight(lookAt(Sampler1,at),at)+fieldBloom;}
// The same for a place that is averaged or compared with others: without looking for the two sides
// of an edge, which would cost four more looks each time.
vec3 litGlance(vec2 at){
    vec4 raw=lookAt(Sampler1,at);
    if(raw.a<.98)return stageGlow(raw)+fieldBloom;
    vec3 base=roughLight(raw.rgb)*fieldTint;
    return base+fieldLamp*(.38+base*.6)+fieldBloom;
}
