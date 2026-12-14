package com.whitecloud233.modid.omniparticles.elements;

import net.minecraft.server.level.ServerPlayer;

/** Resolve the coating for a validated compound loadout; missing materials mean an uncoated loadout.
 * The sampled shell and core survive clearing the active coating. Same pair keeps the live charge. */
public final class LoadoutInfusion {
    private LoadoutInfusion() {}
    public static void sample(ServerPlayer p,boolean shell){InfusionSampling.sample(p,shell);}
    static boolean maySample(ServerPlayer p,net.minecraft.world.level.block.state.BlockState state,String id){
        return com.whitecloud233.modid.omniparticles.settings.RoomRules.party(p)
                ||com.whitecloud233.modid.omniparticles.mimic.MimicBlockKinds.of(state).isEmpty()
                ||ElementLoadout.knownOrCarried(p,Element.materialFamily(id));
    }
    public static boolean apply(ServerPlayer p,String recipe) {
        String old=ElementLoadout.applied(p), requested="";
        boolean missing=false;
        if(recipe.equals("free")) {
            String shell=BookInfusion.draft(p,true), core=BookInfusion.draft(p,false);
            if(shell.isEmpty()||core.isEmpty())missing=true;
            else {
                requested="free";
                for(Element e:Element.values()) if(e.shell().equals(Element.materialFamily(shell))
                        &&e.core().equals(Element.materialFamily(core))){requested=e.id();break;}
            }
        } else if(!recipe.equals("none")){
            var e=Element.byId(recipe).orElseThrow();
            if(old.equals(recipe)||com.whitecloud233.modid.omniparticles.settings.RoomRules.party(p)
                    ||ElementLoadout.knownOrCarried(p,e.shell())&&ElementLoadout.knownOrCarried(p,e.core()))
                requested=recipe;
            else missing=true;
        }
        if(!old.equals(requested)) {
            ElementLoadout.changeApplied(p,requested);
            InfusionActions.reset(p);
            ElementPackets.changed(p);
        }
        return !missing;
    }
}
