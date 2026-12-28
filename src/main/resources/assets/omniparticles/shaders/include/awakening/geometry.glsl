// One of the three faces of a box that can face the camera. 10,368 quads hold 3,456 boxes.
void boxFace(vec3 c,vec4 q,vec3 h,float k,vec2 dg,out vec3 pos,out vec3 nor,out vec3 local){
    vec3 e=qrot(qinv(q),eye-c);
    vec3 s=vec3(e.x<0.?-1.:1.,e.y<0.?-1.:1.,e.z<0.?-1.:1.),n;
    if(k<.5){n=vec3(s.x,0.,0.);local=vec3(s.x,dg.x,dg.y);}
    else if(k<1.5){n=vec3(0.,s.y,0.);local=vec3(dg.x,s.y,dg.y);}
    else{n=vec3(0.,0.,s.z);local=vec3(dg.x,dg.y,s.z);}
    pos=c+qrot(q,local*h);
    nor=qrot(q,n);
}
// A camera-facing sprite. Out-of-focus grains spread and lose brightness by the same factor.
float spritePoint(vec3 p,float size,vec2 dg,float angle,float aperture){
    float z=dot(fromEye(p),axisZ);
    if(z<.06||size<=0.)return 0.;
    float blur=aperture*abs(z-focusAt)/focusAt;
    float r=max(size,z*.0011/focal*1.9);
    float wide=r+blur;
    vec2 d=turn(dg,angle)*wide;
    gl_Position=clipOf(p+axisX*d.x+axisY*d.y);
    return min(1.,size/r)*(r*r)/(wide*wide);
}
// A sprite stretched between two points in space, with round ends.
void spriteLine(vec3 a,vec3 b,float w,vec2 dg){
    vec3 da=fromEye(a),db=fromEye(b);
    float za=dot(da,axisZ),zb=dot(db,axisZ);
    if(max(za,zb)<.05)return;
    if(za<.05){a=mix(a,b,(.05-za)/(zb-za));}
    if(zb<.05){b=mix(b,a,(.05-zb)/(za-zb));}
    vec4 ca=clipOf(a),cb=clipOf(b);
    vec2 aspect=vec2(1./inverseRatio,1.);
    vec2 t=(cb.xy/cb.w-ca.xy/ca.w)*aspect;
    float len=length(t);
    t=len>.00001?t/len:vec2(1.,0.);
    vec4 c=dg.x>0.?cb:ca;
    float r=max(w*focal,c.w*.0016);
    c.xy+=(t*dg.x+vec2(-t.y,t.x)*dg.y)*r/aspect;
    gl_Position=c;
}
