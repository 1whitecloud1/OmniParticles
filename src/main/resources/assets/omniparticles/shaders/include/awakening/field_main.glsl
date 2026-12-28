void main(){
    gl_Position=vec4(3.,3.,2.,1.);
    float id,face;
    vec3 corner;
    decodeParticleVertex(UV0,id,face,corner);
    float slot=6.*id+face;
    if(slot>=Draw.z)return;
    vec2 dg=face<2.?corner.xz:face<4.?corner.xy:corner.zy;
    dg+=Position.xy;
    vmBatch=Draw.x;
    vmRow=Frame.y;vmT=Frame.z;
    dayLight=Blend.z;turnover=Blend.y;pastRow=Blend.x;
    vmMeta=vec4(vmT,dayLight,Draw.y,Field.y);
    float row=vmRow-336.;
    tLive=row/60.;tOne=(row-90.)/60.;tTwo=(row-174.)/60.;
    tEnd=(row-288.)/60.;tOut=(row-490.)/60.;
    hold=tEnd<.9?tEnd:max(.9,tEnd-.25);
    after=tEnd-1.15;
    axisX=normalize(vec3(View[0].x,View[1].x,View[2].x));
    axisY=normalize(vec3(View[0].y,View[1].y,View[2].y));
    axisZ=-normalize(vec3(View[0].z,View[1].z,View[2].z));
    eye=-transpose(mat3(View))*View[3].xyz;
    focal=abs(Projection[1][1]);inverseRatio=abs(Projection[0][0]/Projection[1][1]);focusAt=6.;
    mark3=Mark.xyz;markIndex=Mark.w;goal=Goal.xyz;
    leap=vec3(0.);sunk=0.;
    if(vmBatch<2.){
        leap=ownEyes()?vec3(0.):Info.w>.5?mark3*min(1.,1.2/max(.001,length(mark3))):mark3;
        if(ownEyes())sunk=score3(vmRow,60.,32.).y-travel(vmRow).y-.75;
    }
    // Distribute a fixed GPU budget over the whole score, rather than truncating its later
    // motifs. Groups of three stay together, so cut crystals never lose a side.
    if(Draw.w>Draw.z){
        float group=floor(slot/3.);
        float pitch=Draw.w/Draw.z;
        float pick=floor((group+.08+.84*h11(group+31.))*pitch);
        slot=3.*pick+mod(slot,3.);
    }
    if(Draw.y==2. && slot>=2.)return;
    if(forTarget()){
        float width=Goal.w;
        markIndex=floor(slot/width);
        slot-=markIndex*width;
        mark3=anchor(markIndex+Mark.w);
#ifdef VM_MOTION
        mark3.y+=1.6; // pursuit supplies feet, whereas the authored ice surrounds an eye
#endif
    }
#ifdef VM_LAW
    if(vmBatch==7.){
        float pair=floor(slot/240.);
        slot-=pair*240.;
        mark3=anchor(2.*pair);goal=anchor(2.*pair+1.);
    }
#endif
#ifdef VM_CRAFT
    if(vmBatch==7.){
        float packet=floor(slot/384.);
        slot-=packet*384.;markIndex+=6.*packet;
    }
#endif
    openRoute();
    if(Draw.y==1.){riteLight(slot,dg);return;}
#ifndef VM_RELIC
    if(Draw.y==2.){riteShade(slot,dg);return;}
#endif
    flakeSeed=h11(slot*.731+5.);
    riteFlake(slot,dg);
}
