package com.whitecloud233.modid.omniparticles.elements;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Short-lived world plants and mires. They don't modify terrain or create persistent entities. */
final class ReactionFields {
    private record Field(ReactionEffect cast, Vec3 center, long expires, boolean fruit, int visualSlot) {}
    private final List<Field> active = new ArrayList<>();
    private static final int PER_OWNER = 6, WORLD_LIMIT = 128;
    private int nextVisual;

    void fruit(ReactionEffect cast) {
        add(cast, cast.at().add(-.65,.4,0), 50, true);
        add(cast, cast.at().add(.65,.4,0), 50, true);
    }
    void mire(ReactionEffect cast) { add(cast, cast.at(), 60, false); }
    private void add(ReactionEffect cast, Vec3 center, int ticks, boolean fruit) {
        var own = active.stream().filter(field -> field.cast.owner() == cast.owner()).toList();
        if (own.size() >= PER_OWNER) drop(own.get(0),cast.level());
        if (active.size() >= WORLD_LIMIT) drop(active.get(0),cast.level());
        var row = new Field(cast,center,cast.level().getGameTime()+ticks,fruit,0x5100+(nextVisual++&0x1ff));
        active.add(row);
        visual(row,ticks);
    }

    private static void visual(Field row,long remaining) {
        var style=row.fruit?AlchemyVisuals.Style.BLOOM_FRUIT:AlchemyVisuals.Style.QUICKSAND_MIRE;
        AlchemyVisuals.send(row.cast.owner(),row.visualSlot,style,row.center,row.center,Vec3.ZERO,
                row.fruit?Element.LANTERN:Element.AMBER,row.cast.radius(),remaining);
    }

    private void drop(Field row,ServerLevel world) {
        if(active.remove(row) && !row.cast.owner().isRemoved() && row.cast.owner().level()==world)
            AlchemyVisuals.stop(row.cast.owner(),row.visualSlot);
    }
    void tick(ServerLevel world) {
        long now = world.getGameTime();
        for (var field : List.copyOf(active)) {
            var cast = field.cast;
            if (cast.owner().isRemoved() || !cast.owner().isAlive() || cast.owner().level() != world ||
                    !world.hasChunkAt(net.minecraft.core.BlockPos.containing(field.center))) {
                drop(field,world); continue;
            }
            if (field.fruit) {
                if (now >= field.expires || !cast.enemies(field.center, 2 * cast.reach()).isEmpty()) {
                    drop(field,world);
                    for (var enemy : cast.enemies(field.center, cast.radius())) cast.hit(enemy, 2.5f);
                    friends(cast, field.center, 4 * cast.reach()).forEach(friend -> {
                        friend.heal(2f);
                        friend.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60));
                    });
                } else if (now%4==0) visual(field,field.expires-now);
            } else if (now >= field.expires) {
                drop(field,world);
            } else if (now % 2 == 0) {
                for (var enemy : cast.enemies(field.center, cast.radius()))
                    enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 22, 4));
                if(now%4==0)visual(field,field.expires-now);
            }
        }
    }
    static List<Player> friends(ReactionEffect e, Vec3 pos, double radius) {
        return e.level().players().stream().filter(p -> p.isAlive() && !p.isSpectator() &&
                p.distanceToSqr(pos) <= radius * radius && friendly(e.owner(), p)).map(p -> (Player)p).toList();
    }
    static boolean friendly(Player first, Player second) {
        return com.whitecloud233.modid.omniparticles.settings.PlayerRelations.friendly(first,second);
    }
}
