package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import com.whitecloud233.modid.omniparticles.forms.PuddleFlow;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Original puddle_fx.py surface sampler and packed words. It reads the
 * presentation footprint, not real blocks and not an arbitrary radius. */
public final class PuddleVariantVisuals {
    public static final int MODE = 16;
    private static final int FIRST_SLOT = 0x4840;
    private static final int SLOTS = 11;
    private static final Comparator<BlockPos> LEX = Comparator.<BlockPos>comparingInt(pos -> pos.getX())
            .thenComparingInt(pos -> pos.getY()).thenComparingInt(pos -> pos.getZ());
    private PuddleVariantVisuals() {}

    public static Element exactRecipe(ServerPlayer p) {
        return ElementLoadout.free(p) ? null : ElementLoadout.equipped(p).orElse(null);
    }

    public static boolean solid(Element recipe) {
        return recipe==Element.STORM || recipe==Element.PULSE || recipe==Element.AMBER;
    }

    public static int height(int depth,boolean solid) {
        return solid || depth>=8 ? 8 : Math.max(1,(int)Math.round((8-depth)*8/9d));
    }

    public static boolean update(ServerPlayer p,int slot,BlockPos anchor,List<PuddleFlow.Cell> cells,
                                 Element recipe,boolean unoverlaid,int remainingTicks) {
        if (slot<0 || slot>1 || remainingTicks<=0) return false;
        var sample = unoverlaid ? encode(anchor,cells,recipe) : null;
        if (sample == null) return false;
        boolean sent = BedrockFxWire.track(p,FIRST_SLOT+slot,MODE,sample.parameter,Vec3.atBottomCenterOf(anchor),
                sample.a,sample.b,sample.c,Math.min(45,remainingTicks)/20f,true);
        if (recipe==Element.LANTERN && slot==0 && p.level().getGameTime()%8<4) lamps(p,cells);
        return sent;
    }

    public static void stop(ServerPlayer p,int slot) {
        if (slot>=0 && slot<=1) BedrockFxWire.stop(p,FIRST_SLOT+slot);
    }

    /** Source Footprint.shimmer: one successive, arrived pool cell per 45 script ticks. */
    public static void ambient(ServerPlayer p,List<PuddleFlow.Cell> cells,Element recipe,long now,long age) {
        if (now%30!=0 || recipe==null) return;
        var motif=switch (recipe) {
            case STEAM -> VariantVisuals.Motif.GEYSER_PILLAR;
            case LANTERN -> VariantVisuals.Motif.LOTUS_LANTERN;
            case WATER -> VariantVisuals.Motif.HYDRO_VORTEX;
            case AMBER -> VariantVisuals.Motif.PRISM_TALISMAN;
            default -> null;
        };
        if(motif==null)return;
        var points=cells.stream().filter(c -> age+1 >= c.arrival()/2d).toList();
        if(points.isEmpty())return;
        BlockPos cell=points.get(Math.floorMod(now/30,points.size())).pos();
        // The original ambient bursts are silent, quarter-power and not aimed.
        VariantVisuals.burst(p,recipe,motif,Vec3.atBottomCenterOf(cell),null,.85,.25,false);
    }

    /** Up to 11 exposed cells nearest the authored spiral; each small footprint
     * may contribute the same ordered list twice. Exact integer words < 2^24. */
    public static Packed encode(BlockPos anchor,List<PuddleFlow.Cell> cells,Element recipe) {
        if (recipe==null || cells.isEmpty()) return null;
        var occupied = new HashSet<BlockPos>();
        cells.forEach(cell->occupied.add(cell.pos()));
        var exposed = cells.stream().filter(c -> !occupied.contains(c.pos().above())
                && Math.abs(c.pos().getX()-anchor.getX()) <= 40 && Math.abs(c.pos().getZ()-anchor.getZ()) <= 40
                && c.pos().getY()<=anchor.getY() && c.pos().getY()>=anchor.getY()-32
                && c.depth()>=0 && c.depth()<=8).toList();
        if (exposed.isEmpty()) return null;
        List<PuddleFlow.Cell> left = new ArrayList<>(exposed);
        var first = left.stream().min(Comparator.<PuddleFlow.Cell>comparingDouble(c-> c.pos().distSqr(anchor))
                .thenComparing(PuddleFlow.Cell::pos,LEX)).orElseThrow();
        BlockPos center = first.pos();
        left.remove(first);
        var chosen = new ArrayList<PuddleFlow.Cell>();
        chosen.add(first);
        double extent = Math.sqrt(exposed.stream().mapToDouble(c->horizontal(c.pos(),center.getX(),center.getZ())).max().orElse(0));
        while (!left.isEmpty() && chosen.size()<SLOTS) {
            int n = chosen.size();
            double r=extent*Math.sqrt((n+.5)/SLOTS), a=n*2.39996;
            double x=center.getX()+Math.cos(a)*r,z=center.getZ()+Math.sin(a)*r;
            var next = left.stream().min(Comparator.<PuddleFlow.Cell>comparingDouble(c->horizontal(c.pos(),x,z))
                    .thenComparing(PuddleFlow.Cell::pos,LEX)).orElseThrow();
            chosen.add(next);
            left.remove(next);
        }
        var surface = new HashSet<BlockPos>();
        exposed.forEach(cell -> surface.add(cell.pos()));
        int r=4;
        outer: for (int k=1;k<=4;k++) for (int z=-k;z<=k;z++) for (int x=-k;x<=k;x++) {
            if (x*x+z*z<=k*k && !surface.contains(center.offset(x,0,z))) { r=k-1; break outer; }
        }
        var words = new float[12];
        for (int i=0;i<Math.min(SLOTS,chosen.size()*2);i++) {
            var selected = chosen.get(i%chosen.size());
            int x=selected.pos().getX()-anchor.getX(), y=selected.pos().getY()-anchor.getY(), z=selected.pos().getZ()-anchor.getZ();
            words[i]=1+(x+40)+128*(z+40)+16384*(-y)+1048576*(height(selected.depth(),solid(recipe))-1);
        }
        return new Packed(VariantVisuals.coatCode(recipe)+8*r,
                java.util.Arrays.copyOfRange(words,0,4),java.util.Arrays.copyOfRange(words,4,8),java.util.Arrays.copyOfRange(words,8,12));
    }

    private static double horizontal(BlockPos point,double x,double z) {
        double xx=point.getX()-x,zz=point.getZ()-z;
        return xx*xx+zz*zz;
    }

    private static void lamps(ServerPlayer p,List<PuddleFlow.Cell> cells) {
        var points=cells.stream().map(PuddleFlow.Cell::pos).toList();
        var x=Comparator.<BlockPos>comparingInt(pos -> pos.getX()).thenComparing(LEX);
        var z=Comparator.<BlockPos>comparingInt(pos -> pos.getZ()).thenComparing(LEX);
        var edges=List.of(points.stream().max(x).orElseThrow(),points.stream().min(x).orElseThrow(),points.stream().max(z).orElseThrow());
        for (int i=0;i<edges.size();i++) {
            var pos=edges.get(i);
            if (!edges.subList(0,i).contains(pos)) VariantObjects.stationary(p,VariantObjects.Style.LOTUS,i,Vec3.atBottomCenterOf(pos).add(0,1,0),1,24);
        }
    }

    public record Packed(int parameter,float[] a,float[] b,float[] c) {}
}
