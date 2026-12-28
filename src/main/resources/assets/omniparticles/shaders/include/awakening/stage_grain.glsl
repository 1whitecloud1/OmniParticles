// One of the six sparks of a relic grain, after relic.vert of the preview. The recorded stage and the
// live main-world routes both draw with it. Needs voxel_morph_stage_organ.h and the camera axes.
// detail: stable index, diameter, family (0 wing, 1 halo, 2 claw, 3 dust), presence.
// shape: phase along the organ, scatter, stretch. drive: ticks since the impulse, below zero none.
void relicGrain(vec4 detail,vec3 shape,float face,vec3 paint,float energy,float drive,float time,vec3 viewer,
                float silhouette,inout vec3 at,inout vec3 dir,out float len,out float wide,out vec3 radiance){
  float idx=detail.x*6.+face,seed=fract(idx*.6180339);
  vec3 r=spread(idx,3.7),q=spread(idx+.5,1.3);
  wide=detail.y*(.36+.39*q.x)*(1.+.4*step(.94,q.y));
  len=wide;
  float glow=.85;
  float family=detail.z,phase=shape.x;
  vec3 tint=paint*(.86+.3*q.y);
  tint=mix(tint,vec3(1.),step(.93,q.z)*.6);
  if(family>2.5){
    // organDust 的分段抽样。每个短段沿切向分布六个点，端部相互交错。
    float t=((face+.12+.76*r.x)/6.-.5)*1.5;
    at+=t*dir;
    dir=vec3(0.);
  }
  at+=(r-.5)*shape.y;
  if(family<.5){
    Spark d;
    d.q=vec2(phase*38.,(seed-.5)*3.);
    vec2 base=d.q;
    d.depth=0.;d.axis=vec2(1.,0.);d.len=len;d.wide=wide;
    d.color=tint;d.glow=.85;d.alpha=1.;
    float motion=q.z>.73?2.:(face<2.?4.:face>4.?3.:0.);
    wingStir(d,motion,idx,time);
    if(drive>=0.&&drive<21.)wingFlash(d,5.,1.,drive);
    at+=vec3(d.q.x-base.x,d.q.y-base.y,0.)*.017;
    tint=d.color;glow=d.glow;wide=d.wide;len=d.len;
    if(face<1.5&&shape.z>0.)len*=1.+shape.z;
    else dir=vec3(0.);
  }else{
    Mite d;
    d.p=vec3(cos(phase*6.283185)*16.,sin(phase*6.283185)*16.,q.z*3.);
    if(family>1.5&&family<2.5)d.p.x=phase*16.;
    vec3 rest=d.p;
    d.color=tint;d.size=wide;d.kind=0.;
    if(family>1.5&&family<2.5){
      d.motion=q.z>.88?1.:(q.x>.65?4.:(q.y<.1?10.:9.));
      clawStir(d,idx,time,glow);
      float hit=drive<0.?0.:max(0.,1.-drive/6.);
      d.color=mix(d.color,vec3(1.),.6*hit);
      glow=max(glow,hit);
      // 取爪的出手角及制动后衰减的回弹。以当前手臂方向作局部前向。
      float ticks=drive<0.?10.:min(10.,drive);
      float turn=sweepAngle(ticks);
      float smear=phase*phase*shape.z*armPulse(ticks,3.35,1.85);
      at.y+=.024*phase*swipeSpring(ticks);
      dir.xz=relicTurn(dir.xz,turn*.44);
      float dn=length(dir);
      if(dn>.0001&&smear>.00001){at-=dir*(.5*smear/dn);len=d.size+smear;}
      else {dir=vec3(0.);len=d.size;}
    }else{
      d.motion=q.z>.82?1.:(q.y>.73?4.:q.x>.32?8.:3.);
      if(family>2.5&&face>4.)d.motion=5.;
      haloStir(d,idx,time,glow);
      float flash=drive<0.?0.:max(0.,1.-drive/8.);
      d.color=mix(d.color,vec3(1.),flash*.5);
      d.size*=1.+flash*.27;
      glow=max(glow,flash);
      len=d.size;
      dir=vec3(0.);
    }
    at+=(d.p-rest)*.015;
    tint=d.color;wide=d.size;
  }
  // 与 wingStir / fxSpark 相同，写深度的微粒缩小退场，防止半透明像素挖洞。
  float keep=sqrt(min(1.,max(0.,detail.w)/.84));
  float z=dot(at-viewer,axisZ);
  keep*=smoothstep(.13,.45,z);
  // 河道从镜头前掠过时保留人物轮廓，手上细粒仍按原有空间尺度绘制。
  if(family<.5){
    float range=smoothstep(.42,3.85,z);
    float cx=abs(dot(at-viewer,axisX))/max(.01,z);
    keep*=mix(.12+.31*smoothstep(.11,.42,cx),.84,range);
    float clear=smoothstep(.075,.247,cx);
    keep*=mix(1.,.14+.86*clear,silhouette*(1.-smoothstep(2.5,3.22,z)));
  }else if(family<1.5){
    keep*=.29+.71*smoothstep(.52,3.15,z);
  }
  keep*=min(1.,.0087*max(z,0.)/max(wide,.00001));
  wide*=keep;
  len*=keep;
  float fire=pow(max(0.,sin(time*2.2+seed*47.)),12.);
  float gain=.54+q.x*.76+fire*2.6+step(.966,q.y)*4.5;
  radiance=tint*energy*(.29+.89*glow)*gain;
}
