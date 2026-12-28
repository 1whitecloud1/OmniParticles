package com.whitecloud233.modid.omniparticles.tuning.client;

import com.whitecloud233.modid.omniparticles.tuning.TuningField;
import com.whitecloud233.modid.omniparticles.tuning.TuningRules.Bounds;
import com.whitecloud233.modid.omniparticles.tuning.TuningSnapshot;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Native, localized labels, including the actual server tick rounding in the draft preview. */
final class TuningLabels {
    private TuningLabels() {}

    static MutableComponent text(String id, Object... args) {
        return Component.translatable("tuning.omniparticles." + id, args);
    }

    static MutableComponent label(String kind, Enum<?> value) {
        return text(kind + "." + value.name().toLowerCase(Locale.ROOT));
    }

    static String number(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    static MutableComponent amount(TuningField field, double value) {
        return Component.literal(number(value)).append(field.unit.equals("percent") ? Component.literal("%") : text("unit." + field.unit));
    }

    static MutableComponent amount(TuningField field, TuningSnapshot snapshot) {
        if (!field.clock) return amount(field, snapshot.number(field));
        var timing = snapshot.preview(field);
        return timing.disabled() ? text("mode.off") : amount(field, timing.ticks() / 20.);
    }

    static MutableComponent fieldName(TuningField field, TuningSnapshot snapshot) {
        var name = Component.translatable(field.label());
        if (field.clock) name.append(" · ").append(label("mode", snapshot.preview(field).mode()));
        return name;
    }

    static MutableComponent range(TuningField field, Bounds bounds) {
        return text("range", number(bounds.low()), amount(field, bounds.high()), number(field.step));
    }

    static Component details(TuningEditor editor, TuningField field, TuningSnapshot draft, TuningSnapshot room) {
        var limits = editor.limits(field);
        var description = fieldName(field, draft).append("\n")
                .append(text("comparison", amount(field, field.base), amount(field, room), amount(field, draft)))
                .append("\n").append(limits == null ? text("locked") : range(field, limits));
        if (editor.room()) {
            var grant = editor.draft().grants().get(field);
            if (grant != null) description.append("\n").append(text("grant.bounds", number(grant.low()), number(grant.high())));
        }
        if (field.clock) description.append("\n").append(text("hint.modes"));
        return description;
    }
}
