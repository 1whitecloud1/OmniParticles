package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.Reaction;
import java.util.ArrayList;
import java.util.List;

/** Read-only suggestions for one reticle snapshot. Times are absolute server ticks. */
public final class AwakeningForecast {
    public enum Key { SECONDARY, PRIMARY, BASIC, FINISH }
    public record Option(Key key, Reaction reaction) {}

    private AwakeningForecast() {}

    public static List<Option> suggest(AwakeningElements route, Element coat, List<Element> slots,
                                       long now, long ready, long until, long landing) {
        if (now >= until || slots.isEmpty() || slots.size() > 2) return List.of();
        var result = new ArrayList<Option>(4);
        if (slots.size() == 1) {
            var old = slots.get(0);
            Reaction.of(old, route.secondary()).ifPresent(r -> result.add(new Option(Key.SECONDARY, r)));
            Reaction.of(old, route.primary()).ifPresent(r -> result.add(new Option(Key.PRIMARY, r)));
        } else {
            if (!slots.contains(route.secondary())) result.add(new Option(Key.SECONDARY, null));
            if (!slots.contains(route.primary())) result.add(new Option(Key.PRIMARY, null));
            if (coat != null && !slots.contains(coat)) result.add(new Option(Key.BASIC, null));
            if (landing >= now && ready <= landing && landing < until) {
                var finish = route.select(CastClock.Action.FINISH, new AwakeningElements.Coat(coat, 1), slots);
                if (!slots.contains(finish.element())) result.add(new Option(Key.FINISH, null));
            }
        }
        return List.copyOf(result);
    }
}
