// The player's own 1,728 grains. Bones come from the score, colours from the worn skin.
#moj_import <omniparticles:awakening/stage_skin.glsl>
#moj_import <omniparticles:awakening/rite_spread.glsl>
// Returns the stage position of a grain and fills everything the fragment stage needs.
void heroGrain(float id,float k,vec2 dg){
    vec3 centre,hs;
    float part,cell;
    bodyCell(id,centre,hs,part,cell);
    vec3 rest=vec3(centre.xy,-centre.z);
    vec3 mid=vec3(part<1.5?0.:part<2.5?6.:part<3.5?-6.:part<4.5?2.:-2.,part<.5?28.:part<3.5?18.:6.,0.);
    vec3 box=vec3(part<1.5?4.:2.,part<.5?4.:6.,part<.5?4.:2.);
    vec3 inset=box-abs(rest-mid);
    float shell=1.-step(1.,min(inset.x,min(inset.y,inset.z)));
    bool faceSide=part<.5&&rest.z>3.;
    vec4 h=h14(id+11.);
    float j;
    vec3 d;
    bone(part,rest,j,d);
    vec3 p;
    vec4 q;
    joint(riteRow(rest,h),j,p,q);
    vec2 state=score3(vmRow,10.,128.).xy*.125;
    float ion=spread(part,rest,shell,h,state,vmT);
    if(faceSide)ion=0.;
    vec3 size=vec3(1.,part>.5&&part<1.5?.857142857:1.,1.)*BODY_PIXEL*.5;
    float fill=faceSide?.929:shell>.5?(part<.5?.849:.735)+.059*h.x:(part<.5?.893:.6);
    vec3 pos=p+qrot(q,d);
    vec3 out3=normalize(vec3(rest.x-mid.x,part<.5?max(0.,rest.y-29.):0.,rest.z)+vec3(.0001));
    float heat=0.;
    riteGrain(part,rest,h,shell,ion,out3,pos,q,fill,heat);
    vec3 nor,local;
    boxFace(pos,q,size*fill,k,dg,vPos.xyz,nor,local);
    vec3 n=qrot(qinv(q),nor);
    float surface=step(dot(box,abs(n))-.6,dot(rest-mid,n));
    vPos.w=-2.-part;
    vView=vec4(eye-vPos.xyz,heat);
    vLocal=vec4(local,h.z);
    vNor=vec4(nor,surface);
    vHalf=vec4(size*fill,shell);
    vTan=qrot(q,k<.5?vec3(0.,1.,0.):vec3(1.,0.,0.));
    vTint=vec4(playerColor(part,rest,n,vec3(.21,.14,.1)),ion);
    vLit=riteLamp(vPos.xyz,nor);
    gl_Position=clipOf(vPos.xyz);
}
