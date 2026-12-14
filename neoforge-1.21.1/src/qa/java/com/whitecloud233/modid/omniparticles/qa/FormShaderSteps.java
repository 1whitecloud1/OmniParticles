package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.forms.MovementIntent;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Runtime visual witness separated from production; direct-cue raster is not gameplay. */
@EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class FormShaderSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniFormShaderQA");
    private static final int MODE=31,START=26,WINDOW=28,COUNT=27,LIVE=790;
    private static final float[] SECONDS={.90f,.90f,.55f,.60f,.60f,8/30f,.50f,.80f,.60f,.45f,.45f,.55f,.70f,.80f,
            .60f,8/30f,.55f,.45f,.90f,.70f,.70f,.80f,.40f,.40f,.55f,.60f,.65f};
    private static final String[] NAMES={"shell_absorb","shell_burst","shell_guard","shell_recover",
            "swarm_dash","swarm_sting","swarm_vortex","swarm_release","swarm_gather","swarm_jab","swarm_part",
            "ribbon_hook","ribbon_lunge","ribbon_bind","ribbon_snap","ball_roll","ball_hit","ball_bounce",
            "water_spray","water_surf","sand_dive","sand_emerge","ball_parry","paper_slip","handoff_ambush",
            "handoff_shock","swarm_worker"};
    private static final Map<BlockPos,BlockState> BACKUP=new LinkedHashMap<>();
    private static final AtomicIntegerArray SENT=new AtomicIntegerArray(COUNT);
    private static CameraType oldView;
    private static int visible;
    private static int[] clean;
    private static long before;
    private static final long[] LIVE_BASE=new long[COUNT];
    private static final int[] FIRST_DRAW=new int[COUNT];
    private static Vec3 bench;
    private static Husk mark;
    private static Entity ribbonView,previousCamera;
    private static CameraType previousRibbonView;
    private static long ribbonLungeDraw,ribbonBindDraw,parryDraw;
    private static Arrow parryArrow;
    private static float parryHealth,parryAbsorption;
    private static boolean parryImpact,parryCancelled;
    private static java.util.UUID parryOwner,parryVictim,parryProjectile;
    private static int parryIncoming,parryPaidDamage;
    private static final AtomicIntegerArray PARRY=new AtomicIntegerArray(3);
    private static final String OWN="omni_forms_qa";
    private FormShaderSteps(){}

    public static void step(Minecraft mc,int tick) {
        if(tick==0) {
            visible=0;
            for(int i=0;i<3;i++)PARRY.set(i,0);
            oldView=mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.options.hideGui=true;
            tap("restore");
            server(mc,p->{
                bench=p.position();
                seat(p,bench,0,14);
            });
        }
        if(tick>=START&&tick<START+COUNT*WINDOW){
            int kind=(tick-START)/WINDOW,within=(tick-START)%WINDOW;
            // Set the camera BEFORE the baseline; switching between the two probes
            // would manufacture a pixel difference. Leave the player's aim alone.
            if(within==WINDOW-3 && kind+1<COUNT) framePreview(mc,kind+1);
            if(within==0){
                clean=probe(mc);
                before=BedrockFxRenderer.drawnCount(MODE,kind);
                server(mc,p->SENT.set(kind,fixture(p,kind)?1:-1));
            }
            if(within==sample(kind)){
                int diff=changed(clean,probe(mc));
                long drawn=BedrockFxRenderer.drawnCount(MODE,kind)-before;
                boolean raster=diff>=5;
                boolean pass=SENT.get(kind)==1&&BedrockFxRenderer.ready(MODE,kind)&&drawn>0&&raster;
                if(pass)visible++;
                LOG.info("OMNI_FORM_SHADER_RASTER kind={} name={} pass={} draw={} pixels={} age={}",kind,NAMES[kind],
                        pass,drawn,diff,BedrockFxRenderer.lastAge(MODE));
            }
        }
        if(tick==LIVE){
            LOG.info("OMNI_FORM_SHADER_RASTER_RESULT visible={}/{} directPackets=true",visible,COUNT);
            Arrays.fill(FIRST_DRAW,-1);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            for(int k=0;k<COUNT;k++)LIVE_BASE[k]=BedrockFxRenderer.drawnCount(MODE,k);
            mc.options.hideGui=false;
        }
        if(tick>=LIVE)game(mc,tick-LIVE);
    }

    public static boolean captureAt(int tick){
        int d=tick-START;
        if(d>=0&&d<COUNT*WINDOW)return d%WINDOW==sample(d/WINDOW);
        if(tick<LIVE)return false;
        boolean capture=switch(tick-LIVE){case 15,75,124,172,200,229,267,305,345,393,418,475,529,567,655,704,755,757 ->true;default->false;};
        // Counters attest to a draw, not to unobstructed pixels. Save a matching
        // frame on every route so the screenshot can be checked independently.
        for(int k=0;k<COUNT;k++) {
            if(FIRST_DRAW[k]<0 && BedrockFxRenderer.drawnCount(MODE,k)>LIVE_BASE[k]) FIRST_DRAW[k]=tick;
            if(FIRST_DRAW[k]==tick-2){
                LOG.info("OMNI_FORM_REAL_FRAME kind={} name={} tick={} active={}",
                        k,NAMES[k],tick,BedrockFxRenderer.activeCount(MODE,k));
                capture=true;
            }
        }
        return capture;
    }

    private static void framePreview(Minecraft mc,int kind){
        boolean ahead=switch(kind){case 5,9,11,12,13,16,17,20 -> true;default -> false;};
        mc.options.setCameraType(ahead?CameraType.FIRST_PERSON:CameraType.THIRD_PERSON_BACK);
    }

    private static int sample(int kind) {
        return switch(kind){case 5,15 ->4;case 10,14,22,23 ->6;default ->8;};
    }

    private static boolean fixture(ServerPlayer p,int kind) {
        Vec3 at=p.position().add(0,.06,3.2),body=p.position();
        float[] a=vec(),b=vec(),c=vec();
        switch(kind) {
            case 0,3 -> {at=body; a=vec(-18,7,-40,0xb9c2cc);b=vec(6,20,kind==0?3:2,kind==0?2:6);}
            case 1 -> {a=vec(45,0xb9c2cc,3,22);b=vec(5,0,0,1);}
            case 2 -> {at=body;a=vec(0,0,-1,0xb9c2cc);b=vec(6,21,2,4);}
            case 4,12 -> {at=at.add(-1,.45,0);a=vec(32,8,-18,0);}
            case 5 -> {at=at.add(.35,1.05,0);a=vec(0,0,11,1);b=vec(0,0,22,8/30f);c=vec(0,0,-1,0);}
            case 6 -> {at=body;a=vec(50,.50f,0,.82f);b=vec(5,2,1,0);}
            case 7 -> {a=vec(52,2,0,2);c=vec(.15f,.12f,-.98f,0);}
            case 8 -> {at=body.add(0,.3,0);a=vec(word(-3,0,-12),word(2,0,-9),word(-2,3,-15),0);}
            case 9 -> {a=vec(5,24,0,0);}
            case 10 -> {at=body;a=vec(5,19,0,0);}
            case 11 -> {at=at.add(-.8,.9,0);a=vec(24,-8,-20,0);}
            case 13 -> {a=vec(6,19,0,0);b=vec(-25,0,18,0);}
            case 14 -> {at=at.add(0,.55,0);}
            case 15 -> {at=body;a=vec(0,0,-1,.82f);b=vec(7,8/30f,0,0);}
            case 16 -> {a=vec(0,0,-1,.82f);b=vec(5,22,0,0);}
            case 17 -> {a=vec(.35f,0,-.93f,0);b=vec(6,14,0,0);}
            case 18 -> {a=vec(42,0,0,0);}
            case 19 -> {a=vec(10,0,0,0);}
            case 20,21 -> {a=vec(0xe7bf76,7,0,0);}
            case 22,23 -> {at=body;a=vec(.4f,.1f,.9f,0);b=vec(7,kind==22?16:25,0,0);}
            case 24 -> {a=vec(0,0,-1,0);b=vec(6,20,0,0);}
            case 25 -> {a=vec(52,0,0,0);b=vec(7,20,0,0);}
            case 26 -> {a=vec(56,4,2,3);c=vec(0,.12f,-.99f,0);}
            default -> {return false;}
        }
        return BedrockFxWire.send(p,MODE,kind,at,a,b,c,SECONDS[kind],true);
    }

    private static float[] vec(){return new float[4];}
    private static float[] vec(float a,float b,float c,float d){return new float[]{a,b,c,d};}
    private static float word(int x,int y,int z){return 128+x+256*(128+y)+65536*(128+z);}

    private static void game(Minecraft mc,int t) {
        switch(t){
            case 194,289,371 -> mc.options.setCameraType(CameraType.FIRST_PERSON);
            case 220,333,454 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 1 -> server(mc,p->{stage(p,0,0);floor(p,Blocks.STONE.defaultBlockState());});
            case 5 -> sel("shell");
            case 12 -> tap("primary");
            case 24 -> server(mc,p->p.hurt(p.damageSources().generic(),4));
            case 75 -> tap("primary");
            case 89 -> tap("secondary");
            case 105 -> sel("ball");
            case 113 -> server(mc,p->{
                stage(p,0,0);enemy(p,p.position().add(0,0,1.55),false);
                for(int x=-1;x<=1;x++)for(int y=0;y<2;y++)put(p,p.blockPosition().offset(x,y,4),Blocks.STONE.defaultBlockState());
            });
            case 117 -> act("primary",Phase.PRESS);
            case 133 -> act("primary",Phase.RELEASE);
            case 150 -> tap("restore");
            case 155 -> server(mc,p->stage(p,0,0));
            case 160 -> sel("paper");
            case 167 -> tap("secondary");
            case 173 -> server(mc,p->shootAt(p,1));
            case 185 -> tap("restore");
            case 189 -> server(mc,p->{stage(p,0,-8);mark=enemy(p,p.position().add(0,0,5),false);});
            case 193 -> sel("swarm");
            case 201 -> tap("primary");
            case 222 -> server(mc,p->{
                ItemEntity item=new ItemEntity(p.level(),p.getX()+.4,p.getY()+.2,p.getZ()+2,new ItemStack(Items.WHEAT_SEEDS));
                item.addTag(OWN);p.serverLevel().addFreshEntity(item);
                var soil=p.blockPosition().east().below();
                put(p,soil,Blocks.FARMLAND.defaultBlockState());
                put(p,soil.above(),Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE,7));
            });
            case 228 -> tap("secondary");
            case 256 -> act("secondary",Phase.PRESS);
            case 274 -> act("secondary",Phase.RELEASE);
            case 285 -> server(mc,p->{stage(p,0,-8);mark=enemy(p,p.position().add(0,0,5),false);});
            case 292 -> act("primary",Phase.PRESS);
            case 306 -> act("primary",Phase.RELEASE);
            case 340 -> {
                mc.player.setSprinting(true);
                server(mc,p->{stage(p,0,0);p.setSprinting(true);});
                motion(MovementIntent.FORWARD);
            }
            case 342 -> motion(MovementIntent.FORWARD);
            case 348 -> motion(0);
            case 349 -> {
                mc.player.setSprinting(false);
                server(mc,p->{p.setSprinting(false);shootAt(p,6);});
            }
            case 365 -> tap("restore");
            case 370 -> server(mc,p->{
                stage(p,0,0);
                for(int y=0;y<2;y++)put(p,p.blockPosition().offset(0,y,4),Blocks.STONE.defaultBlockState());
            });
            case 376 -> sel("ribbon");
            case 383 -> tap("secondary");
            case 384 -> observeRibbon(mc,false);
            case 386 -> {
                ribbonLungeDraw=BedrockFxRenderer.drawnCount(MODE,12);
                ribbonBindDraw=BedrockFxRenderer.drawnCount(MODE,13);
                tap("primary");
            }
            case 390,392 -> captureRibbon(mc,"lunge-only-"+t,12,ribbonLungeDraw);
            case 395 -> closeRibbonView(mc);
            case 397 -> server(mc,p->{
                stage(p,0,-12);
                mark=enemy(p,p.position().add(0,0,2.85),false);
                enemy(p,p.position().add(.64,0,3.6),false);
            });
            case 421 -> observeRibbon(mc,true);
            case 424 -> {
                ribbonBindDraw=BedrockFxRenderer.drawnCount(MODE,13);
                tap("primary");
            }
            case 428,430 -> captureRibbon(mc,"bind-side-"+t,13,ribbonBindDraw);
            case 431 -> server(mc,p->{
                if(mark!=null&&mark.isAlive()){
                    Vec3 aim=mark.getBoundingBox().getCenter().subtract(p.getEyePosition());
                    rotate(p,aim);
                }
            });
            case 434 -> tap("secondary");
            case 440 -> closeRibbonView(mc);
            case 453 -> tap("restore");
            case 459 -> server(mc,p->stage(p,0,0));
            case 465 -> sel("puddle");
            case 471 -> tap("primary");
            case 486 -> tap("posture");
            case 510 -> tap("primary");
            case 532 -> tap("restore");
            case 537 -> server(mc,p->{stage(p,0,0);floor(p,Blocks.SAND.defaultBlockState());});
            case 543 -> sel("sand");
            case 558 -> tap("secondary");
            case 578 -> tap("restore");
            case 584 -> server(mc,p->{stage(p,0,0);put(p,p.blockPosition().south(3).above(),Blocks.STONE.defaultBlockState());});
            case 591 -> tap("mimic_scan");
            case 606 -> tap("posture");
            case 650 -> sel("ball");
            case 660 -> tap("restore");
            case 664 -> server(mc,p->stage(p,0,0));
            case 668 -> sel("cube");
            case 676,685 -> tap("cycle_size");
            case 693 -> server(mc,p->seat(p,bench.add(0,4.4,0),0,16));
            // Preserve the hidden-handoff (606–650) and fall-shock (693) gameplay windows.
            // Projectile checks have a fresh stage after those routes complete.
            case 712 -> tap("restore");
            case 715 -> server(mc,p->{stage(p,0,0);floor(p,Blocks.STONE.defaultBlockState());});
            case 719 -> sel("ball");
            case 724 -> beginParry(mc,0);
            case 729 -> endParry(mc,0);
            case 730 -> server(mc,p->seat(p,bench,0,0));
            case 731 -> sel("cube");
            case 736 -> tap("posture");
            case 740 -> {
                LOG.info("OMNI_FORM_PARRY_ARM_SOURCE {}",ClientMorphs.current(mc.player));
                sel("ball");
            }
            case 746 -> beginParry(mc,1);
            case 751 -> endParry(mc,1);
            case 753 -> beginParry(mc,2);
            case 758 -> endParry(mc,2);
            case 768 -> {
                long[] counts=new long[COUNT];
                for(int k=0;k<COUNT;k++){
                    counts[k]=BedrockFxRenderer.drawnCount(MODE,k)-LIVE_BASE[k];
                    LOG.info("OMNI_FORM_SHADER_GAMEPLAY kind={} name={} pass={} seen={}",k,NAMES[k],counts[k]>0,counts[k]);
                }
                LOG.info("OMNI_FORM_SHADER_GAMEPLAY_RESULT rendered={}/{} forms={} draws={} directPacketsDuringGame=false",
                        Arrays.stream(counts).filter(v->v>0).count(),COUNT,ClientMorphs.current(mc.player).form(),Arrays.toString(counts));
                LOG.info("OMNI_FORM_PARRY_RESULT noSpikes={} friendly={} hostile={} draw22={}",
                        PARRY.get(0)==1,PARRY.get(1)==1,PARRY.get(2)==1,counts[22]);
            }
            case 769 -> {
                tap("restore");
                mc.options.hideGui=false;
                mc.options.setCameraType(oldView);
                server(mc,p->{cleanup(p);seat(p,bench,0,10);});
            }
            default -> {}
        }
    }

    /** Fixed lateral viewpoint; no depth change or synthetic shader packets. */
    private static void observeRibbon(Minecraft mc,boolean bind) {
        closeRibbonView(mc);
        if(mc.level==null||mc.player==null)return;
        var eye=EntityType.MARKER.create(mc.level);
        if(eye==null)return;
        Vec3 base=mc.player.position();
        Vec3 at=base.add(bind?3.65:3.9,1.3,bind?2.8:1.25);
        Vec3 d=base.add(0,bind?.78:.47,bind?2.45:1.2).subtract(at);
        eye.setPos(at);
        eye.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
        eye.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
        eye.setOldPosAndRot();
        previousCamera=mc.getCameraEntity();
        previousRibbonView=mc.options.getCameraType();
        ribbonView=eye;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(eye);
    }

    private static void closeRibbonView(Minecraft mc) {
        if(ribbonView==null)return;
        if(mc.getCameraEntity()==ribbonView)mc.setCameraEntity(previousCamera==null?mc.player:previousCamera);
        mc.options.setCameraType(previousRibbonView);
        ribbonView=null;previousCamera=null;previousRibbonView=null;
    }

    private static void captureRibbon(Minecraft mc,String label,int kind,long beforeDraw) {
        long draws=BedrockFxRenderer.drawnCount(MODE,kind)-beforeDraw;
        int active=BedrockFxRenderer.activeCount(MODE,kind);
        long binds=BedrockFxRenderer.drawnCount(MODE,13)-ribbonBindDraw;
        LOG.info("OMNI_RIBBON_SIDE kind={} label={} draws={} active={} bindDraws={} fixedCamera={}",
                kind,label,draws,active,binds,mc.getCameraEntity()==ribbonView&&ribbonView!=null);
        if(draws>0&&active>0&&ribbonView!=null&&mc.getCameraEntity()==ribbonView&&(kind!=12||binds==0)) {
            String world=mc.getSingleplayerServer().getWorldData().getLevelName();
            Screenshot.grab(mc.gameDirectory,world+"-ribbon-"+label+".png",mc.getMainRenderTarget(),
                    msg->LOG.info("OMNI_RIBBON_SIDE_FRAME {}",msg.getString()));
        }
    }

    private static void beginParry(Minecraft mc,int kind) {
        parryDraw=BedrockFxRenderer.drawnCount(MODE,22);
        server(mc,p->{
            if(parryArrow!=null)parryArrow.discard();
            parryImpact=false;parryCancelled=false;parryOwner=null;
            parryVictim=p.getUUID();parryProjectile=null;
            parryIncoming=0;parryPaidDamage=0;
            p.invulnerableTime=0;
            p.setDeltaMovement(Vec3.ZERO);
            parryHealth=p.getHealth();
            parryAbsorption=p.getAbsorptionAmount();
            Vec3 at=p.position();
            Entity shooter;
            if(kind==1) {
                var wolf=EntityType.WOLF.create(p.level());
                if(wolf==null){parryArrow=null;return;}
                wolf.setTame(true,true);wolf.setOwnerUUID(p.getUUID());wolf.setNoAi(true);wolf.addTag(OWN);
                wolf.setPos(at.add(2.4,0,1.6));
                if(!p.serverLevel().addFreshEntity(wolf)){parryArrow=null;return;}
                shooter=wolf;
            } else {
                shooter=enemy(p,at.add(2.4,0,1.6),false);
                if(shooter==null){parryArrow=null;return;}
            }
            var arrow=new Arrow(p.level(),at.x,at.y+p.getBbHeight()*.58,at.z+1.45,Items.ARROW.getDefaultInstance(),null);
            arrow.setOwner(shooter);arrow.setNoGravity(true);arrow.setBaseDamage(.5);arrow.addTag(OWN);
            arrow.setDeltaMovement(0,0,-.90);
            parryOwner=shooter.getUUID();
            parryProjectile=arrow.getUUID();
            parryArrow=p.serverLevel().addFreshEntity(arrow)?arrow:null;
        });
    }

    private static void endParry(Minecraft mc,int kind) {
        long draws=BedrockFxRenderer.drawnCount(MODE,22)-parryDraw;
        server(mc,p->{
            Arrow shot=parryArrow;
            double dz=shot==null?0:shot.getDeltaMovement().z;
            var shape=com.whitecloud233.modid.omniparticles.form.MorphSessions.current(p);
            boolean ball="ball".equals(shape.form())&&shape.scale()==1f;
            boolean reversed=shot!=null&&!shot.isRemoved()&&p.serverLevel().getEntity(shot.getId())==shot&&dz>.05;
            float healthAfter=p.getHealth(),absorptionAfter=p.getAbsorptionAmount();
            boolean noDamage=healthAfter+.001f>=parryHealth&&parryIncoming==0&&parryPaidDamage==0;
            boolean sameOwner=shot!=null&&shot.getOwner()!=null&&shot.getOwner().getUUID().equals(parryOwner);
            boolean pass=shot!=null&&ball&&parryImpact&&(kind==2?parryCancelled&&reversed&&sameOwner&&noDamage&&draws>0:!reversed&&draws==0);
            PARRY.set(kind,pass?1:-1);
            LOG.info("OMNI_FORM_PARRY_CHECK kind={} pass={} impact={} cancelled={} ball={} scale={} reverse={} sameOwner={} noDamage={} vz={} draws={} arrow={} hpBefore={} hpAfter={} absorptionBefore={} absorptionAfter={} incoming={} paidDamage={}",
                    kind,pass,parryImpact,parryCancelled,ball,shape.scale(),reversed,sameOwner,noDamage,dz,draws,parryProjectile,
                    parryHealth,healthAfter,parryAbsorption,absorptionAfter,parryIncoming,parryPaidDamage);
        });
    }

    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public static void witnessParryCollision(ProjectileImpactEvent event) {
        if(event.getProjectile().level().isClientSide()||event.getProjectile()!=parryArrow)return;
        if(event.getRayTraceResult() instanceof EntityHitResult hit&&hit.getEntity() instanceof ServerPlayer p
                &&p.getUUID().equals(parryVictim)) {
            parryImpact=true;
            parryCancelled|=event.isCanceled();
        }
    }

    private static boolean parryDamage(net.minecraft.world.entity.LivingEntity victim,
                                       net.minecraft.world.damagesource.DamageSource source) {
        return victim instanceof ServerPlayer p&&p.getUUID().equals(parryVictim)
                &&source.getDirectEntity()!=null&&source.getDirectEntity().getUUID().equals(parryProjectile);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public static void witnessParryIncoming(LivingIncomingDamageEvent event) {
        if(parryDamage(event.getEntity(),event.getSource()))parryIncoming++;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void witnessParryPaidDamage(LivingDamageEvent.Post event) {
        if(event.getNewDamage()>0&&parryDamage(event.getEntity(),event.getSource()))parryPaidDamage++;
    }

    private static void stage(ServerPlayer p,float yaw,float pitch) {
        cleanup(p);
        seat(p,bench,yaw,pitch);
        p.setHealth(p.getMaxHealth());
        p.invulnerableTime=0;
    }
    private static void seat(ServerPlayer p,Vec3 at,float yaw,float pitch){
        p.connection.teleport(at.x,at.y,at.z,yaw,pitch);
        p.setYRot(yaw);p.setXRot(pitch);p.setYHeadRot(yaw);p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;
    }
    private static void rotate(ServerPlayer p,Vec3 v) {
        float yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(v.y,v.horizontalDistance()));
        seat(p,p.position(),yaw,pitch);
    }

    private static Husk enemy(ServerPlayer p,Vec3 pos,boolean mobile){
        var h=EntityType.HUSK.create(p.level());
        if(h!=null){
            h.moveTo(pos.x,pos.y,pos.z,180,0);
            h.setNoAi(!mobile);h.setSilent(true);h.setPersistenceRequired();h.addTag(OWN);
            p.serverLevel().addFreshEntity(h);
        }
        return h;
    }
    private static void shootAt(ServerPlayer p,int count){
        var level=p.serverLevel();
        for(int i=0;i<count;i++){
            double y=p.getY()+p.getBbHeight()*.60;
            var shot=new Arrow(level,p.getX()+.018*i,y,p.getZ()+2.4+i*.25,net.minecraft.world.item.Items.ARROW.getDefaultInstance(),null);
            shot.setNoGravity(true);shot.setBaseDamage(.1);shot.addTag(OWN);
            shot.setDeltaMovement(0,0,-.92);
            level.addFreshEntity(shot);
        }
    }
    private static void floor(ServerPlayer p,BlockState state){put(p,p.blockPosition().below(),state);}
    private static void put(ServerPlayer p,BlockPos at,BlockState block){
        var level=p.serverLevel();
        BACKUP.putIfAbsent(at.immutable(),level.getBlockState(at));
        level.setBlockAndUpdate(at,block);
    }
    private static void cleanup(ServerPlayer p){
        ServerLevel level=p.serverLevel();
        BACKUP.forEach(level::setBlockAndUpdate);BACKUP.clear();
        for(var actor:level.getEntities(p,p.getBoundingBox().inflate(28),e->e.getTags().contains(OWN)))actor.discard();
    }
    private static void tap(String key){act(key,Phase.TAP);}
    private static void sel(String name){OmniInput.send("select_base_form",name,Phase.TAP);}
    private static void act(String key,Phase phase){OmniInput.send(key,"",phase);}
    private static void motion(int bits){OmniInput.send("motion",Integer.toString(bits),Phase.TAP);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> action){
        var game=mc.getSingleplayerServer();var id=mc.player.getUUID();
        if(game!=null)game.execute(()->{
            var p=game.getPlayerList().getPlayer(id);
            if(p!=null&&p.serverLevel().getServer()==game)action.accept(p);
        });
    }

    private static int[] probe(Minecraft mc){
        try (var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            int sx=img.getWidth()/9,ex=img.getWidth()-sx,sy=img.getHeight()/6,ey=img.getHeight()*5/6;
            int[] values=new int[((ex-sx+2)/3)*((ey-sy+2)/3)];
            int i=0;
            for(int y=sy;y<ey;y+=3)for(int x=sx;x<ex;x+=3)values[i++]=img.getPixelRGBA(x,y);
            return values;
        }
    }
    private static int changed(int[] a,int[] b){
        if(a==null||a.length!=b.length)return 0;
        int n=0;
        for(int i=0;i<a.length;i++){
            int x=a[i],y=b[i];
            int d=Math.abs((x&255)-(y&255))+Math.abs((x>>>8&255)-(y>>>8&255))+Math.abs((x>>>16&255)-(y>>>16&255));
            if(d>=16)n++;
        }
        return n;
    }
}
