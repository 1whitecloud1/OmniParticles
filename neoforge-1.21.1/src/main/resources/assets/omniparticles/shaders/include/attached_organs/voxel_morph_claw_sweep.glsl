// Only the ten-tick tap attack. No additional hold time or second attack.
// The stored stroke has 256 samples. The half-tick clock also supports old poses.
float swipeClock(float halfTime, float stroke) {
    return stroke>0. ? stroke*10. : halfTime;
}

float sweepAngle(float t) {
    return -1.27-.49*armPulse(t,1.15,1.15)+2.60*clawPass(t)
          +.22*armPulse(t,5.24,.94)-.24*armPulse(t,6.35,1.12)
          -2.23*smoothstep(6.38,9.65,t);
}

// Compression ahead of release, then a decaying spring starting at the far stop.
float swipeSpring(float t) {
    return armPulse(t,5.45,1.05)-.61*armPulse(t,6.94,1.18)
          +.31*armPulse(t,8.30,.98)-.12*armPulse(t,9.36,.64);
}

Arm swipeArm(Arm start, Arm ready, float t) {
    float coil=armPulse(t,1.20,1.20), fling=armPulse(t,3.48,1.76);
    float spring=swipeSpring(t), turn=sweepAngle(t);
    float pull=armPulse(t,7.60,1.75);
    // Swing each segment about its parent. The elbow leads on the way out,
    // reverses first, and draws the wrist around the body on the way back.
    float lead=.38*fling-.32*spring-.31*pull;
    float reach=1.-.30*coil+.26*fling-.22*spring-.30*pull;
    float rise=-4.2*coil+4.4*clawPass(t)-2.9*spring;
    vec3 e=CLAW_ROOT+flatSwing(turn+lead)*(11.8*reach)+vec3(0.,-1.7+.55*rise,0.);
    vec3 w=e+flatSwing(turn)*(15.2*reach)+vec3(0.,-2.3+.65*rise,0.);
    vec3 h=w+flatSwing(turn-1.18*lead)*6.+vec3(0.,-.45-1.6*swipeSpring(t-.32),0.);
    float curl=.12+.93*coil+.86*armPulse(t,5.88,1.22)+.52*pull;
    Arm arc=armOf(e,w,h,curl,1.,0.);
    Arm sweep=armBlend(start,arc,smoothstep(0.,2.15,t));
    sweep=armBlend(sweep,ready,smoothstep(6.24,9.38,t));
    // Wrist dips past rest and lifts once, with zero offset and speed at tick 10.
    float settle=-2.35*armPulse(t,8.76,1.11)+.88*armPulse(t,9.57,.43);
    sweep.w.y+=settle;
    sweep.h.y+=1.3*settle;
    return sweep;
}

vec3 swipeHand(vec3 p, float t, float windup) {
    // A bending wave runs from knuckle to tip. Preserve volume under stretch.
    float tip=smoothstep(1.,18.,p.x);
    float local=t-.52*tip;
    float release=1.-smoothstep(0.,1.8,t);
    float fromCharge=-.16*armPulse(windup,1.6,1.6)+.11*armPulse(windup,5.,2.);
    float flex=fromCharge*release-.29*armPulse(local,1.12,1.12)
               +.34*armPulse(local,3.35,1.61)-.32*swipeSpring(local);
    float fade=1.-smoothstep(9.,10.,t);
    float stretch=1.+flex*fade;
    p*=vec3(stretch,vec2(inversesqrt(stretch)));
    p.z+=tip*fade*(-2.7*armPulse(local,3.15,1.85)+3.4*swipeSpring(local));
    return p;
}

void swipeView(float t, float windup, inout float turned, inout float size, inout vec2 shift) {
    float coil=armPulse(t,1.16,1.16), fling=armPulse(t,3.50,1.72);
    float spring=swipeSpring(t);
    float arc=smoothstep(0.,1.75,t)*(1.-smoothstep(6.1,9.55,t));
    float carry=(windup/18.)*(1.-smoothstep(0.,2.,t));
    turned=.39*sweepAngle(t)*arc+.12*spring;
    size=1.+.30*carry-.15*coil+.12*fling-.12*spring;
    shift+=vec2(.04)*carry+vec2(-.04,-.08)*coil+vec2(-.10,.03)*fling+
           vec2(-.095,.105)*spring+vec2(.044,-.065)*armPulse(t,8.82,1.12);
    // Keep the compression and first rebound in sight as the wrist turns down.
    shift.y+=.40*smoothstep(3.75,5.,t)*(1.-smoothstep(6.12,7.64,t));
}
