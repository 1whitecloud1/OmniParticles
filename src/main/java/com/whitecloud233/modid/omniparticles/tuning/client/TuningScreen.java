package com.whitecloud233.modid.omniparticles.tuning.client;

import com.whitecloud233.modid.omniparticles.tuning.TuningField;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Op;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Reply;
import com.whitecloud233.modid.omniparticles.tuning.TuningRules.Preset;
import com.whitecloud233.modid.omniparticles.tuning.TuningRules.Scope;
import com.whitecloud233.modid.omniparticles.tuning.TuningSnapshot;
import com.whitecloud233.modid.omniparticles.tuning.TuningWire;
import com.whitecloud233.modid.omniparticles.tuning.client.TuningEditor.Input;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import static com.whitecloud233.modid.omniparticles.tuning.client.TuningLabels.*;

/** A wheel child. Sections and scopes share one editor, and only explicit operations reach the server. */
public final class TuningScreen extends Screen {
    private static final int GOLD = 0xfff2d293, AQUA = 0xff88e8e2, DIM = 0xffb2c6d4, WARN = 0xffffb389;
    private static final int PANEL_HEIGHT = 220;
    private static final int PAGE_SIZE = 5;
    private final TuningEditor editor = new TuningEditor();
    private final Screen parent;
    private boolean cooldowns, presets;
    private TuningField.Group group;
    private int page, left, top, panelWidth, timeout;
    private TuningField grant, editing;
    private Input input;
    private EditBox entry;
    private boolean invalid;
    private Confirm confirm;
    private Runnable repeat;
    private int repeatDelay;
    private record Confirm(Component message, Runnable action) {}

    public TuningScreen(Screen parent) { this(parent, false); }

    public TuningScreen(Screen parent, boolean cooldowns) {
        super(text("title"));
        this.parent = parent;
        this.cooldowns = cooldowns;
    }

    public static void receive(UUID owner, ResourceLocation dimension, Reply reply) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof TuningScreen screen && mc.player != null && mc.level != null &&
                owner.equals(mc.player.getUUID()) && dimension.equals(mc.level.dimension().location()) &&
                screen.editor.receive(reply)) {
            // An incoming edit can revoke a grant or change what a confirmation would replace.
            if (reply.request() == 0 || screen.editor.locked()) screen.closeDialogs();
            screen.repeat = null;
            screen.refresh();
        }
    }

    @Override protected void init() {
        panelWidth = Math.min(450, width - 12);
        left = (width - panelWidth) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        if (editor.book() == null && !editor.waiting()) send(Op.READ, 0);
        refresh();
    }

    private void send(Op op, int slot) {
        var edit = editor.command(op, slot);
        if (edit == null || minecraft.level == null || minecraft.getConnection() == null) return;
        int id = TuningWire.send(minecraft.level.dimension().location(), edit);
        editor.sent(id, edit);
        timeout = 100;
    }

    @Override public void tick() {
        if (editor.waiting() && --timeout <= 0) {
            if (editor.timeout()) send(Op.READ, 0);
            refresh();
        }
        if (entry != null) entry.tick();
        if (repeat != null && !minecraft.isWindowActive()) repeat = null;
        if (repeat != null && --repeatDelay <= 0) {
            repeat.run();
            repeatDelay = 2;
            refresh();
        }
    }

    private Button button(int x, int y, int w, Component title, boolean active, Runnable action) {
        var button = addRenderableWidget(Button.builder(title, ignored -> {
            action.run();
            if (minecraft.screen == this) refresh();
        }).bounds(left + x, top + y, w, 20).build());
        button.active = active;
        return button;
    }

    private void centered(int y, Component line, int color) {
        addRenderableOnly((g, x, mouseY, partial) -> {
            var parts = font.split(line, panelWidth - 8);
            for (int i = 0; i < parts.size(); i++) g.drawCenteredString(font, parts.get(i), width / 2, top + y + i * 10, color);
        });
    }

    private void refresh() {
        clearWidgets();
        setFocused(null);
        if (editing != null) { keypad(); return; }
        entry = null;
        if (confirm != null) { confirmation(); return; }
        if (grant != null) { permissions(); return; }
        button(0, 2, 48, CommonComponents.GUI_BACK, true, this::back);
        if (editor.book() == null) {
            centered(8, title, GOLD);
            centered(83, text(editor.waiting() ? "reading" : "timeout"), DIM);
            button((panelWidth - 96) / 2, 122, 96, text("retry"), !editor.waiting(), () -> send(Op.READ, 0));
            return;
        }
        boolean ready = !editor.waiting();
        var heading = presets ? text("presets") : group != null ? label("group", group) : text(cooldowns ? "cooldowns" : "values");
        centered(8, heading.append(editor.dirty() ? " *" : ""), GOLD);
        int third = panelWidth / 3;
        for (var scope : Scope.values()) {
            boolean selected = scope == editor.scope();
            var caption = label("scope", scope).append(editor.dirty(scope) ? " *" : "");
            var tab = button(scope.ordinal() * third, 25, third - 1, caption, ready, () -> {
                editor.select(scope);
                presets = false;
            });
            if (selected) tab.setFGColor(AQUA);
        }
        button(2 * third, 25, panelWidth - 2 * third, text("presets"), ready, () -> presets = !presets)
                .setFGColor(presets ? AQUA : 0xffffffff);
        if (presets) slots();
        else if (group != null) fields();
        else index();
        footer();
    }

    private void index() {
        int half = panelWidth / 2;
        button(0, 49, half - 1, text("values"), !editor.waiting(), () -> cooldowns = false)
                .setFGColor(!cooldowns ? AQUA : 0xffffffff);
        button(half, 49, panelWidth - half, text("cooldowns"), !editor.waiting(), () -> cooldowns = true)
                .setFGColor(cooldowns ? AQUA : 0xffffffff);
        int index = 0;
        if (editor.room()) {
            button(0, 73, half - 1, text("personal", text(editor.draft().personal() ? "on" : "off")), !editor.locked(), editor::toggle);
            index++;
        }
        for (var category : TuningField.Group.values()) {
            List<TuningField> fields = section(category);
            if (fields.isEmpty()) continue;
            var caption = label("group", category);
            if (fields.stream().anyMatch(editor.draft().values()::containsKey)) caption.append(" *");
            button(index % 2 * half, 73 + index / 2 * 22, half - 1, caption, !editor.waiting(), () -> {
                group = category;
                page = 0;
            });
            index++;
        }
        centered(162, text(editor.room() ? "hint.index" : "hint.player"), DIM);
    }

    private List<TuningField> section(TuningField.Group category) {
        return TuningField.ALL.stream().filter(f -> f.cooldownPage() == cooldowns && (category == null || f.group == category)).toList();
    }

    private void fields() {
        var rows = section(group);
        int count = (rows.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        if (count > 1) {
            button(panelWidth - 62, 2, 18, Component.literal("<"), true, () -> page = (page + count - 1) % count);
            button(panelWidth - 18, 2, 18, Component.literal(">"), true, () -> page = (page + 1) % count);
            addRenderableOnly((g, mx, my, dt) -> g.drawCenteredString(font, (page + 1) + "/" + count, left + panelWidth - 31, top + 8, DIM));
        }
        var room = new TuningSnapshot(editor.book().room().current(), null);
        var draft = editor.snapshot();
        for (int i = 0, start = page * PAGE_SIZE; i < PAGE_SIZE && start + i < rows.size(); i++) {
            var field = rows.get(start + i);
            field(field, 49 + i * 22, room, draft);
        }
        centered(162, text(!cooldowns ? "hint.values" : group == TuningField.Group.STUDY ? "hint.study" :
                group == TuningField.Group.GENERAL ? "hint.scale" : editor.room() ? "hint.clock" : "hint.fixed"), DIM);
    }

    private void field(TuningField field, int y, TuningSnapshot room, TuningSnapshot draft) {
        boolean editable = !editor.locked();
        boolean permitted = editor.limits(field) != null;
        boolean canInput = editable && permitted;
        int nameWidth = panelWidth - (panelWidth >= 394 ? 242 : 188);
        var tooltip = Tooltip.create(details(editor, field, draft, room));
        var name = button(0, y, nameWidth, fieldName(field, draft), editable && editor.room() && field.clock,
                () -> editor.mode(field));
        name.setTooltip(tooltip);
        if (editor.draft().values().containsKey(field)) name.setFGColor(GOLD);
        int x = nameWidth + 2;
        if (panelWidth >= 394) {
            int baseline = left + x + 26;
            String base = number(field.base) + " > " + (field.clock && room.preview(field).disabled() ? "-" :
                    number(field.clock ? room.preview(field).ticks() / 20. : room.number(field)));
            addRenderableOnly((g, mx, my, dt) -> g.drawCenteredString(font, base, baseline, top + y + 6, DIM));
            x += 54;
        }
        step(x, y, field, -1, canInput);
        var value = button(x + 20, y, 58, amount(field, draft), canInput, () -> startInput(field, Input.VALUE));
        value.setTooltip(Tooltip.create(details(editor, field, draft, room)));
        if (canInput) value.setFGColor(AQUA);
        step(x + 79, y, field, 1, canInput);
        button(x + 99, y, 42, text("inherit"), editable && editor.draft().values().containsKey(field), () -> editor.inherit(field));
        var access = editor.room() ? editor.draft().grants().containsKey(field) ? "granted" : "grant" : permitted ? "allowed" : "read";
        var perm = button(x + 142, y, 44, text(access), editor.room() && editable, () -> grant = field);
        if (access.equals("granted")) perm.setFGColor(AQUA);
    }

    private void step(int x, int y, TuningField field, int delta, boolean active) {
        var key = new Button(Button.builder(Component.literal(delta < 0 ? "-" : "+"), ignored -> {
            editor.step(field, delta);
            refresh();
        }).bounds(left + x, top + y, 19, 20)) {
            @Override public void onClick(double mx, double my) {
                repeat = () -> editor.step(field, delta);
                repeatDelay = 8;
                super.onClick(mx, my);
            }
        };
        key.active = active;
        addRenderableWidget(key);
    }

    private void slots() {
        int third = panelWidth / 3, half = panelWidth / 2;
        boolean edit = !editor.locked();
        var live = editor.book().page(editor.scope());
        if (editor.room()) {
            for (var preset : Preset.values()) {
                var caption = label("preset", preset);
                var b = button(third * preset.ordinal(), 49, third - 1, caption, edit,
                        () -> ask(text("confirm.preset", label("summary", preset)), () -> editor.preset(preset)));
                if (editor.draft().preset() == preset) b.setFGColor(AQUA);
            }
        } else centered(55, text("hint.player"), DIM);
        for (int i = 1; i <= 3; i++) {
            int slot = i, y = 49 + 22 * i;
            boolean used = live.saved(i);
            button(0, y, half - 1, text(used ? "overwrite" : "stash", i), edit,
                    () -> ask(text("confirm.stash", slot), () -> send(Op.STASH, slot)));
            button(half, y, half, text(used ? "load" : "empty", i), edit && used,
                    () -> ask(text("confirm.load", slot), () -> send(Op.LOAD, slot)));
        }
        if (editor.room()) {
            button(0, 137, half - 1, text("undo"), edit && live.undo(), () -> ask(text("confirm.undo"), () -> send(Op.UNDO, 0)));
            addRenderableOnly((g, x, y, dt) -> g.drawCenteredString(font,
                    text("live", label("preset", live.current().preset())), left + half + half / 2, top + 143, DIM));
        }
        centered(162, text("hint.presets"), DIM);
    }

    private void footer() {
        String message = editor.waiting() ? "waiting" : editor.readonly() ? "error.readonly" : editor.stale() ? "stale" :
                editor.room() && !editor.book().host() ? "room_readonly" : editor.message();
        if (message != null) centered(176, text(message), message.equals("applied") || message.equals("stashed") ? AQUA : WARN);
        int quarter = panelWidth / 4;
        button(0, 198, quarter - 1, text("discard"), !editor.waiting() && (editor.dirty() || editor.stale()), editor::discard);
        boolean local = group != null && !presets;
        button(quarter, 198, quarter - 1, text(local ? "reset_group" : "reset_page"), !editor.locked(), () -> {
            var name = local ? label("group", group) : text(cooldowns ? "cooldowns" : "values");
            ask(text("confirm.reset", name), () -> editor.clear(section(local ? group : null)));
        });
        button(2 * quarter, 198, quarter - 1, text("retry"), !editor.waiting(), () -> send(Op.READ, 0));
        button(3 * quarter, 198, panelWidth - 3 * quarter, text("apply"), !editor.locked() && editor.dirty(), () -> send(Op.APPLY, 0));
    }

    private void permissions() {
        centered(9, text("grant.title", Component.translatable(grant.label())), GOLD);
        centered(35, text("grant.info"), DIM);
        int half = panelWidth / 2;
        button(0, 70, half - 1, text("low", number(editor.current(grant, Input.LOW))), true, () -> startInput(grant, Input.LOW));
        button(half, 70, half, text("high", number(editor.current(grant, Input.HIGH))), true, () -> startInput(grant, Input.HIGH));
        button(0, 94, half - 1, text("full"), true, () -> { editor.allow(grant, true); grant = null; });
        boolean granted = editor.draft().grants().containsKey(grant);
        button(half, 94, half, text("revoke"), granted, () -> { editor.allow(grant, false); grant = null; });
        centered(134, text(granted ? "grant.enabled" : "grant.none"), DIM);
        button((panelWidth - 98) / 2, 196, 98, CommonComponents.GUI_BACK, true, this::back);
    }

    private void startInput(TuningField field, Input type) {
        editing = field;
        input = type;
        entry = null;
        invalid = false;
    }

    private void keypad() {
        var title = Component.translatable(editing.label());
        centered(7, input == Input.VALUE ? title : text(input == Input.LOW ? "low" : "high", title), GOLD);
        centered(24, range(editing, editor.limits(editing, input)), DIM);
        centered(39, text("current", amount(editing, editor.current(editing, input))), DIM);
        String previous = entry == null ? "" : entry.getValue();
        entry = addRenderableWidget(new EditBox(font, width / 2 - 85, top + 56, 170, 18, title));
        entry.setMaxLength(7);
        entry.setFilter(s -> s.matches("[0-9]*\\.?[0-9]*"));
        entry.setValue(previous);
        entry.setResponder(s -> invalid = false);
        setInitialFocus(entry);
        int x = panelWidth / 2 - 87;
        for (int i = 0; i < 12; i++) {
            String digit = "123456789.0<".substring(i, i + 1);
            button(x + (i % 3) * 58, 80 + (i / 3) * 22, 56, Component.literal(digit), true, () -> {
                if (digit.equals("<")) entry.deleteChars(-1); else entry.insertText(digit);
            });
        }
        addRenderableOnly((g, mx, my, dt) -> {
            if (invalid) g.drawCenteredString(font, text("invalid_number"), width / 2, top + 174, WARN);
        });
        int third = panelWidth / 3;
        button(0, 196, third - 1, CommonComponents.GUI_CANCEL, true, this::back);
        button(third, 196, third - 1, text("erase"), true, () -> entry.setValue(""));
        button(third * 2, 196, third, CommonComponents.GUI_DONE, true, this::commitNumber);
    }

    private void commitNumber() {
        String raw = entry.getValue();
        invalid = raw.isEmpty() || raw.equals(".") || !editor.input(editing, input, Double.parseDouble(raw));
        if (!invalid) editing = null;
    }

    private void ask(Component message, Runnable action) { confirm = new Confirm(message, action); }

    private void confirmation() {
        centered(19, text("confirm"), GOLD);
        centered(67, confirm.message, DIM);
        int half = panelWidth / 2;
        button(0, 183, half - 1, CommonComponents.GUI_CANCEL, true, this::back);
        button(half, 183, half, CommonComponents.GUI_YES, true, () -> {
            var action = confirm.action;
            confirm = null;
            action.run();
        });
    }

    private void closeDialogs() { grant = editing = null; confirm = null; }

    private void back() {
        repeat = null;
        if (editing != null) editing = null;
        else if (confirm != null) confirm = null;
        else if (grant != null) grant = null;
        else if (presets) presets = false;
        else if (group != null) group = null;
        else if (editor.dirty(Scope.ROOM) || editor.dirty(Scope.PLAYER)) {
            if (!editor.waiting()) ask(text("confirm.leave"), () -> minecraft.setScreen(parent));
        } else minecraft.setScreen(parent);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        repeat = null;
        boolean handled = super.mouseClicked(mx, my, button);
        // ContainerEventHandler focuses the clicked button after its callback, even if that button
        // has just been replaced by the keypad. Restore the live input for immediate typing.
        if (handled && getFocused() != null && !children().contains(getFocused())) setFocused(entry);
        return handled;
    }

    @Override public boolean mouseReleased(double mx, double my, int button) {
        repeat = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (editing != null && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            commitNumber();
            refresh();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.fill(left - 5, top - 3, left + panelWidth + 5, top + PANEL_HEIGHT + 3, 0xec101b25);
        g.renderOutline(left - 5, top - 3, panelWidth + 10, PANEL_HEIGHT + 6, 0xff46747d);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override public void onClose() { back(); if (minecraft.screen == this) refresh(); }
    @Override public boolean isPauseScreen() { return false; }
}
