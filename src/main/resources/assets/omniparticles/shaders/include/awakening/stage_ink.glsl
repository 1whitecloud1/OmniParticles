vec3 contactInk(vec2 st,vec2 center,float age,vec3 color,float route,float aspect,float edge,float sky){
    vec2 d=(st-center)*vec2(aspect,1.);
    float r=length(d),ang=atan(d.y,d.x);
    float uImpStyle=route+5.,uImpPhase=age*.25;
    vec3 uAcc=route==1.?vec3(1.,.08464,.01518):route==2.?vec3(.03423,.425905,1.):vec3(.284452,.170138,1.);
    vec3 uPaper=route==1.?vec3(1.,.673,.369):route==2.?vec3(.465,.957,.957):vec3(.745,.694,1.);
    vec3 uInk=.42*(route==1.?vec3(.00049,.0008,.0033):route==2.?vec3(.000023,.0008,.0111):vec3(.00099,.00026,.01347));
    float l=dot(color,vec3(.2126,.7152,.0722));
    float mask=(1.-sky)*max(smoothstep(.32,.82,l),edge*.65);
    vec3 ink=mix(uInk,uAcc*.43,mask);
    float s;
    if(uImpStyle<6.5){
      float radius=.105+uImpPhase*.09;
      s=abs(r-radius);
      ink+=uAcc*step(.86,h11(floor(ang*72.)))*smoothstep(radius,.6,r)*.74;
      ink*=smoothstep(radius-.008,radius,r);
      s=min(s,abs(d.y-d.x*.071)+.016*step(.58,abs(d.x)));
    }else if(uImpStyle<7.5){
      float v=d.y-.265*d.x+.63*d.x*d.x;
      s=min(abs(v),abs(v-.045-.11*d.x))+.02*smoothstep(.29,.71,abs(d.x));
      ink+=uAcc*.13*exp(-11.*abs(v))*step(.7,h11(floor(v*120.)));
    }else{
      s=abs(d.y);
      float stripe=step(.8,h11(floor(d.x*92.)));
      ink+=uAcc*stripe*.4*exp(-8.*s);
    }
    return ink+uPaper*(1.-smoothstep(.001,.005,s))+uAcc*exp(-78.*s);
}
