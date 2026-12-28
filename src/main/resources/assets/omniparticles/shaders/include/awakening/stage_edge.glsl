// Multisampled edges of the alpha-tagged scene in Sampler1. There the average of two encodings
// means nothing: read alone, a dark line before a bright sky gets a white rim. The neighbours know
// both colours. a: the side with the lowest code, ours; b: the one with the highest, the game's.
// Needs voxel_morph_stage_tap.h.
void edgeSides(vec2 at,vec2 px,vec4 v,out vec4 a,out vec4 b){
    a=v;
    b=v;
    for(int i=0;i<4;i++){
        vec4 w=lookAt(Sampler1,at+px*(i==0?vec2(1.,0.):i==1?vec2(-1.,0.):i==2?vec2(0.,1.):vec2(0.,-1.)));
        if(w.a<a.a)a=w;
        if(w.a>b.a)b=w;
    }
}
