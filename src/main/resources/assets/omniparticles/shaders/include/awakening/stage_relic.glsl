// Six independently moving sparks per slot, read from the recording.
#moj_import <omniparticles:awakening/stage_grain.glsl>
void wingGrains(vec3 aPos,vec3 aNormal,float j,float stride){
#ifdef VM_ARENA
  vec3 position=vector3(j,stride,96.);
#else
  vec3 position=vector3(j,stride,80.);
#endif
#ifdef VM_ARENA
  vec3 along=(fetch3(j+2.*stride)*255.-128.)/127.;
#else
  vec3 along=(fetch3(j+2.*stride)-.5)*4.;
#endif
  vec3 paint=energy3(j+3.*stride);
  vec3 ref=fetch3(j+4.*stride)*255.;
  vec3 light=fetch3(j+6.*stride)*255.;
#ifdef VM_ARENA
  vec4 detail=vec4(floor(ref.z+256.*light.z+.5),ref.x/5500.,mod(floor(ref.y+.5),4.),floor((ref.y+.5)/4.)/63.);
  vec3 shape=fetch3(j+5.*stride)*vec3(1.,255./1440.,detail.z<.5?10.2:255./700.);
#else
  vec3 shape=fetch3(j+5.*stride)*vec3(1.,1.59375,2.125);
  vec4 detail=vec4(light.z+65280.*fetch3(j+7.*stride).x,ref.x/1800.,ref.y,ref.z/255.);
#endif
  light.xy=vec2(light.x/49.,light.y-1.);
  float uClock=stageSeconds(vmPath,vmFrame);
#ifdef VM_ARENA
  float uSilhouette=fetch3(base+22.).z;
#else
  float uSilhouette=0.;
#endif
  vec3 col=abs(aNormal.y)>.5?vec3(1.,0.,0.):vec3(0.,1.,0.);
  vec2 uv=2.*vec2(dot(aPos,col),dot(aPos,cross(aNormal,col)));
  float face=dot(abs(aNormal),vec3(0.,2.,4.))+step(dot(aNormal,vec3(1.)),0.);
  vec3 at=position,dir=along,radiance;
  float len,wide;
  relicGrain(detail,shape,face,paint,light.x,light.y,uClock,origin,uSilhouette,at,dir,len,wide,radiance);
  vQuad=uv;
  gl_Position=project3(at+sparkCorner(dir,len,wide,uv));
  vRGB=radiance;
}
