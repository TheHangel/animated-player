package dev.hangel.animatedplayer.config;

import dev.hangel.animatedplayer.compat.Mth;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;

/**
 * Settings screen (Forge "Config" button): the options on the left, and on the right a 3D player acting out the
 * option under the mouse. Changes apply immediately and are saved on close.
 */
public class SettingsScreen extends GuiScreen {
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

    private final GuiScreen parent;
    private final PlayerPreview preview = new PlayerPreview();
    private OptionList list;
    /** Option whose demo is playing: the last one hovered. */
    private ModSettings.Option<?> shown;
    /** Option hovered at the previous tick: hovering takes over only when it changes. */
    private ModSettings.Option<?> lastHovered;
    private boolean draggingPreview;
    private int lastMouseX;
    private int mouseX;
    private int mouseY;

    public SettingsScreen(GuiScreen parent) {
        this.parent = parent;
    }

    private int listWidth() {
        return Math.min(260, this.width * 11 / 20);
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        this.list = new OptionList(this.mc, this.listWidth(), this.height, 32, this.height - 32);
        this.list.setSlotXBoundsFromLeft(8);
        for (ModSettings.Section section : ModSettings.SECTIONS) {
            this.list.entries.add(new Entry(null, null, I18n.format(PREFIX + "section." + section.key())));
            for (ModSettings.Option<?> option : section.options()) {
                this.list.entries.add(new Entry(option, this.createWidget(option), null));
            }
        }

        int previewX = this.previewLeft();
        int previewWidth = this.width - 8 - previewX;
        Boolean[] skins = {false, true};
        this.buttonList.add(new CycleButton<>(previewX + previewWidth / 2 - 60, this.height - 54, 120,
                I18n.format(PREFIX + "preview.skin"), skins, this.preview.usesOwnSkin(),
                own -> I18n.format(PREFIX + (own ? "preview.own_skin" : "preview.steve")), this.preview::setOwnSkin));
        int buttonsY = this.height - 27;
        this.buttonList.add(new GuiButton(1, this.width / 2 - 154, buttonsY, 150, 20, I18n.format(PREFIX + "reset")));
        this.buttonList.add(new GuiButton(2, this.width / 2 + 4, buttonsY, 150, 20, I18n.format("gui.done")));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button instanceof CycleButton) {
            ((CycleButton<?>) button).cycle();
        } else if (button.id == 1) {
            ModSettings.resetAll();
            this.initGui();
        } else if (button.id == 2) {
            this.close();
        }
    }

    private int previewLeft() {
        return 8 + this.listWidth() + 8;
    }

    private GuiButton createWidget(ModSettings.Option<?> option) {
        // No tooltips: the description is shown in the preview panel, which a tooltip would cover.
        String label = I18n.format(PREFIX + option.key);
        int width = this.listWidth() - 24;
        if (option instanceof ModSettings.BooleanOption bool) {
            Boolean[] values = {false, true};
            return new CycleButton<>(0, 0, width, label, values, bool.on(), on -> I18n.format(on ? "options.on" : "options.off"), bool::set);
        }
        if (option instanceof ModSettings.IntOption integer) {
            return new IntSlider(width, label, integer);
        }
        return enumButton((ModSettings.EnumOption<?>) option, width, label);
    }

    private static <E extends Enum<E>> GuiButton enumButton(ModSettings.EnumOption<E> option, int width, String label) {
        return new CycleButton<>(0, 0, width, label, option.values, option.get(),
                value -> I18n.format(PREFIX + option.key + "." + value.name().toLowerCase(Locale.ROOT)), option::set);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        ModSettings.Option<?> active = this.list.activeOption(this.mouseX, this.mouseY);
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
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.drawDefaultBackground();
        this.list.drawScreen(mouseX, mouseY, partialTicks);
        super.drawScreen(mouseX, mouseY, partialTicks);
        this.drawCenteredString(this.fontRenderer, I18n.format(PREFIX + "title"), this.width / 2, 12, 0xFFFFFF);
        int x0 = this.previewLeft();
        int x1 = this.width - 8;
        int y0 = 32;
        int y1 = this.height - 60;
        Gui.drawRect(x0, y0, x1, y1, 0x40000000);
        int textY = y0 + 6;
        if (this.shown == null) {
            this.drawCenteredString(this.fontRenderer, I18n.format(PREFIX + "preview.hint"), (x0 + x1) / 2, textY, 0xAAAAAA);
            textY += 12;
        } else {
            this.drawCenteredString(this.fontRenderer, I18n.format(PREFIX + this.shown.key), (x0 + x1) / 2, textY, 0xFFFFFF);
            textY += 12;
            for (String line : this.fontRenderer.listFormattedStringToWidth(I18n.format(PREFIX + this.shown.key + ".tooltip"), x1 - x0 - 12)) {
                this.fontRenderer.drawStringWithShadow(line, x0 + 6, textY, 0xAAAAAA);
                textY += 10;
            }
        }
        this.preview.render(x0, textY + 4, x1, y1, mouseX, mouseY, partialTicks);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        this.list.handleMouseInput();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        if (mouseX >= this.previewLeft() && mouseY >= 32 && mouseY < this.height - 60) {
            this.draggingPreview = true;
            this.lastMouseX = mouseX;
            return;
        }
        super.mouseClicked(mouseX, mouseY, button);
        this.list.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int button, long timeSinceLastClick) {
        if (this.draggingPreview) {
            this.preview.rotate(-(mouseX - this.lastMouseX) * 2.0F);
            this.lastMouseX = mouseX;
            return;
        }
        super.mouseClickMove(mouseX, mouseY, button, timeSinceLastClick);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        this.draggingPreview = false;
        super.mouseReleased(mouseX, mouseY, state);
        this.list.mouseReleased(mouseX, mouseY, state);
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

    /** Selects an option as if hovered (tests). */
    public void showOption(String key) {
        for (ModSettings.Section section : ModSettings.SECTIONS) {
            for (ModSettings.Option<?> option : section.options()) {
                if (option.key.equals(key)) {
                    this.shown = option;
                }
            }
        }
    }

    private void close() {
        ModSettings.save();
        this.mc.displayGuiScreen(this.parent);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            this.close();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    /** "Label: value" button cycling through values (no cycle button in 1.12). */
    private static final class CycleButton<T> extends GuiButton {
        private final String label;
        private final T[] values;
        private final Function<T, String> names;
        private final Consumer<T> onChange;
        private int index;

        CycleButton(int x, int y, int width, String label, T[] values, T initial, Function<T, String> names, Consumer<T> onChange) {
            super(0, x, y, width, 20, label);
            this.label = label;
            this.values = values;
            this.names = names;
            this.onChange = onChange;
            for (int i = 0; i < values.length; i++) {
                if (values[i].equals(initial)) {
                    this.index = i;
                }
            }
            this.updateMessage();
        }

        private void updateMessage() {
            this.displayString = this.label + ": " + this.names.apply(this.values[this.index]);
        }

        void cycle() {
            this.index = (this.index + (GuiScreen.isShiftKeyDown() ? this.values.length - 1 : 1)) % this.values.length;
            this.updateMessage();
            this.onChange.accept(this.values[this.index]);
        }
    }

    /** Slider over an integer option (as vanilla's option slider). */
    private static final class IntSlider extends GuiButton {
        private final ModSettings.IntOption option;
        private final String label;
        private double value;
        private boolean dragging;

        IntSlider(int width, String label, ModSettings.IntOption option) {
            super(0, 0, 0, width, 20, label);
            this.option = option;
            this.label = label;
            this.value = (option.get() - option.min) / (double) (option.max - option.min);
            this.updateMessage();
        }

        private int current() {
            int raw = this.option.min + (int) Math.round(this.value * (this.option.max - this.option.min));
            return Mth.clamp(Math.round(raw / (float) this.option.step) * this.option.step, this.option.min, this.option.max);
        }

        private void updateMessage() {
            int value = this.current();
            String text = value == 0 && this.option == ModSettings.ANIMATION_DISTANCE
                    ? I18n.format(PREFIX + this.option.key + ".unlimited")
                    : I18n.format(PREFIX + this.option.key + ".value", value);
            this.displayString = this.label + ": " + text;
        }

        private void setFromMouse(int mouseX) {
            this.value = Mth.clamp((mouseX - (this.x + 4)) / (float) (this.width - 8), 0.0F, 1.0F);
            this.option.set(this.current());
            this.updateMessage();
        }

        @Override
        protected int getHoverState(boolean mouseOver) {
            return 0;
        }

        @Override
        protected void mouseDragged(Minecraft mc, int mouseX, int mouseY) {
            if (this.visible) {
                if (this.dragging) {
                    this.setFromMouse(mouseX);
                }
                mc.getTextureManager().bindTexture(BUTTON_TEXTURES);
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                int handle = this.x + (int) (this.value * (this.width - 8));
                this.drawTexturedModalRect(handle, this.y, 0, 66, 4, 20);
                this.drawTexturedModalRect(handle + 4, this.y, 196, 66, 4, 20);
            }
        }

        @Override
        public boolean mousePressed(Minecraft mc, int mouseX, int mouseY) {
            if (super.mousePressed(mc, mouseX, mouseY)) {
                this.setFromMouse(mouseX);
                this.dragging = true;
                return true;
            }
            return false;
        }

        @Override
        public void mouseReleased(int mouseX, int mouseY) {
            this.dragging = false;
        }
    }

    private static final class Entry implements GuiListExtended.IGuiListEntry {
        final ModSettings.Option<?> option;
        final GuiButton widget;
        final String title;

        Entry(ModSettings.Option<?> option, GuiButton widget, String title) {
            this.option = option;
            this.widget = widget;
            this.title = title;
        }

        @Override
        public void drawEntry(int slotIndex, int x, int y, int listWidth, int slotHeight, int mouseX, int mouseY, boolean isSelected, float partialTicks) {
            Minecraft mc = Minecraft.getMinecraft();
            if (this.widget != null) {
                this.widget.x = x;
                this.widget.y = y + 2;
                this.widget.drawButton(mc, mouseX, mouseY, partialTicks);
            } else {
                mc.fontRenderer.drawStringWithShadow(this.title, x, y + 10, 0xFFE070);
            }
        }

        @Override
        public boolean mousePressed(int slotIndex, int mouseX, int mouseY, int mouseEvent, int relativeX, int relativeY) {
            if (this.widget != null && this.widget.mousePressed(Minecraft.getMinecraft(), mouseX, mouseY)) {
                this.widget.playPressSound(Minecraft.getMinecraft().getSoundHandler());
                if (this.widget instanceof CycleButton) {
                    ((CycleButton<?>) this.widget).cycle();
                }
                return true;
            }
            return false;
        }

        @Override
        public void mouseReleased(int slotIndex, int x, int y, int mouseEvent, int relativeX, int relativeY) {
            if (this.widget != null) {
                this.widget.mouseReleased(x, y);
            }
        }

        @Override
        public void updatePosition(int slotIndex, int x, int y, float partialTicks) {
        }
    }

    private static final class OptionList extends GuiListExtended {
        final List<Entry> entries = new ArrayList<>();

        OptionList(Minecraft mc, int width, int height, int top, int bottom) {
            super(mc, width, height, top, bottom, 24);
        }

        @Override
        public IGuiListEntry getListEntry(int index) {
            return this.entries.get(index);
        }

        @Override
        protected int getSize() {
            return this.entries.size();
        }

        @Override
        public int getListWidth() {
            return this.width - 24;
        }

        @Override
        protected int getScrollBarX() {
            return this.left + this.width - 6;
        }

        /** The option under the mouse, if any. */
        ModSettings.Option<?> activeOption(int mouseX, int mouseY) {
            for (Entry entry : this.entries) {
                if (entry.widget != null && entry.widget.visible && mouseX >= entry.widget.x && mouseY >= entry.widget.y
                        && mouseX < entry.widget.x + entry.widget.width && mouseY < entry.widget.y + entry.widget.height
                        && mouseY >= this.top && mouseY < this.bottom) {
                    return entry.option;
                }
            }
            return null;
        }
    }
}
