package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.study.ArmsStudies;
import com.whitecloud233.modid.omniparticles.study.MotionStudies;
import com.whitecloud233.modid.omniparticles.variants.VariantHooks;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
 
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Rolling momentum, compression stance, and breakable shell plates. */
final class SolidMotion {
    private Vec3 brace;
    private Vec3 roll = Vec3.ZERO;
    private long rollUntil;
    private long springReady;
    private final RollCargo cargo = new RollCargo();
    private int rollCredit;
    private long nextShellCredit;
    private double speed;
    private final Set<UUID> rollHits = new HashSet<>();
    private int plates;
    private Chip chip;

    private record Chip(String material, int count, Vec3 position, long until) {}

    int plates() { return plates; }

    boolean unloadPlate(ServerPlayer p) {
        if (plates <= 0 || plates == 1 && !FormTransitions.style(p, "core")) return false;
        --plates;
        VariantHooks.emit(p, "plate_state", p.position(), null, null, plates);
        return true;
    }

    private void filled(ServerPlayer p) {
        Growth.unlock(p, "claw");
        Growth.relay(p, "shell");
    }

    boolean studyRoll(ServerPlayer p, Vec3 tangent) {
        if (tangent == null || !Double.isFinite(tangent.horizontalDistanceSqr()) || tangent.horizontalDistanceSqr() < 1e-6
                || !FormTransitions.style(p, "rolling")) return false;
        roll = FormPhysics.flat(tangent);
        speed = .8;
        rollUntil = p.level().getGameTime() + 72;
        rollHits.clear();
        rollCredit = 0;
        FormPhysics.motion(p, roll.scale(.52).add(0, Math.max(.09, p.getDeltaMovement().y), 0));
        return true;
    }

    boolean action(ServerPlayer p, BaseForm form, boolean primary, int held) {
        if (form == BaseForm.SHELL) return primary ? buildShell(p) : burst(p);
        if (form == BaseForm.CUBE && !primary && held >= 10) return brace(p);
        if (form == BaseForm.BALL && !primary) {
            var prior = MorphSessions.current(p);
            if (!Growth.preflight(p, "cube", false) || !FormTransitions.base(p, prior,
                    new MorphState("cube", prior.scale(), "", prior.since()))) return false;
            VariantHooks.emit(p,"brake");
            cargo.unload(p);
            if (!Forms.select(p, BaseForm.CUBE.id())) return false;
            FormPhysics.motion(p, Vec3.ZERO);
            return !p.onGround() || brace(p);
        }
        if (form == BaseForm.CUBE && !Forms.select(p, BaseForm.BALL.id())) return false;
        if (!primary) return true;
        roll = FormPhysics.flat(p.getLookAngle());
        if (roll.lengthSqr() < .1) roll = MovementIntent.horizontal(MovementIntent.FORWARD, p.getYRot());
        speed = .48 + 1.35 * held / 30.0;
        rollUntil = p.level().getGameTime() + 72;
        rollCredit=0;
        rollHits.clear();
        FormTransitions.style(p, "rolling");
        FormPhysics.motion(p, roll.scale(speed).add(0, Math.max(.09, p.getDeltaMovement().y), 0));
        return true;
    }

    void ambush(ServerPlayer p) {
        if(!action(p,BaseForm.BALL,true,30))return;
        speed=2.1;
        FormPhysics.motion(p,roll.scale(speed).add(0,.12,0));
    }

    boolean brace(ServerPlayer p) {
        if ("braced".equals(MorphSessions.current(p).style())) {
            boolean witnessed = brace != null && supportedBrace(p);
            boolean changed=FormTransitions.style(p, "");
            if (changed) {
                brace = null;
                VariantHooks.emit(p,"unbrace");
                Vec3 pos = p.position();
                if (witnessed && Growth.known(p, "deconstruct") && FormDimensions.clear(p,
                        new AABB(pos.x-.95, pos.y, pos.z-.95, pos.x+.95, pos.y+1.9, pos.z+.95))) Growth.unlock(p, "big");
            }
            return changed;
        }
        if (!FormPhysics.support(p, p.getBoundingBox())) {
            Forms.notice(p, "brace_support");
            return false;
        }
        if (!FormTransitions.style(p, "braced")) return false;
        brace = p.position();
        Growth.unlock(p, "deconstruct");
        VariantHooks.emit(p,"brace");
        FormPhysics.motion(p, Vec3.ZERO);
        return true;
    }

    boolean supportedBrace(ServerPlayer p) {
        if (brace == null || p.position().distanceToSqr(brace) > 2.25) return false;
        Vec3 offset = brace.subtract(p.position());
        AABB box = p.getBoundingBox();
        return FormDimensions.swept(p, box, offset) && FormPhysics.support(p, box.move(offset));
    }

    void tick(ServerPlayer p, BaseForm form, MorphState active, Vec3 heading, int keys, long now, boolean exterior) {
        if (form == BaseForm.CUBE) {
            if (!"braced".equals(active.style())) return;
            if (!supportedBrace(p)) {
                brace = null;
                FormTransitions.style(p, "");
                VariantHooks.emit(p,"unbrace");
                return;
            }
            if (p.position().distanceToSqr(brace) > .0025) FormTransitions.place(p, brace);
            FormPhysics.motion(p, Vec3.ZERO);
        } else if (form == BaseForm.BALL && speed>0) {
            roll(p, heading, keys, now, exterior);
        } else if (form == BaseForm.SHELL) {
            if (chip != null && now >= chip.until()) chip = null;
            int max=FormDimensions.effectiveScale(p, active)>1 ? 5 : 3;
            if(chip!=null){
                VariantHooks.emit(p,"chip_at",chip.position(),null);
                double distance=VariantHooks.emit(p,"recall",p.position(),null,null,3);
                if(distance>3 && plates<max && recover(p,distance,max,true))return;
            }
            int n=Math.max(0,Math.min(max,(int)VariantHooks.emit(p,"plates",p.position(),null,null,plates)));
            if(n>plates && plates==0 && active.style().equals("core")) {
                if(!FormTransitions.style(p,chip==null?"wood":chip.material()))return;
            }
            if (n > plates && n == max) filled(p);
            plates=n;
        }
    }

    private void roll(ServerPlayer p, Vec3 heading, int keys, long now, boolean exterior) {
        if (roll.lengthSqr() < .1 || speed < .17 || now >= rollUntil || MovementIntent.set(keys, MovementIntent.SNEAK)) {
            speed = 0;
            roll = Vec3.ZERO;
            cargo.unload(p);
            VariantHooks.emit(p,"roll_stop");
            FormShaderCues.rollStop(p);
            Vec3 v = p.getDeltaMovement();
            if(!exterior)FormPhysics.motion(p, new Vec3(v.x * .32, v.y, v.z * .32));
            FormTransitions.style(p, "");
            return;
        }
        double driven=VariantHooks.emit(p,"drive",p.position(),heading,null,speed);
        if(Double.isFinite(driven))speed=Math.max(.11,Math.min(3.4,driven));
        if (heading.lengthSqr() > .1 && heading.dot(roll) > -.2) roll = roll.scale(.94).add(heading.scale(.06)).normalize();
        Vec3 next = roll.scale(speed);
        AABB box = p.getBoundingBox();
        Vec3 step = next.scale(1 / 3.0);
        Vec3 bounceFace = null;
        for (int i = 1; i <= 3; i++) {
            if (!FormPhysics.blocksClear(p, box.move(step.scale(i)))) {
                boolean hitX = !FormPhysics.blocksClear(p, box.move(step.x * i, 0, 0));
                boolean hitZ = !FormPhysics.blocksClear(p, box.move(0, 0, step.z * i));
                bounceFace = new Vec3(hitX || !hitZ ? roll.x : 0,0,hitZ || !hitX ? roll.z : 0);
                roll = new Vec3(hitX || !hitZ ? -roll.x : roll.x, 0, hitZ || !hitX ? -roll.z : roll.z).normalize();
                speed=VariantHooks.emit(p,"bounce",p.position(),roll,null,speed*(FormDimensions.effectiveScale(p,MorphSessions.current(p))<1?1.08:.65));
                speed=Math.max(.15,Math.min(3.4,speed));
                AABB contact = box.move(step.scale(i));
                if (FormDimensions.loaded(p.level(), contact) && p.level().getBlockCollisions(p, contact.deflate(1e-5)).iterator().hasNext()) {
                    Growth.unlock(p, "wall_hit");
                    roll = MotionStudies.bounced(p, roll, speed);
                }
                next = roll.scale(speed);
                FormShaderCues.ballBounce(p,bounceFace);
                break;
            }
        }
        Vec3 middle = p.position().add(0, p.getBbHeight() * .55, 0);
        VariantHooks.emit(p,"rolling",p.position(),roll,null,speed);
        for (var contact : FormPhysics.select(p, box.expandTowards(next).inflate(.18), middle, speed + 2, 12,
                a -> FormPhysics.validTarget(p, a, false))) {
            if (rollHits.contains(contact.getUUID()) || !FormPhysics.visible(p, middle, FormPhysics.center(contact))) continue;
            float damage = Math.max(0,Math.min(24, 2+(int)(2*speed)+(float)VariantHooks.emit(p,"impact_bonus",contact.position(),roll,contact,0)));
            if (FormPhysics.hurt(p, contact, "form/ball_impact", damage, false)) {
                rollHits.add(contact.getUUID());
                int grant=Math.min(220-rollCredit,30+(int)(25*speed));
                if(grant>0){rollCredit+=grant;Forms.formCredit(p,grant,true);}
                FormPhysics.propel(contact, roll.scale(.48).add(0, .22, 0));
                FormShaderCues.ballHit(p,contact,contact.position().subtract(p.position()),speed);
            }
        }
        Vec3 v = p.getDeltaMovement();
        if (!exterior) {
            FormPhysics.motion(p,next.add(0,v.y,0));
            BlockPos under=BlockPos.containing(p.position().add(0,-.08,0));
            if(now>=springReady&&p.onGround()&&p.level().getBlockState(under).is(Blocks.SLIME_BLOCK)) {
                springReady=now+12; spring(p,roll,now);
            }
        }
        double cap=VariantHooks.emit(p,"cargo_limit",p.position(),roll,null,6);
        boolean laden=cargo.step(p,now,Math.max(0,Math.min(12,(int)cap)));
        FormTransitions.style(p,laden?"laden":"rolling");
        if (speed>.35 && now%3==0) FormShaderCues.ballRoll(p,roll,speed/1.95);
        speed *= p.isInWater() ? .90 : p.onGround() ? .9695 : .985;
    }

    boolean spring(ServerPlayer p, Vec3 forward, long now) {
        if (!"ball".equals(MorphSessions.current(p).form()) || speed <= 0) return false;
        speed = Math.min(1.95, speed * 1.25 + .20);
        Vec3 direction = forward.lengthSqr() > .1 ? forward : roll;
        FormPhysics.motion(p, direction.scale(speed).add(0, .58, 0));
        rollUntil = Math.max(rollUntil, now + 12);
        FormShaderCues.ballBounce(p,new Vec3(0,-1,0));
        return true;
    }

    private boolean buildShell(ServerPlayer p) {
        long now = p.level().getGameTime();
        float scale = FormDimensions.effectiveScale(p, MorphSessions.current(p));
        double recover=VariantHooks.emit(p,"recall",p.position(),null,null,3);
        if (recover(p,recover,scale>1?5:3,recover>3))return true;
        Set<BlockPos> candidates = new LinkedHashSet<>();
        var hit = FormPhysics.clip(p, p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(3)));
        if (hit.getType() == HitResult.Type.BLOCK) candidates.add(hit.getBlockPos());
        BlockPos pos = p.blockPosition();
        candidates.add(pos.below());
        for (Direction n : Direction.Plane.HORIZONTAL) candidates.add(pos.relative(n));
        for (BlockPos at : candidates) {
            if (!p.level().hasChunkAt(at)) continue;
            BlockState state = p.level().getBlockState(at);
            String material = material(state);
            if (material == null) continue;
            if (!FormTransitions.style(p, material)) {
                Forms.notice(p, "no_room");
                return false;
            }
            if(plates==0&&now>=nextShellCredit){nextShellCredit=now+200;Forms.formCredit(p,40,false);}
            plates = scale > 1 ? 5 : 3;
            filled(p);
            VariantHooks.emit(p,"plate_state",p.position(),null,null,plates);
            FormShaderCues.shellCollect(p,Vec3.atCenterOf(at),material,plates,false);
            return true;
        }
        Forms.notice(p, "shell_material");
        return false;
    }

    private boolean recover(ServerPlayer p,double range,int max,boolean magnetic) {
        if(chip==null||chip.until()<=p.level().getGameTime()||chip.position().distanceToSqr(p.position())>range*range
                ||(!magnetic && !FormPhysics.visible(p,p.getEyePosition(),chip.position().add(0,.18,0)))
                ||!FormTransitions.style(p,chip.material()))return false;
        Vec3 origin=chip.position();
        FormShaderCues.shellCollect(p,chip.position(),chip.material(),chip.count(),true);
        plates=Math.min(max,plates+chip.count());
        if (plates == max) filled(p);
        chip=null;
        VariantHooks.emit(p,"regrowth_credit",p.position(),null,null,1);
        VariantHooks.emit(p,"plate_state",p.position(),null,null,plates);
        if(magnetic) VariantHooks.emit(p,"recall_done",origin,p.position());
        return true;
    }

    private static String material(BlockState state) {
        if (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE) || state.is(Blocks.PACKED_ICE)
                || state.is(Blocks.BLUE_ICE) || state.is(Blocks.POWDER_SNOW)) return "ice";
        if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN)) return "obsidian";
        if (state.is(Blocks.MAGMA_BLOCK)) return "magma";
        if (state.is(BlockTags.IRON_ORES) || state.is(BlockTags.COPPER_ORES)
                || state.is(Blocks.IRON_BLOCK) || state.is(Blocks.COPPER_BLOCK)) return "metal";
        if (state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS)) return "wood";
        if (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER)
                || state.is(Blocks.COBBLESTONE) || state.is(Blocks.BLACKSTONE)) return "stone";
        return null;
    }

    private boolean burst(ServerPlayer p) {
        if (plates <= 0) return false;
        Vec3 at = p.position().add(0, .42, 0);
        double radius = 3 * FormDimensions.effectiveScale(p, MorphSessions.current(p));
        int n = plates;
        String material=MorphSessions.current(p).style();
        if (!FormTransitions.style(p, "core")) return false;
        plates = 0;
        int hits=0;
        VariantHooks.emit(p,"release",at,p.getLookAngle());
        for (var enemy : FormPhysics.enemies(p, at, radius, 16)) {
            if (FormPhysics.hurt(p, enemy, "form/shell_burst", Math.min(6, n * 2), false)) {
                hits++;
                FormPhysics.propel(enemy, FormPhysics.flat(enemy.position().subtract(at)).scale(.65).add(0, .18, 0));
            }
        }
        if(hits>0)Forms.formCredit(p,Math.min(180,(30+10*n)*hits),true);
        FormShaderCues.shellBurst(p,radius,material,n);
        return true;
    }

    float absorb(ServerPlayer p, DamageSource source, float damage) {
        if (plates <= 0 || source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.STARVE)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return 0;
        String style = MorphSessions.current(p).style();
        if ("ice".equals(style) && source.is(DamageTypes.FREEZE)) return damage;
        float resolved = damage;
        if (("obsidian".equals(style) || "metal".equals(style)) && source.is(DamageTypeTags.IS_EXPLOSION)) resolved *= .4f;
        int used = Math.min(plates, (int)Math.ceil(resolved / 4));
        if (used <= 0) return 0;
        plates -= used;
        long now = p.level().getGameTime();
        int previous = chip != null && now < chip.until() && style.equals(chip.material()) ? chip.count() : 0;
        chip = new Chip(style, Math.min(5, previous + used), p.position(), now + 100);
        var attacker=source.getEntity() instanceof net.minecraft.world.entity.LivingEntity living?living:null;
        VariantHooks.emit(p,"chip",p.position(),null,attacker,used);
        if (attacker != null && FormPhysics.validTarget(p, attacker, false)) {
            ArmsStudies.blocked(p, attacker.position().subtract(p.position()));
            Forms.formCredit(p,Math.min(165,used*55),true);
        }
        if (plates == 0) FormTransitions.style(p, "core");
        Vec3 threat=source.getSourcePosition();
        FormShaderCues.shellGuard(p,threat==null?p.getLookAngle():threat.subtract(p.position()),style,used);
        if ("magma".equals(style) && source.getDirectEntity() instanceof net.minecraft.world.entity.LivingEntity hostile
                && FormPhysics.validTarget(p, hostile, false)) hostile.setSecondsOnFire(2);
        return damage - Math.max(0, resolved - used * 4);
    }

    void leave() {
        brace = null;
        roll = Vec3.ZERO;
        rollHits.clear();
        speed = 0;
        rollCredit = 0;
        cargo.clear();
        plates = 0;
        chip = null;
    }
}
