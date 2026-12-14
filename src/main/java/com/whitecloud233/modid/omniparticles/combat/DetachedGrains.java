package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import com.whitecloud233.modid.omniparticles.body.ArmorAppearance;
import net.minecraft.world.phys.Vec3;

/** Original BASE uniform packing only. This adapter cannot acquire grains or change gameplay. */
public final class DetachedGrains {
    static final Vec3 CHEST=new Vec3(0,18,0);
    private static final EquipmentSlot[] ARMOR={
        EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET
    };

    private DetachedGrains() {}

    /** Take just before a successful synchronous borrow; both snapshots are defensive copies. */
    public static BitSet claims(ServerPlayer p) { return MorphResources.hidden(p); }
    public static BitSet acquired(ServerPlayer p,BitSet previous) {
        var ids=claims(p);
        ids.andNot(previous);
        return ids;
    }

    public static float span(BitSet ids) {
        return ids.isEmpty()?2048f*GrainPool.CAPACITY:pack(ids.nextSetBit(0),ids.length());
    }

    static float[] runs(BitSet ids) {
        if(ids.isEmpty())return new float[]{span(ids),0};
        record Run(int first,int end) {}
        var runs=new ArrayList<Run>();
        for(int start=ids.nextSetBit(0);start>=0;){
            int end=ids.nextClearBit(start);
            runs.add(new Run(start,end));
            start=ids.nextSetBit(end);
        }
        runs.sort(Comparator.comparingInt(row->row.first()-row.end()));
        float[] out={0,0};
        for(int i=0;i<Math.min(2,runs.size());i++) {
            var row=runs.get(i);
            out[i]=pack(row.first,row.end);
        }
        return out;
    }

    static int moundCount(BitSet ids) {
        return ids.isEmpty()?80:Math.max(30,Math.min(80,ids.cardinality()));
    }

    private static float pack(int first,int end) {
        return first+2048*Math.min(2047,Math.max(0,end-first));
    }

    public static float palette(ServerPlayer p) {
        int packed=0;
        for(int i=0;i<ARMOR.length;i++) {
            var item=p.getItemBySlot(ARMOR[i]).getItem();
            if(!(item instanceof ArmorItem armor))continue;
            int code=ArmorAppearance.paletteIndex(armor.getMaterial());
            packed|=code<<(3*i);
        }
        return packed;
    }

    static float[] offset(Vec3 world,Vec3 origin,float fourth) {
        Vec3 point=world.subtract(origin);
        return new float[]{(float)(16*point.x),(float)(16*point.y),(float)(-16*point.z),fourth};
    }

    static Vec3 bodyPoint(ServerPlayer p,Vec3 model) {
        double yaw=Math.toRadians(p.yBodyRot);
        double c=Math.cos(yaw), s=Math.sin(yaw);
        double scale=Forms.effectiveScale(p,MorphSessions.current(p))/16.;
        return p.position().add((model.x*c+model.z*s)*scale,model.y*scale,(model.x*s-model.z*c)*scale);
    }
}
