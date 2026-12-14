package com.whitecloud233.modid.omniparticles.mixin;

import com.whitecloud233.modid.omniparticles.combat.MobDamageBridge;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observation only; do not alter the damage result, iframe, actor or drop. */
@Mixin(LivingEntity.class)
abstract class MobPaidDamageMixin {
    @Inject(method="hurt",at=@At("HEAD"))
    private void omniMobBeforeDamage(DamageSource source,float amount,CallbackInfoReturnable<Boolean> ci){
        MobDamageBridge.before((LivingEntity)(Object)this,source);
    }
    @Inject(method="hurt",at=@At("RETURN"))
    private void omniMobAfterDamage(DamageSource source,float amount,CallbackInfoReturnable<Boolean> ci){
        MobDamageBridge.after((LivingEntity)(Object)this,source,ci.getReturnValueZ());
    }
}
