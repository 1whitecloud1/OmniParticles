package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.LoadoutInfusion;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.forms.ParticleBoat;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.server.level.ServerPlayer;

/** Bedrock variant_loadout: one request, not independent packets for body, coat and skill. */
public final class DiscreteLoadout {
    private DiscreteLoadout() {}
    static void apply(ServerPlayer p,String value,Phase edge) {
        if(edge!=Phase.TAP)return;
        String[] fields=value.split("/",-1);
        if(fields.length!=3)return;
        String form=fields[0], recipe=fields[1], skill=fields[2];
        boolean main=CombatLoadout.HINTS.containsKey(skill), organ=OrganArsenal.known(skill);
        if(BaseForm.byId(form)==null||!(recipe.equals("none")||recipe.equals("free")||Element.byId(recipe).isPresent())
                ||!(main||organ||skill.equals("none")))return;
        if(main&&!form.equals("human")){CombatCooldowns.notice(p,"离散战斗编队需要微粒人形");return;}
        if(!available(p,form))return;
        boolean crossing=!MorphSessions.current(p).form().equals(form);
        if(crossing&&!Forms.select(p,form))return;
        if(!MorphSessions.current(p).form().equals(form))return;

        boolean found=LoadoutInfusion.apply(p,recipe);
        if(main)CombatHooks.select(p,skill,Phase.TAP);
        else if(organ)SpecialSkills.select(p,skill,Phase.TAP);
        else if(form.equals("human")&&!crossing&&(recipe.equals("none")||!found)
                &&!CombatHooks.main(p).isEmpty())CombatHooks.select(p,"off",Phase.TAP);
        if(!main&&!organ)SpecialSkills.appliedMixture(p,found&&!recipe.equals("none"));
        if(!found)CombatCooldowns.notice(p,skill.equals("none")?"缺少配方材料，已仅切换基础形态":"缺少配方材料，已切换纯净特技");
    }

    /** Standalone recipe wheel selection uses the same body/transfer/vehicle guards. */
    public static boolean prepareCoat(ServerPlayer p) {
        String form=MorphSessions.current(p).form();
        return BaseForm.byId(form)!=null ? available(p,form) :
                available(p,"human") && Forms.select(p,"human");
    }

    static boolean available(ServerPlayer p,String form) {
        return available(p,form,true);
    }

    static boolean available(ServerPlayer p,String form,boolean notify) {
        if(!p.isAlive()||p.isRemoved()||p.isSpectator())return false;
        String reason=null;
        if(Forms.transiting(p)||Mobility.scoutTransferring(p))reason="请等微粒在落点重聚";
        else if(p.isVehicle())reason="请等乘客离座后再装备特技";
        else if(p.isPassenger()&&!(form.equals("human")&&p.getVehicle() instanceof ParticleBoat b&&b.drivenBy(p)
                &&b.getPassengers().size()==1))reason="请先离开当前坐骑或载具，再装备特技";
        else if(p.containerMenu!=p.inventoryMenu)reason="请先关闭当前交互窗口再装备特技";
        if(reason!=null){if(notify)CombatCooldowns.notice(p,reason);return false;}
        return true;
    }
}
