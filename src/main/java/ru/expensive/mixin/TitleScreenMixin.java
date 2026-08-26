package ru.expensive.mixin;

import aethereal.ui.AltManagerScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({TitleScreen.class})
public abstract class TitleScreenMixin extends Screen {

    protected TitleScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = {"init"}, at = {@At("TAIL")})
    private void expensive$addAltButton(CallbackInfo callbackInfo) {
        addDrawableChild(ButtonWidget.builder(Text.of("Alts"), button -> {
            MinecraftClient.getInstance().setScreen(new AltManagerScreen(this));
        }).dimensions(4, 4, 60, 20).build());
    }
}
