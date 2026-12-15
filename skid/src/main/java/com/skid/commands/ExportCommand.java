package com.skid.commands;

import com.skid.core.exporter.InfoExporter;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import meteordevelopment.meteorclient.commands.Command;
import net.minecraft.command.CommandSource;

public class ExportCommand extends Command {

    public ExportCommand() {
        super("export", "Exports Skid infos for the website to use.");
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(context -> {
            InfoExporter exporter = new InfoExporter();
            exporter.export();

            return SINGLE_SUCCESS;
        });
    }
}
