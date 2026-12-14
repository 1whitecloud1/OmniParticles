package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.variants.VariantHooks;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Ribbon surface locomotion, paper stance and loose-soil body actions. */
final class SurfaceMotion {
    private final RibbonSnare snare = new RibbonSnare();
    private BlockPos paperBlock;
    private Vec3 paperAnchor;
    private Direction paperFace;
    private Direction ribbonFace;
    private Double hangHeight;
    private final ArrayList<UUID> bound = new ArrayList<>(2);
    private long boundUntil;
    private boolean sinkOnSoft = true;
    private Vec3 sandCushion;
    private long sandCushionUntil;
    private boolean matLoan;
    private long concealReady;
    private static final String MAT="form/field_sand";

    boolean action(ServerPlayer p, BaseForm form, boolean primary, int held) {
        return switch (form) {
            case RIBBON -> primary ? lunge(p) : tie(p);
            case PAPER -> primary ? attachPaper(p) : foldPaper(p);
            case SAND -> primary ? sandFan(p, held) : bury(p);
            default -> false;
        };
    }

    void tick(ServerPlayer p, BaseForm form, MorphState active, Vec3 direction, int bits, long now, boolean exterior) {
        switch (form) {
            case RIBBON -> { if(!exterior)ribbon(p, active, direction, bits); }
            case PAPER -> paper(p, active, direction, bits, exterior);
            case SAND -> sand(p, active, now);
            default -> {}
        }
    }

    void tickDetached(ServerPlayer p, SolidMotion motion, long now) {
        snare.tick(p, motion, now);
        if(matLoan&&now>=sandCushionUntil){MorphResources.release(p,MAT);matLoan=false;sandCushion=null;}
        if(matLoan&&sandCushion!=null&&now%16==0)FormPhysics.cue(p,ParticleTypes.CLOUD,sandCushion,12,.90,.045,.012);
    }

    private boolean tie(ServerPlayer p) {
        LivingEntity first=null,second=null;
        if(p.level().getGameTime()<boundUntil)for(UUID id:bound){
            if(!(p.serverLevel().getEntity(id) instanceof LivingEntity a)||!FormPhysics.validTarget(p,a,true))continue;
            if(first==null)first=a;else second=a;
        }
        if(snare.choose(p,first,second)){bound.clear();return true;}
        return false;
    }

    private boolean lunge(ServerPlayer p) {
        float scale = FormDimensions.effectiveScale(p, MorphSessions.current(p));
        double reach=VariantHooks.emit(p,"lunge_aim",p.position(),p.getLookAngle(),null,5*scale);
        if(reach<0)return true;
        LivingEntity target = FormPhysics.aim(p, reach, .82, false);
        Vec3 direction = target == null ? FormPhysics.flat(p.getLookAngle())
                : FormPhysics.center(target).subtract(p.getEyePosition()).normalize();
        if (direction.lengthSqr() < .2) return false;
        double length = target == null ? 2.25 : Math.min(4.8 * scale,
                p.position().distanceTo(target.position()) - Math.max(.45, target.getBbWidth() * .5));
        Vec3 start = p.position();
        Vec3 end = start;
        AABB startBox = p.getBoundingBox();
        for (double d = .15; d <= Math.max(.25, length); d += .15) {
            Vec3 next = start.add(direction.scale(d));
            if (!FormDimensions.clear(p, startBox.move(next.subtract(start)))) break;
            end = next;
        }
        if (end.equals(start) && target == null) return false;
        if (start.distanceToSqr(end) > .01) FormTransitions.place(p, end);
        FormPhysics.motion(p, direction.scale(.26).add(0, .12, 0));

        int hits = 0;
        bound.clear();
        Vec3 middle = start.add(0, .24, 0);
        Vec3 renderStart = start.add(0,p.getBbHeight()*.5,0);
        Vec3 renderEnd = end.add(0,p.getBbHeight()*.5,0);
        Vec3 bindSource=renderStart;
        for (var caught : FormPhysics.select(p, new AABB(middle, end.add(0, .24, 0)).inflate(.68 * scale),
                middle, 6 * scale, 12, a -> FormPhysics.validTarget(p, a, a == target)
                        && FormPhysics.visible(p, middle, FormPhysics.center(a)))) {
            if (hits == 2) break;
            if (FormPhysics.hurt(p, caught, "form/ribbon_lunge", 2, caught == target)) {
                if (hits==0) {
                    var center = FormPhysics.center(caught);
                    renderEnd = caught.getBoundingBox().clip(renderStart,center).orElse(center);
                }
                caught.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 38, 3), p);
                bound.add(caught.getUUID());
                FormShaderCues.ribbonBind(p,bindSource,caught);
                bindSource=caught.position().add(0,caught.getBbHeight()*.5,0);
                boundUntil=p.level().getGameTime()+38;
                hits++;
            }
        }
        if(hits>0)Forms.formCredit(p,Math.min(120,45*hits),true);
        if (start.distanceToSqr(end)>.01) FormShaderCues.ribbonLunge(p,renderStart,end.add(0,p.getBbHeight()*.5,0));
        VariantHooks.emit(p,"lunge_render",renderStart,renderEnd.subtract(renderStart),null,hits);
        return true;
    }

    private void ribbon(ServerPlayer p, MorphState state, Vec3 direction, int bits) {
        Vec3 center = p.position().add(0, p.getBbHeight() * .55, 0);
        Vec3 v = p.getDeltaMovement();
        boolean jump = MovementIntent.set(bits, MovementIntent.JUMP);
        boolean sneak = MovementIntent.set(bits, MovementIntent.SNEAK);
        if (!sneak && (jump || "ceiling".equals(state.style()))) {
            if (FormPhysics.clip(p, center, center.add(0, p.getBbHeight() * .45 + .18, 0)).getType() == HitResult.Type.BLOCK) {
                if (FormTransitions.style(p, "ceiling")) {
                    VariantHooks.emit(p,"climbing");
                    FormPhysics.motion(p, direction.scale(.24).add(0, .06, 0));
                }
                return;
            }
        }
        Direction[] faces = { Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST };
        for (Direction face : faces) {
            Vec3 toward = Vec3.atLowerCornerOf(face.getNormal());
            double push = direction.dot(toward);
            if (push < .6 && (face != ribbonFace || push < -.3)) continue;
            var hit = FormPhysics.clip(p, center, center.add(toward.scale(p.getBbWidth() * .5 + .26)));
            if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != face.getOpposite()) continue;
            ribbonFace = face;
            if (FormTransitions.style(p, "climb")) {
                VariantHooks.emit(p,"climbing");
                if(hangHeight==null)hangHeight=p.getY();
                double y = jump || push>=.6&&!sneak ? .22 : sneak ? -.19 : Math.max(-.15,Math.min(.15,(hangHeight-p.getY())*.6));
                if(jump||push>=.6||sneak)hangHeight=null;
                Vec3 lateral = direction.subtract(toward.scale(push)).scale(.19);
                FormPhysics.motion(p, lateral.add(toward.scale(.06)).add(0, y, 0));
                p.resetFallDistance();
            }
            return;
        }
        ribbonFace = null;
        hangHeight = null;
        if ("climb".equals(state.style()) || "ceiling".equals(state.style())) {
            FormTransitions.style(p, "");
            VariantHooks.emit(p,"unclimbed");
            FormPhysics.motion(p, new Vec3(v.x, Math.min(-.035, v.y), v.z));
        }
    }

    private boolean attachPaper(ServerPlayer p) {
        if ("wall".equals(MorphSessions.current(p).style())) {
            paperBlock = null;
            paperAnchor = null;
            paperFace=null;
            boolean removed=FormTransitions.style(p, "");
            if(removed)VariantHooks.emit(p,"unfold");
            return removed;
        }
        float scale = FormDimensions.effectiveScale(p, MorphSessions.current(p));
        Vec3 center = p.position().add(0, .65 * scale, 0);
        BlockHitResult picked = null;
        double distance = .86 * .86;
        for (Direction face : Direction.Plane.HORIZONTAL) {
            Vec3 toward = Vec3.atLowerCornerOf(face.getNormal());
            var wall = FormPhysics.clip(p, center, center.add(toward.scale(.85 * Math.max(1, scale))));
            double score = wall.getLocation().distanceToSqr(center);
            if (wall.getType() == HitResult.Type.BLOCK && wall.getDirection() == face.getOpposite() && score < distance) {
                picked = wall;
                distance = score;
            }
        }
        if (picked == null) {
            Forms.notice(p, "paper_wall");
            return false;
        }
        Vec3 n = Vec3.atLowerCornerOf(picked.getDirection().getNormal());
        Vec3 close = picked.getLocation().add(n.scale(Math.max(.28 * scale, p.getBbWidth()) * .5 + .0078125));
        Vec3 feet = new Vec3(close.x, p.getY(), close.z);
        if (!FormDimensions.clear(p, p.getBoundingBox().move(feet.subtract(p.position())))) {
            Forms.notice(p, "no_room");
            return false;
        }
        if (!FormTransitions.style(p, "wall")) return false;
        paperBlock = picked.getBlockPos().immutable();
        paperFace=picked.getDirection();
        paperAnchor = feet;
        // Rotate the sheet so its forward normal points away from the wall.
        p.setYRot(picked.getDirection().toYRot());
        p.setYHeadRot(p.getYRot());
        FormTransitions.place(p, feet);
        VariantHooks.emit(p,"unfold");
        return true;
    }

    private boolean foldPaper(ServerPlayer p) {
        MorphState state = MorphSessions.current(p);
        String next = "edge".equals(state.style()) ? "" : "edge";
        if (!FormTransitions.style(p, next)) {
            Forms.notice(p, "no_room");
            return false;
        }
        paperBlock = null;
        paperAnchor = null;
        paperFace=null;
        VariantHooks.emit(p,"unfold");
        return true;
    }

    private void paper(ServerPlayer p, MorphState state, Vec3 direction, int bits, boolean exterior) {
        boolean jump=MovementIntent.set(bits,MovementIntent.JUMP);
        if(p.isInWater()) {
            if(VariantHooks.emit(p,"immersed",p.position(),direction,null,direction.lengthSqr()>.1?1:0)>1)return;
            if(!exterior)Forms.select(p,"human");
            return;
        }
        if((state.style().equals("wall")||state.style().equals("edge"))&&p.level().getGameTime()%8==0)conceal(p,state);
        if ("wall".equals(state.style())) {
            if (paperBlock == null || paperAnchor == null || !p.level().hasChunkAt(paperBlock)
                    || p.level().getBlockState(paperBlock).getCollisionShape(p.level(), paperBlock).isEmpty()
                    || p.position().distanceToSqr(paperAnchor) > 2.25
                    || !FormDimensions.swept(p, p.getBoundingBox(), paperAnchor.subtract(p.position()))) {
                paperBlock = null;
                paperAnchor = null;
                FormTransitions.style(p, "");
                return;
            }
            Vec3 normal=Vec3.atLowerCornerOf(paperFace.getNormal());
            if(VariantHooks.emit(p,"on_wall",p.position(),normal.reverse(),null,jump?1:0)>1)return;
            Vec3 slide=direction.subtract(normal.scale(direction.dot(normal))).scale(.19);
            Vec3 there=paperAnchor.add(slide);
            if(slide.lengthSqr()>.001&&FormDimensions.swept(p,p.getBoundingBox(),there.subtract(p.position()))){
                Vec3 first=there.add(0,.65*FormDimensions.effectiveScale(p,state),0);
                var face=FormPhysics.clip(p,first,first.subtract(normal.scale(p.getBbWidth()*.5+.08)));
                if(face.getType()==HitResult.Type.BLOCK&&face.getDirection()==paperFace){paperBlock=face.getBlockPos().immutable();paperAnchor=there;}
            }
            if (p.position().distanceToSqr(paperAnchor) > .0025) FormTransitions.place(p, paperAnchor);
            FormPhysics.motion(p, Vec3.ZERO);
            p.resetFallDistance();
            return;
        }
        if ("edge".equals(state.style()) || exterior) return;
        Vec3 current = p.getDeltaMovement();
        if (p.onGround() || p.isInWater()) {
            if ("glide".equals(state.style())) FormTransitions.style(p, "");
        } else if (current.y < -.10 || "glide".equals(state.style())) {
            if (FormTransitions.style(p, "glide")) {
                if (VariantHooks.emit(p,"gliding",p.position(),p.getLookAngle(),null,jump?1:0)>1)return;
                Vec3 look = FormPhysics.flat(p.getLookAngle());
                double lift = warmBelow(p) ? (FormDimensions.effectiveScale(p,state)<1?.38:.19) : -.09;
                FormPhysics.motion(p,look.scale(.24).add(0,lift,0));
                p.resetFallDistance();
            }
        }
    }

    private void conceal(ServerPlayer p,MorphState state) {
        Vec3 center=p.position().add(0,.45,0);
        int cleared=0;
        for(var enemy:FormPhysics.enemies(p,center,14,24)) {
            if(!(enemy instanceof Mob mob)||mob.getTarget()!=p||p.distanceToSqr(mob)<=2.25)continue;
            if(state.style().equals("wall")||Math.abs(FormPhysics.flat(mob.position().subtract(center)).dot(FormPhysics.flat(p.getLookAngle())))>.8){
                mob.setTarget(null);
                cleared++;
            }
        }
        long now=p.level().getGameTime();
        if(cleared>0&&now>=concealReady){concealReady=now+30;Forms.formCredit(p,Math.min(75,cleared*25),true);}
    }

    private static boolean warmBelow(ServerPlayer p) {
        BlockPos start = p.blockPosition();
        for (int i = 1; i <= 5; i++) {
            BlockPos at = start.below(i);
            if (!p.level().hasChunkAt(at)) return false;
            BlockState state = p.level().getBlockState(at);
            if (state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.FIRE) || state.is(Blocks.CAMPFIRE)
                    && state.getValue(net.minecraft.world.level.block.CampfireBlock.LIT)) return true;
            if (state.isSolidRender(p.level(), at)) return false;
        }
        return false;
    }

    private boolean bury(ServerPlayer p) {
        boolean buried = "buried".equals(MorphSessions.current(p).style());
        if (!buried && !looseFloor(p)) {
            Forms.notice(p, "sand_floor");
            return false;
        }
        boolean changed = FormTransitions.style(p, buried ? "" : "buried");
        if (changed) {
            sinkOnSoft = !buried;
            if(buried)VariantHooks.emit(p,"emerge");
            sandPicture(p,buried);
        }
        return changed;
    }

    private void sand(ServerPlayer p, MorphState state, long now) {
        if (looseFloor(p) && sinkOnSoft) {
            boolean entered=!"buried".equals(state.style());
            boolean buried=FormTransitions.style(p, "buried");
            if (buried&&entered) sandPicture(p,false);
            if (buried && now % 10 == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 13, 1, false, false));
                for (var hostile : FormPhysics.enemies(p, p.position().add(0, .18, 0), 3, 12)) {
                    if (hostile instanceof Mob mob && mob.getTarget() == p) mob.setTarget(null);
                }
            }
        } else if (!p.onGround() && p.getDeltaMovement().y < -.4) {
            FormTransitions.style(p, "cascade");

        } else if (!state.style().isEmpty()) {
            if(state.style().equals("buried")){
                VariantHooks.emit(p,"emerge");
                sandPicture(p,true);
            }
            FormTransitions.style(p, "");
        }
    }

    private static void sandPicture(ServerPlayer p,boolean emerged) {
        BlockPos floor=BlockPos.containing(p.getX(),p.getY()-.08,p.getZ());
        FormShaderCues.sand(p,p.level().getBlockState(floor),emerged);
    }

    private static boolean looseFloor(ServerPlayer p) {
        BlockPos floor = BlockPos.containing(p.getX(), p.getY() - .08, p.getZ());
        BlockState state = p.level().getBlockState(floor);
        return state.is(BlockTags.SAND) || state.is(BlockTags.DIRT) || state.is(BlockTags.SNOW)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.POWDER_SNOW);
    }

    private boolean sandFan(ServerPlayer p, int held) {
        double scale = FormDimensions.effectiveScale(p, MorphSessions.current(p));
        double radius = (3 + Math.min(20, held) / 10.0) * scale;
        Vec3 aim = p.getLookAngle().normalize(), from = p.position().add(0, .18 * scale, 0);
        boolean replace=VariantHooks.emit(p,"fan",from,aim,null,held)!=held;
        int hit=0;
        for (var enemy : FormPhysics.enemies(p, from, radius, 20)) {
            if (FormPhysics.center(enemy).subtract(from).normalize().dot(aim) < .45) continue;
            VariantHooks.emit(p,"fan",from,aim,enemy,held);
            if(!replace)enemy.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0), p);
            if (enemy instanceof Mob mob) mob.setTarget(null);
            hit++;
        }
        if(hit>0)Forms.formCredit(p,Math.min(180,(held>=10?45:35)*hit),true);
        BlockPos feet = p.blockPosition();
        for (Direction face : Direction.Plane.HORIZONTAL) {
            if (aim.dot(Vec3.atLowerCornerOf(face.getNormal())) <= 0) continue;
            BlockPos at = feet.relative(face);
            BlockState state = p.level().getBlockState(at);
            if ((state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)) && FormPhysics.mayEdit(p, at, state)) {
                p.level().removeBlock(at, false);
            }
        }
        if (!replace) for (int i = 1; i <= 6; i++) {
            Vec3 at = from.add(aim.scale(radius * i / 6));
            if (!FormPhysics.visible(p, from, at)) break;
            FormPhysics.cue(p, ParticleTypes.CLOUD, at, 5, .11 * i, .04 * i, .04);
        }
        return true;
    }

    void landed(ServerPlayer p) {
        sandCushion=p.position();sandCushionUntil=p.level().getGameTime()+16;
        FormPhysics.cue(p,ParticleTypes.CLOUD,sandCushion,28,.88,.12,.032);
        VariantHooks.emit(p,"mat");
    }

    boolean cushioned(ServerPlayer source, ServerPlayer other) {
        boolean match=sandCushion != null && source.level().getGameTime() < sandCushionUntil
                && Math.abs(other.getY() - sandCushion.y) < .65
                && Math.abs(other.getX() - sandCushion.x) <= 1.5
                && Math.abs(other.getZ() - sandCushion.z) <= 1.5;
        if(match)VariantHooks.emit(source,"mat_land",other);
        return match;
    }

    void leave(ServerPlayer p, boolean keep) {
        if(keep){
            long now=p.level().getGameTime();
            snare.detach(now);
            if(!matLoan&&sandCushion!=null&&now<sandCushionUntil&&MorphResources.borrow(p,MAT,240)){
                matLoan=true;
                sandCushionUntil=now+120;
            }
        }
        paperBlock = null;
        paperAnchor = null;
        paperFace=null;
        ribbonFace = null;
        hangHeight=null;
        bound.clear();
        sinkOnSoft = true;
    }

    void reset(ServerPlayer player) {
        snare.clear(player);
        if(matLoan)MorphResources.release(player,MAT);
        matLoan=false;
        sandCushion = null;
        leave(player,false);
    }
}
