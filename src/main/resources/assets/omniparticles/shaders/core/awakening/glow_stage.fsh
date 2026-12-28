#version 150
#define VM_FIRST
uniform sampler2D Sampler0;
uniform vec4 SourceSize;
in vec2 texCoord;
#define uv texCoord
out vec4 fragColor;
#moj_import <omniparticles:awakening/stage_bloom.glsl>
