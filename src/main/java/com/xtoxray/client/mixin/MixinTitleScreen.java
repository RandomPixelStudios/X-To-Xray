package com.xtoxray.client.mixin;

import com.xtoxray.XtoXray;
import com.xtoxray.client.ModBranding;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class MixinTitleScreen extends Screen {
    protected MixinTitleScreen(Component title) {
        super(title);
    }

    // From 26.4 on. Exactly one of the two methods exists, so neither can be required.
    @Inject(
        method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
        at = @At("TAIL"),
        require = 0
    )
    private void xtoxray$renderBranding(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        xtoxray$drawBranding(graphics);
    }

    // Before 26.4.
    @Inject(
        method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
        at = @At("TAIL"),
        require = 0
    )
    private void xtoxray$renderBranding(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        xtoxray$drawBranding(graphics);
    }

    /** Set after the first failure, so a broken branding is logged once instead of every frame. */
    @Unique
    private static boolean xtoxray$brandingFailed;

    @Unique
    private void xtoxray$drawBranding(GuiGraphicsExtractor graphics) {
        if (xtoxray$brandingFailed) return;
        try {
            ModBranding.render(this, graphics);
        } catch (RuntimeException | LinkageError e) {
            xtoxray$brandingFailed = true;
            XtoXray.LOGGER.warn("Branding render failed, the version label is disabled for this session", e);
        }
    }
}
