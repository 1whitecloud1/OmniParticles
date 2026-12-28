void main(){
    gl_Position=vec4(3.,3.,2.,1.);
    float id,face;
    vec3 corner;
    decodeParticleVertex(UV0,id,face,corner);
    vec2 dg=(face<2.?corner.xz:face<4.?corner.xy:corner.zy)+Position.xy;
    float slot=id*6.+face;
    if(Layer==0. && slot>0.)return;
    flipY=1.;vmRow=Scene.x;inverseRatio=Scene.y;
    eye=score3(vmRow,0.,128.);
    axisZ=normalize(score3(vmRow,2.,4.));
    axisX=normalize(cross(axisZ,score3(vmRow,4.,4.)));
    axisY=cross(axisX,axisZ);
    vec3 lens=score3(vmRow,6.,128.),mood=score3(vmRow,8.,128.);
    focal=1./tan(lens.x*4.*.00872664626);
    vmT=lens.y;focusAt=lens.z;
    vmMeta=vec4(vmT,mood.x*.25,mood.y*.25,mood.z);
    openRoute();
    if(Layer==0.){
        vRay=axisZ*focal+axisX*dg.x/inverseRatio+axisY*dg.y;
        gl_Position=vec4(dg,.99999,1.);
        vEye=vec4(eye,0.);
        riteSky();
    }else if(Layer==1.){
        float n=floor(slot/3.),k=slot-3.*n;
#ifdef VM_ECHO
        if(n>=1728.){n-=1728.;mirrorWorld();}
#endif
        heroGrain(n,k,dg);
    }else if(Layer<5.){
        float n=floor(slot/3.);
        riteSolid(n+3456.*(Layer-2.),slot-3.*n,dg);
    }else riteLight(slot,dg);
    vmClip=vec4(gl_Position.xyw,1./max(.001,inverseRatio));
#ifdef VM_ECHO
    if(Scene.w<.75 && flipY<0.)gl_Position=vec4(3.,3.,2.,1.);
    vmFlip=.5-.5*flipY;
    vmDrop=abs(vView.y)/max(.001,length(vView.xyz));
#endif
}
