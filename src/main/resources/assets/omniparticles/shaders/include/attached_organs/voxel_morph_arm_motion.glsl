// Time in 30 Hz script ticks. A short compression, a slower rebound and a small settling echo.
float armPulse(float t, float peak, float width) {
    return 1.-smoothstep(0.,width,abs(t-peak));
}
float armBounce(float t) {
    return armPulse(t,.55,1.25)-.54*armPulse(t,3.2,1.8)+.18*armPulse(t,5.9,1.5);
}
float armThrust(float t) {
    return -.28*armPulse(t,1.1,1.1)+smoothstep(1.1,3.3,t)*(1.-smoothstep(4.2,7.8,t))
           -.21*armPulse(t,7.8,1.6)+.09*armPulse(t,10.,1.4);
}

// A stride is one left/right pair. Elbow leads, wrist trails, load transfers twice.
vec3 armGait(Motion m, float weight) {
    float stride=m.stride-.15*weight;
    return vec3(sin(stride),sin(stride-.38-.33*weight),
                .5-.5*cos(2.*stride-.7))*m.speed;
}
