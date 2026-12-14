package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.elements.*;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.variants.VariantHooks;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Integrated game: one behavioral witness per variant. Inject the authoritative
 * contact into the actual rules, not a special test implementation. This is
 * deliberately NOT a claim that all 197 input paths have been played through. */
public final class VariantSteps {
    private static final Logger LOG = LoggerFactory.getLogger("OmniNativeQA");
    private static final List<String> FORMS = List.of("human","cube","ball","swarm","puddle","ribbon","paper","sand","shell");
    private static final Vec3 AIM = new Vec3(0,0,1);
    private static Vec3 base;
    private static int checked, passed;
    private static boolean primed;
    private static java.util.UUID fanTarget;
    private static Vec3 fanStart;
    private static boolean stationary;
    private static float beforeFan;
    private VariantSteps() {}

    public static void step(Minecraft mc, int tick) {
        if (tick >= 386) { exerciseInput(mc,tick); return; }
        if (tick == 346) { OmniInput.send("posture","",OmniIntents.Phase.TAP); return; }
        if (tick != 0 && tick != 327 && tick != 341 && tick != 376 && tick != 380
                && (tick < 6 || tick > 324 || tick%6 != 0)) return;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            if (p == null) return;
            if (tick == 0) {
                checked = passed = 0;
                base = p.position();
                MorphSessions.transition(p,"human",1f,"");
                for (var item : List.of(Items.POWDER_SNOW_BUCKET,Items.MAGMA_BLOCK,Items.OBSIDIAN,Items.LIGHTNING_ROD,
                        Items.SLIME_BLOCK,Items.REDSTONE_BLOCK,Items.OAK_LEAVES,Items.GLOWSTONE,Items.SPONGE,
                        Items.SEA_LANTERN,Items.HONEY_BLOCK,Items.AMETHYST_BLOCK)) {
                    p.getInventory().setItem(9 + checked++,new ItemStack(item));
                }
                checked = 0;
                return;
            }
            if (tick == 327) {
                reset(p);
                primed = Forms.select(p,"ball") && ElementLoadout.equip(p,Element.LANTERN);
                emit(p,"rolling",null,.9);
                return;
            }
            if (tick == 341) {
                boolean ok = primed && p.hasEffect(MobEffects.MOVEMENT_SPEED) && p.getHealth()>12;
                checked++;
                if (ok) passed++;
                LOG.info("OMNI_QA_VARIANT form=ball recipe=lantern ok={} sporeHealth={} speed={}",ok,p.getHealth(),p.hasEffect(MobEffects.MOVEMENT_SPEED));
                reset(p);
                primed = Forms.select(p,"cube") && ElementLoadout.equip(p,Element.STEAM);
                return;
            }
            if (tick == 376) {
                boolean braced = MorphSessions.current(p).style().equals("braced");
                emit(p,"unbrace",null,0);
                boolean ok = primed && braced && p.getDeltaMovement().y > 1.05;
                checked++;
                if (ok) passed++;
                LOG.info("OMNI_QA_VARIANT form=cube recipe=steam ok={} braced={} launchY={}",ok,braced,p.getDeltaMovement().y);
                reset(p);
                return;
            }
            if (tick == 380) {
                ElementLoadout.clear(p);
                boolean uncoated = VariantHooks.emit(p,"recall",base,null,null,3) == 3;
                reset(p);
                Forms.select(p,"human");
                LOG.info("OMNI_QA_VARIANTS passed={}/{} total=54 uncoated={} mode={} injected=server_contacts",
                        passed,checked,uncoated,p.gameMode.getGameModeForPlayer());
                return;
            }
            int index = tick/6 - 1;
            String form = FORMS.get(index/6);
            Element coat = Element.values()[index%6];
            if (form.equals("cube") && coat == Element.STEAM || form.equals("ball") && coat == Element.LANTERN) return;
            checked++;
            Husk enemy = EntityType.HUSK.create(p.serverLevel());
            if (enemy == null) return;
            try {
                reset(p);
                require(Forms.select(p,form),"cannot select " + form);
                require(ElementLoadout.equip(p,coat),"materials");
                require(MorphSessions.current(p).form().equals(form) && ElementLoadout.equipped(p).orElseThrow() == coat,"wrong pair");
                enemy.setNoAi(true); enemy.setNoGravity(true); enemy.setSilent(true);
                enemy.moveTo(base.x,base.y,base.z+1.55,180,0);
                require(p.serverLevel().addFreshEntity(enemy),"spawn");
                float hp = enemy.getHealth();
                boolean ok = dispatch(p,form,coat,enemy,hp);
                LOG.info("OMNI_QA_VARIANT form={} recipe={} ok={} enemyHp={}->{} motion={} ownerHp={}",
                        form,coat.id(),ok,hp,enemy.getHealth(),enemy.getDeltaMovement(),p.getHealth());
                if (ok) passed++;
            } catch (RuntimeException error) {
                LOG.error("OMNI_QA_VARIANT form={} recipe={} ok=false",form,coat.id(),error);
            } finally {
                enemy.discard();
                reset(p);
            }
        });
    }

    /** Separate C2S proof: no direct dispatch/emit for this fan or its hit. */
    private static void exerciseInput(Minecraft mc,int tick) {
        switch (tick) {
            case 388 -> OmniInput.send("select_base_form","sand",OmniIntents.Phase.TAP);
            case 395 -> OmniInput.send("equip_element","pulse",OmniIntents.Phase.TAP);
            case 407 -> OmniInput.send("primary","",OmniIntents.Phase.TAP);
            case 430 -> OmniInput.send("equip_element","clear",OmniIntents.Phase.TAP);
            case 437 -> OmniInput.send("select_base_form","human",OmniIntents.Phase.TAP);
            case 401, 406, 418, 446 -> {
                var server = mc.getSingleplayerServer();
                var id = mc.player.getUUID();
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    if (p == null) return;
                    if (tick == 401) {
                        reset(p);
                        Husk mob = EntityType.HUSK.create(p.serverLevel());
                        if (mob == null) return;
                        // NoAI disables the server-side mob travel step. Remove
                        // autonomous goals without suppressing impulse physics.
                        mob.setSilent(true);
                        mob.removeAllGoals(goal -> true);
                        mob.setNoGravity(true);
                        mob.setPersistenceRequired();
                        stationary = false; beforeFan = -1;
                        fanStart = p.position().add(AIM.scale(2));
                        mob.moveTo(fanStart.x,fanStart.y,fanStart.z,180,0);
                        if (p.serverLevel().addFreshEntity(mob)) fanTarget = mob.getUUID();
                    } else if (tick == 406) {
                        if (fanTarget != null && p.serverLevel().getEntity(fanTarget) instanceof Husk h) {
                            stationary = h.position().distanceToSqr(fanStart) < .001 && h.getDeltaMovement().lengthSqr() < .001;
                            beforeFan = h.getHealth();
                            fanStart = h.position();
                            LOG.info("OMNI_QA_FAN_BEFORE stationary={} effectiveAi={} hp={} origin={}",
                                    stationary,h.isEffectiveAi(),beforeFan,fanStart);
                        }
                    } else if (tick == 418) {
                        var mob = fanTarget == null ? null : p.serverLevel().getEntity(fanTarget);
                        boolean selected = MorphSessions.current(p).form().equals("sand")
                                && ElementLoadout.equipped(p).orElse(null) == Element.PULSE;
                        boolean damaged = mob instanceof Husk h && h.getHealth() < beforeFan;
                        Vec3 delta = mob == null ? Vec3.ZERO : mob.position().subtract(fanStart);
                        boolean moved = delta.lengthSqr() > .2 && delta.y > .25 && delta.dot(AIM) > .35;
                        LOG.info("OMNI_QA_VARIANTS_INPUT ok={} selected={} damaged={} moved={} input=C2S stationary={} delta={}",
                                selected && damaged && moved && stationary,selected,damaged,moved,stationary,delta);
                        if (mob != null) mob.discard();
                    } else {
                        LOG.info("OMNI_QA_VARIANTS_CLEAN pairCleared={} human={}",
                                ElementLoadout.equipped(p).isEmpty(),MorphSessions.current(p).form().equals("human"));
                    }
                });
            }
        }
    }

    private static void reset(ServerPlayer p) {
        p.connection.teleport(base.x,base.y,base.z,0,0);
        p.setDeltaMovement(Vec3.ZERO); p.hurtMarked = true;
        p.resetFallDistance(); p.clearFire(); p.removeAllEffects();
        p.setHealth(12);
    }
    private static void require(boolean ok,String cause) { if (!ok) throw new IllegalStateException(cause); }
    private static double emit(ServerPlayer p,String key,LivingEntity target,double value) {
        return VariantHooks.emit(p,key,base,AIM,target,value);
    }
    private static boolean slowed(LivingEntity a) { return a.hasEffect(MobEffects.MOVEMENT_SLOWDOWN); }
    private static boolean blind(LivingEntity a) { return a.hasEffect(MobEffects.BLINDNESS); }
    private static boolean dispatch(ServerPlayer p,String form, Element e, LivingEntity a,float hp) {
        return switch (form) {
            case "human" -> switch (e) {
                case STEAM -> { emit(p,"burst",null,0); yield emit(p,"strike_damage",a,1) == 3; }
                case STORM -> { InfusionActions.addCharge(p,-3); emit(p,"strike",a,1); yield Math.abs(InfusionActions.charge(p)-.35f) < .001; }
                case PULSE -> { emit(p,"burst",null,0); yield a.getHealth()<hp && a.getDeltaMovement().y>.5; }
                case LANTERN -> { emit(p,"burst",null,0); yield a.isOnFire() && p.getHealth()>12; }
                case WATER -> { emit(p,"jet_hit",a,0); yield slowed(a) && a.getDeltaMovement().z>.4; }
                case AMBER -> {
                    emit(p,"burst",null,0); double marked = emit(p,"mark_damage",a,1);
                    emit(p,"confirmed",a,1); yield marked == 4 && emit(p,"mark_damage",a,1)==1;
                }
            };
            case "cube" -> switch (e) {
                case STEAM -> throw new IllegalStateException("steam needs fixture dwell");
                case LANTERN -> {
                    require(MorphSessions.transition(p,"cube",1,"braced"),"brace");
                    emit(p,"tick",null,0);
                    yield p.getHealth()>12;
                }
                case STORM -> {
                    require(MorphSessions.transition(p,"cube",1,"braced"),"brace");
                    yield emit(p,"projectile",a,8)==2;
                }
                case PULSE -> { emit(p,"tick",null,0); yield a.getDeltaMovement().y>.4; }
                case WATER -> { emit(p,"brace",null,0); yield slowed(a) && a.getDeltaMovement().y>.3; }
                case AMBER -> { emit(p,"hurt",a,1); yield slowed(a); }
            };
            case "ball" -> switch (e) {
                case STEAM -> {
                    for (int i=0;i<4;i++) VariantHooks.emit(p,"rolling",base.add(i,0,0),AIM,null,1.3);
                    emit(p,"brake",null,0); yield a.isOnFire() && blind(a);
                }
                case STORM -> { emit(p,"rolling",null,.6); yield a.getDeltaMovement().z<-.25; }
                case PULSE -> { emit(p,"bounce",null,1); yield emit(p,"impact_bonus",a,0)==1.5; }
                case LANTERN -> throw new IllegalStateException("spores need fixture dwell");
                case WATER -> { emit(p,"rolling",null,.9); emit(p,"brake",null,0); yield slowed(a) && a.getHealth()<hp; }
                case AMBER -> { emit(p,"impact",a,1); emit(p,"roll_stop",null,0); yield a.getHealth()<hp && a.getDeltaMovement().z>1; }
            };
            case "swarm" -> {
                emit(p,"sting",a,1);
                yield switch (e) {
                    case STEAM -> blind(a) && a.isOnFire();
                    case STORM -> a.hasEffect(MobEffects.WEAKNESS);
                    case PULSE -> a.getDeltaMovement().y>.4;
                    case LANTERN -> p.getHealth()>12;
                    case WATER -> slowed(a) && a.getDeltaMovement().z>.5;
                    case AMBER -> slowed(a) && emit(p,"gather",null,5)==9;
                };
            }
            case "puddle" -> {
                emit(p,"spray",null,0);
                yield switch (e) {
                    case STEAM -> a.getDeltaMovement().y>.9;
                    case STORM -> a.hasEffect(MobEffects.WEAKNESS);
                    case PULSE -> a.getDeltaMovement().y>.7;
                    case LANTERN -> p.getHealth()>12 && blind(a);
                    case WATER -> a.getDeltaMovement().z>1;
                    case AMBER -> slowed(a) && a.hasEffect(MobEffects.WEAKNESS);
                };
            }
            case "ribbon" -> {
                emit(p,"lunge",a,1);
                yield switch (e) {
                    case STEAM -> a.isOnFire() && blind(a);
                    case STORM -> a.hasEffect(MobEffects.WEAKNESS);
                    case PULSE -> a.getDeltaMovement().y>.6 && p.getDeltaMovement().y>.6;
                    case LANTERN -> p.getHealth()>12;
                    case WATER -> Math.abs(a.getDeltaMovement().x)>.7;
                    case AMBER -> slowed(a);
                };
            }
            case "paper" -> switch (e) {
                case STEAM -> { emit(p,"unfold",null,0); yield blind(a); }
                case STORM -> { emit(p,"dodge",a,0); emit(p,"landed",null,0); yield a.hasEffect(MobEffects.WEAKNESS); }
                case PULSE -> { emit(p,"gliding",null,0); emit(p,"landed",null,0); yield a.getDeltaMovement().y>.5; }
                case LANTERN -> { emit(p,"gliding",null,0); yield p.getHealth()>12 && blind(a); }
                case WATER -> { emit(p,"unfold",null,0); yield slowed(a) && a.getDeltaMovement().z>.8; }
                case AMBER -> { emit(p,"unfold",null,0); yield slowed(a) && emit(p,"mark_damage",a,1)==3; }
            };
            case "sand" -> {
                emit(p,"fan",null,12); emit(p,"fan",a,12);
                yield switch (e) {
                    case STEAM -> a.isOnFire() && a.getHealth()<hp;
                    case STORM -> a.hasEffect(MobEffects.WEAKNESS);
                    case PULSE -> a.getDeltaMovement().y>.5;
                    case LANTERN -> p.getHealth()>12 && p.hasEffect(MobEffects.REGENERATION);
                    case WATER -> slowed(a) && a.getDeltaMovement().z>.8;
                    case AMBER -> emit(p,"damaged",a,8)==4 && emit(p,"damaged",a,8)==8;
                };
            }
            case "shell" -> {
                emit(p,"plates",null,3); emit(p,"chip",a,1);
                yield switch (e) {
                    case STEAM -> a.isOnFire() && blind(a);
                    case STORM -> a.hasEffect(MobEffects.WEAKNESS) && emit(p,"recall",null,3)==5;
                    case PULSE -> a.getHealth()<hp && emit(p,"fall",a,4)==0;
                    case LANTERN -> p.getHealth()>12;
                    case WATER -> slowed(a) && a.getDeltaMovement().z>.9;
                    case AMBER -> slowed(a) && a.getHealth()<hp;
                };
            }
            default -> false;
        };
    }
}
