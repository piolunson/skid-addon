package com.skid.systems.modules.misc;

import com.skid.Skid;
import com.skid.systems.modules.SkidModule;
import com.skid.systems.screens.SkidCategoryCustomizerScreen;
import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.widgets.WWidget;
import meteordevelopment.meteorclient.gui.widgets.pressable.WButton;

public class SkidCategoryCustomizer extends SkidModule {

    public SkidCategoryCustomizer() {
        super(Skid.MISC, "skid-category-customizer", "Customize every Meteor category: show or hide, custom name, size and icon.");
    }

    @Override
    public WWidget getWidget(GuiTheme theme) {
        WButton open = theme.button("Open Category Customizer");
        open.action = () -> mc.setScreen(new SkidCategoryCustomizerScreen(theme));
        return open;
    }
}
