package com.skid.vector.modules.misc;

import com.skid.Skid;

import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;

public class NoWorldBorder extends Module {
    public NoWorldBorder() {
        super(Skid.WORLD, "no-world-border", "Removes the world border completely.");
    }
}
