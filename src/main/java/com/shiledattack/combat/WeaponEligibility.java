package com.shiledattack.combat;

import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * 锥形攻击的武器资格判定。
 *
 * <p>不能读取玩家总攻击力：饰品、套装和临时 buff 都会把空手/非武器物品的
 * {@code ATTACK_DAMAGE} 抬高，导致火把、方块也能触发锥形。这里只看主手物品
 * 自身在主手槽提供的攻击力修正，因此只有真正的武器/工具会通过。</p>
 */
public final class WeaponEligibility {

    private WeaponEligibility() {
    }

    public static boolean isHoldingWeapon(Player player) {
        return player != null && isWeapon(player.getMainHandItem());
    }

    public static boolean isWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        double bonus = 0.0D;
        for (AttributeModifier modifier : stack.getAttributeModifiers(EquipmentSlot.MAINHAND)
                .get(Attributes.ATTACK_DAMAGE)) {
            if (modifier.getOperation() == AttributeModifier.Operation.ADDITION) {
                bonus += modifier.getAmount();
            }
        }
        return bonus > 0.0D;
    }
}
