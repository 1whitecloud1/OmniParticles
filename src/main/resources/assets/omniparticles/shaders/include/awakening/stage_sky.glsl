// sky.frag. The live firmament is drawn by its own point batches.
// No second actor/world traversal for the mobile water surface.
uniform sampler2D Sampler1;
#ifndef VM_ARENA
uniform sampler2D Sampler2;
#endif
const int uGray=1,uBand=0;
#ifdef VM_ARENA
const float uMode=0.;
#else
const float uMode=1.;
#endif
const vec2 uCarry=vec2(0.);
#define uPat (vmMeta.x+6.)
#define uTime (vmMeta.y/30.)
#define uWaterOn int(vmData.w)
#define uAnchor vmData.xyz
#define WaveTime (uTime*.65)
#define uEclipse vec4(normalize(vec3(.5,.303,1.)),vmMeta.w)
float hash(vec2 p) {
    vec3 h = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    h += dot(h, h.yzx + 33.33);
    return fract((h.x + h.y) * h.z);
}

float skyNoise(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(cell), hash(cell + vec2(1.0, 0.0)), f.x),
               mix(hash(cell + vec2(0.0, 1.0)), hash(cell + vec2(1.0)), f.x), f.y);
}

float cloud(vec2 p) {
#ifdef VM_ARENA
    return 0.60 * skyNoise(p) + 0.28 * skyNoise(p * 2.1 + 7.3)
         + 0.12 * skyNoise(p * 4.3 - 4.2);
#else
    // Same three octaves, sampled over their complete reachable domain.
    // Projection, drift, silhouette and parallax still move each frame.
    return texture(Sampler2,(p+11.5)/32.).r;
#endif
}

float atmosphere(vec3 dir) {
    float longitude = atan(dir.z, dir.x) / 6.2831853 + 0.5;
    float latitude = asin(clamp(dir.y, 0.0, 1.0)) / 1.5707963;
    vec2 uv = vec2(1.0 - abs(2.0 * longitude - 1.0), 0.99 - 0.97 * latitude);
    vec3 map=texture(Sampler1, uv).rgb;
    float stars=uGray!=0?map.r:dot(map,vec3(.21,.72,.07));
    vec2 cloudUV = dir.xz / (0.65 + max(dir.y, 0.0)) * 5.0;
    float mist = cloud(cloudUV + WaveTime * vec2(0.018, -0.006));
    return 0.012 + 0.20 * stars + (0.033 + 0.045 * smoothstep(0.5, 0.95, dir.y)) * mist
         + (0.018 + 0.085 * mist) * exp(-7.0 * abs(dir.y));
}

float wave(vec2 p, vec2 k, float speed) {
    float phase = dot(k, p) + WaveTime * speed;
    return sin(phase) * (1.0 - smoothstep(0.45, 2.8, vmWidth(phase)*(uBand==1?.5:1.)));
}

float water(vec3 ray, vec2 point, out vec3 reflected, out float sky) {
    float warp = wave(point, vec2(0.37, 0.61), -0.55);
    vec2 p = point + vec2(0.42, 0.19) * warp;
    p.y += 0.18 * skyNoise(point * vec2(2.1, 1.4) - WaveTime * 0.28);
    float swell = wave(p, vec2(0.48, 2.7), 1.15);
    float chop = wave(p, vec2(1.33, -5.8), -1.8);
    float ripple = wave(p, vec2(-2.4, 13.2), 2.5);
    float capillary = wave(p, vec2(4.5, 24.6), -3.2);
    vec3 normal = normalize(vec3(0.055 * chop + 0.025 * ripple, 1.0,
                                 0.13 * swell + 0.10 * chop + 0.065 * ripple + 0.035 * capillary));
    reflected = reflect(ray, normal);
    sky=atmosphere(reflected);
    float base = 0.014 + 0.40 * sky + 0.012 * swell;
    float front = smoothstep(0.78, 0.98, ray.z);
    float lateral = ray.x * ray.x;
    float elevation = (ray.y + 0.16) / 0.063;
    float path = exp(-lateral * 24.0 - elevation * elevation);
    float tilt = (reflected.y - 0.19) / 0.17;
    float facet = exp(-tilt * tilt - reflected.x * reflected.x * 12.0);
    float grain = skyNoise(p * vec2(5.9, 7.5) + vec2(WaveTime * 0.55, -WaveTime * 1.4));
    float crest = smoothstep(0.16, 0.83, grain + swell * 0.13 + chop * 0.12);
    float sparks = path * (0.045 + facet * (0.18 + 1.15 * crest));
    float horizon = (0.11 + 0.10 * swell) * exp(ray.y * 145.0 - lateral * 6.0);
    return base + front * (sparks + horizon);
}


const float pi=3.14159265;
vec2 spin(vec2 p,float a){
  float c=cos(a),s=sin(a);
  return vec2(c*p.x-s*p.y,s*p.x+c*p.y);
}
float sq(float x){return x*x;}
float chart(vec2 uv){
  vec2 uv0=clamp(uv,.0,1.);
  vec3 map=texture(Sampler1,uv0).rgb;
  return uGray!=0?map.r:dot(map,vec3(.21,.72,.07));
}
vec3 stardust(vec2 angles,float k){
  vec2 p=angles*k;
  vec2 cell=floor(p);
  float w=max(.024,.5*vmWidth(p.x));
  float rnd=hash(cell*.83+17.);
  if(rnd<=.934)return vec3(0.);
  vec2 s=fract(p)-.13-.74*vec2(hash(cell-3.3),hash(cell+37.));
  float b=dot(s,s)/(w*w);
  float tw=.76+.24*sin(5.*WaveTime+rnd*932.);
  float g=exp(-b)+.056*exp(-b*.073);
  float light=pow(max(0.,(rnd-.934)/.066),3.)*tw;
  return mix(vec3(.56,.73,1.),vec3(1.,.76,.58),hash(cell+53.))*g*light*min(3.,.13/w);
}
// 对星图作球面投影。在大亮斑内有暗尘遮蔽和薄云，不用同心规则噪声画星云。
vec3 cloudsOf(vec3 d,float t,float height){
  vec3 axis=normalize(vec3(.22,.91,-.39));
  vec3 tangent=normalize(cross(axis,vec3(.8,-.3,.64)));
  vec3 side=cross(axis,tangent);
  float x=atan(dot(side,d),dot(tangent,d));
  float y=dot(d,axis);
  vec2 oval=vec2(sin(x+.37)*.39,y*.57);
  float layer=chart(.5+spin(oval,.37));
  float haze=cloud(oval*7.3+vec2(t*.023,7.2));
  vec2 u=vec2(d.x+d.z*.63,d.y+.17*d.x);
  float broad=chart(.5+spin(u,.28)*.39+vec2(t*.003,-.04));
  float fine=chart(.5+spin(u,.41)*.69+vec2(.07,t*.004));
  float gauze=cloud(vec2(.23*sin(x),y)*15.+1.1*haze+4.+vec2(-t*.031,0.));
  float stripe=y-height+.21*(haze-.5)+.094*(gauze-.5);
  float thick=exp(-3.7*abs(stripe));
  float glow=max(0.,(layer*.74+broad*.44+fine*.24)-.012);
  float grain=pow(glow*3.15,1.32);
  float seam=exp(-34.*abs(stripe+.037*sin(6.*x+t*.16)));
  float rift=.61+1.04*gauze-.64*seam*(1.-broad);
  return vec3(grain*(.32+.68*thick)*rift,thick*(.075+gauze*gauze)*haze,glow*seam);
}
// 天幕只为微粒让出暗部，日冕、旋臂和所有亮边由独立粒子绘制。

vec3 suspension(vec3 d,float t,bool warm,float relief){
  float a=atan(d.x,d.z);
  float shear=warm?.13*sin(a*2.6+t*.27):.15*sin(a*2.1-.53*t);
  vec3 ray=normalize(d+vec3(0.,shear,0.));
  vec3 fog=cloudsOf(ray,t,warm?-.032:.057);
  float elevation=abs(d.y);
  vec2 angles=vec2(a,asin(clamp(d.y,-1.,1.)));
  float distanceToSheet=abs(d.y-.092-.55*shear);
  float filament=exp(-distanceToSheet*21.);
  vec3 dust=uBand==1?vec3(0.):stardust(angles,61.)*.47+stardust(angles,176.)*.37;
  vec3 cold=warm?vec3(.013,.002,.007):vec3(.0007,.003,.018);
  vec3 shade=warm?vec3(.33,.022,.004):vec3(.023,.088,.33);
  vec3 light=warm?vec3(.95,.188,.044):vec3(.17,.58,1.);
  vec3 edge=warm?vec3(1.23,.51,.16):vec3(.35,.73,1.);
  float optic=warm?.7+.3*sin(a*3.+.4):.5+.4*cos(a*4.-.5);
  vec3 c=cold+shade*(fog.x*.66+fog.y*.61+relief*.87);
  c+=light*(.28*fog.x+.94*fog.z+.16*fog.y)*optic;
  c+=light*(.05+.27*relief)*filament;
  c+=edge*exp(-elevation*19.)*(.11+optic*.35+fog.x*.21);
  c+=dust*mix(edge,vec3(1.),.23);
  if(warm){
    float axial=dot(d,uEclipse.xyz);
    float radius=length(cross(d,uEclipse.xyz))/max(.0001,axial)/uEclipse.w;
    float hollow=1.-smoothstep(.954,1.065,radius);
    float fire=exp(-5.*abs(radius-1.))*smoothstep(.92,1.09,radius);
    c*=.53+.31*exp(-elevation*16.);
    c=mix(c,vec3(.001,.0003,.0032)+c*.007,hollow);
    c+=vec3(.84,.077,.008)*.078*fire;
#ifdef VM_ECLIPSE
    vec3 U=normalize(cross(uEclipse.xyz,vec3(0.,1.,0.)));
    vec3 V=cross(U,uEclipse.xyz);
    vec2 radial=vec2(dot(d,U),dot(d,V))/max(.0001,axial*uEclipse.w);
    float f=vmMeta.y;
    float grip=smoothstep(53.,74.,f)*(1.-smoothstep(78.,99.,f));
    float fling=smoothstep(20.,38.,f)*(1.-smoothstep(48.,66.,f));
    float a=.54+.66*fling-grip*2.;
    vec2 focus=radial-vec2(cos(a),sin(a))*1.024;
    float t=radius-1.039;
    c+=vec3(.73,.44,.25)*(.026*exp(-t*t*136.)+.33*exp(-dot(focus,focus)*32.));
#endif
  }else{
    c*=.56+.28*exp(-elevation*12.);
  }
  return c;
}

vec3 citadel(vec3 d,float t){
  float squeeze=1.-.88*smoothstep(2.48,2.82,t)+.65*smoothstep(3.06,3.98,t);
  float h=abs(d.y)/squeeze;
  vec3 sheet=vec3(d.x,abs(d.y),d.z);
  vec3 storm=cloudsOf(sheet,t,.04);
  vec3 c=vec3(.004,.002,.022)+vec3(.17,.036,.47)*storm.x+vec3(.094,.026,.24)*storm.y;
  float across=atan(d.x,d.z);
  vec2 angles=vec2(across,asin(clamp(d.y,-1.,1.)));
  if(uBand!=1)c+=stardust(angles,66.)*.69+stardust(angles,163.)*.37;
  float az=sin(across*2.+.51);
  float v=.46*az+1.31;
  float column=chart(vec2(.5+sin(across*.98)*.45,.51+h*.14))+.05;
  float flare=exp(-h*6.6)*(.42+2.6*column);
  float light=pow(skyNoise(vec2(az*19.+t*.048,5.12)),2.1);
  vec3 rays=vec3(.31,.24,.78)*(.57+1.25*light)*exp(-h*3.5);
  c+=vec3(.39,.13,.51)*exp(-h*3.1)*(.14+storm.x);
  c+=rays*(.31+column*1.17)+vec3(.49,.19,.37)*flare;
  c+=vec3(.73,.52,.94)*exp(-h*36.)*v;
  return c;
}
// 第一遍仅计算低频光照。缩小的是天光采样网格，星点、前景和水面细节保持像素精度。
vec3 skyDetail(vec3 d){
  vec2 angles=vec2(atan(d.x,d.z),asin(clamp(d.y,-1.,1.)));
  if(uPat>8.5)return stardust(angles,66.)*.69+stardust(angles,163.)*.37;
  bool warm=uPat<7.5;
  vec3 dust=stardust(angles,61.)*.47+stardust(angles,176.)*.37;
  vec3 edge=warm?vec3(1.23,.51,.16):vec3(.35,.73,1.);
  float gain=warm?.53+.31*exp(-abs(d.y)*16.):.56+.28*exp(-abs(d.y)*12.);
  if(warm){
    float r=length(cross(d,uEclipse.xyz))/max(.0001,dot(d,uEclipse.xyz))/uEclipse.w;
    gain*=mix(.007,1.,smoothstep(.954,1.065,r));
  }
  return dust*mix(edge,vec3(1.),.23)*gain;
}
vec3 sea(vec3 d,float t,bool hot){
  float height=max(uCam.y,.055);
  vec2 hit=uCam.xz+d.xz*(height/max(-d.y,.00003));
  vec2 offset=hit-uAnchor.xz;
  float r=length(offset);
  // 越接近地平线，几何光程越长。衰减细浪并钳制坐标，避免闪烁。
  float farWave=1.-smoothstep(26.,176.,length(hit));
  vec2 p=hit*(175./(175.+length(hit)));
  float wake=wave(p,vec2(.8,.27),-1.3);
  p+=wake*.071;
  float ripples=sin(12.*r-8.1*t)*exp(-1.1*r)*smoothstep(0.,.15,r);
  p+=offset*ripples*.098;
  vec3 reflected;
  float relief;
  float shine=water(d,p,reflected,relief);
  if(reflected.y<0.){
    reflected.y=-reflected.y;
    relief=atmosphere(reflected);
  }
  vec3 environment=suspension(reflected,t,hot,relief);
  if(uBand==1)return environment;
  float horizon=pow(1.-abs(d.y),6.);
  vec3 tint=hot?vec3(.97,.22,.059):vec3(.059,.33,.77);
  vec3 c=vec3(.002,.003,.009)+shine*tint*(hot?.72:.66);
  c+=environment*mix(.15,.45,horizon)*(.47+.53*farWave);
  c+=tint*exp(-abs(d.y)*34.)*.15;
  float shadow=.35*exp(-r*r*.85);
  vec2 disturb=(reflected.xy-vec2(d.x,-d.y))*vec2(.041,.087);

  c+=tint*(.11+.19*ripples)*exp(-.83*r)*(.74+1.27*shine);
  // 掠过天际线时，让远水逐渐消隐在天光里，避免一条锯齿硬边。
  float fog=exp(d.y*117.);
  vec3 line=hot?vec3(.23,.065,.01):vec3(.075,.19,.39);
  return c*(1.-shadow)+line*fog;
}
vec3 skyOf(vec3 d){
  float t=uCarry.x>0.?uCarry.y:uTime;
  if(uMode>.5&&uPat<8.5&&uWaterOn==0&&d.y<-.0002){
    // 保留天际线下的空气透视，完整跳过波面法线、镜像和水面高光。
    vec3 fog=uPat<7.5?vec3(.26,.071,.014):vec3(.067,.178,.39);
    return vec3(.0018,.002,.007)+fog*(.58*exp(d.y*48.)+.33*exp(d.y*9.));
  }
  if(uPat>8.5)return citadel(d,t);
  if(uMode>.5&&d.y<-.0002)return sea(d,t,uPat<7.5);
  return suspension(d,t,uPat<7.5,atmosphere(d));
}
#ifdef VM_ARENA
vec3 arenaSky(vec3 d){
    // The original main-world sky is visible only in uncovered depth pixels.
    // It never changes game time, weather, or the other players' environment.
    float power=vmData.x;
    vec3 top=vec3(.0160677,.0277553,.0759261)*(1.-.74*power);
    vec3 hor=vec3(.7011695,.2844521,.1449721)*(1.-.68*power);
    vec3 bot=vec3(.0384727,.0315514,.0277553)*(1.-.60*power);
    vec3 sun=vec3(.1622161,.7705264,-.6164211);
    vec3 sunCol=vec3(2.1,1.124847,.543957)*(1.-.62*power);
    vec3 color=d.y<0.?mix(hor,bot,smoothstep(0.,.25,-d.y)):mix(hor,top,pow(smoothstep(0.,1.,d.y),.55));
    float s=max(dot(d,sun),0.);
    color+=sunCol*(pow(s,900.)*30.+pow(s,24.)*.35+pow(s,4.)*.08);
    if(vmData.y>0.)color=mix(color,skyOf(d*vec3(-1.,1.,-1.)),vmData.y);
    return color;
}
#endif
