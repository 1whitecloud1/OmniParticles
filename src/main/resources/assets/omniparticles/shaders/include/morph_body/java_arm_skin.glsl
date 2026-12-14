// Keep the canonical four columns and grain IDs. Slim compresses the rendered arm
// towards its inside edge (+/-4), leaving the shoulder attached to the torso.
void javaArmShape(inout Grain g) {
    if(BodyArms.x!=3. || (g.part!=2. && g.part!=3.))return;
    float inside=g.part==2.?4.:-4.;
    g.rest.x=inside+(g.rest.x-inside)*.75;
    g.halfSize.x*=.75;
}

// Always address the original numbered cell, never the travelling / rotated position.
// Source face IDs: bottom, top, front (-Z), back, -X, +X. Java layers are not mirrored.
vec2 javaSkinUV(Grain g, float face) {
    if(BodyArms.x<2.5 || (g.part!=2. && g.part!=3.))return skinUV(g.part,face,g.rest);
    vec2 origin=g.part==2.?vec2(32.,48.):vec2(40.,16.);
    float w=BodyArms.x;
    float x=floor((mod(g.localId,4.)+.5)*.25*w);
    float y=11.-floor(g.localId/16.);
    float z=mod(floor(g.localId/4.),4.);
    vec2 texel;
    if(face==0.)texel=vec2(4.+w+x,3.-z);
    else if(face==1.)texel=vec2(4.+x,3.-z);
    else if(face==2.)texel=vec2(4.+x,4.+y);
    else if(face==3.)texel=vec2(8.+2.*w-1.-x,4.+y);
    else if(face==4.)texel=vec2(3.-z,4.+y);
    else texel=vec2(4.+w+z,4.+y);
    return (origin+texel+.5)/64.;
}
