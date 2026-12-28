package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Always samples first; only a host-enabled, protected natural source may be removed without drops. */
final class MatterCannon {
    private final List<Round> rounds = new ArrayList<>();
    private final List<Shell> orbit = new ArrayList<>();
    private final Map<BlockPos,Long> eaten=new LinkedHashMap<>();
    private int orbitSerial, roundSerial;
    private record Hook(UUID target, long until) {}
    private Hook hook;
    void forgetHook() { hook=null; }
    void hook(LivingEntity actor, long now) { hook=new Hook(actor.getUUID(),now+30); }
    private Hook nextHook(ServerPlayer owner) {
        Hook next=hook;
        hook=null;
        return next!=null && SpecialMotion.now(owner)<next.until && SpecialSkills.worn(owner,"claw") ? next : null;
    }
    int loaded(){return orbit.size();}

    private enum Panel {
        STONE(8, 2), ICE(6, 3.5), SAND(5, 4.5), MAGMA(7, 3.5),
        METAL(10, 0), BOUNCY(6, 3), COMMON(6, 2.5);
        final float damage;
        final double radius;
        Panel(float damage, double radius) { this.damage = damage; this.radius = radius; }

        static Panel of(BlockState state) {
            String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            if (name.endsWith("_ore")) return STONE;
            if (name.contains("copper") && (name.endsWith("copper") || name.endsWith("_block"))) return METAL;
            return switch (name) {
                case "stone", "cobblestone", "deepslate", "cobbled_deepslate", "granite", "andesite",
                        "diorite", "tuff", "calcite", "sandstone", "red_sandstone", "basalt", "end_stone" -> STONE;
                case "ice", "packed_ice", "blue_ice", "frosted_ice", "powder_snow" -> ICE;
                case "sand", "red_sand", "gravel" -> SAND;
                case "magma_block", "blackstone", "netherrack" -> MAGMA;
                case "obsidian", "crying_obsidian", "iron_block", "gold_block", "diamond_block",
                        "emerald_block", "netherite_block", "raw_iron_block", "raw_gold_block", "amethyst_block" -> METAL;
                case "slime_block", "honey_block" -> BOUNCY;
                default -> COMMON;
            };
        }
    }

    private static final class Shell {
        final BlockState state;
        final Panel panel;
        final CannonMaterial art;
        final BlockPos source;
        final int slot;
        final long risesUntil;
        double turn;
        int armor=2;
        boolean shown, broken;
        Shell(BlockState state,BlockPos source,int slot,long now,double turn) {
            this.state=state;
            this.source=source.immutable();
            this.slot=slot;
            this.turn=turn;
            risesUntil=now+7;
            panel=Panel.of(state);
            art=CannonMaterial.of(state);
        }
        void vanish(ServerPlayer owner) {
            if(shown) CannonVisual.stop(owner,slot);
            shown=false;
        }
    }

    void lift(ServerPlayer owner) {
        if (orbit.size() >= switch (CombatTuning.now(owner).stage()) { case 0 -> 3; case 1,2 -> 4; default -> 6; }) {
            CombatCooldowns.notice(owner, "combat.omniparticles.cannon.full");
            return;
        }
        var level = owner.serverLevel();
        Vec3 eye = owner.getEyePosition(), end = eye.add(owner.getLookAngle().scale(6));
        if (!CombatWorld.loaded(owner, eye, end)) return;
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, owner));
        BlockPos pos = hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos()
                : BlockPos.containing(owner.position().add(0, -.1, 0));
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.liquid() || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)) {
            CombatCooldowns.notice(owner, "combat.omniparticles.cannon.aim");
            return;
        }
        long now=level.getGameTime();
        double turn=orbit.size()/(double)(orbit.size()+1);
        Shell shell=new Shell(state,pos,20100+orbitSerial++%100,now,turn);
        orbit.add(shell);
        shell.broken = MatterSourcePermission.consume(owner,pos,state);
        CannonVisual.lift(owner,owner.position(),CannonVisual.slot(owner,turn,now),shell.art);
        CombatFx.sound(owner, owner.position(), SoundEvents.GRAVEL_BREAK, .6f, .8f);
        count(owner);
    }

    void fire(ServerPlayer owner, CombatCooldowns cooldowns, boolean meteor) {
        if (orbit.size() < (meteor ? 2 : 1)) {
            CombatCooldowns.notice(owner, meteor ? "combat.omniparticles.cannon.meteor" : "combat.omniparticles.cannon.lift");
            return;
        }
        if (meteor && !cooldowns.ready(owner, "cannon_meteor")) return;
        int count=meteor?orbit.size():1;
        var cast=CombatTuning.now(owner);
        int matches=(int)orbit.stream().limit(count).filter(shell->shell.art.matches(cast.element())).count();
        var shell=orbit.remove(0);
        shell.vanish(owner);
        if (meteor) {
            orbit.forEach(row->row.vanish(owner));
            orbit.clear();
            cooldowns.start(owner, "cannon_meteor", 4);
        }
        var hook = meteor ? null : nextHook(owner);
        rounds.add(new Round(owner,shell,count,21000+roundSerial++%1000,cast,2*matches>=count,hook));
        com.whitecloud233.modid.omniparticles.study.ArmsStudies.practice(owner,"cannon",12);
        CombatFx.sound(owner, owner.getEyePosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, .65f, meteor ? .45f : .9f);
        count(owner);
    }

    void devour(ServerPlayer owner,CombatCooldowns cooldowns) {
        boolean party = com.whitecloud233.modid.omniparticles.settings.RoomRules.party(owner);
        if (orbit.isEmpty() || !com.whitecloud233.modid.omniparticles.tuning.Tuning.require(owner,"cannon_devour")
                || !party && !cooldowns.ready(owner,"cannon_devour")) return;
        long now=owner.serverLevel().getGameTime();
        eaten.values().removeIf(until->until<=now);
        var cast=CombatTuning.now(owner);
        float gain=0;
        for(var shell:orbit) {
            shell.vanish(owner);
            CannonVisual.devour(owner,CannonVisual.slot(owner,shell.turn,now),shell.turn,shell.art);
            if(party || eaten.putIfAbsent(shell.source,now+600)==null) {
                float paid=(shell.broken||party?1f:.6f)*shell.art.grains();
                if(shell.art.matches(cast.element())) {
                    paid*=1+(cast.overdrive()?.35f:.25f)*cast.strength();
                    if(cast.is(Element.STEAM)||cast.is(Element.LANTERN))
                        owner.heal((cast.is(Element.LANTERN)?2f:1f)*cast.strength());
                }
                gain+=paid;
            }
        }
        while(eaten.size()>64)eaten.remove(eaten.keySet().iterator().next());
        orbit.clear();
        if (!party) cooldowns.start(owner,"cannon_devour",5);
        if(gain>0)ElementSurplus.creditAmbient(owner,Math.round(gain));
        count(owner);
    }

    private void count(ServerPlayer owner) {
        CombatCooldowns.notice(owner, "combat.omniparticles.cannon.orbit", orbit.size());
    }

    boolean intercept(ServerPlayer owner) {
        if (orbit.isEmpty()) return false;
        var shell=orbit.get(0);
        if(--shell.armor==0) {
            orbit.remove(0);
            shell.vanish(owner);
            var cast=CombatTuning.now(owner);
            Vec3 at=CannonVisual.slot(owner,shell.turn,owner.serverLevel().getGameTime());
            CannonVisual.muzzle(owner,at,at.subtract(owner.position()).normalize(),1,shell.art,
                    cast,shell.art.matches(cast.element()));
        }
        CombatFx.sound(owner, owner.position(), SoundEvents.SHIELD_BLOCK, .8f, .95f);
        return true;
    }

    void tick(ServerPlayer owner,long now,boolean equipped) {
        if(equipped&&now%2==0) {
            var cast=CombatTuning.now(owner);
            for(int i=0;i<orbit.size();i++) {
                var shell=orbit.get(i);
                double wanted=i/(double)orbit.size();
                double delta=Math.IEEEremainder(wanted-shell.turn,1.);
                shell.turn+=.2*delta;
                if(now<shell.risesUntil)continue;
                shell.shown=true;
                CannonVisual.orbit(owner,shell.slot,CannonVisual.slot(owner,shell.turn,now),shell.turn,shell.art,cast);
            }
        } else if(!equipped) orbit.forEach(shell->shell.vanish(owner));
        rounds.removeIf(round->{
            if(!round.advance(owner))return false;
            CannonVisual.stop(owner,round.slot);
            return true;
        });
    }

    void clearVisuals(ServerPlayer owner) {
        orbit.forEach(shell->shell.vanish(owner));
        for(var shot:rounds) CannonVisual.stop(owner,shot.slot);
        orbit.clear();
        rounds.clear();
    }

    /** One material projectile. Each step sweeps the path, not only the end position. */
    private static final class Round {
        private final Shell shell;
        private final int count,slot;
        private final CombatTuning cast;
        private final boolean powered;
        private final Set<UUID> paid = new HashSet<>();
        private Vec3 point, direction;
        private double traveled;
        private final int pierce;
        private double speed, spread=1;
        private int remainingBounces, surplusPaid;
        private boolean falling;
        private final Hook hook;
        private final double range;

        Round(ServerPlayer owner,Shell shell,int count,int slot,CombatTuning cast,boolean powered,Hook hook) {
            this.hook=hook;
            this.range=CannonBallistics.range(cast);
            this.shell=shell;
            this.count=count;
            this.slot=slot;
            this.cast=cast;
            this.powered=powered;
            point=owner.getEyePosition();
            direction=count==1 ? CombatLinks.steer(owner,point,owner.getLookAngle(),range) : owner.getLookAngle();
            speed=CannonBallistics.speed(cast);
            pierce=CannonBallistics.pierce(cast,count>1,shell.panel==Panel.METAL);
            remainingBounces=CannonBallistics.bounces(cast,shell.state.is(Blocks.SLIME_BLOCK),count>1);
            CannonVisual.muzzle(owner,point,direction,count,shell.art,cast,powered);
            draw(owner);
        }

        private void draw(ServerPlayer owner) {
            CannonVisual.shot(owner,slot,point,direction.scale(speed),count,shell.art,cast,powered);
        }

        boolean advance(ServerPlayer owner) {
            double gravity=falling?.14:cast.is(Element.STEAM)?.045:0;
            if (gravity>0) {
                Vec3 velocity=direction.scale(speed).add(0,-gravity*1.5,0);
                speed=velocity.length();
                direction=velocity.normalize();
            }
            Vec3 end = point.add(direction.scale(Math.min(range - traveled, speed * 1.5)));
            var result = CombatWorld.sweep(owner, point, end, count == 1 ? .18 : .35, true, paid);
            if (result.unloaded()) return true;
            Vec3 contact = result.point();
            traveled += point.distanceTo(contact);
            point=contact;
            if(result.wall()==null&&result.target()==null&&traveled<range-.001) {
                draw(owner);
                return false;
            }
            Vec3 center = result.wall() == null ? point : point.subtract(direction.scale(.015));
            impact(owner, center, result.target());
            if (traveled >= range-.001) return true;
            if(result.target()!=null && pierce>0) {
                if (paid.size()>=pierce) return true;
                draw(owner);
                return false;
            }
            if (remainingBounces <= 0) return true;
            remainingBounces--;
            falling=true;
            speed*=.8;
            if (cast.is(Element.PULSE)) spread*=.85;
            Direction face = result.wall() == null ? Direction.UP : result.wall().getDirection();
            Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
            direction = direction.subtract(normal.scale(2 * direction.dot(normal)));
            direction = new Vec3(direction.x, Math.max(.3, direction.y), direction.z).normalize();
            point=center.add(direction.scale(.02));
            draw(owner);
            return false;
        }

        private void impact(ServerPlayer owner, Vec3 center, LivingEntity direct) {
            float amount = count > 1 ? 6 + 3 * count : shell.panel.damage;
            if (cast.is(Element.PULSE) && !(powered && shell.art.natural()==Element.PULSE)) amount*=spread;
            double radius=CannonBallistics.radius(cast,count>1,count>1?3.5+.6*count:shell.panel.radius,spread);
            var victims = new ArrayList<LivingEntity>();
            if (direct != null) victims.add(direct);
            if (radius > 0) victims.addAll(CannonBallistics.contacts(owner,center,direction,radius,cast));
            int enemies=0;
            for (var target : victims) {
                if (!paid.add(target.getUUID())) continue;
                boolean hostile=CombatWorld.canHit(owner,target,false);
                if (!CombatWorld.coated(owner,target,count>1?"cannon_meteor":"cannon",amount,center,target==direct,false,cast)) continue;
                if (hostile) enemies++;
                if (hook!=null && direct==target && hook.target.equals(target.getUUID()) && SpecialMotion.now(owner)<hook.until
                        && hostile && target.getMaxHealth()<50) SpecialMotion.velocity(target,new Vec3(0,.64,0));
                else if (!cast.is(Element.WATER)) CombatWorld.push(target, center, shell.panel == Panel.STONE ? 1.25 : .48, .1);
                CannonBallistics.contact(owner,target,center,direction,cast,powered,count>1);
                switch (shell.panel) {
                    case ICE -> {
                        target.clearFire();
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                    }
                    case SAND -> {
                        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60));
                        if (target instanceof Mob mob) mob.setTarget(null);
                    }
                    case STONE -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 14, 9));
                    case MAGMA -> target.igniteForSeconds(3);
                    case BOUNCY -> {
                        if (shell.state.is(Blocks.HONEY_BLOCK))
                            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 9));
                    }
                    default -> { }
                }
            }
            int credit=CannonBallistics.credit(count>1,count,enemies,surplusPaid);
            if (credit>0) {
                surplusPaid+=credit;
                ElementSurplus.creditCombat(owner,credit,false);
            }
            CannonBallistics.field(owner,center,cast,powered,count>1);
            CannonVisual.impact(owner,center,direction,count,radius,shell.art,cast,powered);
            CombatFx.sound(owner, center, SoundEvents.STONE_BREAK, .9f, .75f);
        }
    }
}
