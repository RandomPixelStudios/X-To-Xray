package com.xtoxray.compat;

/** Same as the class of the game from 1.21.9 on; used on older versions. */
public record MouseButtonEvent(double x, double y, MouseButtonInfo buttonInfo) {
    public int button() {
        return buttonInfo.button();
    }
}
