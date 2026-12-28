// Read at LOD zero even inside divergent branches. The actual input size can be odd.
#define lookAt(map,at) textureLod(map,at,0.)
#define sizeOf(map) vec2(textureSize(map,0))
vec3 roughLight(vec3 c){return c*c*(.68+.32*c);}
