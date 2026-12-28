package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

/** Runtime for one player. Switches discard held input but never replay a released shot. */
final class CombatLoadout {
    static final Map<String, String> HINTS = Map.of(
            "deconstruct", "combat.omniparticles.hint.deconstruct",
            "cannon", "combat.omniparticles.hint.cannon",
            "singularity", "combat.omniparticles.hint.singularity"
    );
    private static final String SELECTION = "selected";
    private final CombatCooldowns cooldowns = new CombatCooldowns();
    private final Deconstruction ray = new Deconstruction();
    boolean steady() {
        return held[0] != null && !held[0].fired && held[0].skill.equals("cannon") && cannon.loaded()>=2;
    }
    Deconstruction beam() { return ray; }
    MatterCannon cannon() { return cannon; }
    Singularity gravity() { return core; }

    boolean beaming() { return ray.beaming(); }
    void extendMark(net.minecraft.world.entity.LivingEntity target, long now) { ray.extend(target.getUUID(), now); }
    boolean hasBrittleMark(ServerPlayer target,long now){return ray.marked(target.getUUID(),now);}
    private final MatterCannon cannon = new MatterCannon();
    private final Singularity core = new Singularity();
    private final Press[] held = new Press[2];
    private String selected;

    private static final class Press {
        final String skill;
        final long start;
        final int core;
        boolean fired;
        Press(String skill, long start, int core) {
            this.skill = skill;
            this.start = start;
            this.core = core;
        }
    }

    CombatLoadout(ServerPlayer player) {
        String id = CombatCooldowns.stored(player).getString(SELECTION);
        selected = HINTS.containsKey(id) && com.whitecloud233.modid.omniparticles.growth.Growth.known(player,id) ? id : "";
    }

    void select(ServerPlayer player,String next){select(player,next,true);}
    void select(ServerPlayer player,String next,boolean notify) {
        cancel(player);
        if (selected.equals("cannon") && !next.equals(selected)) cannon.forgetHook();
        selected = next;
        if (selected.isEmpty()) CombatCooldowns.stored(player).remove(SELECTION);
        else CombatCooldowns.stored(player).putString(SELECTION, selected);
        if(notify)CombatCooldowns.notice(player,HINTS.getOrDefault(next,"combat.omniparticles.loadout.body"));
    }

    static void forgetSelection(ServerPlayer player) { CombatCooldowns.stored(player).remove(SELECTION); }

    void cancel(ServerPlayer player) {
        held[0] = held[1] = null;
        ray.release(player, 0, true);
    }

    void close(ServerPlayer player) {
        cancel(player);
        ray.clearVisuals(player);
        cannon.clearVisuals(player);
        core.clear(player);
    }

    boolean action(ServerPlayer player, int button, Phase phase) {
        if (selected.isEmpty() || !com.whitecloud233.modid.omniparticles.growth.Growth.known(player,selected)) return false;
        long now = player.serverLevel().getGameTime();
        if (phase == Phase.PRESS || phase == Phase.TAP) {
            if (held[button] != null) return true;
            held[button] = new Press(selected, now, core.active() ? core.serial() : -1);
            if (button == 0 && selected.equals("deconstruct")) ray.press(player,now,phase == Phase.PRESS);
            if (phase == Phase.PRESS) return true;
        }
        Press press = held[button];
        held[button] = null;
        if (press == null || !selected.equals(press.skill)) return true;
        if (selected.equals("deconstruct") && button == 0) {
            ray.release(player, now, phase == Phase.CANCEL);
        } else if (phase != Phase.CANCEL) {
            advanceHold(player, press, button, now);
            if (!press.fired) tap(player, press, button, now);
        }
        return true;
    }

    private void advanceHold(ServerPlayer player, Press press, int button, long now) {
        if (press.fired) return;
        if (button == 0 && press.skill.equals("cannon") && now - press.start >= 10) {
            press.fired = true;
            cannon.fire(player, cooldowns, true);
        } else if (button == 1 && now - press.start >= 8) {
            if (press.skill.equals("deconstruct")) {
                press.fired = true;
                ray.shatter(player, cooldowns, true, now);
            } else if (press.skill.equals("cannon")) {
                press.fired=true;
                cannon.devour(player,cooldowns);
            } else if (press.skill.equals("singularity") && press.core != -1) {
                press.fired = true;
                if (core.active() && core.serial() == press.core) core.finish(player, true);
            }
        }
    }

    private void tap(ServerPlayer player, Press press, int button, long now) {
        switch (press.skill) {
            case "deconstruct" -> ray.shatter(player, cooldowns, false, now);
            case "cannon" -> {
                if (button == 0) cannon.fire(player, cooldowns, false);
                else cannon.lift(player);
            }
            case "singularity" -> {
                if (button == 0 && press.core < 0) core.cast(player, cooldowns);
                else if (button == 1) {
                    if (press.core == -1 && !core.active()) core.wave(player);
                    else if (core.active() && core.serial() == press.core) core.finish(player, false);
                }
            }
        }
    }

    void tick(ServerPlayer player, long now, boolean human) {
        if (human) {
            for (int i = 0; i < held.length; i++) {
                if (held[i] != null) advanceHold(player, held[i], i, now);
            }
        } else if (held[0] != null || held[1] != null) cancel(player);
        ray.tick(player, now);
        cannon.tick(player, now, human && selected.equals("cannon"));
        core.tick(player, now);
    }

    boolean refundPrimary(ServerPlayer player,int ticks) {
        return switch(selected) {
            case "cannon" -> cooldowns.refund(player,"cannon_meteor",ticks);
            case "singularity" -> cooldowns.refund(player,"singularity_cast",ticks);
            // Deconstruction primary is an ongoing beam, not a timed ultimate.
            default -> false;
        };
    }

    HudSync.Buttons buttons(ServerPlayer p,String id) {
        if(!selected.equals(id))return HudSync.Buttons.EMPTY;
        return switch(id) {
            case "deconstruct" -> new HudSync.Buttons(ray.beaming()?"beam":"ready",0,cooldowns.remainingTicks(p,"decon_shatter"),0,cooldowns.totalTicks(p,"decon_shatter",80));
            // Meteor and devour are hold-only cooldowns: a tap can still fire or lift matter.
            case "cannon" -> new HudSync.Buttons(cannon.loaded()>0?"loaded":"ready",0,0,0,0);
            case "singularity" -> new HudSync.Buttons(core.active()?(core.pulling()?"pull":"flight"):"ready",
                    core.active()?0:cooldowns.remainingTicks(p,"singularity_cast"),0,cooldowns.totalTicks(p,"singularity_cast",120),0);
            default -> HudSync.Buttons.EMPTY;
        };
    }

    net.minecraft.world.phys.Vec3 aimedCore(ServerPlayer player) { return core.aimed(player); }

    boolean intercept(ServerPlayer player) {
        return selected.equals("cannon") && cannon.intercept(player);
    }
}
