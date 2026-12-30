package dev.kdj.pathcreator;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class WandItem extends Item {
    public WandItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return context.getPlayer() == null ? InteractionResult.PASS : click(context.getPlayer(), context.getHand());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) { return click(player, hand); }

    private InteractionResult click(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        boolean menu = player.isSecondaryUseActive();
        if (player instanceof ServerPlayer p) {
            if (!PathCreator.allowed(p)) {
                PathCreator.deny(p);
                return InteractionResult.FAIL;
            }
            if (menu) PathMenu.open(p, PathCreator.session(p));
            else PathCreator.session(p).press(p);
        }
        if (!menu) player.startUsingItem(hand); // lets the server see the button being held
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.NONE; }
}
