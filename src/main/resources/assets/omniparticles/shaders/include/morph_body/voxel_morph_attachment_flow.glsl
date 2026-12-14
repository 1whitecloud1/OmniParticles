// The same numbered cells leave both body meshes, including during a morph.
// Mirrors particle_layout.ATTACHMENT_SOURCES. The chest rule stays outside the
// heart, and the back of the head never takes the brow or the central column.
float attachmentSource(Grain g) {
    if (g.part==0.) {
        float row=floor(g.localId/8.);
        return abs(g.rest.x)>1. && g.rest.z>0. && abs(g.rest.y-28.)<3. &&
               mod(g.localId+row+floor(row/8.),2.)==0. ? 64. : 0.;
    }
    float y=floor(g.rest.y+.001);
    if (y>14. && y<23. && mod(y,3.)==0.) return 0.;
    if (g.part==3.) return 4096.;
    if (g.part==1. && abs(g.rest.x)>(g.rest.z>1.?1.:(g.rest.z< -1.?3.:2.))) return 1.;
    return 0.;
}

// Model-space height, back and side at the end of a stream. Only evaluated
// for moving cells. The attachment mesh uses the interpolated socket itself.
vec3 flowPivot(float form, float tile) {
    if (form==1.) return vec3(21.4,2.8,7.2);
    if (form==3.) return vec3(13.,4.,7.);
    if (form==6.) return vec3(16.,1.,4.);
    if (tile==0. || tile==18.) return vec3(12.,7.8,8.);
    if (tile==6. || tile==9.) return vec3(1.8,1.,4.);
    if (tile==1. || tile==15.) return vec3(8.,5.5,5.5);
    if (tile==2.) return vec3(2.2,1.5,1.6);
    if (tile==3. || tile==7. || tile==8.) return vec3(17.,.5,6.);
    if (tile==4. || tile==11. || tile==17.) return vec3(4.,2.,4.);
    return vec3(14.,3.,6.);
}

// Returns -1 for transferred cells, 0 for ordinary skin, or a travelling glint.
// Start from the posed vertex, so walking, falling and the ribbon trail all feed
// the stream. Playing the same path backwards fits each cell into its own gap.
float feedAttachment(Grain g, float loans, float form, float tile, float size,
                     vec3 center, inout vec3 vertex, out vec3 ink) {
    ink=vec3(0.);
    float slot=attachmentSource(g);
    if (slot==0.) {
        // Fold the three surviving rows into a shoulder cuff, never a second hand.
        if (form==1. && g.part==3.) {
            float fold=smoothstep(.09,.69,floor(loans/4096.)/63.);
            vec3 cuff=vec3(g.rest.x-.45,21.6+(g.rest.y-18.5)*.32,g.rest.z);
            vertex+=fold*(cuff*size-center);
        }
        return 0.;
    }
    float progress=mod(floor(loans/slot),64.)/63.;
    if (progress<=0.) return 0.;
    if (progress>=.78) return -1.;
    bool arm=slot==4096., halo=slot==64.;
    float side=sign(g.rest.x);
    float delay=.26*g.seed.x+.14*(arm?(g.rest.y-12.)/12.:1.-abs(g.rest.x)*.25);
    float k=smoothstep(delay,delay+.37,progress);
    if (k<=0.) return 0.;
    if (k>=1.) return -1.;
    vec3 pivot=flowPivot(form,tile);
    vec3 goal=vec3(side*3.5,pivot.x+1.,pivot.y+1.6);
    vec3 bend=vec3(side*(4.+g.seed.y*3.),3.,5.);
    ink=vec3(.35,.87,1.);
    if (arm) {
        goal=vec3(-pivot.z-2.8,pivot.x+.25,-.7);
        bend=vec3(-3.-3.*g.seed.z,1.+g.seed.z*2.,-3.-g.seed.y*6.);
        ink=vec3(1.,.62,.27);
    } else if (halo) {
        goal=vec3(side*1.6,pivot.x+6.5,pivot.y+4.);
        bend=vec3(side*(5.+g.seed.y*4.),6.+g.seed.z*3.,1.);
        ink=vec3(1.,.88,.46);
    }
    float arc=4.*k*(1.-k);
    vec3 path=goal*size-center;
    vec3 offset=vertex-center;
    vec3 tangent=normalize(path+bend*(4.-8.*k)*size+vec3(.001));
    vec3 point=center+path*k+arc*bend*size;
    point.y=max(point.y,.4*size);
    float keep=1.-smoothstep(.65,1.,k);
    offset=offset*(1.-arc*(.49+.22*g.seed.z))+tangent*sign(dot(tangent,offset))*arc*size*.56;
    vertex=point+offset*keep;
    return arc*(.56+.36*g.seed.y);
}
