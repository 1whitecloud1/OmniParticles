// 创元构界: ink stone, ivory porcelain and gold laid grain by grain.
const vec3 CRAFT_GOLD=vec3(.83,.42,.10),CRAFT_HOT=vec3(1.,.72,.34),CRAFT_IVORY=vec3(.80,.69,.52);
const vec3 CRAFT_STONE=vec3(.030,.036,.034),CRAFT_JADE=vec3(.055,.105,.090);
const float NAVE_Y=1.55;
// Colour of the air towards the gate. Shared by the sky and by every surface that fades out.
vec3 craftAir(vec3 d,float open){
    float s=max(0.,d.z);
    vec2 g=abs(d.xy/max(.05,d.z));
    float m=max(g.x,g.y);
    float beam=pow(s,24.)*.5+pow(s,5.)*.17;
    vec3 c=vec3(.0045,.0075,.0072)+CRAFT_JADE*.055*(1.-abs(d.y));
    return c+(CRAFT_GOLD*beam*.85+CRAFT_HOT*pow(s,60.)*.5/(1.+m*3.))*open;
}
#ifdef VM_SOLID
vec3 craftSurface(){
    vec3 n0=normalize(vNor.xyz),V=normalize(vView.xyz);
    float dist=length(vView.xyz),state=vPos.w,heat=vView.w,front=vNor.w,open=vTint.w;
    vec3 a=abs(vLocal.xyz);
    // Coordinates on this face in blocks, and the distance to the nearest edge of the block.
    vec2 f,hf;
    if(a.x>=a.y&&a.x>=a.z){f=vLocal.yz*vHalf.yz;hf=vHalf.yz;}
    else if(a.y>=a.z){f=vLocal.xz*vHalf.xz;hf=vHalf.xz;}
    else{f=vLocal.xy*vHalf.xy;hf=vHalf.xy;}
    vec3 t0=normalize(vTan),t1=cross(n0,t0);
    vec2 rim2=hf-abs(f);
    float rim=min(rim2.x,rim2.y);
    float px=dist*.0011;
    // Twelve grains to a block edge, like the player.
    const float g=.0833333;
    vec2 cell=floor(f/g+.5),in2=f/g+.5-cell;
    float wide=px/g;
    float detail=1.-smoothstep(.12,.55,wide);
    float seed=h21(cell+vLocal.w*91.+floor(vTint.x*37.));
    vec4 rnd=vec4(seed,fract(seed*17.31),fract(seed*53.17),fract(seed*91.7));
    if(state<1.5){
        // Laid from the bottom up. Each grain waits for the sheet at its own height.
        vec3 at=vPos.xyz-t0*(in2.x-.5)*g-t1*(in2.y-.5)*g;
        if(state>.5&&at.y>front+(rnd.x-.5)*.34*step(vHalf.x,9.))discard;
    }
    vec2 edge2=smoothstep(vec2(.5-.17-wide),vec2(.5),abs(in2-.5))*sign(in2-.5);
    vec2 tilt=(rnd.yz-.5)*.30*detail+edge2*.62*detail;
    vec3 n=normalize(n0+t0*tilt.x+t1*tilt.y);
    float groove=max(abs(edge2.x),abs(edge2.y))*detail;
    // Materials: mostly ink stone, some ivory, thin courses of gold leaf.
    // A interpolator can turn ring 12 into 11.999. Classify the
    // integer course once, so the ivory piers do not flicker into dark stone.
    float kind=vTint.x,pier=1.-step(.5,mod(floor(vTint.y+.5),3.));
    kind=mix(kind,.60+.40*kind,pier*step(vTint.y,16.5));
    vec3 base=mix(CRAFT_STONE,CRAFT_JADE,.28*rnd.w+.2*step(.5,fract(kind*7.)));
    float leaf=step(.90,kind)+step(.965,rnd.x)*step(kind,.62);
    float ivory=step(.62,kind)*step(kind,.90);
    base=mix(base,CRAFT_IVORY*(.72+.42*rnd.y),ivory);
    base=mix(base,CRAFT_GOLD,sat(leaf));
    // The cube is black lacquer with gold joints and a few leaves of gold.
    float lacquer=sat(state-1.)*step(vTint.x,.84);
    if(state>1.)base=mix(base,mix(CRAFT_STONE*.42,CRAFT_GOLD*1.15,step(.84,vTint.x)),state-1.);
    leaf=sat(leaf+step(state,.5));
    leaf=mix(leaf,step(.84,vTint.x),sat(state-1.));
    // The gate is a wide lamp far down the nave.
    vec3 L=normalize(vec3(0.,NAVE_Y,44.)-vPos.xyz),H=normalize(L+V);
    float fall=open*(.30+.9*exp(-(44.-vPos.z)*.04));
    float wrap=max(0.,dot(n,L)*.86+.14);
    float rough=mix(26.,90.,ivory)*mix(1.,.55,leaf);
    float spec=pow(max(0.,dot(n,H)),rough);
    float graze=pow(1.-max(0.,dot(n,V)),4.);
    vec3 c=base*(vec3(.034,.066,.066)*(.62+.38*n.y)+vec3(1.,.70,.36)*wrap*fall*2.6);
    c+=mix(vec3(1.,.80,.52),CRAFT_HOT,leaf)*(spec*mix(.55,2.4,leaf)+graze*.30*max(0.,dot(-V,L)))*fall*(1.-.6*groove);
    // Lacquer is a clear coat: the faces mirror the nave as long soft bands.
    vec3 rv=reflect(-V,n0);
    // The inlay is polished gold. It carries a glow of its own, so the cube reads against any wall.
    float inlay=sat(state-1.)*step(.84,vTint.x);
    c+=inlay*(CRAFT_GOLD*(.34+.30*rnd.y)+CRAFT_HOT*(.10+.55*graze));
    c+=lacquer*(CRAFT_JADE*.55*smoothstep(-.2,.9,rv.y)+CRAFT_GOLD*.55*pow(sat(rv.z*.5+.5),5.)*(.35+.65*open))*(.25+.75*pow(1.-max(0.,dot(n0,V)),2.));
    // Light of the sheet that lays the grains, then the heat left in fresh ones.
    float below=front-vPos.y;
    float sheet=exp(-abs(below)*1.1);
    // Portals that carry the rhythm get more ivory and a brighter arris.
    c+=base*vec3(1.,.70,.35)*sheet*(max(0.,below>0.?n.y:-n.y)*2.6+.7);
    float fresh=state>.5&&state<1.5?exp(-max(0.,below-(rnd.x-.5)*.3)*4.4):0.;
    c=mix(c,mix(CRAFT_GOLD*1.5,CRAFT_HOT*3.4,fresh*fresh),fresh*(.82-.35*groove));
    // Waiting grains and the inside of the cube: amber faces, bright arrises.
    float facing=.42+.38*n0.y+.35*max(0.,dot(n0,V));
    float arris=1.-smoothstep(.0,.22,rim/max(.001,min(hf.x,hf.y)));
    vec3 coal=mix(CRAFT_GOLD*.80*facing,CRAFT_HOT*1.7,.06+.70*arris);
    c=mix(c,coal,heat*.94);
    float ember=max(fresh,heat);
    // Gold runs in the joints between blocks.
    float line=mix(.011,.0045,sat(state-1.));
    float joint=1.-smoothstep(line,line*2.+px*1.4,rim);
    float vein=(.30+.70*step(.45,fract(kind*13.7)))*exp(-max(0.,below)*.05);
    c=mix(c,CRAFT_GOLD*(.9+1.6*fall)*vein,joint*(1.-ember)*min(1.,.02/max(px,.0001))*mix(.85,.10,lacquer));
    c*=1.-.45*groove*(1.-ember)*(1.-lacquer);
    // Air.
    float fog=1.-exp(-dist*.0165-dist*dist*.00022);
    return mix(c,craftAir(-V,open)*1.15,fog);
}
#endif
vec3 riteEdge(vec3 n,vec3 V,vec3 p){
    // Backlight on the player.
    float r=pow(1.-max(0.,dot(n,V)),2.6);
    return vec3(1.,.66,.30)*r*(.25+.75*max(0.,n.z*.7+.3*n.y));
}
vec3 riteIon(vec3 skin,vec3 n,vec3 V,float ion,float bevel,float seed,float heat,float surface,vec3 lit){
    // Assimilated grains: ivory courses between climbing bands of gold.
    vec3 L=normalize(vec3(.25,.55,.8));
    float leaf=smoothstep(.2,.8,heat);
    vec3 base=mix(CRAFT_IVORY*(.80+.22*seed),CRAFT_GOLD*1.05,leaf);
    float spec=pow(max(0.,dot(n,normalize(L+V))),38.);
    vec3 c=base*(.20+.55*max(0.,dot(n,L))+lit*1.1);
    c+=CRAFT_HOT*(spec*(.5+1.6*leaf)+bevel*(.30+.9*leaf));
    return mix(c*.35,c,surface);
}
vec3 riteSkyColor(vec3 d,vec3 E,vec4 cue,float open){
    // The nave continues behind the blocks: an endless square shaft around the same axis.
    vec3 c=craftAir(d,open);
    vec2 e=E.xy-vec2(0.,NAVE_Y);
    const float W=8.6;
    vec2 to=(sign(d.xy)*W-e)/(abs(d.xy)+.00001)*sign(d.xy)*sign(d.xy);
    to=(W-e*sign(d.xy))/(abs(d.xy)+.00001);
    float t=min(to.x,to.y);
    float z=E.z+d.z*t,u=to.x<to.y?e.y+d.y*t:e.x+d.x*t;
    float laid=smoothstep(-.4,.4,cue.x-(E.y+d.y*t));
    if(t<190.){
        vec2 q=vec2(u,z)/1.36,k=floor(q),f=abs(fract(q)-.5);
        float px=.0016*t/1.36*(1.+abs(d.z)*3.);
        float r=h21(k+3.7);
        float joint=smoothstep(.5-.03-px,.5-.006,max(f.x,f.y))*exp(-px*7.);
        vec3 wall=mix(CRAFT_STONE,CRAFT_JADE,r)*(.10+.55*open*exp(-(44.-z)*.02)*(.35+.65*r));
        wall+=CRAFT_GOLD*joint*(.05+.65*step(.72,h21(k*1.7+9.)))*(.25+open);
        float lamp=step(.945,h21(k+41.))*smoothstep(.22,.10,max(f.x,f.y));
        wall+=CRAFT_HOT*lamp*1.1*(.3+open);
        float fog=1.-exp(-t*.026);
        c=mix(c,mix(wall,c*1.1,fog),laid*(1.-smoothstep(120.,190.,t)));
    }
    // The gate: a square of light with thinner squares around it.
    if(d.z>.02){
        float reach=(44.-E.z)/d.z;
        vec2 p=abs(e+d.xy*reach);
        float m=max(p.x,p.y),half2=4.7*open,aa=.035;
        float core=1.-smoothstep(half2-aa*2.,half2+aa,m);
        float glow=pow(half2/max(half2,m),2.1);
        vec3 gate=mix(CRAFT_HOT*2.4,vec3(1.6,1.36,1.02),smoothstep(half2,.0,m)*.8);
        float lace=0.;
        for(int i=1;i<5;i++){
            float r=half2*(1.+.34*float(i)+.05*float(i*i));
            lace+=(1.-smoothstep(.03,.03+aa*2.4,abs(m-r)))*(1.-.18*float(i));
        }
        c+=CRAFT_GOLD*glow*.62*open+CRAFT_HOT*lace*.5*open;
        c=mix(c,gate,core*step(.01,open));
        // Beams keep the square symmetry of the gate.
        vec2 dir=(e+d.xy*reach)/max(m,.001);
        float side=abs(dir.x)>.999?dir.y:dir.x;
        float ray=pow(vnoise(vec2(side*7.+floor(atan(dir.y,dir.x)*2.)*3.1,vmMeta.x*.35)),3.);
        c+=CRAFT_GOLD*ray*open*.75*pow(half2/max(half2,m),.9)*(1.-core);
    }
    return c;
}
#ifdef VM_SOLID
vec3 riteSurface(){return craftSurface();}
#endif
vec3 contactPrint(vec3 x,vec2 s,float sky){
    // Gold leaf rubbed over ink. The leaf changes sides after the first frame.
    vec3 ink=vec3(.0045,.0060,.0056),leaf=vec3(.80,.47,.13);
    float l=luma(x),flip=step(vmMeta.w,.012);
    float tone=smoothstep(.10,.30,l);
    vec2 p=abs(s*vec2(vmClip.w,1.)-vec2(.10,-.18));
    float m=max(p.x,p.y);
    float lines=step(.72,h11(floor(m*46.)))*smoothstep(.25,.9,m);
    float ground=mix(tone,1.-.85*lines,flip);
    if(Layer==1.){
    // Sleeves and folds are drawn in ink on the first plate.
    tone=mix(tone,1.-tone,flip);
    }else{
    // The lacquer is ink on both plates. Only its inlay and its shafts take the leaf.
    tone=smoothstep(.10,.26,l);
    }
    return mix(ink,leaf*(.86+.14*h21(floor(gl_FragCoord.xy*.5))),mix(tone,ground,sky));
}
