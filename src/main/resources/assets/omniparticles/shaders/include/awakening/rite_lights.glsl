// Soft sprites of light the routes share in the main world. Shapes are those of
// voxel_morph_rite_sprite.h: 0 round, 3 star, 5 tube, 7 ring on the ground.
// Soft lights sit underneath the hard glints. No HDR/post chain is installed.
float wideShare(){return .72;}
// The same place seen from the eye, further away: a soft light there never cuts through a body.
vec3 behind(vec3 p,float by){return p+normalize(p-eye)*by;}
// How far a tube of light keeps from the camera.
float clearOf(vec3 a,vec3 b,float far){return smoothstep(.8,far,min(length(a-eye),length(b-eye)));}
void glow(vec3 p,float size,vec3 color,float power,float shape,float angle,vec2 dg){
    float a=spritePoint(p,size,dg,angle,0.)*power*(shape<.5&&size>.5?wideShare():1.);
    if(a<.004){gl_Position=vec4(3.,3.,2.,1.);return;}
    vQuad=vec4(dg,shape,0.);
    vRGB=vec4(color*a,0.);
}
void glow(vec3 p,float size,vec3 color,float power,float shape,vec2 dg){glow(p,size,color,power,shape,0.,dg);}
// A tube of light, even along its length.
void tube(vec3 a,vec3 b,float w,vec3 color,float power,float shape,vec2 dg){
    if(power<.004)return;
    spriteLine(a,b,w,dg);
    vQuad=vec4(dg,shape,0.);
    vRGB=vec4(color*power,0.);
}
// Light spilt on the ground.
void pool(vec3 p,float r,vec3 color,float power,float shape,vec2 dg){
    if(power<.004)return;
    groundQuad(p,vec2(r),0.,dg);
    vQuad=vec4(dg,shape,0.);
    vRGB=vec4(color*power,0.);
}
