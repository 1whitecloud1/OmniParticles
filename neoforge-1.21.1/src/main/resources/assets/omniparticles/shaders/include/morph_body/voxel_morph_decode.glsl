// Each face has its own packed UV tile. Its quadrants distinguish the four
// corners regardless of the coordinate system of the incoming skinned mesh.
void decodeParticleVertex(vec2 packedUV, out float id, out float face, out vec3 corner) {
    vec2 grid = packedUV * FACE_SLOTS_PER_ROW;
    float slot = dot(floor(grid), vec2(1.0, FACE_SLOTS_PER_ROW));
    id = floor(slot / FACES_PER_PARTICLE);
    face = mod(slot, FACES_PER_PARTICLE);
    vec2 side = step(vec2(0.5), fract(grid)) * 2.0 - 1.0;
    if      (face == 0.0) corner = vec3( side.x,   -1.0,  side.y); // down
    else if (face == 1.0) corner = vec3( side.x,    1.0, -side.y); // up
    else if (face == 2.0) corner = vec3( side.x, -side.y,   -1.0); // north
    else if (face == 3.0) corner = vec3(-side.x, -side.y,    1.0); // south
    else if (face == 4.0) corner = vec3(   -1.0, -side.y, -side.x); // west
    else                  corner = vec3(    1.0, -side.y,  side.x); // east
}
