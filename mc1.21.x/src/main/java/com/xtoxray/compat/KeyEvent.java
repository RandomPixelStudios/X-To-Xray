package com.xtoxray.compat;

import com.mojang.blaze3d.platform.InputConstants;

/** Same as the class of the game from 1.21.9 on; used on older versions. */
public record KeyEvent(int key, int scancode, int modifiers) {
    public boolean isConfirmation() {
        return key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER;
    }
}
