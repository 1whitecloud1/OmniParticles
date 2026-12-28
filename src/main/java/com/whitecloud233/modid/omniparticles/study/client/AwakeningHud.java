package com.whitecloud233.modid.omniparticles.study.client;

import com.whitecloud233.modid.omniparticles.awakening.AwakeningElements;
import com.whitecloud233.modid.omniparticles.awakening.AwakeningForecast;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import static com.whitecloud233.modid.omniparticles.study.client.WheelResearch.tr;

/** Formats the owner's clock and reticle snapshot. No input, targeting or damage is decided here. */
final class AwakeningHud {
    private AwakeningHud() {}

    private static String attack() {
        return Minecraft.getInstance().options.keyAttack.getTranslatedKeyMessage().getString();
    }

    private static String element(String id) {
        return tr("aura." + id);
    }

    static String controls(StudyPath path) {
        String id = path.id();
        var elements = AwakeningElements.forPath(path);
        String h = LayoutPrefs.touch() ? "A" : OmniInput.keyLabel("primary").getString();
        String j = LayoutPrefs.touch() ? "B" : OmniInput.keyLabel("secondary").getString();
        return tr("cast.keys", attack(), tr("basic." + id), j, tr("secondary." + id), element(elements.secondary().id()),
                h, tr("skill." + id), element(elements.primary().id()), tr("ultimate." + id));
    }

    private static String cooldown(String key) {
        int left = StudyView.left(key);
        if (left <= 0) return "";
        int tenths = (left + 1) / 2;
        return " " + tenths / 10 + "." + tenths % 10;
    }

    static String describe(String id, String h, String j) {
        var view = StudyView.data();
        int duration = (StudyView.left("remaining") + 19) / 20;
        int next = (StudyView.left("ultimate") + 19) / 20;
        String header = tr("hud.cast", tr("awake." + id), duration, h, tr("ultimate." + id),
                view.getBoolean("finishing") ? tr("cast.charging") : next == 0 ? tr("ready") : tr("seconds", next));
        String actions = attack() + " " + tr("basic." + id) + "   " + j + " " + tr("secondary." + id)
                + cooldown("secondary") + "   " + h + " " + tr("skill." + id) + cooldown("skill");
        var status = new StringJoiner("  ·  ");
        long now = StudyView.now();
        if (now < view.getLong("resultUntil")) {
            if (view.getInt("hits") > 0)
                status.add(tr(view.getBoolean("heavy") ? "cast.heavy" : "cast.hit", view.getInt("hits")));
            else if ("basic".equals(view.getString("result"))) status.add(tr("cast.miss"));
        }
        if (view.getInt("combo") > 0) status.add(tr("combo." + id));
        if ("bio".equals(id)) sample(view, now, status);
        var path = StudyPath.find(id);
        if (path != null) status.add(forecast(view, now, AwakeningElements.forPath(path), h, j));
        return header + "\n" + actions + (status.length() == 0 ? "" : "\n" + status);
    }

    private static String forecast(CompoundTag view, long now, AwakeningElements route, String h, String j) {
        var coat = Element.byId(view.getString("coat")).orElse(null);
        var a = Element.byId(view.getString("aura")).orElse(null);
        var b = Element.byId(view.getString("aura2")).orElse(null);
        long ready = view.getLong("auraReady"), until = view.getLong("auraUntil");
        if (a == null || now >= until) {
            String basic = coat == null ? "" : tr("cast.coat", element(coat.id())) + "  ";
            return basic + j + " " + element(route.secondary().id()) + "  " + h + " " + element(route.primary().id());
        }
        long landing = StudyView.left("ultimate") == 0 && !view.getBoolean("finishing")
                ? now + view.getInt("finishDelay") : -1;
        var slots = b == null ? List.of(a) : List.of(a, b);
        var choices = new StringJoiner(b == null ? "  " : " / ");
        for (var option : AwakeningForecast.suggest(route, coat, slots, now, ready, until, landing)) {
            String key = switch (option.key()) {
                case SECONDARY -> j;
                case PRIMARY -> h;
                case BASIC -> attack();
                case FINISH -> tr("cast.hold", h);
            };
            if (option.reaction() != null) key += " " + tr("reaction." + option.reaction().name().toLowerCase(Locale.ROOT));
            choices.add(key);
        }
        String aura = element(a.id());
        if (b == null) return tr("cast.aura", aura) + "  " + choices;
        long tenths = (ready - now + 1) / 2;
        String when = now >= ready ? tr("cast.double") : tr("seconds", tenths / 10 + "." + tenths % 10);
        return aura + " + " + element(b.id()) + "  " + when + "  "
                + (choices.length() == 0 ? tr("cast.third") : choices);
    }

    private static void sample(CompoundTag view, long now, StringJoiner status) {
        if (now < view.getLong("organUntil")) status.add(tr("cast.stored", tr("organ." + view.getString("organ"))));
        else if (view.contains("sampleOrgan")) status.add(tr("cast.sample", tr("organ." + view.getString("sampleOrgan"))));
        if (now < view.getLong("woundUntil")) status.add(tr("cast.wound"));
    }
}
