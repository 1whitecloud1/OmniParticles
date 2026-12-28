package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.combat.OrganTelemetry.WingPhase;
import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import net.minecraft.resources.ResourceLocation;
import com.whitecloud233.modid.omniparticles.tuning.Tuning;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Wings own their slots and movement, not collision box, flight permissions or main combat selection. */
final class OrganWing {
    private static final String NAME = "wings";
    private static final ResourceLocation BARE_SPEED = ResourceLocation.fromNamespaceAndPath("omniparticles","bare_wings_speed");
    final FeatherFlights feathers = new FeatherFlights();
    private OrganSlots slots;
    private OrganShaderFx.Wake wake;
    private WingRain rain;
    private long weatherDue, shoreDue;
    private boolean outdoors, shore, weatherFlap, readyReported;
    private boolean gust, flying, air;
    private int flaps;
    private WingPhase mode=WingPhase.READY;
    private int pilot=OrganTelemetry.WING_READY;
    private double pilotUp;
    private double altitude = Double.NaN;
    private long bare, shield, shieldReady, safe, launchUntil, soft, coast;
    long equippedAt=-1, flapAt=-1, gustAt=-1, dashAt=-1, airAt=-1;
    long bareUntil() {return bare;}
    long shieldUntil() {return shield;}

    boolean equipped() { return slots != null; }
    int free() { return slots == null ? -1 : slots.free(); }
    int max() { return slots == null ? 0 : slots.maximum(); }
    boolean gust() { return gust; }
    boolean motion() { return gust || flying; }
    int pose(long now) { return shield > now ? 3 : gust ? 2 : flying ? 1 : 0; }
    int pilot(long now) {
        if(slots==null)return OrganTelemetry.WING_READY;
        if(slots.free()==0)return OrganTelemetry.packWing(WingPhase.BARE,0,false);
        return shield>now?OrganTelemetry.packWing(WingPhase.SHIELD,0,false):pilot;
    }
    private void pilot(WingPhase phase,double up,boolean sprinting) {
        mode=phase;pilotUp=up;pilot=OrganTelemetry.packWing(phase,up,sprinting);
    }

    void equip(ServerPlayer player, long now) {
        if (slots != null) return;
        slots = new OrganSlots(capacity(CombatTuning.now(player)), now);
        equippedAt=now; flapAt=gustAt=dashAt=airAt=-1;
        MorphResources.attach(player, NAME);
    }

    private void stop() {
        gust=flying=false;altitude=Double.NaN;launchUntil=coast=0;airAt=-1;
        pilot(WingPhase.READY,0,false);
    }

    void detach(ServerPlayer player, boolean clear) {
        if (clear || aiming()) clearRain(player);
        slots = null;
        stop();
        bare = shield = shieldReady = safe = soft = 0;
        flaps = 0; air = weatherFlap = readyReported = outdoors = shore = false;
        weatherDue = shoreDue = 0;
        if (clear) feathers.clear(player);
        else feathers.detach(player);
        if(wake!=null)OrganShaderFx.stop(player,OrganShaderFx.WING_WAKE);
        wake=null;
        MorphResources.detach(player, NAME);
        speed(player,false);
    }

    void resetMotion() { stop(); flaps = 0; air = weatherFlap = false; }

    boolean aiming() { return rain != null && rain.aiming(); }
    boolean raining() { return rain != null; }
    int objects() { return feathers.size() + (raining() ? 1 : 0); }

    String secondary(ServerPlayer player) {
        return WingRainRules.secondary(gust, feathers.stuck(), WingRain.outdoors(player));
    }

    String rainPhase(ServerPlayer owner, CombatCooldowns cd) {
        if (!outdoors) return "ready";
        int left = cd.remainingTicks(owner, WingRain.KEY);
        return left > 0 ? "rain_wait_" + ((left + 19) / 20) : "rain_ready";
    }

    void rainFeedback(ServerPlayer owner, CombatCooldowns cd, long now) {
        if (!outdoors || raining() || now < shield || gust || feathers.stuck() || free() <= 0
                || readyReported || now % 6 != 0 || cd.cooling(owner, WingRain.KEY)) return;
        readyReported = true;
        CombatCooldowns.notice(owner, "combat.omniparticles.rain.ready");
    }

    void beginRain(ServerPlayer player, CombatCooldowns cd, long now, boolean blocked) {
        WingRain cast = WingRain.begin(player, this, cd, now, blocked);
        if (cast == null) return;
        rain = cast;
        stop();
        flying = true;
        airAt = flapAt = now;
        pilot(WingPhase.FLIGHT, 0, false);
    }

    void cancelRain(ServerPlayer owner) {
        if (aiming()) {
            clearRain(owner);
            stop();
        }
    }

    private void clearRain(ServerPlayer owner) {
        if (rain != null) OrganShaderFx.stop(owner, WingRainRules.SLOT);
        rain = null;
    }

    private void hover(ServerPlayer player, long now) {
        Vec3 before = player.getDeltaMovement();
        double climb = Mth.clamp((rain.altitude() - player.getY()) * .34, -.15, .34);
        double up = before.y + Mth.clamp(climb - before.y, -.22, .30);
        SpecialMotion.velocity(player, new Vec3(before.x * .45, up, before.z * .45));
        if (up >= -.2 && before.y >= -.3) soft = now + 2;
        pilot(WingPhase.FLIGHT, 0, false);
    }

    private boolean nearShore(ServerPlayer player, long now) {
        if (now >= shoreDue) {
            shoreDue = now + SpecialMotion.ticks(9);
            shore = false;
            var below = player.blockPosition().below();
            for (var direction : Direction.Plane.HORIZONTAL) {
                var pos = below.relative(direction);
                if (player.level().hasChunkAt(pos) && player.level().getFluidState(pos).is(FluidTags.WATER)) {
                    shore = true;
                    break;
                }
            }
        }
        return shore;
    }

    private static int capacity(CombatTuning mod) { return mod.stage() >= 3 ? 20 : mod.stage() == 2 ? 16 : 12; }

    void shoot(ServerPlayer player, CombatCooldowns cd, boolean barrage, long now) {
        if (slots == null || slots.free() == 0) return;
        String key = barrage ? "feather_barrage" : "feather_burst";
        if (!cd.ready(player,key)) return;
        var mod = CombatTuning.now(player);
        int shot = slots.take(barrage ? 20 : 3,now);
        cd.startTicks(player,key,SpecialMotion.ticks(barrage ? 120 : 18));
        feathers.launch(player,shot,barrage,mod,now);
        if(barrage) gustAt=now;
        if(barrage)OrganShaderFx.gust(player,player.position(),player.getLookAngle(),mod.radius(4.5),
            null,OrganShaderFx.CONE,mod);
        if (slots.free() == 0) { stop(); bare = now + SpecialMotion.ticks(75); speed(player,true); }
        CombatFx.sound(player,player.position(),SoundEvents.ARROW_SHOOT,.65f,barrage?.72f:1.45f);
    }

    void recall(ServerPlayer player, CombatCooldowns cd, long now) {
        if (slots == null || !feathers.stuck() || !cd.ready(player,"feather_recall")) return;
        cd.startTicks(player,"feather_recall",SpecialMotion.ticks(30));
        feathers.recall(player,CombatTuning.now(player),now);
        slots.refill(now); bare = 0; speed(player,false);
        CombatFx.sound(player,player.position(),SoundEvents.TRIDENT_RETURN,.6f,1.25f);
    }

    void coast(long now) {
        double up=pilotUp;
        stop(); flying = true; coast = now + SpecialMotion.ticks(12);
        pilot(WingPhase.GLIDE,up,false);
    }

    void launch(ServerPlayer player, CombatCooldowns cd, int bits, long now) {
        if (slots == null || slots.free() == 0 || gust || shield > now || !SpecialMotion.allowed(player)
                || player.isInWaterOrBubble() || !cd.ready(player,"wing_gust")
                || !com.whitecloud233.modid.omniparticles.growth.Growth.canFly(player)) return;
        cd.startTicks(player,"wing_gust",SpecialMotion.ticks(45));
        var mod = CombatTuning.now(player);
        Vec3 origin = player.position().add(0,.24,0), aim = SpecialMotion.steer(player,bits,true);
        double up = mod.is(Element.PULSE) ? .94 * mod.strength() : player.onGround() ? .54
                : Math.max(-.18, Math.min(.42, player.getDeltaMovement().y));
        gust = flying = true;
        gustAt=dashAt=now; if(airAt<0)airAt=now;
        launchUntil = now + SpecialMotion.ticks(mod.is(Element.PULSE) ? 9 : 6);
        pilot(WingPhase.FLIGHT,up,true);
        if (mod.is(Element.PULSE)) safe = now + mod.duration(90);
        SpecialMotion.velocity(player,aim.scale(.72).add(0,up,0));
        double radius = mod.radius(Tuning.number(player, "gust_radius"));
        float damage = (float) Tuning.number(player, "gust_damage");
        for (var target : CombatWorld.enemies(player,origin,radius))
            if (aim.dot(CombatWorld.center(target).subtract(origin).normalize()) > .35
                    && CombatWorld.coated(player,target,"wings_gust",damage,origin,false,false,mod))
                CombatWorld.push(target,origin,.7,.12);
        int destroyed = 0;
        for (var projectile : player.serverLevel().getEntitiesOfClass(Projectile.class,new AABB(origin,origin).inflate(radius),
                shot -> OrganProjectiles.hostile(player,shot) && shot.position().distanceToSqr(origin) <= radius*radius
                        && aim.dot(shot.position().subtract(origin).normalize()) > .35
                        && CombatWorld.clear(player,origin,shot.position()))) {
            if (++destroyed > 40) break;
            projectile.discard();
        }
        if (destroyed > 0) ElementSurplus.creditCombat(player,Math.min(60,destroyed * 20),false);
        wake=OrganShaderFx.startWake(player,player.position(),aim,radius,
            mod.is(Element.PULSE)?OrganShaderFx.ROCKET:OrganShaderFx.CONE,mod,now);
        CombatFx.sound(player,origin,SoundEvents.ENDER_DRAGON_FLAP,.65f,1.35f);
    }

    private void shield(ServerPlayer player, CombatTuning mod, long now) {
        if (now < shieldReady || slots.free() == 0) return;
        stop(); shield = now + SpecialMotion.ticks(18); shieldReady = now + SpecialMotion.ticks(45);
        Vec3 origin = player.position().add(0,.15,0);
        double radius = mod.radius(3.5 + (mod.is(Element.WATER) ? mod.strength() : 0));
        for (var target : CombatWorld.enemies(player,origin,radius)) {
            if (CombatWorld.coated(player,target,"wings_slam",2,origin,false,false,mod)) {
                CombatWorld.push(target,origin,.8,.14);
                if (mod.is(Element.WATER)) target.clearFire();
            }
        }
        OrganShaderFx.gust(player,player.position(),player.getLookAngle(),radius,null,OrganShaderFx.WING_SHIELD,mod);
        CombatFx.sound(player,origin,SoundEvents.SHIELD_BLOCK,.75f,.75f);
    }

    boolean deflect(ServerPlayer player, Projectile shot, long now) {
        if (slots == null || shield <= now || !CombatTuning.now(player).is(Element.PULSE)
                || !OrganProjectiles.hostile(player,shot) || shot.getOwner() == null
                || !SpecialMotion.faces(player,shot.getOwner().position(),.15)) return false;
        OrganProjectiles.stop(player,shot,true);
        return true;
    }

    float defend(ServerPlayer player, DamageSource hit, float amount, long now) {
        if (slots == null) return amount;
        if (hit.is(DamageTypes.FALL)) {
            if (player.isShiftKeyDown() && player.fallDistance > 3f) shield(player,CombatTuning.now(player),now);
            return Math.max(safe,Math.max(soft,shield)) > now ? 0 : amount;
        }
        return shield > now && hit.getEntity() != null && SpecialMotion.faces(player,hit.getEntity().position(),.15)
                && OrganArsenal.frontStrike(hit) ? amount * .4f : amount;
    }

    void tick(ServerPlayer player, long now, int bits, int edges, boolean deferMovement) {
        // A locked sweep outlives a change of equipment. Never gate it on slots or the new pilot.
        if (rain != null && !aiming() && !rain.tick(player, this, now, false)) clearRain(player);
        feathers.tick(player,now);
        if(wake!=null && !wake.visual(player,now))wake=null;
        if (slots == null) return;
        var mod = CombatTuning.now(player);
        boolean wet = player.isInWaterOrBubble();
        if (now >= weatherDue) {
            outdoors = WingRain.outdoors(player);
            weatherDue = now + SpecialMotion.ticks(9);
            if (!outdoors) readyReported = false;
        }
        boolean weather = mod.is(Element.STORM) && (wet || outdoors);
        boolean charged = weather || mod.is(Element.STORM) && nearShore(player, now);
        int interval = SpecialMotion.ticks(18) - (charged ? mod.duration(9) : 0);
        slots.advance(capacity(mod),0,false,now,Math.max(1,interval));
        speed(player,bare > now);
        if (aiming()) {
            if (!rain.tick(player, this, now, deferMovement || (bits & SpecialMotion.CROUCH) != 0)) clearRain(player);
            else if (aiming()) {
                hover(player, now);
                return; // discard jump edges, not gaze, for the entire gather
            } else readyReported = false;
        }
        if (deferMovement || !SpecialMotion.allowed(player) || wet && !mod.is(Element.WATER) || slots.free() == 0) {
            stop(); return;
        }
        boolean grounded = player.onGround() && now >= launchUntil;
        boolean priorAir = air; air = !grounded;
        if (grounded && !wet) {
            if (priorAir && player.isShiftKeyDown() && (player.isSprinting() || player.fallDistance > 3f)) shield(player,mod,now);
            stop(); flaps = 0; weatherFlap = false;
            return;
        }
        Vec3 before = player.getDeltaMovement();
        if (shield > now) {
            SpecialMotion.velocity(player,new Vec3(before.x*.2, Math.max(-.12,Math.min(.06,before.y)),before.z*.2));
            return;
        }
        if (!wet && player.isShiftKeyDown() && (before.y <= 0 || flying)) {
            if (gust) coast(now);
            shield(player,mod,now);
            return;
        }
        String form = MorphSessionsBridge.form(player);
        if (!flying && !gust && (edges & SpecialMotion.JUMP) == 0
                && (form.equals("swarm") || form.equals("ribbon"))) return;
        Vec3 aim = SpecialMotion.steer(player,bits,gust);
        boolean held=(bits&SpecialMotion.JUMP)!=0;
        if (!wet && (gust || held || (edges & SpecialMotion.JUMP) != 0)
                && !com.whitecloud233.modid.omniparticles.growth.Growth.canFly(player)) {
            com.whitecloud233.modid.omniparticles.growth.Growth.power(player);
            coast(now);
            return;
        }
        if((edges&SpecialMotion.JUMP)!=0&&!gust&&!wet) {
            // A tap and a hold share the impulse, but only a hold owns the cruise rhythm.
            boolean bonus = weather && !weatherFlap;
            if (bonus || flaps < (mod.overdrive() ? 3 : 2)) {
                if (bonus) weatherFlap = true;
                else ++flaps;
                flying=true;launchUntil=now+SpecialMotion.ticks(6);altitude=Double.NaN;coast=0;
                flapAt=now;airAt=held?now:-1;
                double lift=.42+.2*slots.count()/slots.maximum();
                pilot(held?WingPhase.FLIGHT:WingPhase.FLAP,lift,held&&player.isSprinting());
                Vec3 push=aim.lengthSqr()<1e-6?SpecialMotion.forward(player):aim;
                SpecialMotion.velocity(player,before.add(push.scale(.30)).multiply(1,0,1).add(0,lift,0));
                CombatFx.sound(player,player.position(),SoundEvents.ENDER_DRAGON_FLAP,.45f,1.4f);
                return;
            }
            if(held&&airAt<0){flying=true;airAt=now;altitude=Double.NaN;coast=0;}
        }
        if(!gust&&!held&&mode==WingPhase.FLIGHT)coast(now);
        WingPhase phase;
        double speed, up;
        if (wet) {
            phase=WingPhase.GLIDE;
            airAt=-1;flying=true;speed=.58;up=aim.lengthSqr()>.01?player.getLookAngle().y*.58:before.y;
            if (now % 20 == 0) player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,40,0));
        } else if (gust || flying && held) {
            if (!com.whitecloud233.modid.omniparticles.growth.Growth.power(player)) {
                coast(now);
                SpecialMotion.velocity(player, new Vec3(before.x, Math.max(-.16, Math.min(0, before.y)), before.z));
                return;
            }
            phase=WingPhase.FLIGHT;
            if(airAt<0)airAt=now;
            flying = true;
            if (!gust && CombatLinks.steady(player)) {
                altitude = player.getY();
                SpecialMotion.velocity(player, Vec3.ZERO);
                pilot(WingPhase.FLIGHT,0,false);
                return;
            }
            double tilt = player.getLookAngle().y;
            double t = Math.max(0,(Math.abs(tilt)-.13)/.87);
            if (t > 0) altitude = Double.NaN;
            else if (!Double.isFinite(altitude)) altitude=player.getY();
            up = t > 0 ? t*(tilt > 0 ? (gust ? .74 : .39) : (gust ? -.86 : -.54))
                    : Math.max(-.18,Math.min(.18,(altitude-player.getY())*.35));
            if (now < launchUntil) up = before.y;
            speed = (gust ? 1.2 : .62) * (1 - (gust ? .82 : .38)*t*t) * (.8 + .2*slots.count()/slots.maximum());
            if(gust&&player.horizontalCollision&&before.horizontalDistanceSqr()<.0064){coast(now);return;}
        } else if(now<coast || held&&before.y<0) {
            phase=WingPhase.GLIDE;
            airAt=-1;flying=true;speed=now<coast?.35:.52;up=Math.max(before.y,-.14);
        } else if(mode==WingPhase.FLAP && now<flapAt+SpecialMotion.ticks(12)) {
            // The native impulse continues unforced; its pose follows the current arc.
            pilot(WingPhase.FLAP,before.y,false);
            return;
        } else {
            // Merely stepping off a ledge is not a wing action.
            stop();return;
        }
        if (now < launchUntil) up = before.y;
        Vec3 flat = before.multiply(1,0,1), set = aim.scale(speed);
        double step = gust ? .26 : .14; Vec3 diff = set.subtract(flat);
        if (diff.lengthSqr() > step*step) diff = diff.normalize().scale(step);
        Vec3 target = flat.add(diff).add(0,up,0);
        SpecialMotion.velocity(player,target);
        pilot(phase,up,(gust||player.isSprinting())&&aim.lengthSqr()>.01);
        if (up >= -.2 && before.y >= -.3) soft = now + 2;
    }

    private static void speed(ServerPlayer player, boolean active) {
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        var current = speed.getModifier(BARE_SPEED);
        if (active && current == null) speed.addTransientModifier(new AttributeModifier(BARE_SPEED,
                .25,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else if (!active && current != null) speed.removeModifier(BARE_SPEED);
    }

    // Only the authoritative current form is needed here, not any per-form controller.
    private static final class MorphSessionsBridge {
        static String form(ServerPlayer player) {
            return com.whitecloud233.modid.omniparticles.form.MorphSessions.current(player).form();
        }
    }
}
