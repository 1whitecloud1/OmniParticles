// Reference coordinates are in blocks. Rebase the event on the cast and
// the real view. No damage, actor positions or aim are written by this code.
vec3 arenaRight,arenaUp,arenaLook,goalShift;
float eventPhase,focusScale;
vec3 focusPoint;
void arenaBasis(){
    eventPhase=Scene.w;
    arenaLook=normalize(-vec3(View[0].z,View[1].z,View[2].z));
    arenaRight=normalize(cross(arenaLook,vec3(0.,1.,.00001)));
    arenaUp=cross(arenaRight,arenaLook);
    float dist=vmPath==3.?7.2:8.6;
    vec3 ref=vec3(vmPath==1.?.3:vmPath==2.?.4:0.,vmPath==1.?1.3:vmPath==2.?1.52:1.05,dist);
    if(vmPath==1.&&eventPhase<2.5)ref=vec3(-.81,1.12,9.17);
    vec3 delta=ref-origin;
    vec3 center=(-transpose(mat3(View))*View[3].xyz)+dot(delta,axisX)*arenaRight+dot(delta,axisY)*arenaUp+dot(delta,axisZ)*arenaLook;
    goalShift=(vmPath==1.&&Aim.w>.5)?Aim.xyz-center:vec3(0.);
    focusPoint=vec3(dot(delta,axisX),dot(delta,axisY),dot(delta,axisZ));
    // Preserve the angular span of a flash at short/long hit distances.
    focusScale=0.;
    if(focusPoint.z>.01)
        focusScale=clamp(dot(goalShift,arenaLook)/focusPoint.z,-.85,1.8);
}
vec4 project3(vec3 wp){
    if(vmPath==3.&&(eventPhase==1.||eventPhase==2.)&&abs(Aim.w)>.5){
        // The recorded contact face is at -X. Pivot on its bottom edge, then
        // mirror the entire grid and impact bursts in the server's yaw frame.
        vec4 tilt=Aim;
        float c=cos(tilt.y),s=sin(tilt.y);
        vec2 pivot=vec2(-6.625,0.);
        vec2 p=pivot+mat2(c,s,-s,c)*(wp.xy-pivot);
        vec2 world=tilt.xz*wp.z+vec2(tilt.z,-tilt.x)*p.x*tilt.w;
        return Projection*View*vec4(world.x,p.y,world.y,1.);
    }
    vec3 delta=wp-origin;
    vec3 viewPos=vec3(dot(delta,axisX),dot(delta,axisY),dot(delta,axisZ));
    if(eventPhase!=4.){
        vec3 correction=vec3(dot(goalShift,arenaRight),dot(goalShift,arenaUp),dot(goalShift,arenaLook));
        viewPos+=(correction+(viewPos-focusPoint)*focusScale)*smoothstep(1.5,7.2,wp.z);
    }
    float z=viewPos.z;
    vec4 clip=Projection*vec4(viewPos.xy,-z,1.);
    return vec4(viewPos.x*inverseRatio*focal,viewPos.y*focal,clip.z,z);
}
