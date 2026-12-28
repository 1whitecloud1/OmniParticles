#version 150
in vec3 Position;
in vec2 UV0;
out vec2 texCoord;
#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
void main(){
    float id,face;vec3 corner;
    decodeParticleVertex(UV0,id,face,corner);
    texCoord=.5+.5*corner.xz;
    gl_Position=face==0.?vec4(corner.xz+Position.xy,0.,1.):vec4(3.,3.,2.,1.);
}
