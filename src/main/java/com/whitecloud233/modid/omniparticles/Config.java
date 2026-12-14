package com.whitecloud233.modid.omniparticles;

import net.minecraftforge.common.ForgeConfigSpec;

/** Local presentation settings never affect server rules. */
public final class Config {
    static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue FIRST_PERSON_RIM;
    public enum OwnEffects { FULL, FADED, OFF }
    public static final ForgeConfigSpec.EnumValue<OwnEffects> FIRST_PERSON_EFFECTS;
    private static final java.util.Map<String,ForgeConfigSpec.ConfigValue<String>> DEVICE=new java.util.LinkedHashMap<>();
    private static final java.util.List<ForgeConfigSpec.ConfigValue<String>> PINS;

    static {
        var builder = new ForgeConfigSpec.Builder();
        FIRST_PERSON_RIM = builder.comment("Show subtle grain specks around the first-person view while transformed.")
                .define("firstPersonGrainRim", false);
        FIRST_PERSON_EFFECTS = builder.comment("Own world effects in first person: full, faded, or hide one-shot flashes.")
                .defineEnum("firstPersonEffects",OwnEffects.FADED);
        var slots=new java.util.ArrayList<ForgeConfigSpec.ConfigValue<String>>(3);
        builder.push("wheel");
        for(int i=0;i<3;i++) slots.add(builder.define("pin"+(i+1),new String[]{"special:tether","skill:throw","special:camouflage"}[i],
                value->value instanceof String s && s.length()<=96 && s.matches("[a-z0-9_.:~/-]*")));
        builder.pop();
        PINS=java.util.List.copyOf(slots);
        builder.push("device");
        for(var row:com.whitecloud233.modid.omniparticles.settings.LayoutChoices.ROWS)
            if(!row.id().equals("own_fx")&&!row.id().equals("first_person_border"))
                DEVICE.put(row.id(),builder.defineInList(row.id(),row.initial(),row.values()));
        builder.pop();
        SPEC = builder.build();
    }

    public static String pin(int slot) {
        return PINS.get(slot).get();
    }

    public static void pin(int slot,String label) {
        PINS.get(slot).set(label);
        SPEC.save();
    }

    public static String device(String k){
        if(k.equals("own_fx"))return FIRST_PERSON_EFFECTS.get().name().toLowerCase(java.util.Locale.ROOT);
        if(k.equals("first_person_border"))return Boolean.toString(FIRST_PERSON_RIM.get());
        var value=DEVICE.get(k);return value!=null?value.get():"";
    }
    public static void device(String k,String value){
        var row=com.whitecloud233.modid.omniparticles.settings.LayoutChoices.find(k);
        if(row==null||!row.values().contains(value))return;
        if(k.equals("own_fx"))FIRST_PERSON_EFFECTS.set(OwnEffects.valueOf(value.toUpperCase(java.util.Locale.ROOT)));
        else if(k.equals("first_person_border"))FIRST_PERSON_RIM.set(Boolean.parseBoolean(value));
        else DEVICE.get(k).set(value);
        SPEC.save();
    }
    private Config() {}
}
