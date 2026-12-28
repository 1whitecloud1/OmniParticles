package com.whitecloud233.modid.omniparticles.mimic.compat;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.List;

/** One explicit encounter per craft. No natural spawns, world edits, stack-supplied entity NBT or journal writes. */
final class SourcePrism extends Item {
    private static final String KEY = "item.omniparticles.source_prism.";
    private static final int LOCAL_LIMIT = 6;

    SourcePrism() { super(new Properties().stacksTo(16)); }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(KEY + "use").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(KEY + "cost").withStyle(ChatFormatting.GRAY));
        for (var source : LaterSpecies.values()) {
            var item = BuiltInRegistries.ITEM.get(source.catalyst);
            var color = switch (source.family) {
                case SWIM -> ChatFormatting.BLUE;
                case HOSTILE -> ChatFormatting.RED;
                default -> ChatFormatting.GRAY;
            };
            lines.add(Component.translatable(KEY + "pair", item.getDescription(), source.body().title()).withStyle(color));
        }
        lines.add(Component.translatable(KEY + "water").withStyle(ChatFormatting.AQUA));
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        if (context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
                || player.getCooldowns().isOnCooldown(this)) return InteractionResult.FAIL;
        var world = player.serverLevel();
        var catalyst = player.getOffhandItem();
        var source = LaterSpecies.fromCatalyst(BuiltInRegistries.ITEM.getKey(catalyst.getItem()));
        if (source == null || catalyst.isEmpty()) return fail(player, "use");
        if (source.family == LaterSpecies.Family.HOSTILE && world.getDifficulty() == Difficulty.PEACEFUL)
            return fail(player, "peaceful");

        var floor = context.getClickedPos();
        var pos = floor.above();
        if (context.getClickedFace() != Direction.UP || !world.hasChunkAt(floor) || !player.canReach(floor, 0)
                || !world.mayInteract(player, floor) || !world.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, Direction.UP, context.getItemInHand())
                || !world.getBlockState(floor).isFaceSturdy(world, floor, Direction.UP)) return fail(player, "space");
        if (source.family == LaterSpecies.Family.SWIM && !world.isWaterAt(pos)) return fail(player, "water");
        if (world.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(12),
                m -> m instanceof LaterMob || m instanceof LaterHostile).size() >= LOCAL_LIMIT) return fail(player, "limit");

        var type = LaterForms.type(source.id);
        if (!(type.create(world) instanceof Mob mob)) return InteractionResult.FAIL;
        boolean hover = source.family == LaterSpecies.Family.FLY && source != LaterSpecies.HAPPY_GHAST;
        mob.moveTo(hover ? pos.above() : pos, player.getYRot() + 180, 0);
        if (!fits(world, mob, source)) return fail(player, "space");
        if (mob instanceof LaterFlier flier && source.fleeting()) flier.calledBy(player);
        ForgeEventFactory.onFinalizeSpawn(mob, world, world.getCurrentDifficultyAt(pos), MobSpawnType.TRIGGERED, null, null);
        if (mob.isSpawnCancelled() || !world.addFreshEntity(mob)) return InteractionResult.FAIL;

        if (!player.isCreative()) {
            catalyst.shrink(1);
            context.getItemInHand().shrink(1);
        }
        player.getCooldowns().addCooldown(this, 40);
        mob.gameEvent(GameEvent.ENTITY_PLACE, player);
        mob.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1);
        world.sendParticles(ParticleTypes.END_ROD, mob.getX(), mob.getY(.5), mob.getZ(), 12, .25, .4, .25, .02);
        if (source == LaterSpecies.ZOMBIE_NAUTILUS || source == LaterSpecies.COPPER_GOLEM || source.fleeting())
            player.displayClientMessage(Component.translatable(KEY + (source.fleeting() ? "fleeting" : source.id)), true);
        return InteractionResult.CONSUME;
    }

    private static boolean fits(ServerLevel world, Mob mob, LaterSpecies source) {
        var box = mob.getBoundingBox();
        var min = BlockPos.containing(box.minX, box.minY, box.minZ);
        var max = BlockPos.containing(box.maxX - 1e-6, box.maxY - 1e-6, box.maxZ - 1e-6);
        var border = world.getWorldBorder();
        return world.isInWorldBounds(min) && world.isInWorldBounds(max) && world.hasChunksAt(min, max)
                && border.isWithinBounds(min) && border.isWithinBounds(max)
                && world.noCollision(mob, box) && world.isUnobstructed(mob)
                && (source.family == LaterSpecies.Family.SWIM || !world.containsAnyLiquid(box));
    }

    private static InteractionResult fail(ServerPlayer player, String reason) {
        player.displayClientMessage(Component.translatable(KEY + reason), true);
        return InteractionResult.FAIL;
    }
}
