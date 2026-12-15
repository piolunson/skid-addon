package com.skid.commands;

import com.skid.systems.config.SkidConfig;
import com.skid.utils.SkidChatUtils;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import meteordevelopment.meteorclient.commands.Command;
import net.minecraft.command.CommandSource;

public class DiscordTurnOffCommand extends Command {

    public DiscordTurnOffCommand() {
        super("imapussy", "Turns off Skid Discord. It's like a cheat code.");
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(context -> {
            SkidConfig.get().makeDiscordVisible();
            SkidChatUtils.sendInfo("Sorry to hear that. :( You can now turn off the SkidDiscord module.");

            return SINGLE_SUCCESS;
        });
    }
}
