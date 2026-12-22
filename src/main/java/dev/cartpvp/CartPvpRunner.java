package dev.cartpvp;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Predicate;

/**
 * The combo, one step per client tick:
 * rail -> TNT minecart -> (wait for the cart to appear) -> flint and steel -> bow / loaded crossbow.
 */
final class CartPvpRunner {

    private enum Phase { IDLE, RAIL, CART, WAIT_CART, IGNITE, SHOOT, HOLD_BOW }

    private static final double MAX_REACH = 3.4; // flint and steel on an entity only reaches about 3 blocks

    private Phase phase = Phase.IDLE;
    private CartPvpConfig config = new CartPvpConfig();

    private BlockPos railPos;
    private BlockHitResult railHit;
    private boolean needRail;
    private int railSlot = -1;
    private int cartSlot = -1;
    private int flintSlot = -1;
    private int bowSlot = -1;
    private int crossbowSlot = -1;

    private int cooldown;
    private int timer;
    private Entity cart;

    // ------------------------------------------------------------------ start

    void start(Minecraft mc) {
        if (phase != Phase.IDLE) {
            abort(mc, "Cancelled.");
            return;
        }
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null) return;

        config = CartPvpConfig.load();

        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            say(player, "Aim at a block first.");
            return;
        }

        BlockPos clicked = hit.getBlockPos();
        if (mc.level.getBlockState(clicked).is(BlockTags.RAILS)) {
            railPos = clicked;     // aiming at an existing rail: use it
            needRail = false;
        } else {
            railPos = clicked.relative(hit.getDirection());
            needRail = true;
            if (!mc.level.getBlockState(railPos).canBeReplaced()) {
                say(player, "No room for a rail there.");
                return;
            }
            BlockPos below = railPos.below();
            if (!mc.level.getBlockState(below).isFaceSturdy(mc.level, below, Direction.UP)) {
                say(player, "A rail needs a solid block under it.");
                return;
            }
        }
        railHit = hit;

        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(railPos)) > MAX_REACH) {
            say(player, "Too far away. Flint and steel only reaches about 3 blocks.");
            return;
        }

        Inventory inv = player.getInventory();
        railSlot = needRail ? findSlot(inv, s -> s.is(ItemTags.RAILS)) : 0;
        cartSlot = findSlot(inv, s -> s.is(Items.TNT_MINECART));
        flintSlot = findSlot(inv, s -> s.is(Items.FLINT_AND_STEEL));
        crossbowSlot = findSlot(inv, s -> s.is(Items.CROSSBOW) && CrossbowItem.isCharged(s));
        bowSlot = findSlot(inv, s -> s.is(Items.BOW));

        StringBuilder missing = new StringBuilder();
        if (railSlot < 0) missing.append("rail, ");
        if (cartSlot < 0) missing.append("TNT minecart, ");
        if (flintSlot < 0) missing.append("flint and steel, ");
        if (config.shoot && crossbowSlot < 0 && bowSlot < 0) missing.append("bow or loaded crossbow, ");
        if (missing.length() > 0) {
            say(player, "Put these in your hotbar: " + missing.substring(0, missing.length() - 2));
            return;
        }

        cart = null;
        timer = 0;
        cooldown = 0;
        phase = needRail ? Phase.RAIL : Phase.CART;
    }

    // ------------------------------------------------------------------- tick

    void tick(Minecraft mc) {
        if (phase == Phase.IDLE) return;

        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null) {
            abort(mc, null);
            return;
        }
        if (cooldown > 0) {
            cooldown--;
            return;
        }

        switch (phase) {
            case RAIL -> {
                select(player, railSlot);
                mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, railHit);
                player.swing(InteractionHand.MAIN_HAND);
                phase = Phase.CART;
                cooldown = config.actionDelayTicks;
            }
            case CART -> {
                select(player, cartSlot);
                BlockHitResult onRail = new BlockHitResult(Vec3.atCenterOf(railPos), Direction.UP, railPos, false);
                mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, onRail);
                player.swing(InteractionHand.MAIN_HAND);
                phase = Phase.WAIT_CART;
                timer = 0;
            }
            case WAIT_CART -> {
                cart = findCart(mc.level);
                if (cart != null) {
                    phase = Phase.IGNITE;
                    tick(mc); // light it in the same tick the cart shows up
                } else if (++timer > 40) {
                    abort(mc, "The TNT minecart never appeared (is the rail there?).");
                }
            }
            case IGNITE -> {
                select(player, flintSlot);
                mc.gameMode.interact(player, cart, InteractionHand.MAIN_HAND);
                player.swing(InteractionHand.MAIN_HAND);
                if (config.shoot) {
                    phase = Phase.SHOOT;
                    cooldown = config.actionDelayTicks;
                } else {
                    finish(mc);
                }
            }
            case SHOOT -> {
                if (crossbowSlot >= 0) {
                    select(player, crossbowSlot);
                    mc.gameMode.useItem(player, InteractionHand.MAIN_HAND); // loaded crossbow fires at once
                    finish(mc);
                } else {
                    select(player, bowSlot);
                    mc.options.keyUse.setDown(true); // vanilla starts drawing the bow
                    timer = 0;
                    phase = Phase.HOLD_BOW;
                }
            }
            case HOLD_BOW -> {
                if (++timer >= Math.max(1, config.bowChargeTicks)) {
                    mc.options.keyUse.setDown(false); // releasing = shooting
                    finish(mc);
                }
            }
            default -> { }
        }
    }

    // ---------------------------------------------------------------- helpers

    private Entity findCart(Level level) {
        AABB box = new AABB(railPos).inflate(1.5);
        List<Entity> found = level.getEntities((Entity) null, box, e -> e.getType() == EntityType.TNT_MINECART);
        return found.isEmpty() ? null : found.get(0);
    }

    private static int findSlot(Inventory inv, Predicate<ItemStack> test) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && test.test(stack)) return i;
        }
        return -1;
    }

    private static void select(LocalPlayer player, int slot) {
        player.getInventory().setSelectedSlot(slot);
    }

    private void finish(Minecraft mc) {
        phase = Phase.IDLE;
        cart = null;
    }

    private void abort(Minecraft mc, String message) {
        if (mc.options != null) mc.options.keyUse.setDown(false);
        phase = Phase.IDLE;
        cart = null;
        if (message != null && mc.player != null) say(mc.player, message);
    }

    private static void say(LocalPlayer player, String text) {
        player.displayClientMessage(Component.literal("[Cart PvP] " + text), true);
    }
}
