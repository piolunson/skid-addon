package com.skid.mixin.meteor;

import com.skid.systems.config.CategoryCustomizerConfig;
import meteordevelopment.meteorclient.gui.screens.ModulesScreen;
import meteordevelopment.meteorclient.gui.utils.Cell;
import meteordevelopment.meteorclient.gui.widgets.WWidget;
import meteordevelopment.meteorclient.gui.widgets.containers.WContainer;
import meteordevelopment.meteorclient.gui.widgets.containers.WWindow;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Module;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = ModulesScreen.class, remap = false)
public class MixinModulesScreen {
    @Unique private int skid$lastRevision = -1;

    @Inject(method = "init", at = @At("HEAD"))
    private void skid$rebuildOnConfigChange(CallbackInfo ci) {
        CategoryCustomizerConfig config = CategoryCustomizerConfig.get();
        int revision = config == null ? 0 : config.revision();

        if (skid$lastRevision != -1 && skid$lastRevision != revision) {
            ModulesScreen self = (ModulesScreen) (Object) this;
            self.clear();
            self.initWidgets();
        }

        skid$lastRevision = revision;
    }

    @ModifyArg(method = "createCategory", at = @At(value = "INVOKE",
        target = "Lmeteordevelopment/meteorclient/gui/GuiTheme;window(Ljava/lang/String;)Lmeteordevelopment/meteorclient/gui/widgets/containers/WWindow;"), index = 0)
    private String skid$customCategoryName(String name) {
        CategoryCustomizerConfig config = CategoryCustomizerConfig.get();
        return config == null ? name : config.getDisplayName(name);
    }

    @Redirect(method = "createCategory", at = @At(value = "INVOKE",
        target = "Lmeteordevelopment/meteorclient/gui/widgets/containers/WContainer;add(Lmeteordevelopment/meteorclient/gui/widgets/WWidget;)Lmeteordevelopment/meteorclient/gui/utils/Cell;"))
    private Cell<WWidget> skid$applyCategoryIcon(WContainer container, WWidget widget) {
        if (widget instanceof WWindow window && window.id != null) {
            CategoryCustomizerConfig config = CategoryCustomizerConfig.get();
            if (config != null && !config.getIcon(window.id).isEmpty()) {
                ItemStack stack = config.getIconStack(window.id, ItemStack.EMPTY);
                window.beforeHeaderInit = wContainer -> wContainer.add(window.theme.item(stack)).pad(2);
            }
        }

        return container.add(widget);
    }
}
