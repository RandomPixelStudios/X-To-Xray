package com.xtoxray.client.mixin;

import com.xtoxray.client.ScreenSwitcher;
import com.xtoxray.client.gui.XrayConfigScreen;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
public abstract class MixinPauseScreen extends Screen {
    protected MixinPauseScreen(Component title) {
        super(title);
    }

    @Inject(method = "createPauseMenu", at = @At("TAIL"))
    private void xtoxray$addConfigButton(CallbackInfo ci) {
        Button configButton = Button.builder(
            Component.translatable("xtoxray.pause.config"),
            btn -> ScreenSwitcher.open(new XrayConfigScreen())
        ).width(204).build();

        // Place below the lowest button of the menu
        AbstractWidget lowest = null;
        for (var child : this.children()) {
            if (child instanceof AbstractWidget w && (lowest == null || w.getBottom() > lowest.getBottom())) {
                lowest = w;
            }
        }
        configButton.setX(this.width / 2 - 102);
        configButton.setY(lowest != null ? lowest.getBottom() + 4 : this.height / 4 + 120);

        this.addRenderableWidget(configButton);
    }
}
