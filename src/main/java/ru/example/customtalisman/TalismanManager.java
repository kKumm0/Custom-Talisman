package ru.example.customtalisman;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class TalismanManager {

    public record EffectEntry(PotionEffectType type, int amplifier, String displayName) {}

    private final NamespacedKey isTalismanKey;
    private final NamespacedKey effectsKey;
    private final NamespacedKey heartsKey;
    private final NamespacedKey damageKey;
    private final Map<String, PotionEffectType> russianEffects = new HashMap<>();

    public TalismanManager(CustomTalisman plugin) {
        this.isTalismanKey = new NamespacedKey(plugin, "is_talisman");
        this.effectsKey = new NamespacedKey(plugin, "talisman_effects");
        this.heartsKey = new NamespacedKey(plugin, "talisman_hearts");
        this.damageKey = new NamespacedKey(plugin, "talisman_damage");
        registerEffectNames();
    }

    private void registerEffectNames() {
        mapEffect(PotionEffectType.SPEED, "скорость", "speed");
        mapEffect(PotionEffectType.SLOWNESS, "замедление", "медленность", "slowness");
        mapEffect(PotionEffectType.HASTE, "спешка", "ускорение", "haste");
        mapEffect(PotionEffectType.MINING_FATIGUE, "утомление", "усталость", "mining_fatigue");
        mapEffect(PotionEffectType.STRENGTH, "сила", "strength");
        mapEffect(PotionEffectType.INSTANT_HEALTH, "мгновенное лечение", "лечение", "instant_health");
        mapEffect(PotionEffectType.INSTANT_DAMAGE, "моментальный урон", "урон", "instant_damage");
        mapEffect(PotionEffectType.JUMP_BOOST, "прыжок", "прыгучесть", "jump", "jump_boost");
        mapEffect(PotionEffectType.NAUSEA, "тошнота", "nausea");
        mapEffect(PotionEffectType.REGENERATION, "регенерация", "regeneration");
        mapEffect(PotionEffectType.RESISTANCE, "сопротивление", "защита", "resistance");
        mapEffect(PotionEffectType.FIRE_RESISTANCE, "огнестойкость", "fire_resistance");
        mapEffect(PotionEffectType.WATER_BREATHING, "подводное дыхание", "water_breathing");
        mapEffect(PotionEffectType.INVISIBILITY, "невидимость", "invisibility");
        mapEffect(PotionEffectType.BLINDNESS, "слепота", "blindness");
        mapEffect(PotionEffectType.NIGHT_VISION, "ночное зрение", "night_vision");
        mapEffect(PotionEffectType.HUNGER, "голод", "hunger");
        mapEffect(PotionEffectType.WEAKNESS, "слабость", "weakness");
        mapEffect(PotionEffectType.POISON, "отравление", "poison");
        mapEffect(PotionEffectType.WITHER, "иссушение", "wither");
        mapEffect(PotionEffectType.HEALTH_BOOST, "прилив здоровья", "health_boost");
        mapEffect(PotionEffectType.ABSORPTION, "поглощение", "absorption");
        mapEffect(PotionEffectType.SATURATION, "насыщение", "saturation");
        mapEffect(PotionEffectType.GLOWING, "свечение", "glowing");
        mapEffect(PotionEffectType.LEVITATION, "левитация", "levitation");
        mapEffect(PotionEffectType.LUCK, "удача", "везение", "luck");
        mapEffect(PotionEffectType.UNLUCK, "невезение", "unluck");
        mapEffect(PotionEffectType.SLOW_FALLING, "плавное падение", "slow_falling");
        mapEffect(PotionEffectType.CONDUIT_POWER, "сила источника", "conduit_power");
        mapEffect(PotionEffectType.DOLPHINS_GRACE, "грация дельфина", "dolphins_grace");
        mapEffect(PotionEffectType.HERO_OF_THE_VILLAGE, "герой деревни", "hero_of_the_village");
    }

    private void mapEffect(PotionEffectType type, String... aliases) {
        if (type == null) return;
        for (String alias : aliases) {
            russianEffects.put(alias.toLowerCase(), type);
        }
    }

    public List<EffectEntry> parseEffectsInput(String rawInput) {
        List<EffectEntry> result = new ArrayList<>();
        List<String> parts = Arrays.asList(rawInput.split("[,\\n;]+"));

        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) continue;

            List<String> tokens = Arrays.asList(trimmed.split("\\s+"));
            int level = 1;
            String namePart = trimmed;

            if (tokens.size() > 1) {
                String lastToken = tokens.get(tokens.size() - 1);
                try {
                    int parsedLevel = Integer.parseInt(lastToken);
                    if (parsedLevel >= 1 && parsedLevel <= 255) {
                        level = parsedLevel;
                        namePart = trimmed.substring(0, trimmed.lastIndexOf(lastToken)).trim();
                    }
                } catch (NumberFormatException ignored) {}
            }

            PotionEffectType type = russianEffects.get(namePart.toLowerCase());
            if (type == null) {
                type = PotionEffectType.getByName(namePart.toUpperCase().replace(" ", "_"));
            }

            if (type != null) {
                String niceName = capitalize(namePart) + (level > 1 ? " " + level : "");
                result.add(new EffectEntry(type, level - 1, niceName));
            }
        }
        return result;
    }

    private String capitalize(String str) {
        if (str.isEmpty()) return str;
        return str.substring(0, 1).toUpperCase() + str.substring(1).toLowerCase();
    }

    public ItemStack createTalismanItem(String rawName, List<EffectEntry> effects, double damageDelta, double heartsDelta, String customLoreRaw) {
        ItemStack item = new ItemStack(Material.TOTEM_OF_UNDYING);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        Component displayName = LegacyComponentSerializer.legacyAmpersand()
                .deserialize(rawName)
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
        meta.displayName(displayName);

        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);

        List<Component> lore = new ArrayList<>();

        if (customLoreRaw != null && !customLoreRaw.isBlank()) {
            // Если игрок ввёл своё описание на листке (разделитель строк | или перенос)
            for (String line : customLoreRaw.split("\\||\\n")) {
                lore.add(LegacyComponentSerializer.legacyAmpersand()
                        .deserialize(line.trim())
                        .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            }
        } else {
            // Стандартное описание по умолчанию
            lore.add(Component.text("Работает когда в левой руке!", NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));

            if (Double.compare(heartsDelta, 0.0) != 0) {
                String sign = heartsDelta > 0 ? "+" : "";
                NamedTextColor color = heartsDelta > 0 ? NamedTextColor.RED : NamedTextColor.DARK_RED;
                lore.add(Component.text("• " + sign + formatNum(heartsDelta) + " ❤", color)
                        .decoration(TextDecoration.ITALIC, false));
            }

            if (Double.compare(damageDelta, 0.0) != 0) {
                String sign = damageDelta > 0 ? "+" : "";
                NamedTextColor color = damageDelta > 0 ? NamedTextColor.GOLD : NamedTextColor.RED;
                lore.add(Component.text("• " + sign + formatNum(damageDelta) + " 🗡", color)
                        .decoration(TextDecoration.ITALIC, false));
            }

            if (!effects.isEmpty()) {
                String joinedEffects = effects.stream()
                        .map(EffectEntry::displayName)
                        .collect(Collectors.joining(", "));
                lore.add(Component.text("• " + joinedEffects + " 🧪", NamedTextColor.AQUA)
                        .decoration(TextDecoration.ITALIC, false));
            }
        }

        meta.lore(lore);

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(isTalismanKey, PersistentDataType.BYTE, (byte) 1);
        pdc.set(damageKey, PersistentDataType.DOUBLE, damageDelta);
        pdc.set(heartsKey, PersistentDataType.DOUBLE, heartsDelta);

        StringBuilder sb = new StringBuilder();
        for (EffectEntry eff : effects) {
            if (!sb.isEmpty()) sb.append(";");
            sb.append(eff.type().getKey().getKey()).append(":").append(eff.amplifier());
        }
        pdc.set(effectsKey, PersistentDataType.STRING, sb.toString());

        item.setItemMeta(meta);
        return item;
    }

    public static String formatNum(double val) {
        return (val == (long) val) ? String.format("%d", (long) val) : String.valueOf(val);
    }

    public boolean isTalisman(ItemStack item) {
        if (item == null || item.getType() != Material.TOTEM_OF_UNDYING || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(isTalismanKey, PersistentDataType.BYTE);
    }

    public double getDamageDelta(ItemStack item) {
        if (!isTalisman(item)) return 0.0;
        return item.getItemMeta().getPersistentDataContainer().getOrDefault(damageKey, PersistentDataType.DOUBLE, 0.0);
    }

    public double getHeartsDelta(ItemStack item) {
        if (!isTalisman(item)) return 0.0;
        return item.getItemMeta().getPersistentDataContainer().getOrDefault(heartsKey, PersistentDataType.DOUBLE, 0.0);
    }

    public List<EffectEntry> getStoredEffects(ItemStack item) {
        List<EffectEntry> list = new ArrayList<>();
        if (!isTalisman(item)) return list;

        String raw = item.getItemMeta().getPersistentDataContainer().get(effectsKey, PersistentDataType.STRING);
        if (raw == null || raw.isEmpty()) return list;

        for (String token : raw.split(";")) {
            List<String> pair = Arrays.asList(token.split(":"));
            if (pair.size() == 2) {
                PotionEffectType type = PotionEffectType.getByKey(NamespacedKey.minecraft(pair.get(0)));
                try {
                    int amp = Integer.parseInt(pair.get(1));
                    if (type != null) {
                        list.add(new EffectEntry(type, amp, pair.get(0)));
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        return list;
    }
}
