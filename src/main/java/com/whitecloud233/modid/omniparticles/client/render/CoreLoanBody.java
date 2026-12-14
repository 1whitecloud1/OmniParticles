package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.combat.CombatLook;
import java.util.BitSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ShaderInstance;

/** Implements Bedrock CORE_LOAN without swapping a coated human for the fallback skin.
 * The usual loan is a constant prefix. With sockets or a wound, use the real server IDs
 * instead; exact socket feed/split rendering remains the attachment program's job. */
public final class CoreLoanBody {
    private record Packed(BitSet mask,int mode,float[] words) {}
    private static final Map<AbstractClientPlayer,Packed> PACKED=new WeakHashMap<>();
    public record Draw(long serial,int coat,int mode,int hidden) {}
    private static final boolean QA=Boolean.getBoolean("omniparticles.nativeQa");
    private static final Map<AbstractClientPlayer,Draw> DRAWS=new WeakHashMap<>();
    private static long serial;
    private CoreLoanBody() {}
    static boolean active(CombatLook.Payload gear) { return gear!=null&&!gear.coreMask().isEmpty(); }
    public static Draw lastDraw(AbstractClientPlayer p) { return DRAWS.get(p); }

    static void bind(ShaderInstance shader,AbstractClientPlayer p,CombatLook.Payload gear,int coat) {
        BitSet mask=gear==null?null:gear.coreMask();
        int mode=0;
        if(mask!=null&&!mask.isEmpty()) {
            Packed entry=PACKED.get(p);
            if(entry==null||entry.mask()!=mask) {
                mode=mask.nextClearBit(0)==240&&mask.length()==240?1:2;
                entry=new Packed(mask,mode,mode==1?null:ShaderGrainMask.words(mask));
                PACKED.put(p,entry);
            }
            mode=entry.mode();
            if(mode==2)shader.safeGetUniform("BodyClaimWords").set(entry.words());
        }
        shader.safeGetUniform("BodyClaimMode").set((float)mode);
        if(QA)DRAWS.put(p,new Draw(++serial,coat,mode,mask==null?0:mask.cardinality()));
    }

    static void clear(ShaderInstance shader){shader.safeGetUniform("BodyClaimMode").set(0f);}
    static void logout(){PACKED.clear();DRAWS.clear();}
}
