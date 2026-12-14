package com.whitecloud233.modid.omniparticles.form;

import java.util.regex.Pattern;

/** Authority-owned form descriptor. Style identifies a pose, not an engine object. */
public record MorphState(String form, float scale, String style, long since) {
    private static final Pattern FORM = Pattern.compile("[a-z][a-z0-9_./:-]{0,47}");
    private static final Pattern STYLE = Pattern.compile("[a-z0-9_./:-]{0,64}");
    public static final MorphState DEFAULT = new MorphState("native", 1f, "", 0L);

    public static boolean valid(String form, float scale, String style) {
        return form != null && FORM.matcher(form).matches()
                && Float.isFinite(scale) && scale >= .1f && scale <= 8f
                && style != null && STYLE.matcher(style).matches();
    }

    public boolean nativeBody() {
        return "native".equals(form);
    }

    public boolean samePose(MorphState other) {
        return form.equals(other.form) && scale == other.scale && style.equals(other.style);
    }
}
