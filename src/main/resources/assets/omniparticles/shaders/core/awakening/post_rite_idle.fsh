#version 150
#define VM_IDLE
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler3;
uniform vec4 Score, Lighting, Strike;
in vec2 texCoord;
#define uv texCoord
uniform float Opacity;
out vec4 fragColor;
#moj_import <omniparticles:awakening/rite_post.glsl>
