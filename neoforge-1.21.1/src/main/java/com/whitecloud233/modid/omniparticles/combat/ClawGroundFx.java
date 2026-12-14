package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import java.util.ArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Short-lived authored ground art. It follows an accepted claw impact without changing Java damage or terrain. */
final class ClawGroundFx {
    private record Ground(int slot, Vec3 at, Vec3 aim, double radius,int style,long born,long until,CombatTuning mod) {}
    private final ArrayList<Ground> fields=new ArrayList<>(2);

    int size() { return fields.size(); }
    long oldest() { return fields.isEmpty()?Long.MAX_VALUE:fields.get(0).born(); }

    void add(ServerPlayer owner,Vec3 at,Vec3 aim,CombatTuning mod,long now) {
        if(mod.element()==null)return;
        int style=switch(mod.element()) {
            case AMBER -> OrganShaderFx.CRYSTALS;
            case STEAM -> OrganShaderFx.LAVA;
            case LANTERN -> OrganShaderFx.ROOTS;
            default -> -1;
        };
        if(style<0)return;
        if(fields.size()>=2)evict(owner);
        int slot=OrganShaderFx.FIELD_START;
        if(!fields.isEmpty()&&fields.get(0).slot()==slot)slot++;
        long total=mod.duration(mod.is(Element.AMBER)?120:90);
        double radius=mod.radius(mod.is(Element.LANTERN)?5:4.5);
        var field=new Ground(slot,at,aim,radius,style,now,now+total,mod);
        fields.add(field);
        write(owner,field,now);
    }

    void tick(ServerPlayer owner,long now) {
        for(var it=fields.iterator();it.hasNext();) {
            var field=it.next();
            if(now>=field.until() || owner.distanceToSqr(field.at())>48*48
                    || !CombatWorld.loaded(owner,field.at(),field.at())) {
                OrganShaderFx.stop(owner,field.slot());
                it.remove();
            } else if((now-field.born())%4==0)write(owner,field,now);
        }
    }

    private static void write(ServerPlayer owner,Ground field,long now) {
        OrganShaderFx.ground(owner,field.slot(),field.at(),field.aim(),field.radius(),field.style(),
            field.until()-now,field.until()-field.born(),field.mod());
    }

    void evict(ServerPlayer owner) {
        if(!fields.isEmpty())OrganShaderFx.stop(owner,fields.remove(0).slot());
    }

    void clear(ServerPlayer owner) {
        for(var field:fields)OrganShaderFx.stop(owner,field.slot());
        fields.clear();
    }
}
