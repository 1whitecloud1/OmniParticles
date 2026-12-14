package com.whitecloud233.modid.omniparticles.qa;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import com.whitecloud233.modid.omniparticles.client.render.BodyRemains;
import com.whitecloud233.modid.omniparticles.client.render.FirstPersonGrains;
import com.whitecloud233.modid.omniparticles.body.RemainsCue;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.whitecloud233.modid.omniparticles.client.ui.GuideScreen;
import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.guide.GuideItems;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

public final class P1Steps {
    private static boolean wheelKey, fallback, guide, draw, rejoined;
    private static int countFirst = -1;
    private static int countAfter = -1;
    private static Object firstConnection;
    private static CameraType camera;

    private P1Steps() {}

    public static void step(Minecraft mc,int tick) {
        switch (tick) {
            case 0 -> {
                camera=mc.options.getCameraType();
                firstConnection=mc.getConnection();
                countFirst=count(mc);
                check(countFirst == 1 && mc.player.getInventory().items.get(8).is(GuideItems.HANDBOOK.get()), "first grant in hotbar index 8");
                mc.player.getInventory().selected=8;
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            }
            case 4 -> {
                guide=mc.screen instanceof GuideScreen;
                check(guide,"right-click opened handbook from actual vanilla item use");
                capture(mc,"handbook");
                mc.screen.onClose();
            }
            case 9 -> {
                wheelKey=mc.isWindowActive();
                if (wheelKey) KeyMapping.click(OmniInput.wheel().getKey());
                else {
                    fallback=true;
                    mc.setScreen(new MorphWheel());
                }
            }
            case 13 -> {
                check(mc.screen instanceof MorphWheel,"wheel opened");
                capture(mc,"wheel");
                clickNode(mc,"wheel/categories/forms",0);
            }
            case 17 -> {
                clickNode(mc,"wheel/outer/slot0",1);
                clickNode(mc,"wheel/pins/slot0",0);
                check(MorphWheel.slotValue(0).equals("become_human:"),
                        "slot owns the registered command, not localized display text");
            }
            case 19 -> clickNode(mc,"wheel/outer/slot0",0);
            case 23 -> {
                check(form(mc,"human"),"wheel request became human on client snapshot");
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            }
            case 34 -> {
                draw="human".equals(MorphRenderer.lastDrawn(mc.player));
                check(draw,"human pre-render accepted in the actual frame");
            }
            case 39 -> tap(mc,"restore","restore");
            case 44 -> {
                check(form(mc,"native"),"restore returned to original body");
                tap(mc,"human","become_human");
            }
            case 55 -> {
                check(form(mc,"human"),"second activation before saving");
                var world=mc.getSingleplayerServer().getWorldData().getLevelName();
                mc.level.disconnect();
                mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
                mc.createWorldOpenFlows().openWorld(world, () -> mc.setScreen(new TitleScreen()));
            }
            case 68 -> {
                rejoined=mc.getConnection()!=firstConnection;
                countAfter=count(mc);
                check(rejoined && form(mc,"human") && countAfter==1,
                        "rejoined same actual save and restored body without a duplicate book");
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                capture(mc,"rejoined");
            }
            case 80 -> tap(mc,"restore","restore");
            case 86 -> {
                check(form(mc,"native"),"restore after rejoin");
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.player.getInventory().selected=0;
                LogUtils.getLogger().info(
                        "OMNI_P1_RESULT guide={} first={} postReload={} wheelKey={} directWheelFallback={} rendered={} rejoined={} restored=true",
                        guide,countFirst,countAfter,wheelKey,fallback,draw,rejoined);
            }
            case 89 -> tap(mc,"human","become_human");
            case 98 -> {
                check(form(mc,"human") && FirstPersonGrains.drewRecently(mc.player),
                        "Forge first-person arm callback drew 192 skin grains");
                capture(mc,"first-person");
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                var server=mc.getSingleplayerServer();
                var id=mc.player.getUUID();
                server.execute(() -> {
                    var player=server.getPlayerList().getPlayer(id);
                    if (player==null) return;
                    player.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.GOLDEN_HELMET));
                    player.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));
                    player.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.NETHERITE_LEGGINGS));
                    player.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
                });
            }
            case 102 -> capture(mc,"four-armors");
            case 105 -> {
                var server=mc.getSingleplayerServer();
                var id=mc.player.getUUID();
                server.execute(() -> {
                    var player=server.getPlayerList().getPlayer(id);
                    if (player!=null) {
                        // This fixture starts the death check with the original handbook lost.
                        // Remove it before the drop pass, so post-respawn pickup cannot mimic a regrant.
                        for (int i=0;i<player.getInventory().items.size();i++) {
                            if (player.getInventory().items.get(i).is(GuideItems.HANDBOOK.get())) {
                                player.getInventory().setItem(i,ItemStack.EMPTY);
                            }
                        }
                        player.hurt(player.damageSources().genericKill(),Float.MAX_VALUE);
                    }
                });
            }
            case 122 -> {
                check(mc.player.isDeadOrDying() && BodyRemains.phase(mc.player)==RemainsCue.Phase.COLLAPSE
                        && BodyRemains.drawn(mc.player),"confirmed death sent real corpse render");
                capture(mc,"remains");
            }
            case 135 -> {
                check(mc.screen instanceof DeathScreen,"normal death screen shown");
                mc.player.respawn();
                mc.setScreen(null);
            }
            case 145 -> {
                check(mc.player.isAlive() && form(mc,"native") &&
                        BodyRemains.phase(mc.player)==RemainsCue.Phase.GATHER && BodyRemains.drawn(mc.player),
                        "normal respawn kept original body state and drew gather animation");
                capture(mc,"gather");
            }
            case 170 -> {
                check(form(mc,"native") && BodyRemains.phase(mc.player)==null && count(mc)==0,
                        "death did not regrant a lost handbook and finished visual lease");
                mc.options.setCameraType(camera);
                LogUtils.getLogger().info("OMNI_P1_EXTENDED firstPerson=true death=true reformed=true cleaned=true");
            }
            default -> {}
        }
    }

    private static void click(Minecraft mc,Component label) {
        Button button=target(mc,label);
        check(mc.screen.mouseClicked(button.getX()+button.getWidth()/2d,button.getY()+button.getHeight()/2d,0),
                "wheel click " + label.getString());
    }

    private static void clickNode(Minecraft mc,String id,int mouse){
        MorphWheel wheel=(MorphWheel)mc.screen;
        var r=wheel.controlBounds(id);double x=r[0]+r[2]/2,y=r[1]+r[3]/2;
        check(wheel.controlShown(id)&&wheel.mouseClicked(x,y,mouse),"wheel hit "+id);
        if(mouse==0)check(wheel.mouseReleased(x,y,mouse),"wheel release "+id);
    }

    private static Button target(Minecraft mc,Component label) {
        check(mc.screen instanceof MorphWheel,"wheel active for " + label.getString());
        return mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.getMessage().getString().equals(label.getString())).findFirst().orElseThrow();
    }

    private static boolean form(Minecraft mc,String id) {
        return ClientMorphs.current(mc.player).form().equals(id);
    }

    private static int count(Minecraft mc) {
        return (int)mc.player.getInventory().items.stream().filter(i -> i.is(GuideItems.HANDBOOK.get())).count();
    }

    private static void tap(Minecraft mc,String key,String intent) {
        KeyMapping mapping=OmniInput.binding(key);
        if (mc.isWindowActive() && mapping!=null) {
            KeyMapping.click(mapping.getKey());
        } else {
            OmniInput.send(intent,"",OmniIntents.Phase.TAP);
        }
    }

    private static void capture(Minecraft mc,String cue) {
        String world=mc.getSingleplayerServer().getWorldData().getLevelName();
        Screenshot.grab(mc.gameDirectory,world+"-p1-"+cue+".png",mc.getMainRenderTarget(),
                result -> LogUtils.getLogger().info("OMNI_P1_CAPTURE {} {}",cue,result.getString()));
    }

    private static void check(boolean condition,String label) {
        if (!condition) throw new IllegalStateException(label);
        LogUtils.getLogger().info("OMNI_P1_PASS {}",label);
    }
}
