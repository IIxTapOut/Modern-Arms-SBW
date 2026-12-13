package de.masbw.world;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import de.masbw.MaSbw;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * {@code /masbw sperrzone ...} (Rechte wie für Cheats):
 * <ul>
 *     <li>{@code hier <radius>}: ein Quadrat um deinen Standort,</li>
 *     <li>{@code neu <x1> <z1> <x2> <z2>}: ein Rechteck zwischen zwei Ecken,</li>
 *     <li>{@code liste}, {@code weg <nr>}, {@code leeren}.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = MaSbw.MODID)
public final class SperrzoneCommand {
    private SperrzoneCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        register(e.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("masbw").requires(s -> s.hasPermission(2))
                .then(Commands.literal("sperrzone")
                        .then(Commands.literal("liste").executes(SperrzoneCommand::list))
                        .then(Commands.literal("leeren").executes(c -> {
                            Sperrzonen z = Sperrzonen.get(c.getSource().getLevel());
                            z.zones.clear();
                            z.setDirty();
                            c.getSource().sendSuccess(() -> Component.translatable("command.masbw.sperrzone.cleared"), true);
                            return 1;
                        }))
                        .then(Commands.literal("weg").then(Commands.argument("nr", IntegerArgumentType.integer(1)).executes(c -> {
                            Sperrzonen z = Sperrzonen.get(c.getSource().getLevel());
                            int i = IntegerArgumentType.getInteger(c, "nr") - 1;
                            if (i >= z.zones.size()) {
                                c.getSource().sendFailure(Component.translatable("command.masbw.sperrzone.no_such", i + 1));
                                return 0;
                            }
                            var gone = z.zones.remove(i);
                            z.setDirty();
                            c.getSource().sendSuccess(() -> Component.translatable("command.masbw.sperrzone.removed", gone.toString()), true);
                            return 1;
                        })))
                        .then(Commands.literal("hier").then(Commands.argument("radius", IntegerArgumentType.integer(8, 5000)).executes(c -> {
                            int r = IntegerArgumentType.getInteger(c, "radius");
                            var p = c.getSource().getPosition();
                            return add(c, (int) p.x - r, (int) p.z - r, (int) p.x + r, (int) p.z + r);
                        })))
                        .then(Commands.literal("neu")
                                .then(Commands.argument("x1", IntegerArgumentType.integer()).then(Commands.argument("z1", IntegerArgumentType.integer())
                                        .then(Commands.argument("x2", IntegerArgumentType.integer()).then(Commands.argument("z2", IntegerArgumentType.integer())
                                                .executes(c -> add(c, IntegerArgumentType.getInteger(c, "x1"), IntegerArgumentType.getInteger(c, "z1"),
                                                        IntegerArgumentType.getInteger(c, "x2"), IntegerArgumentType.getInteger(c, "z2"))))))))));
    }

    private static int add(CommandContext<CommandSourceStack> c, int x1, int z1, int x2, int z2) {
        Sperrzonen z = Sperrzonen.get(c.getSource().getLevel());
        var zone = Sperrzonen.Zone.of(x1, z1, x2, z2);
        z.zones.add(zone);
        z.setDirty();
        c.getSource().sendSuccess(() -> Component.translatable("command.masbw.sperrzone.added", z.zones.size(), zone.toString())
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        Sperrzonen z = Sperrzonen.get(c.getSource().getLevel());
        if (z.zones.isEmpty()) {
            c.getSource().sendSuccess(() -> Component.translatable("command.masbw.sperrzone.none"), false);
            return 0;
        }
        for (int i = 0; i < z.zones.size(); i++) {
            int n = i + 1;
            String s = z.zones.get(i).toString();
            c.getSource().sendSuccess(() -> Component.literal(n + ": " + s), false);
        }
        return z.zones.size();
    }
}
