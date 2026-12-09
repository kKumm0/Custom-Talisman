package ru.example.customtalisman;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import ru.example.customtalisman.TalismanManager.EffectEntry;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class TalismanEffectListener implements Listener {

    private final TalismanManager talismanManager;
    private final NamespacedKey healthModifierKey;
    private final NamespacedKey damageModifierKey;
    private final Map<UUID, Set<PotionEffectType>> appliedEffects = new HashMap<>();

    public TalismanEffectListener(CustomTalisman plugin, TalismanManager talismanManager) {
        this.talismanManager = talismanManager;
        this.healthModifierKey = new NamespacedKey(plugin, "talisman_health_bonus");
        this.damageModifierKey = new NamespacedKey(plugin, "talisman_damage_bonus");

        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                updatePlayerTalisman(player);
            }
        }, 5L, 10L);
    }

    private void updatePlayerTalisman(Player player) {
        UUID uuid = player.getUniqueId();
        ItemStack offHand = player.getInventory().getItemInOffHand();

        if (talismanManager.isTalisman(offHand)) {
            List<EffectEntry> effects = talismanManager.getStoredEffects(offHand);
            double damageDelta = talismanManager.getDamageDelta(offHand);
            double heartsDelta = talismanManager.getHeartsDelta(offHand);

            Set<PotionEffectType> currentTypes = new HashSet<>();
            for (EffectEntry eff : effects) {
                currentTypes.add(eff.type());
                player.addPotionEffect(new PotionEffect(eff.type(), 45, eff.amplifier(), true, false, true));
            }

            Set<PotionEffectType> previousTypes = appliedEffects.getOrDefault(uuid, Set.of());
            for (PotionEffectType oldType : previousTypes) {
                if (!currentTypes.contains(oldType)) {
                    player.removePotionEffect(oldType);
                }
            }
            appliedEffects.put(uuid, currentTypes);

            applyAttributeModifier(player, Attribute.ATTACK_DAMAGE, damageModifierKey, damageDelta);
            applyAttributeModifier(player, Attribute.MAX_HEALTH, healthModifierKey, heartsDelta * 2.0);
        } else {
            clearTalismanEffects(player);
        }
    }

    private void applyAttributeModifier(Player player, Attribute attribute, NamespacedKey key, double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;

        AttributeModifier existing = instance.getModifier(key);
        if (existing != null) {
            if (Double.compare(existing.getAmount(), amount) == 0) {
                return;
            }
            instance.removeModifier(key);
        }

        if (Double.compare(amount, 0.0) != 0) {
            AttributeModifier modifier = new AttributeModifier(
                    key,
                    amount,
                    AttributeModifier.Operation.ADD_NUMBER
            );
            instance.addModifier(modifier);
        }
    }

    private void clearTalismanEffects(Player player) {
        UUID uuid = player.getUniqueId();
        Set<PotionEffectType> oldEffects = appliedEffects.remove(uuid);
        if (oldEffects != null) {
            for (PotionEffectType type : oldEffects) {
                player.removePotionEffect(type);
            }
        }

        AttributeInstance maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null && maxHealth.getModifier(healthModifierKey) != null) {
            maxHealth.removeModifier(healthModifierKey);
        }

        AttributeInstance attackDamage = player.getAttribute(Attribute.ATTACK_DAMAGE);
        if (attackDamage != null && attackDamage.getModifier(damageModifierKey) != null) {
            attackDamage.removeModifier(damageModifierKey);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        clearTalismanEffects(event.getPlayer());
    }
}
