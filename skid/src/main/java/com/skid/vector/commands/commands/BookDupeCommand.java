package com.skid.vector.commands.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import meteordevelopment.meteorclient.commands.Command;
import net.minecraft.command.CommandSource;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.BookUpdateC2SPacket;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.mojang.brigadier.Command.SINGLE_SUCCESS;

// Ported from supakeks/meteor-book-dupe-addon (original credits: Gaider10/BookDupe).
public class BookDupeCommand extends Command {

    public BookDupeCommand() {
        super("dupe", "Dupes using a held, writable book.");
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(context -> {
            if (mc.player == null || !mc.player.getMainHandStack().isOf(Items.WRITABLE_BOOK)) {
                error("No book found, you must be holding a writable book!");
                return SINGLE_SUCCESS;
            }

            StringBuilder stringBuilder = new StringBuilder();

            for (int i = 0; i < 21845; i++) {
                stringBuilder.append((char) 2048);
            }

            List<String> pages = new ArrayList<>();
            pages.add(stringBuilder.toString());

            String filler = "a".repeat(256);
            for (int i = 1; i < 40; i++) {
                pages.add(filler);
            }

            mc.player.networkHandler.sendPacket(new BookUpdateC2SPacket(
                    mc.player.getInventory().getSelectedSlot(),
                    pages,
                    Optional.of("a")
            ));

            return SINGLE_SUCCESS;
        });
    }
}
