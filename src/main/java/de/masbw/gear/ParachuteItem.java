package de.masbw.gear;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Der Fallschirm (siehe {@link Parachutes}): wirkt, solange er irgendwo im Inventar liegt. */
public class ParachuteItem extends Item {
    public ParachuteItem(Properties p) {
        super(p);
    }

    @Override
    public void appendHoverText(ItemStack st, @javax.annotation.Nullable net.minecraft.world.level.Level ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.masbw.parachute.tip").withStyle(ChatFormatting.GRAY));
    }
}
