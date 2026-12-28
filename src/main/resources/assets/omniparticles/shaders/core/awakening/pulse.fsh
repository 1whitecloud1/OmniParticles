#version 150
in vec2 uv;
in vec3 energy;
out vec4 fragColor;
void main(){
    vec2 d=abs(uv);
    float brightness=(1.-smoothstep(.1,1.,d.y+.44*d.x))*(1.-smoothstep(.45,1.,d.x));
    fragColor=vec4(energy*brightness,0.);
}
