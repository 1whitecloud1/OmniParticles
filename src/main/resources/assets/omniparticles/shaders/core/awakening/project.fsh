#version 150
uniform sampler2D Sampler0;
uniform float Opacity;
in vec2 texCoord;
out vec4 fragColor;
void main(){
    vec3 color=texture(Sampler0,texCoord).rgb;
    fragColor=vec4(color,Opacity);
}
