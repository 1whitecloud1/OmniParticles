package com.whitecloud233.modid.omniparticles.mimic.client;

import com.whitecloud233.modid.omniparticles.mimic.MimicJournal;
import net.minecraft.client.resources.language.I18n;

import java.util.ArrayList;
import java.util.Locale;

/** Localize each accepted page once. Keep legacy plain text readable and never translate offer IDs. */
final class JournalDisplay {
    private static final String PREFIX = "mimic.omniparticles.";

    private JournalDisplay() {}

    static MimicJournal.Page localize(MimicJournal.Page page) {
        var rows = page.rows().stream().map(r -> new MimicJournal.Row(
            r.token(), r.title(), detail(r.detail()), r.status(), r.formId(), look(r.formId(),r.look()),
            r.variant(), r.variants(), r.favorite(), r.pin())).toList();
        return new MimicJournal.Page(page.blocks(),page.learnedOnly(),page.index(),page.requested(),
            page.total(),page.learned(),rows,page.query(),page.mass(),page.shell(),page.core());
    }

    private static String detail(String source) {
        if (!source.startsWith("@")) return source;
        var lines = new ArrayList<String>();
        for (String line : source.split(";")) {
            if (line.equals("@phase")) {
                lines.add(I18n.get(PREFIX + "journal.phase"));
                continue;
            }
            String[] fields = line.split("\\|",-1);
            if (fields.length != 4 || !(fields[0].equals("@A") || fields[0].equals("@B"))) continue;
            String action = PREFIX + "action." + fields[1];
            String label = I18n.exists(action) ? I18n.get(action) : I18n.get(PREFIX + "journal.situational");
            lines.add(I18n.get(PREFIX + "journal.cost", fields[0].equals("@A") ? "{A}" : "{B}",
                label,fields[2],fields[3]));
        }
        return String.join("    ",lines);
    }

    private static String look(String species, String source) {
        if (!source.startsWith("@")) return source;
        String[] f = source.split("\\|",-1);
        if (f[0].equals("@block") || f[0].equals("@double")) return block(f);
        if (f.length < 2) return source;
        return switch (f[0]) {
            case "@name" -> I18n.get(f[1]);
            case "@look" -> I18n.get(PREFIX + "look." + f[1]);
            case "@size" -> I18n.get(PREFIX + "look.size",f[1]);
            case "@index" -> I18n.get(PREFIX + "look.variant",f[1]);
            case "@color" -> I18n.get(PREFIX + "color." + f[1]);
            case "@variant" -> f.length == 5 ? variant(species,f) : source;
            default -> source;
        };
    }

    private static String variant(String species, String[] fields) {
        String value = fields[2];
        int colon = value.indexOf(':');
        String namespace = colon < 0 ? "minecraft" : value.substring(0,colon);
        String id = value.substring(colon+1);
        String group = switch (species) {
            case "llama", "trader_llama" -> "horse";
            case "killer_rabbit" -> "rabbit";
            case "chest_boat" -> "boat";
            case "zombie_villager" -> "villager";
            default -> species;
        };
        String key = switch (fields[1]) {
            case "Painting" -> "painting." + namespace + "." + id + ".title";
            case "Profession" -> (id.equals("none") || id.equals("nitwit"))
                ? PREFIX + "look.villager." + id : "entity.minecraft.villager." + id;
            default -> group.equals("tropicalfish") ? "entity.minecraft.tropical_fish.type." + id
                : PREFIX + "look." + group + "." + id;
        };
        String text = I18n.exists(key) ? I18n.get(key) : (namespace.equals("minecraft") ? id : value);
        String marking = PREFIX + "look.mark." + fields[3];
        if (!fields[3].isEmpty() && I18n.exists(marking))
            text = I18n.get(PREFIX + "look.marked",text,I18n.get(marking));
        if (!fields[4].isEmpty()) text = I18n.get(PREFIX + "look.strength",text,fields[4]);
        return text;
    }

    private static String block(String[] fields) {
        var values = new ArrayList<String>();
        if (fields[0].equals("@double")) values.add(I18n.get(PREFIX + "look.double"));
        for (int i=1;i<fields.length;i++) {
            String[] pair = fields[i].split("=",2);
            if (pair.length == 2) values.add(property(pair[0]) + "=" + property(pair[1]));
        }
        return values.isEmpty() ? I18n.get(PREFIX + "look.default") : String.join(" · ",values);
    }

    private static String property(String name) {
        String key = PREFIX + "property." + name.toLowerCase(Locale.ROOT);
        return I18n.exists(key) ? I18n.get(key) : name;
    }
}
