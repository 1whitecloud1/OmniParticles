#version 150
#define VM_FIELD
#define VM_IDLE
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;
uniform vec4 Score, Lighting, Strike, Depth;
in vec2 texCoord;
#define uv texCoord
uniform float Opacity;
out vec4 fragColor;
float linearDepth(float z){return Depth.y/max(.000001,Depth.x-z);}
#moj_import <omniparticles:awakening/stage_post.glsl>
