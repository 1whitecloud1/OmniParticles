package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.elements.Element;
import net.minecraft.resources.ResourceLocation;

/** Native water_surface.py palette. Keep the old surface-field wire integer,
 * interpreting it as a material family instead of a color for an untextured sheet. */
public enum PuddleMaterial {
    WATER(0x439de9,"water_still"), ICE(0x8cddff,"ice"),
    STORM(0xffdf65,"purple_stained_glass"), PULSE(0x8de768,"lime_stained_glass"),
    AMBER(0xe2a544,"yellow_stained_glass"), HEAL(0xe68aae,"pink_stained_glass"),
    FIRE(0xe2a35e,"orange_stained_glass"), STRENGTH(0xb56b92,"red_stained_glass");

    private final int wire;
    private final ResourceLocation sprite;
    PuddleMaterial(int wire,String sprite){this.wire=wire;this.sprite=ResourceLocation.fromNamespaceAndPath("minecraft","block/"+sprite);}
    public boolean fluid(){return this==WATER;}
    public ResourceLocation sprite(){return sprite;}

    public static PuddleMaterial decode(int code) {
        for(var material:values())if(material.wire==code)return material;
        return WATER;
    }

    static int choose(int environment,Element coat) {
        // Fog changes the ambient layer, not the copied water/glass palette.
        if(environment!=WATER.wire && environment!=0xd7e8f6)return environment;
        if(coat==Element.STORM)return STORM.wire;
        if(coat==Element.PULSE)return PULSE.wire;
        if(coat==Element.AMBER)return AMBER.wire;
        return WATER.wire;
    }

    static Element surfaceFx(int environment,Element naked) {
        if(environment==STORM.wire)return Element.STORM;
        return environment==WATER.wire || environment==0xd7e8f6 ? naked : null;
    }
}
