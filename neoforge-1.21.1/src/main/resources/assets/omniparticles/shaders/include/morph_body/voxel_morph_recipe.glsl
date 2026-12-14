// One palette per infusion recipe, shared by bodies, bursts, detached objects and pools.
// recipe: 1 steam, 2 storm, 3 pulse, 4 lantern, 5 water, 6 amber, anything else pearl.
// tone: 0 shadow, 1 base, 2 highlight, 3 emissive accent.
vec3 recipeTone(float recipe, float tone) {
    vec3 a, b, c, d;
    if (recipe<1.5)      {a=vec3(.19,.36,.60); b=vec3(.45,.74,.95); c=vec3(.91,.98,1.);  d=vec3(1.,.52,.18);}
    else if (recipe<2.5) {a=vec3(.10,.08,.19); b=vec3(.25,.19,.50); c=vec3(.60,.46,1.);  d=vec3(.82,.96,1.);}
    else if (recipe<3.5) {a=vec3(.05,.36,.40); b=vec3(.19,.79,.62); c=vec3(.74,1.,.85);  d=vec3(1.,.30,.43);}
    else if (recipe<4.5) {a=vec3(.09,.25,.21); b=vec3(.24,.54,.31); c=vec3(.68,.86,.40); d=vec3(1.,.85,.42);}
    else if (recipe<5.5) {a=vec3(.03,.15,.38); b=vec3(.05,.43,.75); c=vec3(.27,.84,.91); d=vec3(.90,.99,1.);}
    else if (recipe<6.5) {a=vec3(.60,.25,.05); b=vec3(.95,.57,.09); c=vec3(1.,.85,.38);  d=vec3(.70,.43,1.);}
    else                 {a=vec3(.40,.42,.52); b=vec3(.68,.70,.80); c=vec3(.94,.95,1.);  d=vec3(.82,.88,1.);}
    return tone<.5 ? a : tone<1.5 ? b : tone<2.5 ? c : d;
}
// Shadow to base to highlight as x runs from 0 to 1.
vec3 recipeRamp(float recipe, float x) {
    x=clamp(x,0.,1.)*2.;
    return x<1. ? mix(recipeTone(recipe,0.),recipeTone(recipe,1.),x)
                : mix(recipeTone(recipe,1.),recipeTone(recipe,2.),x-1.);
}
// Which grains play a special part. The id is scrambled because the base poses already
// place grains by grain.seed; selecting on the same numbers would carve a visible wedge.
vec3 moteSeed(float id) {
    return grainSeed(mod(id*619.+227.,1728.)+2311.);
}
float easeOut(float x) {
    x=1.-clamp(x,0.,1.);
    return 1.-x*x*x;
}
// Ease out with a small overshoot.
float easeBack(float x) {
    x=clamp(x,0.,1.)-1.;
    return 1.+2.7*x*x*x+1.7*x*x;
}
float bell(float x, float width) {
    float y=x/width;
    return exp(-y*y);
}
// Jagged wave in -1.5..1.5 for lightning.
float zigzag(float x) {
    return abs(fract(x)-.5)*4.-1.+.5*(abs(fract(x*2.71+.31)-.5)*4.-1.);
}
// A double thump once every 1.1 seconds.
float thump(float time) {
    float x=fract(time*.9);
    return bell(x-.10,.055)+.6*bell(x-.28,.065);
}
