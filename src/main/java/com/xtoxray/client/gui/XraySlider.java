package com.xtoxray.client.gui;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

public class XraySlider extends AbstractSliderButton {
    private final IntConsumer onChange;
    private final Component label;
    private final int min;
    private final int max;

    public XraySlider(int x, int y, int width, int height, Component label, int min, int max, int current, IntConsumer onChange) {
        super(x, y, width, height, message(label, current), (double) (current - min) / (max - min));
        this.onChange = onChange;
        this.label = label;
        this.min = min;
        this.max = max;
    }

    private static Component message(Component label, int value) {
        return Component.empty().append(label).append(": " + value);
    }

    private int currentValue() {
        return (int) Math.round(this.value * (max - min) + min);
    }

    protected void updateMessage() {
        this.setMessage(message(this.label, currentValue()));
    }

    protected void applyValue() {
        this.onChange.accept(currentValue());
    }
}
