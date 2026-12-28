// Hand-off cube.vert. Read each face of the actual player's 64-unit chart.
uniform sampler2D Sampler1;
vec2 skinUV(float part, float face, vec3 rest) {
    // Custom geometries have independent UV charts. Each grain keeps one
    // swatch of the worn skin through motion, detachment and reassembly.
    // The six body parts of a standard 64x64 Bedrock skin.
    vec2 origin; vec3 extent, low;
    if(part==0.) {origin=vec2(0.); extent=vec3(8.); low=vec3(-4.,24.,-4.);}
    else if(part==1.) {origin=vec2(16.); extent=vec3(8.,12.,4.); low=vec3(-4.,12.,-2.);}
    else if(part<4.) {origin=part==2.?vec2(32.,48.):vec2(40.,16.);extent=vec3(4.,12.,4.);low=vec3(part==2.?4.:-8.,12.,-2.);}
    else {origin=part==4.?vec2(16.,48.):vec2(0.,16.);extent=vec3(4.,12.,4.);low=vec3(part==4.?0.:-4.,0.,-2.);}
    vec3 u=clamp((rest-low)/extent,vec3(.001),vec3(.999));
    vec2 off, dim, local;
    if(face<2.) {off=vec2(extent.z+(face==0.?extent.x:0.),0.);dim=extent.xz;local=u.xz;}
    else if(face<4.) {off=vec2(extent.z+(face==3.?extent.x+extent.z:0.),extent.z);dim=extent.xy;local=vec2(face==2.?1.-u.x:u.x,1.-u.y);}
    else {off=vec2(face==4.?extent.z+extent.x:0.,extent.z);dim=extent.zy;local=vec2(face==4.?u.z:1.-u.z,1.-u.y);}
    return (origin+off+floor(local*dim)+.5)/64.;
}
// The vertex programs already select a base texel at the centre of a skin cell.
// Work in the 64-unit chart so higher resolution skins use the same islands.
vec4 playerLayers(vec2 uv) {
    vec2 p = uv * 64.;
    bool left = p.y >= 48.;
    // Hat is beside the head. Jacket, right sleeve and right trouser are below.
    // At the bottom of the chart the left trouser and sleeve face opposite ways.
    vec2 offset = p.y < 16. ? vec2(32.,0.) : vec2(0.,16.);
    if (left) offset = vec2(p.x < 32. ? -16. : 16., 0.);

    // Alex has a 3-pixel front and back, but 4-pixel sides. Test the unused
    // right-arm base column, independent of which sleeves the player painted.
    float arm = left ? 32. : 40.;
    float x = p.x - arm;
    if (x >= 4. && textureLod(Sampler1,vec2(55.5,20.5)/64.,0.).a < .01) {
        bool cap = p.y < (left ? 52. : 20.);
        float slim = cap || x < 8. ? 4.+(x-4.)*.75 : (x < 12. ? x-1. : 11.+(x-12.)*.75);
        uv.x = (arm + floor(slim) + .5)/64.;
    }
    vec4 base = textureLod(Sampler1,uv,0.);
    vec4 outer = textureLod(Sampler1,uv + offset/64.,0.);
    float alpha = outer.a + base.a*(1.-outer.a);
    return vec4(mix(base.rgb,outer.rgb,outer.a/max(alpha,.00001)),alpha);
}
vec3 playerColor(float part, vec3 rest, vec3 faceNormal, vec3 base){
  int uSkinMode=1;
#if __VERSION__ >= 150
  if(textureSize(Sampler1,0).x==2*textureSize(Sampler1,0).y) uSkinMode=2;
#endif
  // 老式半高贴图左右共用袖子与裤腿。右臂在预览的 -X，面朝 +Z。
  if(uSkinMode==2&&(part==2.||part==4.)){
    rest.x=-rest.x;
    faceNormal.x=-faceNormal.x;
    part+=1.;
  }
  float face;
  if(abs(faceNormal.y)>.5){
    face=faceNormal.y>0.?1.:0.;
  }else{
    float center=part<2.?0.:part==2.?6.:part==3.?-6.:part==4.?2.:-2.;
    rest.x=2.*center-rest.x;
    rest.z=-rest.z;
    face=abs(faceNormal.z)>.5?(faceNormal.z>0.?2.:3.):(faceNormal.x>0.?4.:5.);
  }
  vec2 uv=skinUV(part,face,rest);
  vec4 skin;
  if(uSkinMode==2){
    uv.y*=2.;
    skin=textureLod(Sampler1,uv,0.);
    if(part==0.){
      vec4 hat=textureLod(Sampler1,uv+vec2(.5,0.),0.);
      skin.rgb=mix(skin.rgb,hat.rgb,hat.a);
      skin.a+=hat.a*(1.-skin.a);
    }
  }else skin=playerLayers(uv);
  return mix(base,pow(skin.rgb,vec3(2.2)),skin.a);
}
