package org.agmas.morpheus.mixin.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Screen.class)
public interface LimitedScreenInvoker {

    @Invoker("addRenderableWidget")
    <T extends GuiEventListener & Renderable & NarratableEntry> T morpheus$addWidget(T widget);

    @Invoker("removeWidget")
    void morpheus$removeWidget(GuiEventListener widget);

    @Invoker("clearWidgets")
    void morpheus$clearWidgets();
}
