// 全息离散. Champagne dusk over a mirror of still water. Colour belongs to the angle of a
// prism, never to a lamp: rose, aqua and pale gold only appear where light is split.
const vec3 ECHO_ROSE=vec3(.82,.37,.38),ECHO_PEARL=vec3(.92,.82,.72),ECHO_AQUA=vec3(.27,.68,.71);
const vec3 ECHO_GOLD=vec3(1.,.70,.35),ECHO_SLATE=vec3(.017,.026,.043);
vec3 nacre(float x){
    x=fract(x)*5.;
    float f=fract(x);
    f=f*f*(3.-2.*f);
    if(x<1.)return mix(ECHO_ROSE,ECHO_PEARL,f);
    if(x<2.)return mix(ECHO_PEARL,ECHO_AQUA,f);
    if(x<3.)return mix(ECHO_AQUA,ECHO_PEARL,f);
    if(x<4.)return mix(ECHO_PEARL,ECHO_GOLD,f);
    return mix(ECHO_GOLD,ECHO_ROSE,f);
}
