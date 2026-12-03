package dev.hangel.animatedplayer.config;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * Settings screen of both loaders (NeoForge "Config" button, Fabric Mod Menu): the options on the left, and on the
 * right a 3D player acting out the option under the mouse. Changes apply immediately and are saved on close.
 */
public class SettingsScreen extends Screen {
    private static final String PREFIX = "animatedplayer.configuration.";
    /** What the preview shows while an option is hovered or focused. */
    private static final Map<ModSettings.Option<?>, PlayerPreview.Demo> DEMOS = new HashMap<>();

    static {
        DEMOS.put(ModSettings.ENABLED, PlayerPreview.Demo.CYCLE);
        DEMOS.put(ModSettings.INTENSITY, PlayerPreview.Demo.WALK);
        DEMOS.put(ModSettings.IDLE_ANIMATION, PlayerPreview.Demo.IDLE);
        DEMOS.put(ModSettings.SWORD_ANIMATION, PlayerPreview.Demo.SWORD);
        DEMOS.put(ModSettings.SUPERMAN_FLY, PlayerPreview.Demo.CREATIVE_FLIGHT);
        DEMOS.put(ModSettings.ANIMATE_FACE, PlayerPreview.Demo.LOOK_AROUND);
        DEMOS.put(ModSettings.EYE_MOVEMENT, PlayerPreview.Demo.LOOK_AROUND);
        DEMOS.put(ModSettings.EYEBROW_EXPRESSIONS, PlayerPreview.Demo.EYEBROWS);
        DEMOS.put(ModSettings.HUNGER_EYEBROWS, PlayerPreview.Demo.HUNGER);
        DEMOS.put(ModSettings.BREATHLESS_MOUTH, PlayerPreview.Demo.BREATHLESS);
        DEMOS.put(ModSettings.ROUNDED_LIMBS, PlayerPreview.Demo.JOINTS);
        DEMOS.put(ModSettings.BETTER_HAT, PlayerPreview.Demo.IDLE);
        DEMOS.put(ModSettings.SKIN_LAYERS_3D, PlayerPreview.Demo.WALK);
    }

    private final Screen parent;
    private final PlayerPreview preview = new PlayerPreview();
    private OptionList list;
    /** Option whose demo is playing: the last one hovered or focused. */
    private ModSettings.Option<?> shown;
    /** Option hovered at the previous tick: hovering takes over only when it changes. */
    private ModSettings.Option<?> lastHovered;
    private boolean draggingPreview;

    public SettingsScreen(Screen parent) {
        super(new TranslatableComponent(PREFIX + "title"));
        this.parent = parent;
    }

    private int listWidth() {
        return Math.min(260, this.width * 11 / 20);
    }

    @Override
    protected void init() {
        this.list = new OptionList(this.minecraft, this.listWidth(), this.height - 64, 32);
        this.list.setLeftPos(8);
        for (ModSettings.Section section : ModSettings.SECTIONS) {
            this.list.addSection(new TranslatableComponent(PREFIX + "section." + section.key()));
            for (ModSettings.Option<?> option : section.options()) {
                this.list.addOption(option, this.createWidget(option));
            }
        }
        this.children.add(this.list);

        int previewX = this.previewLeft();
        int previewWidth = this.width - 8 - previewX;
        Boolean[] skins = {false, true};
        this.addButton(new CycleButton<>(previewX + previewWidth / 2 - 60, this.height - 54, 120, 20,
                new TranslatableComponent(PREFIX + "preview.skin"), skins, this.preview.usesOwnSkin(),
                own -> new TranslatableComponent(PREFIX + (own ? "preview.own_skin" : "preview.steve")), this.preview::setOwnSkin));

        int buttonsY = this.height - 27;
        this.addButton(new Button(this.width / 2 - 154, buttonsY, 150, 20, new TranslatableComponent(PREFIX + "reset"), button -> {
            ModSettings.resetAll();
            this.init(this.minecraft, this.width, this.height);
        }));
        this.addButton(new Button(this.width / 2 + 4, buttonsY, 150, 20, CommonComponents.GUI_DONE, button -> this.onClose()));
    }

    private int previewLeft() {
        return 8 + this.listWidth() + 8;
    }

    private AbstractWidget createWidget(ModSettings.Option<?> option) {
        // No tooltips: the description is shown in the preview panel, which a tooltip would cover.
        Component label = new TranslatableComponent(PREFIX + option.key);
        int width = this.listWidth() - 24;
        if (option instanceof ModSettings.BooleanOption bool) {
            Boolean[] values = {false, true};
            return new CycleButton<>(0, 0, width, 20, label, values, bool.on(),
                    on -> on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF, bool::set);
        }
        if (option instanceof ModSettings.IntOption integer) {
            return new IntSlider(width, label, integer);
        }
        return enumButton((ModSettings.EnumOption<?>) option, width, label);
    }

    private static <E extends Enum<E>> AbstractWidget enumButton(ModSettings.EnumOption<E> option, int width, Component label) {
        return new CycleButton<>(0, 0, width, 20, label, option.values, option.get(),
                value -> new TranslatableComponent(PREFIX + option.key + "." + value.name().toLowerCase(Locale.ROOT)), option::set);
    }

    @Override
    public void tick() {
        super.tick();
        ModSettings.Option<?> active = this.list.activeOption();
        if (active != null && active != this.lastHovered) {
            this.shown = active;
        }
        this.lastHovered = active;
        PlayerPreview.Demo demo = this.shown == null ? PlayerPreview.Demo.CYCLE : DEMOS.getOrDefault(this.shown, PlayerPreview.Demo.CYCLE);
        if (!ModSettings.ENABLED.on()) {
            demo = PlayerPreview.Demo.VANILLA;
        }
        this.preview.setDemo(demo);
        this.preview.tick();
    }

    @Override
    public void render(PoseStack graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        this.list.render(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        drawCenteredString(graphics, this.font, this.title, this.width / 2, 12, 0xFFFFFF);
        int x0 = this.previewLeft();
        int x1 = this.width - 8;
        int y0 = 32;
        int y1 = this.height - 60;
        fill(graphics, x0, y0, x1, y1, 0x40000000);
        int textY = y0 + 6;
        if (this.shown == null) {
            drawCenteredString(graphics, this.font, new TranslatableComponent(PREFIX + "preview.hint"), (x0 + x1) / 2, textY, 0xAAAAAA);
            textY += 12;
        } else {
            drawCenteredString(graphics, this.font, new TranslatableComponent(PREFIX + this.shown.key), (x0 + x1) / 2, textY, 0xFFFFFF);
            textY += 12;
            for (FormattedCharSequence line : this.font.split(new TranslatableComponent(PREFIX + this.shown.key + ".tooltip"), x1 - x0 - 12)) {
                this.font.drawShadow(graphics, line, x0 + 6, textY, 0xAAAAAA);
                textY += 10;
            }
        }
        this.preview.render(graphics, x0, textY + 4, x1, y1, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseX >= this.previewLeft() && mouseY >= 32 && mouseY < this.height - 60) {
            this.draggingPreview = true;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.draggingPreview) {
            this.preview.rotate((float) -dragX * 2.0F);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.draggingPreview = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    public void useOwnSkin(boolean own) {
        this.preview.setOwnSkin(own);
    }

    /** Shows another skin in the preview (tests). */
    public void previewSkin(ResourceLocation texture) {
        this.preview.skinOverride = texture;
    }

    /** Pauses the preview on its current frame. */
    public void freezePreview(boolean frozen) {
        this.preview.frozen = frozen;
    }

    /** Turns the preview player, as dragging it does. */
    public void rotatePreview(float degrees) {
        this.preview.rotate(degrees);
    }

    /** Selects an option as if hovered (keyboard navigation, tests). */
    public void showOption(String key) {
        for (ModSettings.Section section : ModSettings.SECTIONS) {
            for (ModSettings.Option<?> option : section.options()) {
                if (option.key.equals(key)) {
                    this.shown = option;
                }
            }
        }
    }

    @Override
    public void onClose() {
        ModSettings.save();
        this.minecraft.setScreen(this.parent);
    }

    private static final class IntSlider extends AbstractSliderButton {
        private final ModSettings.IntOption option;
        private final Component label;

        IntSlider(int width, Component label, ModSettings.IntOption option) {
            super(0, 0, width, 20, label, (option.get() - option.min) / (double) (option.max - option.min));
            this.option = option;
            this.label = label;
            this.updateMessage();
        }

        private int current() {
            int raw = this.option.min + (int) Math.round(this.value * (this.option.max - this.option.min));
            return Mth.clamp(Math.round(raw / (float) this.option.step) * this.option.step, this.option.min, this.option.max);
        }

        @Override
        protected void updateMessage() {
            int value = this.current();
            String unit = PREFIX + this.option.key + ".value";
            Component text = value == 0 && this.option == ModSettings.ANIMATION_DISTANCE
                    ? new TranslatableComponent(PREFIX + this.option.key + ".unlimited")
                    : new TranslatableComponent(unit, value);
            this.setMessage(new TranslatableComponent("options.generic_value", this.label, text));
        }

        @Override
        protected void applyValue() {
            this.option.set(this.current());
        }
    }

    private static final class OptionList extends ContainerObjectSelectionList<OptionList.Entry> {
        OptionList(Minecraft minecraft, int width, int height, int y) {
            super(minecraft, width, height, y, y + height, 24);
            this.setRenderBackground(false);
            this.setRenderTopAndBottom(false);
        }

        void addSection(Component title) {
            this.addEntry(new Entry(null, null, title));
        }

        void addOption(ModSettings.Option<?> option, AbstractWidget widget) {
            this.addEntry(new Entry(option, widget, null));
        }

        /** The option under the mouse or with keyboard focus, if any. */
        ModSettings.Option<?> activeOption() {
            for (Entry entry : this.children()) {
                if (entry.widget != null && (entry.widget.isHovered() || entry.widget.isFocused())) {
                    return entry.option;
                }
            }
            return null;
        }

        @Override
        public int getRowWidth() {
            return this.width - 24;
        }

        /** Without the dirt top and bottom, rows are clipped to the list. */
        @Override
        public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            Window window = Minecraft.getInstance().getWindow();
            double scale = window.getGuiScale();
            RenderSystem.enableScissor((int) (this.x0 * scale), (int) (window.getHeight() - this.y1 * scale),
                    (int) (this.width * scale), (int) ((this.y1 - this.y0) * scale));
            super.render(poseStack, mouseX, mouseY, partialTick);
            RenderSystem.disableScissor();
        }

        @Override
        protected int getScrollbarPosition() {
            return this.x0 + this.width - 6;
        }

        static final class Entry extends ContainerObjectSelectionList.Entry<Entry> {
            final ModSettings.Option<?> option;
            final AbstractWidget widget;
            final Component title;

            Entry(ModSettings.Option<?> option, AbstractWidget widget, Component title) {
                this.option = option;
                this.widget = widget;
                this.title = title;
            }

            @Override
            public void render(PoseStack graphics, int index, int top, int left, int width, int height, int mouseX, int mouseY,
                               boolean hovering, float partialTick) {
                if (this.widget != null) {
                    this.widget.x = left;
                    this.widget.y = top + 2;
                    this.widget.render(graphics, mouseX, mouseY, partialTick);
                } else {
                    Minecraft.getInstance().font.drawShadow(graphics, this.title, left, top + 10, 0xFFE070);
                }
            }

            @Override
            public List<? extends GuiEventListener> children() {
                return this.widget == null ? Collections.emptyList() : Collections.singletonList(this.widget);
            }
        }
    }

    /** "Label: value" button cycling through values (vanilla CycleButton came in 1.17). */
    private static final class CycleButton<T> extends Button {
        private final Component label;
        private final T[] values;
        private final Function<T, Component> names;
        private int index;

        CycleButton(int x, int y, int width, int height, Component label, T[] values, T initial, Function<T, Component> names, Consumer<T> onChange) {
            super(x, y, width, height, label, button -> {
            });
            this.label = label;
            this.values = values;
            this.names = names;
            for (int i = 0; i < values.length; i++) {
                if (values[i].equals(initial)) {
                    this.index = i;
                }
            }
            this.onChange = onChange;
            this.updateMessage();
        }

        private final Consumer<T> onChange;

        private void updateMessage() {
            this.setMessage(new TranslatableComponent("options.generic_value", this.label, this.names.apply(this.values[this.index])));
        }

        @Override
        public void onPress() {
            this.index = (this.index + (Screen.hasShiftDown() ? this.values.length - 1 : 1)) % this.values.length;
            this.updateMessage();
            this.onChange.accept(this.values[this.index]);
        }
    }
}
