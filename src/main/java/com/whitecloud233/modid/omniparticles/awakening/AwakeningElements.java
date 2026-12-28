package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.util.List;
import static com.whitecloud233.modid.omniparticles.elements.Element.*;

/** The two skill slots have their own elements. A finisher only falls back when the coat cannot add a third. */
public record AwakeningElements(Element secondary, Element primary, Element fallback) {
    public record Coat(Element element, float strength) {}

    public static AwakeningElements forPath(StudyPath path) {
        return switch (path) {
            case ARMS -> new AwakeningElements(STORM, PULSE, PULSE);
            case MOTION -> new AwakeningElements(WATER, STEAM, STEAM);
            case LAW -> new AwakeningElements(PULSE, AMBER, PULSE);
            case CRAFT -> new AwakeningElements(AMBER, STORM, STORM);
            case BIO -> new AwakeningElements(LANTERN, WATER, WATER);
            case ECHO -> new AwakeningElements(STORM, WATER, WATER);
        };
    }

    Coat select(CastClock.Action action, Coat equipped, List<Element> active) {
        return switch (action) {
            case BASIC -> equipped;
            case SECONDARY -> new Coat(secondary, 1);
            case PRIMARY -> new Coat(primary, 1);
            case FINISH -> equipped.element == null || active.size() == 2 && active.contains(equipped.element)
                    ? new Coat(fallback, 1) : equipped;
            case NONE -> throw new IllegalArgumentException("Missing attack");
        };
    }
}
