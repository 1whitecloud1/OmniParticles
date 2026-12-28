void main(){
    if(Layer==5.){fragColor=vec4(spriteLight(),0.);return;}
    vec3 c;
    if(Layer==0.)c=riteSkyColor(normalize(vRay),vEye.xyz,vCue,vEye.w);
    else{
        if(Layer==1.)c=bodySurface();
        else{
            c=riteSurface();
#ifdef VM_BIO
            if(vmCover<.5)discard;
#endif
        }
#ifdef VM_ECHO
        c=echoMirror(c);
#endif
    }
    vec3 x=film(max(vec3(0.),c*vmMeta.y));
    vec2 s=screenAt();
    if(vmMeta.w>-.004&&vmMeta.w<.075)x=mix(contactPrint(x,s,Layer==0.?1.:0.),x,smoothstep(.045,.075,vmMeta.w));
    float noise=fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715))))-.5;
    x=pow(max(vec3(0.),x*vignette(s)),vec3(1./2.2))+noise/255.;
    fragColor=vec4(x*frameMask(s),1.);
}
