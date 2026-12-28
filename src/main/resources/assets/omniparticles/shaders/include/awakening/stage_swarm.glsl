// swarm.vert and firmament.vert. Expand each GL point into a face of the shared mesh.
#define uFrame vmFrame
#define uPath (vmPath+6.)
vec3 uLookFrom;
#define uEclipse vec4(normalize(vec3(.50,.303,1.)),eclipseRadius())
float uHeight,fadeStars,streak;
#if defined(VM_STARS) && !defined(VM_ARENA)
vec2 starScale;
#endif
vec2 uReturn;

// Expand the GL point in screen pixels. The basis follows the radial
// shutter, not the tangent of the grain inside the original square sprite.
vec4 pointFootprint(vec4 clip,vec2 dg,float px){
#ifndef VM_ARENA
  // Compensate area in screen pixels, never speed, lifetime or blur length.
  if(vmMeta.z<0.){
#ifdef VM_STARS
    if(vmPath==2.){
        // Screen size and *all* colour channels matter here. Retain
        // gold sparks and avoid a hard cutoff as the camera approaches.
        float peak=max(vRGB.r,max(vRGB.g,vRGB.b));
        float visible=max(smoothstep(.008,.012,peak),smoothstep(1.45,1.7,px));
        if(visible<=0.)return vec4(3.,3.,2.,1.);
        vRGB*=visible;
        starScale*=mix(vec2(1.07,.99),vec2(.87,1.16),smoothstep(1.1,5.,px));
    }
    px*=starScale.x;
    vRGB*=starScale.y;
#else
    px*=1.34;
    vRGB*=1.12;
#endif
  }
  // Outward trails cannot enter through the two black bars. Include the
  // original point radius and a guard pixel at the edge of the aperture.
  if(uReturn.x<0.&&abs(clip.y)>clip.w*(.8804+(px+1.)/uHeight))return vec4(3.,3.,2.,1.);
#endif
  vec2 size=vec2(inverseRatio,1.);
  vec2 shift=clip.xy*vec2(1.,-1.)/size*(uHeight/clip.w);
  vmTrail=shift*(2.*streak/(max(.001,1.-2.*streak)*px));
  float slide=length(vmTrail);
  vec2 p=dg*vec2(1.,-1.);
  if(slide>.005){
    vec2 dir=vmTrail/slide;
    float radius=abs(dir.x)+abs(dir.y);
    vec2 ext=vec2(radius);
    vec2 hull=vec2(1.)+.5*abs(vmTrail);
#ifdef VM_STARS
    if(vmSpot.w>=1.){
      // Intersect the footprint with the rotated support of a resolved
      // grain. Leave a guard for the mediump interpolator.
      vec2 major=abs(vmSpot.xy);
      vec2 crossAxis=vec2(-dir.y,dir.x);
      vec2 alignment=abs(vec2(dot(vmSpot.xy,dir),dot(vmSpot.xy,crossAxis)));
      ext=min(ext,1.023*(alignment+alignment.yx/vmSpot.z)+.003);
      hull=min(hull,1.023*(major+major.yx/vmSpot.z)+.003+.5*abs(vmTrail));
    }
#endif
    ext.x+=.5*slide;
    // A nearly stationary square often has a smaller axis-aligned box.
    p=.5*vmTrail+(hull.x*hull.y<ext.x*ext.y?p*hull:
       dir*(p.x*ext.x)+vec2(-dir.y,dir.x)*(p.y*ext.y));
  }
  vQuad=p;
  clip.xy+=p*vec2(1.,-1.)*size*(px*clip.w/uHeight);
  return clip;
}
#if __VERSION__ < 150
vec4 stable(float i){return fract(sin(i*vec4(.177,.119,.971,.311))*3191.013);}
#endif
#ifdef VM_SWARM
#if __VERSION__ >= 150
vec4 randoms(uint i){
  uvec4 v=uvec4(i)^uvec4(32713,16993,2609,75473);
  v*=2246822519u;v^=v>>13u;v*=3266489917u;v^=v>>16u;
  return vec4(v>>8u)/16777216.;
}

#endif
float gauss(float x){return exp(-x*x);}
void nearMotes(float slot,vec2 dg){
  float idx=slot;
  vec3 uRoot=unpack3(base+14.,64.),uWristA=unpack3(base+16.,64.),uWristB=unpack3(base+18.,64.);
#if __VERSION__ >= 150
  uint id=uint(idx);
  vec4 a=randoms(id+27u),b=randoms(id+7311u),c=randoms(id+764129u);
#else
  vec4 a=stable(idx+27.),b=stable(idx+7311.),c=stable(idx+764129.);
#endif
  float side=a.w>.5?1.:-1.;
  vec3 hand=side<0.?uWristB:uWristA;
  float f=uFrame,t=f/60.;
  float seed=6.283185*c.x;
  float spark=pow(.5+.5*cos(t*(3.1+a.y*6.)+seed),11.);
  float fleck=pow(b.x,8.);
  float radiance=.0,size=.0;
  vec3 p,tint;
  vTerms.y=step(.971,b.x);
  if(uPath<7.5){
    // 两股结构相反的粒群，从松散悬浮到剪切层，再沿双掌的受力方向收拢。
    float pull=smoothstep(20.,36.,f)*(1.-smoothstep(52.,71.,f));
    float gather=smoothstep(52.,74.,f);
    float surge=smoothstep(77.,98.,f);
    float flow=fract(a.x-.041*t-.06*pull-.24*gather+.13*surge);
    float lane=(floor(14.*a.y)+.20*b.y)/14.;
    float fan=lane*2.-1.;
    float j=c.z-.5;
    float z=flow*(21.-12.2*gather+3.*pull+14.*surge);
    float curve=z*.51-.95*t+side*1.7+fan*.85;
    float split=1.04+.42*pull-.64*gather+.4*surge;
    float x=(.375+lane*.38+sin(.32*z+side*.84-t*1.3)*.19)*z*split;
    float y=.84+(.18+.24*sin(2.7*lane+side*.94)+.14*fan)*z;
    float spread=sin(lane*11.+.66*t)*.34+.27*sin(curve+z*.26+fan);
    x+=sin(curve+spread)*(.44+.075*z)+.28*fan;
    y+=cos(curve+spread)*(.81+.145*z)+.44*sin(z*.89+lane*4.);
    float haze=(.006+1.26*pow(c.w,5.))*(.57+flow);
    float fracture=(.037+.47*pow(a.z,4.))*split;
    vec3 field=vec3(x*side,y,z)+vec3(j,b.w-.5,b.z-.5)*haze;
    field.xy+=vec2(cos(seed),sin(seed))*fracture;
    float connect=smoothstep(.009,.251+gather*.21,flow);
    p=mix(hand,field,connect);
    float inward=gauss((flow-.85+gather*.83)*12.);
    float wake=gauss((flow-.12-pull*.36)*17.);
    float core=1.-smoothstep(.02,.18,haze);
    tint=mix(vec3(.93,.029,.007),vec3(1.,.37,.081),core*.59+b.y*.22);
    tint=mix(tint,vec3(1.,.87,.66),pow(c.y,7.));
    radiance=(.19+.52*core+2.14*fleck+.69*spark)*(1.+2.37*inward+1.52*wake);
    float sheet=pow(.5+.5*sin(lane*45.+flow*2.+side+1.85*t),2.);
    radiance*=(.21+.56*sheet)*(.71+.29*pull);
    size=(.010+.018*a.z+.045*fleck)*(.81+.48*flow);
    radiance*=smoothstep(.016,.17,flow)*(1.-smoothstep(.79,1.,flow))*(1.-.74*gather+.59*surge);
    // 远处的碎屑以不同速度沉降，勾勒主流外围的空隙。
    if(c.y<.16){
      p=vec3(side*(1.52+17.4*c.x),.24+10.6*b.z+sin(seed+2.1*t)*.48,1.+19.*a.y);
      p=mix(p,hand,(.19+.63*b.y)*gather*(1.-surge));
      radiance=.064+.46*fleck+.44*spark;
      size*=1.34;
    }
  }else if(uPath<8.5){
    // 微粒河从身后追上，遇到躯干后分成两支，急刹时顺手腕切线卷回。
    float run=smoothstep(16.,28.,f)*(1.-smoothstep(40.,55.,f));
    float brake=smoothstep(45.,61.,f);
    float lane=(floor(a.y*15.)+.16*b.z)/15.;
    float fan=lane*2.-1.;
    float flow=fract(a.x+t*.097+.078*run+.086*brake);
    float ribbon=step(.57,c.z);
    float z=flow*36.-12.+uRoot.z*.43;
    float dz=z-uRoot.z;
    float turn=.27*z+side*.87+.59*t+lane*1.24;
    float branch=sin(turn*1.73+fan*.16+.37*brake);
    float x=side*(3.4+2.2*ribbon+fan*.51+1.18*sin(turn*1.05)+1.8*brake*branch);
    float y=1.41+.63*ribbon+.53*fan+1.81*branch+cos(turn*.74)*.41;
    y+=.93*(1.-ribbon)*sin(2.2*turn-.38*t)+.26*fan*cos(turn*2.);
    float turbulence=pow(b.w,4.);
    float width=.009+.071*b.y+.92*turbulence;
    p=vec3(x,y,z)+vec3(b.z-.5,b.y-.5,c.w-.5)*width;
    if(c.z<.35){
      float u=fract(flow+.08*t);
      float k=side*(.72+fan*.17+.46*cos(u*6.4+side-2.*t));
      float dist=u*(17.+run*8.);
      vec3 fromHand=hand+vec3(k*dist*.45, (.12+.11*lane+.12*sin(turn))*dist+.15*sin(11.*u),dist);
      fromHand.y+=sin(u*7.+side*2.-1.2*t)*u*1.5;
      fromHand.xy+=vec2(cos(seed),sin(seed))*width*(.22+1.34*u);
      p=fromHand;
      flow=u;
    }
    float flicker=gauss(sin(2.43*turn-3.1*t+fan*.65)*5.);
    tint=mix(vec3(.035,.21,.91),vec3(.31,.88,1.),lane);
    tint=mix(tint,vec3(.94,1.,1.),pow(c.y,5.));
    radiance=(.22+.37*lane+spark*.87+1.21*flicker+fleck*2.03)*(1.-turbulence*.61);
    radiance*=smoothstep(.024,.19,flow)*(1.-smoothstep(.91,1.,flow));
    radiance*=(.26+.38*pow(.5+.5*cos(32.*lane+turn-t*3.),2.))*(.71+.51*run);
    size=.011+.021*a.z+.038*fleck;
    if(c.z>.92){
      p=vec3((c.w-.5)*42.,.06+10.34*b.z+.47*sin(turn),z);
      radiance*=.53;size*=1.74;
    }
  }else{
    // 玻璃幕墙的碎粒沿窗列悬落，跟随掌压折到同一个断面。
    float weight=smoothstep(22.,46.,f);
    float collapse=1.-.996*smoothstep(76.,84.,f);
    float x=floor((a.x-.5)*32.)*.91;
    float z=floor(b.y*20.)*.98+1.7;
    float u=fract(a.y+t*(.11+c.w*.11));
    float y=(.18+6.5*u)*collapse;
    p=vec3(x+(.31+b.w*.8)*(c.z-.5),1.15+(1.47*weight+side*y)*collapse,z+.6*(b.z-.5));
    tint=mix(vec3(.32,.12,.83),vec3(.83,.68,1.),c.y);
    radiance=(.29+spark*.29+fleck*1.42)*sin(3.14159*u)*collapse;
    size=.013+.034*a.z+.032*fleck;
  }
  if(uPath<7.5){
    // 最近的掌上碎粒穿过暗心，较远的暖流被日冕背光吞没。
    vec3 sight=p-uLookFrom;
    float x=length(normalize(sight)-uEclipse.xyz)/uEclipse.w;
    float shade=(1.-smoothstep(.77,1.2,x))*smoothstep(2.3,5.,length(sight));
    radiance*=1.-.997*shade;
  }
  if(uReturn.x>=0.){
    p.xz=-p.xz-vec2(0.,uReturn.y);
    radiance*=1.-smoothstep(0.,.25,uReturn.x);
  }
  vec4 clip=project3(p);
  if(clip.w<=1.||radiance<=0.||(uPath<8.5&&p.y<=.02)){
    gl_Position=vec4(0.,0.,2.,1.);return;
  }
  float depth=clip.w;
  float px=size*uHeight/depth;
  float visibility=smoothstep(1.,3.12,depth);
  if(uPath<8.5)visibility*=smoothstep(.02,.24,p.y);
  float coverage=min(1.,px*px)*(uPath>8.5?1.:uPath<7.5?.21:.35);
  vTerms.x=clamp(px*.24,0.,1.);
  vRGB=visibility*tint*radiance*coverage;

  if(any(greaterThan(abs(clip.xy),vec2(clip.w*(1.+12./uHeight)))))return;
  if(max(max(vRGB.r,vRGB.g),vRGB.b)<.00008)return;
  vmSpot=vec4(0.);
  gl_Position=pointFootprint(clip,dg,clamp(px,1.,10.));
}
#else
#if __VERSION__ >= 150
vec4 seeds(uint i){
  uvec4 v=uvec4(i)^uvec4(12289,64121,12907,1009);
  v*=2246822519u;v^=v>>13u;v*=3266489917u;v^=v>>16u;
  return vec4(v>>8u)/16777216.;
}

#endif
const float tau=6.28318530718;
float bell(float u){return exp(-u*u);}
vec3 yawRay(float a,float b){return vec3(-sin(a)*cos(b),sin(b),cos(a)*cos(b));}
// 日冕的明边由独立光粒累积。稀薄外层沿弧线回落，近心层保持缺口。
void eclipse(float id,vec4 a,vec4 b,vec4 c,float f,out vec3 d,out vec3 tangent,
             out vec3 tint,out float size,out float elong){
  float t=f/60.,k=0.;
  float grip=smoothstep(53.,74.,f)*(1.-smoothstep(78.,99.,f));
  float fling=smoothstep(20.,38.,f)*(1.-smoothstep(48.,66.,f));
  float drift=.085*t+.17*fling-.09*grip;
  float angle=a.x*tau+drift;
  float r,heat;
  float band=floor(a.y*37.);
  float sparkle=pow(c.x,11.);
  float thin=pow(b.z,3.);
  float tide=sin(5.*angle+.6*t)*.62+.38*sin(angle*11.-1.33*t);
  float knot=.48+.52*abs(tide);
  float gap=.45+.55*pow(.5+.5*sin(3.*angle-.92+t*.54),2.);
  size=.96+1.27*a.w+2.35*sparkle;
  elong=1.;
  float family=0.;
  if(a.z<.32){
    // 神环内缘与悬浮的明珠。
    float groove=sin(angle*7.+t+band*.24)*.018+.012*sin(angle*11.-t*2.);
    r=1.+groove*.36+(.1+.1*knot)*pow(b.y,3.7)+.025*(b.w-.44);
    r+=.009*sin(23.*angle+t+band*.08);
    k=(.13+.16*b.x+.92*sparkle)*gap*(.59+.41*tide*tide);
    heat=.25+.64*pow(b.x,3.)+.21*sparkle;
  }else if(a.z<.68){
    // 爪的余火沿磁拱抛出、折返。每道弧线有自己的弯曲和速度。
    float group=floor(a.y*34.);
    float lever=fract(group*.618034);
    float root=group*2.39996+drift;
    float life=fract(a.x+t*(.084+.17*lever));
    float loop=life*3.14159265;
    float flare=.13+.58*lever*lever+.36*fling;
    float width=.013+.076*thin;
    angle=root+(.032+.18*b.x)*cos(loop)+.135*sin(loop)*sin(root*7.+t)+width*(c.z-.5);
    r=1.012+flare*(.58+.42*b.x)*sin(loop)+width*(c.y-.5);
    k=(.065+.11*b.x+.52*sparkle)*(.56+.8*knot)*(.26+.91*lever);
    k*=.41+.59*sin(loop);
    heat=.51*pow(b.y,4.)+.24*sparkle;
    family=1.;
  }else{
    // 斜向的羽状风带。避开均匀放射的直线。
    float strand=floor(a.x*173.);
    float curve=fract(strand*.381966);
    float l=fract(b.x+t*(.068+.093*curve));
    float lift=pow(l,1.86);
    float base=strand*2.4+drift;
    float arc=base+.037*sin(9.*base+t)+lift*(.16+.33*sin(base*3.1-t));
    angle=arc+(.043+.44*thin)*(b.w-.5);
    r=.985+lift*(.5+1.61*curve+.57*fling)+.046*(b.z-.25);
    heat=.02+.27*c.y+.65*sparkle;
    k=(.064+.18*b.z+1.14*sparkle)*(.17+.83*knot*knot)*pow(1.-l,1.32);
    elong=1.+1.91*pow(b.w,5.);family=2.;
  }
  float edge=bell((r-1.01)*27.);
  float arcLight=pow(.5+.5*cos(angle-.54-.66*fling+grip*2.),36.);
  k*=.37+arcLight*(.92+1.16*fling)+grip*.38;
  vec2 radial=vec2(cos(angle),sin(angle));
  vec2 ortho=vec2(-radial.y,radial.x);
  vec2 q=r*radial;
  vec3 base=mix(vec3(1.,.027,.003),vec3(1.,.31,.036),min(1.,heat*1.6));
  base=mix(base,vec3(1.,.89,.66),clamp(heat*heat+.19*edge+arcLight*.45,0.,1.));
  float glow=.85;
  if(family<1.5){
    Mite dotFx=Mite(vec3(q*36.,b.y*8.),size,0.,0.,base);
    vec2 start=dotFx.p.xy;
    if(family<.5){
      dotFx.motion=c.w<.49?1.:(c.w<.79?8.:4.);
      haloStir(dotFx,id,t,glow);
    }else{
      // 固定模式单独调用，避免 ANGLE 在 D3D11 上展开未使用的爪形分支。
      if(c.w<.66){dotFx.motion=2.;clawStir(dotFx,id,t,glow);}
      else if(c.w<.86){dotFx.motion=9.;clawStir(dotFx,id,t,glow);}
      else{dotFx.motion=4.;clawStir(dotFx,id,t,glow);}
    }
    q+=(dotFx.p.xy-start)/36.;
    base=dotFx.color;size=dotFx.size;
  }else{
    Spark plume=Spark(q*28.,0.,radial,elong*size,size,base,1.,.82);
    wingStir(plume,c.w<.47?4.:2.,id,t);
    q=mix(q,plume.q/28.,.74);
    glow=plume.glow;base=plume.color;size=plume.wide;
    elong=plume.len/max(.01,size);
  }
  vec3 axis=uEclipse.xyz;
  vec3 U=normalize(cross(axis,vec3(0.,1.,0.))),V=cross(U,axis);
  d=normalize(axis+uEclipse.w*(U*q.x+V*q.y));
  vec2 curve=family<1.5?ortho:normalize(radial+.29*ortho);
  tangent=curve.x*U+curve.y*V;
  base*=mix(vec3(1.,.47,.21),vec3(1.),.2+.78*sparkle+.17*arcLight);
  tint=base*k*(.34+glow)*smoothstep(.956,.991,length(q));
}
// 星河以天球经度展开。多条疏密不一的旋臂折过高空，各臂中的亮粒沿切线加速。
void spiral(float id,vec4 a,vec4 b,vec4 c,float f,out vec3 d,out vec3 tangent,
             out vec3 tint,out float size,out float elong){
  float t=f/60.;
  float run=smoothstep(15.,30.,f)*(1.-smoothstep(44.,56.,f));
  float stop=smoothstep(44.,61.,f)*(1.-smoothstep(65.,84.,f));
  float u=fract(a.x-.021*t-.029*run-.018*stop);
  float r=.019+2.26*pow(u,1.21);
  if(r>=2.22&&(a.z<.30||a.z>=.43)){
    d=vec3(0.,-1.,0.);tangent=vec3(0.);tint=vec3(0.);size=elong=0.;return;
  }
  float arm=floor(a.y*2.);
  float rib=fract(a.y*2.);
  float branch=(floor(9.*rib)+.19*b.z)/9.;
  float filaments=pow(c.x,4.);
  float pieces=pow(b.w,12.);
  float thin=.006+filaments*.23+.028*b.x;
  float phi=.25+arm*3.14159+4.14*log(1.+r*5.28)+.32*t+.28*run+.12*stop;
  phi+=.18*sin(r*7.3+arm+.56*t)+.041*cos(13.*r+3.14*arm-t*.57);
  float scatter=(c.y+c.w-1.);
  phi+=(.28+.19/(r+.69))*(branch-.5)+scatter*thin+.13*sin(branch*11.+r*1.93);
  float spin=phi;
  vec2 lane=vec2(cos(spin),sin(spin));
  float brightness=.31+.69*pow(.5+.5*sin(19.*r-2.6*t+branch*31.+b.z),2.);
  float energy=.0,fire=0.,mist=1.;
  vec2 q=r*lane+vec2(b.y-.5,c.w-.5)*thin;
  if(a.z<.30){
    // 旋臂之间的离散星团，保留一条有厚度的暗尘带。
    float angle=tau*b.y+t*.14;
    q=r*vec2(cos(angle),sin(angle));
    q.y*=.75;
    energy=.087+.11*pieces;
    mist=.57;
  }else if(a.z<.43){
    float rr=.008+.149*pow(a.x,1.24);
    q=rr*vec2(cos(tau*a.y+t*.24),sin(tau*a.y+t*.24));
    energy=.072+.12*pieces;
    fire=1.-smoothstep(.01,.25,rr);
    mist=.75;
  }else{
    energy=(.23+.65*brightness+2.7*pieces)*(.69+.31*run);
    energy*=.33+.67*pow(.5+.5*cos(branch*36.+r*7.+t),2.);
  }
  size=1.03+1.39*b.y+2.32*pieces;
  elong=1.+(1.2+1.97*run)*pow(c.z,3.);
  vec3 base=mix(vec3(.027,.085,.91),vec3(.082,.68,1.),.25+.71*branch);
  base=mix(base,vec3(.53,.38,1.),.52*smoothstep(.60,.91,c.y));
  base=mix(base,vec3(.81,.99,1.),clamp(.58*pieces+.73*fire+.24*b.z,0.,1.));
  if(b.z>.942)base=vec3(1.,.71,.37);
  vec2 axis=normalize(vec2(-q.y,q.x)+lane*.13);
  float glow=.89;
  if(c.w<.68){
    Spark feather=Spark(q*62.,0.,axis,size*elong,size,base,1.,.83);
    wingStir(feather,c.z<.41?2.:(c.z<.77?4.:1.),id,t);
    wingFlash(feather,5.,1.,(f-18.)*.5);
    q=feather.q/62.;
    glow=feather.glow;base=feather.color;
    size=feather.wide;elong=feather.len/max(size,.01);
  }else{
    Mite grain=Mite(vec3(55.*q,c.y*11.),size,0.,0.,base);
    if(c.w<.84){
      grain.motion=b.x<.62?1.:8.;
      haloStir(grain,id,t,glow);
    }else{
      if(b.y<.7){grain.motion=9.;clawStir(grain,id,t,glow);}
      else{grain.motion=2.;clawStir(grain,id,t,glow);}
    }
    q=grain.p.xy/55.;size=grain.size;base=grain.color;
  }
  float side=q.x;
  float altitude=.283+.14*side+.354*q.y+.037*sin(3.2*side-.16);
  altitude+=.081*(b.y-.5)*(.33+filaments)*(.31+r)+.015*run;
  float yaw=.582+side+.11*run;
  d=yawRay(yaw,altitude);
  tangent=yawRay(yaw+.01*axis.x,altitude+.00354*axis.y+.0014*axis.x)-d;
  float dust=abs(q.y+.14*sin(4.5*side+.21*t)-.12*side-.11);
  float shadow=1.-.82*exp(-dust*12.);
  float taper=(1.-smoothstep(1.45,2.22,r))*smoothstep(.0,.16,u);
  if(a.z>=.30&&a.z<.43)taper=.63;
  vec3 veil=mix(vec3(.47,.18,1.),vec3(.076,.88,1.),.5+.5*cos(branch*8.+r*5.1));
  base*=mix(veil,vec3(1.),clamp(.08+fire*.73+.62*pieces,0.,1.));
  tint=base*energy*mist*(.39+glow)*(.14+.86*shadow)*taper*(1.-.41*filaments)*.495;
}

void stars(float slot,vec2 dg){
  if(vmPath>2.5)return;
  float i=slot;
#if __VERSION__ >= 150
  uint n=uint(i);
  vec4 a=seeds(n+471u),b=seeds(n+73601u),c=seeds(n+173703u);
#else
  vec4 a=stable(i+471.),b=stable(i+73601.),c=stable(i+173703.);
#endif
  float size,elong;
  vec3 d,tint,axis;
  if(uPath<7.5)eclipse(i,a,b,c,uFrame,d,axis,tint,size,elong);
  else spiral(i,a,b,c,uFrame,d,axis,tint,size,elong);

  float energy=smoothstep(.002,.063,d.y)*fadeStars;
if(uReturn.x>=0.){d.xz=-d.xz;axis.xz=-axis.xz;}
  if(energy<=0.)return;
  vec4 clip=project3(origin+d);
  if(clip.w<=0.||any(greaterThan(abs(clip.xy),vec2(clip.w*(1.+32./uHeight)))))return;
  vec4 tip=project3(origin+axis);
  vec2 slope=tip.xy*clip.w-clip.xy*tip.w;
  slope.y*=-.5625;
  vec2 tan2=slope*inversesqrt(max(1.e-16,dot(slope,slope)));
  float dia=size*(uHeight/1080.)/(.42+.58*max(.44,clip.w));
  float px=clamp(dia*elong,1.,15.);
  float width=clamp(dia,1.,px);
  vmSpot=vec4(tan2,px/width,smoothstep(1.01,2.95,px));
  vTerms.y=step(.91,c.w);
  vRGB=tint*energy*min(1.,dia/width)*min(1.,dia*elong/px);
  if(max(max(vRGB.r,vRGB.g),vRGB.b)<.00004)return;
  gl_Position=pointFootprint(vec4(clip.xy,clip.w*.99985,clip.w),dg,px);
}
#endif
