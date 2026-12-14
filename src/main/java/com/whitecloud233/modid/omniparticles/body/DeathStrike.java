package com.whitecloud233.modid.omniparticles.body;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import com.whitecloud233.modid.omniparticles.combat.HealthDamage;

/** Read only: preserve the actual fatal damage direction, pre-death velocity and lost red hearts. */
@net.neoforged.fml.common.EventBusSubscriber(modid=Omniparticles.MODID)
public final class DeathStrike {
    private DeathStrike() {}
    private record Sample(WeakReference<DamageSource> source,long tick,Vec3 velocity,Vec3 impulse) {}
    record Motion(Vec3 velocity,Vec3 impulse) {}
    private static final Map<ServerPlayer,Sample> FATAL=new WeakHashMap<>();

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void finalDamage(LivingDamageEvent.Pre e) {
        if(!(e.getEntity() instanceof ServerPlayer p) || HealthDamage.amount(e)<=0 || HealthDamage.amount(e)<p.getHealth()) return;
        float force=Math.min(1f,.38f+Math.min(p.getHealth(),HealthDamage.amount(e))*.09f);
        FATAL.put(p,new Sample(new WeakReference<>(e.getSource()),p.level().getGameTime(),p.getDeltaMovement(),
                away(p,e.getSource(),true).scale(force)));
    }
    static Motion at(ServerPlayer p,DamageSource source) {
        var s=FATAL.remove(p);
        if(s!=null&&s.source().get()==source&&p.level().getGameTime()-s.tick()<=2)
            return new Motion(s.velocity(),s.impulse());
        return new Motion(p.getDeltaMovement(),away(p,source,false).scale(.65));
    }
    private static Vec3 away(ServerPlayer p,DamageSource source,boolean mark) {
        var direct=source.getDirectEntity();
        if(direct instanceof Projectile projectile && projectile.getDeltaMovement().lengthSqr()>.0001)
            return projectile.getDeltaMovement().normalize();
        var point=source.getSourcePosition();
        if(point!=null&&!point.equals(p.position()))return p.position().subtract(point).normalize();
        // The source hurt context uses towards=(0,0,-1) when there is no attacker.
        // If no damage mark exists, the source death-only path has no fallback impulse.
        return mark?new Vec3(0,0,1):Vec3.ZERO;
    }
}
