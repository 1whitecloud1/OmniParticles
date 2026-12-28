// What a surface of the main world can reflect. Only daylight is known: sky above, haze at the
// horizon, meadow below.
vec3 arenaAir(vec3 d,float day){
    vec3 low=mix(vec3(.030,.040,.078),vec3(.60,.72,.88),day),top=mix(vec3(.006,.010,.026),vec3(.12,.26,.62),day);
    vec3 ground=mix(vec3(.004,.006,.007),vec3(.060,.085,.036),day);
    return d.y>0.?mix(low,top,sqrt(sat(d.y))):mix(low*.45,ground,smoothstep(0.,.2,-d.y));
}
float arenaKey(float day){return mix(.24,.86,day);}
