package com.skid.systems.screens;

import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.WindowScreen;

public class SkidCreditsScreen extends WindowScreen {
    public SkidCreditsScreen(GuiTheme theme) {
        super(theme, "#1 skid by piolunson - Credits");
    }

    @Override
    public void initWidgets() {
        add(theme.label("Credits")).expandX();
        add(theme.horizontalSeparator()).expandX();

        add(theme.label("Skid core (Genyo 2.2.2) - wuritz, Barnika18, Awakeyv")).expandX();
        add(theme.label("Vector Addon - cally72jhb")).expandX();
        add(theme.label("Meteor Rejects - Cloudburst, StormyBytes, AntiCope")).expandX();
        add(theme.label("Book Dupe - supakeks (original idea: Gaider10)")).expandX();
        add(theme.label("Christmas Gift - crabs3, victor")).expandX();

        add(theme.horizontalSeparator()).expandX();
        add(theme.label("Combined, ported and maintained by piolunson")).expandX();

        add(theme.button("Close")).expandX().widget().action = this::close;
    }
}
