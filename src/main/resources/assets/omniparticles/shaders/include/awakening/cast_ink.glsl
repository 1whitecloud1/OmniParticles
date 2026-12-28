vec3 castFilm(vec3 x){return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.);}
// The radiance that the film curve turns back into this display light.
vec3 castUnfilm(vec3 y){
    y=min(y,vec3(.86));
    vec3 a=2.51-2.43*y,b=.59*y-.03;
    return (b+sqrt(b*b+.56*a*y))/(2.*a);
}
vec3 opalOf(float x){
    x=fract(x)*4.;
    float f=fract(x);
    f=f*f*(3.-2.*f);
    vec3 a=vec3(.80,.17,.24),b=vec3(.92,.58,.32),c=vec3(.07,.50,.58),d=vec3(.24,.20,.66);
    return x<1.?mix(a,b,f):x<2.?mix(b,c,f):x<3.?mix(c,d,f):mix(d,a,f);
}
vec3 castRim(float route){
    return route<.5?vec3(1.,.30,.12):route<1.5?vec3(.16,.52,1.):route<2.5?vec3(.34,.24,1.):
           route<3.5?vec3(1.,.62,.26):route<4.5?vec3(.10,.60,.44):vec3(.95,.66,.60);
}
// Crystal of the first three routes: a dark core, fire inside and a hot edge.
vec3 burning(float route,vec3 base,float ion,float facing,vec3 n,vec3 a,float bevel,float seed,float surface,float t){
    vec3 c=route<.5?vec3(1.,.0865,.0194):route<1.5?vec3(.0382,.4179,1.):vec3(.2789,.1683,1.);
    vec3 hot=route<.5?vec3(1.,.6654,.3613):route<1.5?vec3(.4564,.9560,.9560):vec3(.7379,.6867,1.);
    float hi=max(a.x,max(a.y,a.z)),plane=dot(a,a)-hi*hi;
    float core=smoothstep(.65,.98,seed),film=(1.-facing)*(1.-facing),lens=1.-smoothstep(0.,1.34,plane);
    float scatter=pow(.5+.5*sin(t*10.9+34.*seed),8.),wave=smoothstep(.63,.93,seed+.18*ion);
    float fire=clamp(.31*wave+.67*scatter+.25*core,0.,1.);
    vec3 gem=mix(c,hot,clamp(.03+.6*fire+.17*film,0.,1.));
    float key=max(0.,dot(n,vec3(-.36,.62,-.70)));
    vec3 dark=base*.18+c*(.018+.109*key);
    vec3 light=(gem*(.067+.29*seed+.71*fire*fire+.15*lens*fire)+.22*gem*film
               +mix(c,hot,clamp(.16+.67*bevel+.15*core,0.,1.))*bevel*(.56+.82*smoothstep(.76,1.,ion)+.8*fire))*mix(.4,1.,surface)
               +gem*(.11+.73*fire)*lens*lens*ion*surface;
    return mix(base,dark,.94*smoothstep(.04,.73,ion))+light*ion;
}
vec3 goldLeaf(vec3 n,float facing,float bevel,float seed,float heat,float day,float t){
    float leaf=smoothstep(.35,.75,heat),key=max(0.,dot(n,ARENA_SUN))*arenaKey(day);
    vec3 gold=mix(vec3(.34,.105,.014),vec3(.76,.325,.058),.25+.75*seed),jade=mix(vec3(.010,.115,.150),vec3(.12,.56,.56),seed*seed);
    vec3 base=mix(jade,gold,leaf);
    vec3 c=base*(.62+.34*n.y+.30*facing)+base*(vec3(1.1,1.05,.95)*key+arenaAir(n,day)*.5);
    c+=mix(vec3(.76,.325,.058),vec3(1.,.60,.20),leaf)*bevel*(.34+.5*leaf);
    return c+vec3(1.,.86,.62)*pow(max(0.,sin(t*2.2+seed*47.)),26.)*.5;
}
vec3 livingSkin(vec3 p,vec3 n,vec3 a,float facing,float bevel,float seed,float heat,float day,float t,float near){
    float rim=pow(1.-facing,2.2),s2=fract(seed*13.7);
    float w=sin(p.y*9.+p.x*5.-t*4.2+sin(p.z*7.+t*1.3)*1.2)*.5+.5,x=sin(p.y*6.-p.z*8.+t*3.1)*.5+.5;
    float vein=smoothstep(.55,1.,pow(w,5.)*.75+pow(w*x,3.)*.5+.35*(s2-.5));
    vec3 body=vec3(.008,.150,.142),mint=vec3(.13,.62,.42),foam=vec3(.62,1.,.80);
    vec3 c=mix(vec3(.004,.040,.062),body,.06+.74*seed*seed)*(.55+.45*n.y+.45*facing);
    c+=mix(body,mint,.55)*vein*.80+mint*rim*.42+mix(mint,foam,.4)*heat*(.10+.34*vein+.25*rim);
    c+=vec3(1.,.42,.18)*step(.88,s2)*(.10+.22*heat);
    c*=1.-.20*bevel;
    // Close to the lens a grain is a cell: jelly, membrane, nucleus.
    float hi=max(a.x,max(a.y,a.z)),r=sqrt(max(0.,dot(a,a)-hi*hi));
    vec3 cell=c*.55+mint*(.55+.5*vein)*smoothstep(.62,.88,r)*(1.-smoothstep(.98,1.12,r))+foam*.35*heat*(1.-smoothstep(.10,.34,r));
    c=mix(c,cell,near);
    return c+body*(vec3(1.1,1.05,.95)*max(0.,dot(n,ARENA_SUN))*arenaKey(day)+arenaAir(n,day)*.6);
}
vec3 opalGlass(vec3 p,vec3 n,vec3 V,float facing,float bevel,float seed,float heat,float day,float t,float near){
    vec3 film=opalOf(p.y*.85-t*.22+p.x*.45+facing*.42+seed*mix(.02,.14,near)),r=arenaAir(reflect(-V,n),day);
    float wave=.5+.5*cos((p.y*1.5-t*.9)*TAU+p.x*4.),band=pow(wave,5.),rim=pow(1.-facing,2.4);
    vec3 c=mix(vec3(.010,.014,.030),vec3(.030,.034,.066),.5+.5*n.y)*(.75+.5*seed*near);
    c+=film*(.10+.30*wave*wave+.62*band+.70*rim)*(.45+.55*day)+r*(.05+.45*pow(1.-facing,4.));
    c+=film*bevel*.30*near*(1.+heat);
    return c+vec3(1.,.90,.80)*(pow(wave,40.)*.30+pow(.5+.5*cos(t*1.9+seed*40.+p.y*3.),20.)*step(mix(.90,.60,near),fract(seed*13.7))*(.45+.8*heat));
}
// `picture` is the finished colour of the ordinary body. Returns what goes into the frame.
vec4 castPicture(vec3 picture){
    vec3 shown=pow(clamp(picture,0.,1.),vec3(2.2));
    // castMode.x is a whole number, but interpolation leaves it a little to either side.
    float mode=floor(castMode.x+.5),route=mod(mode,8.),ion=castAt.w,t=castMode.w,day=castMode.z,away=length(castEye.xyz);
    vec3 n=normalize(castNor.xyz),V=castEye.xyz/max(.001,away),a=abs(castCut.xyz);
    float facing=max(0.,dot(n,V)),surface=castCut.w,seed=castNor.w,heat=castEye.w;
    // The light of the work lies along the edge of the whole figure.
    shown+=castRim(route)*pow(1.-facing,3.)*surface*castMode.y*.20;
    // The first three routes leave the player's own skin as the game would have drawn it.
    vec4 mine=vec4(pow(min(shown,vec3(1.)),vec3(1./2.2)),1.);
    if(ion<.03){
        if(Encode<.5)return mine;
        return route<2.5?vec4(mine.rgb,26./255.):vec4(riteStore(shown),25./255.);
    }
    float hi=max(a.x,max(a.y,a.z)),lo=min(a.x,min(a.y,a.z)),mid=a.x+a.y+a.z-hi-lo;
    float px=min(.5,away*.045),bevel=smoothstep(1.-min(.42,.10+px),1.,mid),near=1.-smoothstep(1.4,3.6,away);
    vec3 base=castUnfilm(shown),c;
    if(route<2.5)c=burning(route,base,ion,facing,n,a,bevel,seed,surface,t);
    else{
        c=route<3.5?goldLeaf(n,facing,bevel,seed,heat,day,t):
          route<4.5?livingSkin(castAt.xyz,n,a,facing,bevel,seed,heat,day,t,near):
                    opalGlass(castAt.xyz,n,V,facing,bevel,seed,heat,day,t,near);
        c=mix(base,mix(c*.33,c,surface),smoothstep(.10,.55,ion));
    }
    c=max(c,vec3(0.));
    if(Encode>.5)return vec4(riteStore(c),28./255.);
    return vec4(pow(castFilm(c),vec3(1./2.2)),1.);
}
