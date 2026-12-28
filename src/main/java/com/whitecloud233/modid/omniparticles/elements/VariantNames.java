package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.forms.BaseForm;

/** Stable translation keys, independent of enum order and the server language. */
public final class VariantNames {
    private VariantNames() {}

    public static String name(String form, Element element) {
        return BaseForm.byId(form) == null ? "" : "element.omniparticles.variant." + form + "." + element.id();
    }
}
