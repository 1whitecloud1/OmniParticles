// The proxy travels with the centre of the flight. Work in model pixels relative to its start.
vec3 transferVertex(bool squeeze, vec3 vertex, vec3 center, vec3 seed, vec3 route,
                    vec3 opening, float depth, float progress) {
    if (!squeeze) {
        float phase=smoothstep(0.,1.,(progress-.24*seed.x)/.76);
        float arc=sin(3.141593*phase);
        return vertex+route*(phase-progress)+arc*vec3(9.*sin(seed.y*TAU+phase*TAU),
                                                      5.+12.*seed.z,9.*cos(seed.y*TAU+phase*TAU));
    }
    float t=clamp((progress-.34*seed.x)/.66,0.,1.);
    float gather=smoothstep(0.,.40,t), crossGate=smoothstep(.40,.60,t), emerge=smoothstep(.60,1.,t);
    vec3 normal=normalize(vec3(route.x,0.,route.z));
    vec3 side=vec3(-normal.z,0.,normal.x);
    vec3 lane=opening+normal*(crossGate-.5)*depth+side*(seed.y-.5)*.45;
    lane.y+=(seed.z-.5)*.45;
    vec3 grain=mix(mix(center,lane,gather),center+route,emerge);
    float width=mix(1.,.14,gather*(1.-emerge));
    return grain-route*progress+(vertex-center)*width;
}