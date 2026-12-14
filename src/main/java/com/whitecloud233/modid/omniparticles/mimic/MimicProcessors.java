package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.MenuConstructor;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.event.EventHooks;

import java.util.Set;

/** Server-simulated portable vanilla recipe processors; no fake placed block or original machine is touched. */
final class MimicProcessors {
    static final Set<String> KINDS = Set.of("furnace", "blast_furnace", "smoker", "brewing_stand", "campfire", "soul_campfire");
    private static final int[] BOTTLES = {0,1,2};

    private MimicProcessors() {}

    static MenuConstructor menu(ServerPlayer p,String kind) {
        var inventory=inventory(p,kind);
        var state=progress(p,kind);
        ContainerData data=fields(state,kind.equals("brewing_stand")?2:4);
        return switch(kind) {
            case "brewing_stand" -> (id,inv,owner)-> new BrewingStandMenu(id,inv,inventory,data);
            case "blast_furnace" -> (id,inv,owner)-> new BlastFurnaceMenu(id,inv,inventory,data) {
                @Override public void clicked(int slot,int button,ClickType click,Player actor) {
                    int before=inventory.getItem(2).getCount();
                    super.clicked(slot,button,click,actor);
                    if(actor instanceof ServerPlayer recipient)reward(recipient,state,before-inventory.getItem(2).getCount(),before);
                }
            };
            case "smoker" -> (id,inv,owner)-> new SmokerMenu(id,inv,inventory,data) {
                @Override public void clicked(int slot,int button,ClickType click,Player actor) {
                    int before=inventory.getItem(2).getCount();
                    super.clicked(slot,button,click,actor);
                    if(actor instanceof ServerPlayer recipient)reward(recipient,state,before-inventory.getItem(2).getCount(),before);
                }
            };
            case "furnace" -> (id,inv,owner)-> new FurnaceMenu(id,inv,inventory,data) {
                @Override public void clicked(int slot,int button,ClickType click,Player actor) {
                    int before=inventory.getItem(2).getCount();
                    super.clicked(slot,button,click,actor);
                    if(actor instanceof ServerPlayer recipient)reward(recipient,state,before-inventory.getItem(2).getCount(),before);
                }
            };
            // Campfire owns only separate input/output slots; tick uses the campfire cooking recipe and doesn't consume fuel.
            default -> (id,inv,owner)-> new net.minecraft.world.inventory.DispenserMenu(id,inv,inventory);
        };
    }

    static void tick(ServerPlayer p,String kind) {
        if (!KINDS.contains(kind)) return;
        var inventory=inventory(p,kind);
        var data=progress(p,kind);
        if (kind.equals("brewing_stand")) brew(p,inventory,data);
        else if (kind.equals("campfire")||kind.equals("soul_campfire")) camp(p,inventory,data);
        else cook(p,inventory,data,switch(kind){
            case "smoker" -> RecipeType.SMOKING;
            case "blast_furnace" -> RecipeType.BLASTING;
            default -> RecipeType.SMELTING;
        });
    }

    private static SimpleContainer inventory(ServerPlayer p,String kind) {
        return MimicStations.owned(p,kind,kind.equals("brewing_stand")?5:kind.endsWith("campfire")?9:3);
    }

    private static CompoundTag progress(ServerPlayer p,String kind) {
        var root=MimicMemory.traits(p);
        String key="machine/"+kind;
        if (!root.contains(key,net.minecraft.nbt.Tag.TAG_COMPOUND)) root.put(key,new CompoundTag());
        return root.getCompound(key);
    }

    private static ContainerData fields(CompoundTag tag,int count) {
        return new ContainerData() {
            @Override public int get(int index) { return tag.getInt("d"+index); }
            @Override public void set(int index,int value) { tag.putInt("d"+index,value); }
            @Override public int getCount() { return count; }
        };
    }

    private static void cook(ServerPlayer p, SimpleContainer inv, CompoundTag tag, RecipeType<? extends AbstractCookingRecipe> type) {
        int fire=tag.getInt("d0");
        if (fire>0) tag.putInt("d0",--fire);
        var recipe=recipe(p,new SingleRecipeInput(inv.getItem(0)),type);
        if (recipe==null) { resetCooking(tag); return; }
        var result=recipe.value().assemble(new SingleRecipeInput(inv.getItem(0)),p.level().registryAccess());
        if (!canOutput(inv,2,result)) { resetCooking(tag); return; }
        if (!tag.getString("Recipe").equals(recipe.id().toString())) {
            resetCooking(tag);
            tag.putString("Recipe",recipe.id().toString());
            tag.putInt("d3",Math.max(1,recipe.value().getCookingTime()));
        }
        if (fire<=0) {
            var fuel=inv.getItem(1);
            fire=fuel.getBurnTime(type);
            if (fire<=0) return;
            tag.putInt("d0",fire);
            tag.putInt("d1",fire);
            consume(inv,1);
        }
        int elapsed=tag.getInt("d2")+1;
        if (elapsed<tag.getInt("d3")) { tag.putInt("d2",elapsed); return; }
        output(inv,2,result);
        inv.removeItem(0,1);
        tag.putInt("d2",0);
        tag.putFloat("Xp", tag.getFloat("Xp")+recipe.value().getExperience());
    }

    private static void camp(ServerPlayer p,SimpleContainer inv,CompoundTag tag) {
        for (int lane=0;lane<4;lane++) {
            int outputSlot=lane+4;
            var one=new SingleRecipeInput(inv.getItem(lane).copyWithCount(1));
            var recipe=recipe(p,one,RecipeType.CAMPFIRE_COOKING);
            var result=recipe==null?ItemStack.EMPTY:recipe.value().assemble(one,p.level().registryAccess());
            String key="camp"+lane, sig=key+"_recipe";
            if (recipe==null || !canOutput(inv,outputSlot,result)) {
                tag.remove(key); tag.remove(sig); continue;
            }
            String current=recipe.id().toString();
            int ticks=current.equals(tag.getString(sig))?tag.getInt(key)+1:1;
            tag.putString(sig,current); tag.putInt(key,ticks);
            if (ticks<recipe.value().getCookingTime()) continue;
            output(inv,outputSlot,result); inv.removeItem(lane,1); tag.putInt(key,0);
        }
    }

    private static <T extends AbstractCookingRecipe> RecipeHolder<T> recipe(ServerPlayer p,SingleRecipeInput inv,RecipeType<T> type) {
        return p.level().getRecipeManager().getRecipeFor(type,inv,p.level()).orElse(null);
    }

    private static void resetCooking(CompoundTag tag) { tag.putInt("d2",0); tag.remove("Recipe"); }

    private static void brew(ServerPlayer p,SimpleContainer inv,CompoundTag tag) {
        var slots=NonNullList.withSize(5,ItemStack.EMPTY);
        for(int i=0;i<5;i++) slots.set(i,inv.getItem(i).copy());
        var ingredient=slots.get(3);
        var brewing = p.serverLevel().potionBrewing();
        boolean canBrew = brewing.isIngredient(ingredient) && java.util.Arrays.stream(BOTTLES)
                .anyMatch(slot -> !slots.get(slot).isEmpty() && brewing.hasMix(slots.get(slot), ingredient));
        if (!canBrew) {tag.putInt("d0",0);tag.remove("Ingredient");return;}
        String current=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ingredient.getItem()).toString();
        int ticks=tag.getInt("d0");
        if (ticks>0&&!current.equals(tag.getString("Ingredient"))) {
            tag.putInt("d0",0);tag.remove("Ingredient");return;
        }
        int charges=tag.getInt("d1");
        if (ticks<=0) {
            if (charges<1 && slots.get(4).is(Items.BLAZE_POWDER)) {charges=20;inv.removeItem(4,1);}
            if(charges<1)return;
            tag.putInt("d1",charges-1);tag.putInt("d0",400);tag.putString("Ingredient",current);return;
        }
        tag.putInt("d0",--ticks);
        if(ticks>0 || EventHooks.onPotionAttemptBrew(slots))return;
        for(int slot:BOTTLES)slots.set(slot, brewing.mix(ingredient, slots.get(slot)));
        EventHooks.onPotionBrewed(slots);
        for(int slot:BOTTLES)inv.setItem(slot,slots.get(slot));
        consume(inv,3);
        p.level().levelEvent(1035,p.blockPosition(),0);
    }

    private static boolean canOutput(SimpleContainer inventory,int slot,ItemStack result) {
        if(result.isEmpty()||result.getCount()>result.getMaxStackSize())return false;
        var target=inventory.getItem(slot);
        return target.isEmpty()||ItemStack.isSameItemSameComponents(target,result)&&target.getCount()+result.getCount()<=target.getMaxStackSize();
    }

    private static void output(SimpleContainer inv,int slot,ItemStack result) {
        var old=inv.getItem(slot);
        inv.setItem(slot,old.isEmpty()?result.copy():old.copyWithCount(old.getCount()+result.getCount()));
    }

    private static void consume(SimpleContainer inv,int slot) {
        var before=inv.getItem(slot);
        var remainder=before.getCraftingRemainingItem();
        inv.removeItem(slot,1);
        if(inv.getItem(slot).isEmpty()&&!remainder.isEmpty())inv.setItem(slot,remainder);
    }

    private static void reward(ServerPlayer p,CompoundTag tag,int removed,int before) {
        if(removed<=0||before<=0||!p.isAlive())return;
        float total=tag.getFloat("Xp");
        float portion=Math.max(0,total*removed/before);
        tag.putFloat("Xp",Math.max(0,total-portion));
        int earned=(int)portion;
        if (p.getRandom().nextFloat()<portion-earned) earned++;
        if(earned>0)ExperienceOrb.award(p.serverLevel(),p.position(),earned);
    }
}
