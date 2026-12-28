// cube.frag. Keep the untoned skin separate from the luminous crystal.
#ifdef VM_ARENA
// ENV.dusk and Arena.field, in linear light.
const vec3 uSun=vec3(.162216085,.770526405,-.616421124);
#define fieldPower min(1.,vmField.w/1.43)
#define uSunCol (vec3(2.1,1.124847,.543957)*(1.-.62*fieldPower))
#define uSkyAmb (vec3(.150822,.188130,.331742)*(1.-.44*fieldPower))
#define uGndAmb (vec3(.055630,.036165,.024504)*(1.-.40*fieldPower))
#define uFogCol mix(vec3(.345531,.167180,.101480)*(1.-.7*fieldPower),vec3(.001,.001,.005),.34*fieldPower)
#define uField vmField
#define uLamp vec4(uIon,vMisc.x)
const float uFogDen=.008,uFlat=0.;
#else
const vec3 uSun=vec3(.553663,.735035,-.391382),uSunCol=vec3(1.25,1.32,1.41);
const vec3 uSkyAmb=vec3(.22,.24,.31),uGndAmb=vec3(.02),uFogCol=vec3(.0005,.0008,.0033);
const float uFogDen=.013,uFlat=0.;
const vec4 uField=vec4(0.),uLamp=vec4(0.);
#endif
#define uTime stageSeconds(vmMeta.x,vmMeta.y)
#define uIonTime vmMeta.w
float facadeHash(vec2 p){
  vec3 q=fract(vec3(p.xyx)*vec3(.1031,.103,.0973));
  q+=dot(q,q.yzx+33.33);
  return fract((q.x+q.y)*q.z);
}
vec3 facade(vec3 n,float dist){
  vec3 local=(vLocal+.5)*vSize;
  float signY=vGlow.y;
  float seed=vGlow.x;
  float x=abs(n.x)>.52?local.z:local.x;
  float y=signY>0.?local.y:vSize.y-local.y;
  float scale=1./max(.5,vGlow.z);
  vec2 coord=vec2(x*8.3,y*11.7)*scale;
  vec2 cell=floor(coord),uv=fract(coord),aa=min(vec2(.49),vmWidth(coord));
  float v=facadeHash(cell+seed);
  float col=facadeHash(vec2(cell.x,seed));
  float lift=facadeHash(vec2(cell.y,seed));
  vec2 win=1.-smoothstep(vec2(.25,.14)-aa*.5,vec2(.25,.14)+aa*.5,abs(uv-.5));
  float lights=win.x*win.y*step(.61,v+.16*lift)*step(.27,col);
  float regular=1.-smoothstep(.25,.92,max(aa.x,aa.y));
  float linear=abs(fract(coord.y*.0625)-.5);
  float ledge=1.-smoothstep(.018,.029+vmWidth(linear),linear);
  float vertical=1.-smoothstep(.016,.03+aa.x*.066,abs(fract(coord.x*.2)-.5));
  float h=clamp(y/max(.01,vSize.y),0.,1.);
  float skyline=smoothstep(.65,1.,h);
  vec3 stone=mix(vec3(.018,.012,.067),vec3(.073,.047,.139),col);
  stone*=.34+.46*max(n.z,0.)+.51*h;
  vec3 glass=mix(vec3(.46,.32,.94),vec3(1.,.69,.46),step(.88,seed));
  vec3 glow=glass*(lights*(.21+.63*pow(v,4.))*regular+.036*col);
  glow+=vec3(.42,.26,.96)*(.35*ledge+.25*vertical)*(1.-.82*smoothstep(.15,1.,aa.y));
  glow+=glass*skyline*skyline*.12;
  float edge=abs(n.y)>.9?.0:1.;
  vec3 facadeColor=mix(vec3(.024,.015,.08),stone+glow,edge);
  float depth=smoothstep(5.,68.,dist);
  return mix(facadeColor,vec3(.17,.078,.39),depth*.89);
}
float edgeF(vec3 a,float w){float mx=max(a.x,max(a.y,a.z));float mn=min(a.x,min(a.y,a.z));float mid=a.x+a.y+a.z-mx-mn;return smoothstep(1.0-w,1.0,mid);}
vec3 shadeGrain(){
  float alpha=vMisc.x,kind=vMisc.y;vec3 a=abs(vLocal)*2.0;vec3 n=normalize(vNor);vec3 V=normalize(uCam-vWorld);
  float dist=length(uCam-vWorld);float fog=1.0-exp(-uFogDen*dist);float ndl=max(dot(n,uSun),0.0);
  vec3 amb=mix(uGndAmb,uSkyAmb,n.y*0.5+0.5);vec3 col;float fw=vmWidth(a.x+a.y+a.z);

  if(kind< -1.5){
    // 皮肤底色使用中性光。在微粒扩散范围外保留原色和图案。
    float diffuse=dot(n,normalize(vec3(.42,.83,.42)));
    float soft=(.87+.21*diffuse)*(.88+.16*vGlow.z);
    float cavity=mix(.19,.62,vGlow.x);
    float bevel=edgeF(a,min(.27,.088+fw*.21));
    float rim=pow(1.-clamp(dot(n,V),0.,1.),3.);
    vec3 base=vCol*soft*mix(cavity,1.,vGlow.y);
    base*=1.+bevel*(.12+.21*max(0.,diffuse))+.04*rim;
    // 不透明皮肤实例的 x 超出 1 的部分表示这个像素已同化的比例。
    float ion=clamp(alpha-1.,0.,1.);
    float cover=1.;
    if(ion>0.){
      float crystal=smoothstep(.04,.73,ion);
      float core=smoothstep(.65,.98,vGlow.z);
      float film=pow(1.-clamp(abs(dot(n,V)),0.,1.),2.);
      float lens=1.-smoothstep(.0,1.34,dot(a,a)-1.);
      float scatter=pow(max(0.,.5+.5*sin(uIonTime*10.9+vGlow.z*34.)),8.);
      float wave=smoothstep(.63,.93,vGlow.z+.18*ion);
      float fire=clamp(.31*wave+.67*scatter+.25*core,0.,1.);
      float bevelLight=edgeF(a,min(.41,.139+.57*fw));
      float spark=smoothstep(.76,1.,ion);
      float face=mix(.4,1.,vGlow.y);
      vec3 gem=mix(uIon,uEmber,.03+fire*.6+.17*film);
      vec3 dark=base*.18+uIon*(.018+.109*max(0.,diffuse));
      vec3 inside=gem*(.067+.29*vGlow.z+.71*fire*fire+.15*lens*fire);
      vec3 edge=mix(uIon,uEmber,.16+.67*bevelLight+.15*core);
      // 略暗的有色晶面，亮缝深入粒间。掠射角下保持细薄的高光。
      vec3 light=(inside+.22*gem*film+edge*bevelLight*(.56+.82*spark+.8*fire))*face;
      light+=gem*(.11+.73*fire)*lens*lens*ion*face;
      light+=mix(uIon,uEmber,.27)*(.41+1.09*fire)*(1.-vGlow.y);
      base=mix(base,dark,crystal*.94)+light*ion;
      cover=1.-.50*crystal;
    }
    bodyCoverage=cover;
    bodyBase=base;
#ifdef VM_ARENA
    return mix(stageTone(base),base,cover);
#else
    return stageTone(base);
#endif
  }
  if(kind<-.5){
    float fill=smoothstep(.03,.28,ndl);
    vec3 light=mix(amb*1.45+vec3(.06,.045,.05),amb+uSunCol*(.59+.37*ndl),fill);
    float sheen=pow(1.-clamp(dot(n,V),0.,1.),3.);
    col=vCol*light+vGlow+uEdgeCol*sheen*.22;
  }else if(kind<0.5){float e=edgeF(a,0.06+fw);
    vec3 surface=vCol;
    if(vWorld.y<.001&&n.y>.98&&vSize.x>=.99){
      // 草块保留像素色差。相邻方块的顶面共面，不给接缝描黑边。
      vec2 pixel=floor(vWorld.xz*16.);
      vec3 q=fract(pixel.xyx*vec3(.1031,.1030,.0973));
      q+=dot(q,q.yzx+33.33);
      float grain=fract((q.x+q.y)*q.z)-.5;
      surface*=vec3(.81,.93,.99)*(.94+.22*grain*(1.-smoothstep(6.,18.,dist)));
      e=0.;
    }
    col=surface*(amb+uSunCol*ndl)*(1.0-0.25*e)+vGlow;
      }
  else if(kind<.8){col=facade(n,dist);}
  else if(kind<1.5){float e=edgeF(a,0.13+fw*0.8);float fr=pow(1.0-max(dot(n,V),0.0),4.0);
    col=vCol*(amb+uSunCol*ndl);col+=(uEdgeCol+vCol*0.35)*(e*0.85+fr*0.12)*(0.35+0.65*ndl+0.2*n.y);col+=vGlow*(0.55+0.9*e);}
  else if(kind<2.5){float e=edgeF(a,0.2+fw);float scan=0.62+0.38*sin(vWorld.y*44.0-uTime*7.0);col=vGlow*(e*1.3+0.07)*scan;}
  else if(kind<3.5){float face=max(a.x,max(a.y,a.z));float r=(a.x+a.y+a.z-face);float core=1.0-smoothstep(0.0,1.5,r);col=vGlow*(0.18+1.2*core*core)+vCol*0.12;}
  else if(kind<4.5){float u=(vLocal.x+0.5)*vSize.x/0.14;float d=fract(u);float f=vmWidth(u)*1.3;float m=1.0-smoothstep(0.45-f,0.45+f,d);m=mix(m,0.45,clamp(f*1.5,0.0,1.0));col=vGlow*m;}
  else if(kind<5.5){float e=edgeF(a,0.26+fw);float fr=pow(1.0-abs(dot(n,V)),2.0);vec3 sp=0.5+0.5*cos(6.2831*(fr*1.2+vec3(0.0,0.33,0.67)));col=vGlow*(0.14+0.95*e+0.55*fr)+sp*fr*0.22*length(vGlow);}
  else {col=vGlow;}
  // 环境按原有日照绘制，技能光源只照在实体上。
if(kind<.5&&kind>-.5&&uField.w>0.){
    vec3 toLight=uField.xyz-vWorld;
    float falloff=exp(-length(toLight)*3./max(.1,uLamp.w));
    float diffuse=.2+.8*max(0.,dot(normalize(toLight+vec3(.0,.005,.0)),n));
    col+=uLamp.rgb*falloff*uField.w*diffuse*(.38+vCol*.6);
  }
  if(uFlat>0.5&&kind<1.5){col=vCol*0.9+vGlow;}
  if(kind<1.5)col=mix(col,uFogCol,fog);else col*=1.0-fog*0.9;
  return stageTone(col);
}
