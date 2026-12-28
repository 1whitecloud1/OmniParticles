// Lens impulse shared by the level compositor and the virtual impact surface.
vec3 burstLight(inout vec2 st,vec4 burst,vec3 rim,float aspect){
  vec3 shock=vec3(0.);
  if(burst.w>0.){
    float t=burst.z,f=burst.w*(1.-t)*(1.-t);
    vec2 asp=vec2(aspect,1.);
    vec2 p=(st-burst.xy)*asp;
    float r=max(length(p),.00001);
    float phase=r-.07-1.49*(1.-pow(1.-t,1.6));
    float wave=exp(-phase*phase*230.);
    float ang=atan(p.y,p.x);
    float l=h11(floor(ang*99.));
    float radial=(r-.18-l*.14-t*.82);
    float cut=pow(max(0.,sin(ang*182.+l*13.)),9.)*smoothstep(.73,1.,l);
    float line=cut*exp(-radial*radial*25.);
    st-=p/r/asp*f*(phase*wave*.39+.008*line);
    float sparks=.66*exp(-abs(phase)*267.)+.2*wave+line*.94;
    shock=(rim+vec3(.03))*f*sparks;
  }
  return shock;
}
