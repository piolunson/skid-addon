package com.skid.mixin.meteor;

import com.skid.systems.config.CategoryCustomizerConfig;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.List;

@Mixin(targets = "meteordevelopment.meteorclient.gui.screens.ModulesScreen$WCategoryController", remap = false)
public class MixinCategoryController {

    @Redirect(method = "init", at = @At(value = "INVOKE",
        target = "Lmeteordevelopment/meteorclient/systems/modules/Modules;loopCategories()Ljava/lang/Iterable;"))
    private Iterable<Category> skid$filterCategories() {
        CategoryCustomizerConfig config = CategoryCustomizerConfig.get();
        if (config == null) return Modules.loopCategories();

        List<Category> visible = new ArrayList<>();
        for (Category category : Modules.loopCategories()) {
            if (config.isVisible(category.name)) visible.add(category);
        }
        return visible;
    }
}
