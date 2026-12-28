#version 150
#define VM_UP
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
#define Sampler3 Sampler1
uniform vec4 SourceSize;
in vec2 texCoord;
#define uv texCoord
out vec4 fragColor;
#moj_import <omniparticles:awakening/stage_bloom.glsl>
