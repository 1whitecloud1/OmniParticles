// Additional anchors only exist in a live cast. Draw each wall with the core it joins.
// Use the original filigree, nested cubes, heat and kingfisher inlay for every object.
void printedFlake(float s,vec2 dg){
    if(vmBatch<3.5){
        if(Mark.w<0.){
            if(s<1200.)screenFlake(s,dg);
        }else if(s<936.)gimbalFlake(s,dg);
        else if(s<2856.)heartFlake(s-936.,dg);
        else if(s<4056.)screenFlake(s-2856.,dg);
        return;
    }
    if(vmBatch<5.5){
        // A 4 by 4 landing. Dissolve the inlaid tiles at different phases of the warning.
        if(s>=2048.||tEnd>=.9)return;
        float i=floor(s/128.),r=s-128.*i,q=floor(r/32.);
        vec2 cell=vec2(mod(i,4.),floor(i*.25))-1.5;
        vec2 offset=r<64.?onSquare(q,(mod(r,32.)+hs.y)/32.)*.49:
                    onDiamond(q-2.,(mod(r,32.)+hs.y)/32.)*.42;
        float left=Mark.w;
        float hot=left>5.?0.:.5+.5*sin(10.*vmT+i*.81+hs.w*1.4);
        float lift=ramp(.1,.88,tEnd);
        vec3 p=mark3+vec3(cell.x+offset.x,.018,cell.y+offset.y);
        gem(mix(p,skyAt(),lift*lift),.022*(1.-.75*hot),vec3(0.,lift*.28,0.),
            .42+.42*hs.y,r<64.?0.:1.,hot+.12,dg);
        return;
    }
    // Up to six real intercepted projectiles or homing missiles per packet.
    if(s>=384.||hold>.85)return;
    float i=floor(s/64.),m=s-i*64.,v=pointWord(i);
    if(v<.5)return;
    vec3 at=unpackPoint(v);
    float u=ramp(.03+.15*hs.z,.50+.20*hs.x,hold);
    vec3 d=vec3(mod(m,4.),mod(floor(m*.25),4.),floor(m*.0625))-1.5;
    bool moving=vmBatch>6.5;
    vec3 p=mix(at,skyAt(),u*u)+qrot(qaxis(vec3(0.,1.,0.),vmT+i),d)*(moving?.036:.076);
    gem(p,moving?.024:.035,vec3(0.,.19*u,0.),moving?.94:.19+.44*step(4.4,dot(d,d)),0.,
        moving?1.:.4*u,dg);
}
