// Grains of light, the particle of the wings, claws and halos: a rhombus that always faces the
// camera and lights itself. A grain never fades by alpha. It grows narrow, and far away the grains
// thin out instead of shimmering. Inks are display colours; a power above one is light that the
// caster's bloom picks up. dg runs over the corners of one quad of the shared mesh.
float flakeSeed;
vec3 unfilm(vec3 y){
    vec3 a=2.51-2.43*y,b=.59*y-.03;
    return (b+sqrt(b*b+.56*a*y))/(2.*a);
}
// `along` is half of the streak as a vector in space, zero for a diamond standing on its corner.
void flake(vec3 p,float size,float thin,vec3 along,vec3 ink,float power,float cut,vec2 dg){
    vec3 d=fromEye(p);
    float z=dot(d,axisZ);
    if(z<.12||size<.0003)return;
    float px=z*.00185/focal,least=px*1.1;
    // Never a plate in front of the lens.
    size=min(size*smoothstep(.10,1.3,z),px*30.);
    if(size<least){
        if(flakeSeed*least>size)return;
        size=least;
    }
    vec3 V=-d/length(d),major=axisY*size,minor=axisX*size*thin;
    if(dot(along,along)>.000001){
        vec3 s=along-V*dot(along,V);
        float wide=length(s);
        vec3 u=wide>.0001?s/wide:axisY;
        major=u*max(size,wide);
        minor=cross(V,u)*size*thin;
    }
    vec2 r=.5*vec2(dg.x+dg.y,dg.y-dg.x);
    gl_Position=clipOf(p+major*r.x+minor*r.y);
    vQuad=vec4(r,cut,min(length(major),32.*px)/size);
    // Below white the inverse of the film curve stays tame, so the bloom keeps the hue of the ink.
    vRGB=vec4(unfilm(pow(clamp(ink,0.,1.),vec3(2.2))*.84)*power,size/px);
}
// Once in a while a grain turns its face to the light. One in `rare` takes part.
float glint(float seed,float rate,float rare){
    return max(0.,1.-abs(fract(vmT*rate+seed*17.)-.5)*9.)*step(fract(seed*31.7),rare);
}
// Head of light with a tail, running along a path of length one.
float comet(float run,float sharp){return pow(fract(run),sharp);}
