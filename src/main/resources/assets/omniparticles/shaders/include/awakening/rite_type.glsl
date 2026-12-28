// Inscriptions are dot matrices of grains, three wide and five high. i counts dots row by row.
float digitDot(float digit,float i){
    float code=digit<.5?31599.:digit<1.5?11415.:digit<2.5?29671.:digit<3.5?29647.:digit<4.5?23497.:
               digit<5.5?31183.:digit<6.5?31215.:digit<7.5?29257.:digit<8.5?31727.:31695.;
    return mod(floor(code/floor(exp2(14.-i)+.5)),2.);
}
vec2 digitAt(float i){return vec2(mod(i,3.)-1.,2.-floor(i/3.));}
