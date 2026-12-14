// Secondary masks are baked on the same bones as the underlying coat.
// The material index shares the low three bits used for nautilus armour.
void entityGear(float slot, Motion m, float mask, inout vec3 point, inout vec3 halfSize, inout vec3 ink) {
    if (mask < .5) return;
    float material = mod(m.landingSlide.y, 8.);
    if (slot == E_BEE) {
        if (material > .5) halfSize = vec3(0.);
        return;
    }
    if (slot == E_DONKEY || slot == E_MULE || slot == E_LLAMA || slot == E_TRADER_LLAMA) {
        bool equine = slot == E_DONKEY || slot == E_MULE;
        float lift = equine ? smoothstep(11.6,13.6,point.y) : smoothstep(14.5,17.4,point.y);
        point.y += .27*lift*material;
        point.x += .14*sign(point.x)*lift*material;
        return;
    }
    if (material < .5 || (slot != E_HORSE && slot != E_WOLF)) return;
    vec3 color = vec3(.61,.34,.20);
    if (slot == E_WOLF) color = vec3(.79,.51,.40);
    else if (material > 5.5) color = vec3(.31,.25,.34);
    else if (material > 4.5) color = vec3(.20,.89,.89);
    else if (material > 3.5) color = vec3(1.,.80,.24);
    else if (material > 2.5) color = vec3(.81,.84,.89);
    else if (material > 1.5) color = vec3(.82,.45,.29);
    float edge = smoothstep(.87,1.,abs(sin(point.y*1.35)));
    ink = mix(color*(.76+.32*ink.r),color*.56,edge*.55);
    halfSize *= 1.035;
}
