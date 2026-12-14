package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import net.minecraft.world.phys.Vec3;

/** Original Bedrock reaction_kinds/reaction_fx ABI, cues separate from hit settlement. */
final class ReactionShader {
    private ReactionShader(){}

    static void emit(ReactionEffect cast,Element trigger,Reaction other,Vec3 origin,Vec3 visualTarget,int extra) {
        var owner=cast.owner();
        var id=cast.reaction();
        Element consumed=id.other(trigger);
        Vec3 end=visualTarget;
        if(end==null) {
            float fallback=switch(id){case PISTON_BURST->3.5f;case HYDRO_HAMMER->5f;case RAILGUN_BOOST->6f;
                case CRYSTAL_SHATTER->3f;default->0f;};
            Vec3 away=origin.subtract(owner.getEyePosition()).multiply(1,0,1);
            end=away.lengthSqr()>.09? origin.add(away.normalize().scale(fallback)):
                    origin.add(cast.aim().scale(fallback));
        }
        Vec3 endPx=modelOffset(end,origin);
        float scale=Forms.effectiveScale(owner,MorphSessions.current(owner));
        Vec3 chest=modelOffset(owner.position().add(0,18*scale/16d,0),origin);
        float size=16*(float)Math.max(.25,Math.min(12,cast.radius()*scale));
        var visual = id.visual();
        float seconds = (float) visual.seconds();
        BedrockFxWire.send(owner,24,visual.id(),origin,vec(endPx,size),
                new float[]{seconds,code(consumed),code(trigger),Math.min(1,cast.strength()*id.power())},
                new float[]{extra,packed(chest),0,0},seconds,true);
        if(other!=null) {
            int coexist=coexist(consumed,other.other(trigger));
            if(coexist>=0) {
                float radius=(float)Math.max(.25,Math.min(12,Math.max(cast.radius(),other.radius()*cast.reach())*scale))*16;
                BedrockFxWire.send(owner,25,0,origin,vec(chest,radius),
                        new float[]{1.45f,coexist,code(trigger),visual.id()},
                        new float[]{other.visual().id(),0,0,0},1.45f,true);
            }
        }
    }

    static Vec3 visualEnd(ReactionEffect cast,Vec3 origin) {
        return switch(cast.reaction()) {
            case RAILGUN_BOOST -> cast.endClear(cast.target(),cast.aim().scale(cast.radius()));
            case HYDRO_HAMMER -> origin.add(cast.aim().scale(cast.radius()));
            default -> null;
        };
    }
    static float code(Element element) {return element==null?0:element.shaderCode();}
    static float[] vec(Vec3 v,float extra){return new float[]{(float)v.x,(float)v.y,(float)v.z,extra};}
    static Vec3 modelOffset(Vec3 location,Vec3 origin){
        Vec3 d=location.subtract(origin);
        return new Vec3(d.x*16,d.y*16,d.z*-16);
    }
    private static float packed(Vec3 p) {
        return cell(p.x)+256*cell(p.y)+65536*cell(p.z);
    }
    private static int cell(double v){return (int)Math.max(0,Math.min(255,Math.rint(v/4d)+128));}
    static int coexist(Element a,Element b) {
        if(a==null||b==null||a==b)return -1;
        if(pair(a,b,Element.STORM,Element.WATER))return 0;
        if(pair(a,b,Element.AMBER,Element.WATER))return 1;
        if(pair(a,b,Element.STORM,Element.LANTERN))return 2;
        if(pair(a,b,Element.AMBER,Element.LANTERN))return 3;
        return -1;
    }
    private static boolean pair(Element a,Element b,Element x,Element y){return a==x&&b==y||a==y&&b==x;}
}
