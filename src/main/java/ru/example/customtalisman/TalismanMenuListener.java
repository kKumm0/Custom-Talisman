package ru.example.customtalisman;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;
import org.jetbrains.annotations.NotNull;
import ru.example.customtalisman.TalismanManager.EffectEntry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class TalismanMenuListener implements Listener {

    private final CustomTalisman plugin;
    private final TalismanManager talismanManager;

    private static class TalismanSession {
        final String rawName;
        List<EffectEntry> effects = new ArrayList<>();
        double damageDelta = 0.0;
        double heartsDelta = 0.0;
        String customLore = null;

        TalismanSession(String rawName) {
            this.rawName = rawName;
        }
    }

    private enum ChatInputMode {
        EFFECTS, DAMAGE, HEARTS, LORE
    }

    private record TalismanMenuHolder() implements InventoryHolder {
        @Override public @NotNull Inventory getInventory() { return null; }
    }

    private final Map<UUID, TalismanSession> sessions = new HashMap<>();
    private final Map<UUID, ChatInputMode> waitingChat = new HashMap<>();

    public TalismanMenuListener(CustomTalisman plugin, TalismanManager talismanManager) {
        this.plugin = plugin;
        this.talismanManager = talismanManager;
    }

    public void startNewSession(Player player, String rawName) {
        sessions.put(player.getUniqueId(), new TalismanSession(rawName));
        openBuilderMenu(player);
    }

    public void openBuilderMenu(Player player) {
        TalismanSession session = sessions.get(player.getUniqueId());
        if (session == null) return;

        Inventory inv = Bukkit.createInventory(new TalismanMenuHolder(), 27,
                Component.text("Создание талисмана", NamedTextColor.DARK_GRAY));

        // 1. Бутылка зелья силы (слот 10) — эффекты
        ItemStack potionBtn = new ItemStack(Material.POTION);
        if (potionBtn.getItemMeta() instanceof PotionMeta pMeta) {
            pMeta.setBasePotionType(PotionType.STRENGTH);
            pMeta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            pMeta.displayName(Component.text("Настроить эффекты", NamedTextColor.AQUA, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("Нажмите, чтобы написать эффекты в чат", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            if (!session.effects.isEmpty()) {
                lore.add(Component.empty());
                for (EffectEntry eff : session.effects) {
                    lore.add(Component.text("• " + eff.displayName(), NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false));
                }
            }
            pMeta.lore(lore);
            potionBtn.setItemMeta(pMeta);
        }

        // 2. Железный меч (слот 12) — урон
        String dmgSign = session.damageDelta > 0 ? "+" : "";
        ItemStack swordBtn = createButton(Material.IRON_SWORD,
                Component.text("Настроить урон (" + dmgSign + TalismanManager.formatNum(session.damageDelta) + ")", NamedTextColor.GOLD, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false),
                List.of(Component.text("Нажмите, чтобы ввести число в чат", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));

        // 3. Красная шерсть (слот 14) — сердца
        String hpSign = session.heartsDelta > 0 ? "+" : "";
        ItemStack woolBtn = createButton(Material.RED_WOOL,
                Component.text("Настроить сердца (" + hpSign + TalismanManager.formatNum(session.heartsDelta) + " ❤)", NamedTextColor.RED, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false),
                List.of(Component.text("Нажмите, чтобы ввести число в чат", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));

        // 4. Листок (слот 16) — описание
        List<Component> paperLore = new ArrayList<>();
        paperLore.add(Component.text("Нажмите, чтобы написать описание в чат", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        paperLore.add(Component.text("Статус: " + (session.customLore != null ? "Своё описание" : "Стандартное"), NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false));
        ItemStack paperBtn = createButton(Material.PAPER,
                Component.text("Настроить описание", NamedTextColor.WHITE, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false),
                paperLore);

        // 5. Изумрудный блок (слот 26 — справа снизу) — создать и выдать
        Component previewName = LegacyComponentSerializer.legacyAmpersand().deserialize(session.rawName);
        ItemStack confirmBtn = createButton(Material.EMERALD_BLOCK,
                Component.text("СОЗДАТЬ И ПОЛУЧИТЬ ТАЛИСМАН", NamedTextColor.GREEN, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false),
                List.of(
                        Component.text("Название: ", NamedTextColor.GRAY).append(previewName).decoration(TextDecoration.ITALIC, false),
                        Component.text("Нажмите, чтобы получить в инвентарь", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false)
                ));

        inv.setItem(10, potionBtn);
        inv.setItem(12, swordBtn);
        inv.setItem(14, woolBtn);
        inv.setItem(16, paperBtn);
        inv.setItem(26, confirmBtn);

        player.openInventory(inv);
    }

    private ItemStack createButton(Material mat, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(name);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getView().getTopInventory().getHolder() instanceof TalismanMenuHolder)) return;

        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;

        int slot = event.getSlot();
        UUID uuid = player.getUniqueId();

        if (slot == 10) {
            player.closeInventory();
            waitingChat.put(uuid, ChatInputMode.EFFECTS);
            player.sendMessage(Component.text("Напишите в чат эффекты:", NamedTextColor.YELLOW));
        } else if (slot == 12) {
            player.closeInventory();
            waitingChat.put(uuid, ChatInputMode.DAMAGE);
            player.sendMessage(Component.text("Напишите в чат число для урона:", NamedTextColor.YELLOW));
        } else if (slot == 14) {
            player.closeInventory();
            waitingChat.put(uuid, ChatInputMode.HEARTS);
            player.sendMessage(Component.text("Напишите в чат число сердец:", NamedTextColor.YELLOW));
        } else if (slot == 16) {
            player.closeInventory();
            waitingChat.put(uuid, ChatInputMode.LORE);
            player.sendMessage(Component.text("Напишите в чат описание (для новой строки используйте |):", NamedTextColor.YELLOW));
        } else if (slot == 26) {
            TalismanSession session = sessions.remove(uuid);
            if (session != null) {
                ItemStack talisman = talismanManager.createTalismanItem(
                        session.rawName, session.effects, session.damageDelta, session.heartsDelta, session.customLore
                );
                player.closeInventory();
                player.getInventory().addItem(talisman);
                player.sendMessage(Component.text("Талисман успешно создан и выдан вам!", NamedTextColor.GREEN));
            }
        }
    }

    @EventHandler
    public void onPlayerChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        if (!waitingChat.containsKey(uuid)) return;

        event.setCancelled(true);
        ChatInputMode mode = waitingChat.get(uuid);
        String msg = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();

        if (mode == ChatInputMode.EFFECTS) {
            List<EffectEntry> parsed = talismanManager.parseEffectsInput(msg);
            if (parsed.isEmpty()) {
                player.sendMessage(Component.text("Не удалось распознать эффекты! Попробуйте ещё раз:", NamedTextColor.RED));
                return;
            }

            waitingChat.remove(uuid);
            Bukkit.getScheduler().runTask(plugin, () -> {
                TalismanSession session = sessions.get(uuid);
                if (session != null) session.effects = parsed;
                player.sendMessage(Component.text("Записано эффектов: " + parsed.size() + "!", NamedTextColor.GREEN));
                openBuilderMenu(player);
            });
            return;
        }

        if (mode == ChatInputMode.DAMAGE) {
            try {
                double dmg = Double.parseDouble(msg.replace(",", "."));
                waitingChat.remove(uuid);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    TalismanSession session = sessions.get(uuid);
                    if (session != null) session.damageDelta = dmg;
                    player.sendMessage(Component.text("Бонус к урону установлен: " + TalismanManager.formatNum(dmg) + "!", NamedTextColor.GREEN));
                    openBuilderMenu(player);
                });
            } catch (NumberFormatException e) {
                player.sendMessage(Component.text("Ошибка! Введите число:", NamedTextColor.RED));
            }
            return;
        }

        if (mode == ChatInputMode.HEARTS) {
            try {
                double hearts = Double.parseDouble(msg.replace(",", "."));
                if (hearts < -19 || hearts > 100) throw new NumberFormatException();

                waitingChat.remove(uuid);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    TalismanSession session = sessions.get(uuid);
                    if (session != null) session.heartsDelta = hearts;
                    player.sendMessage(Component.text("Бонус сердец установлен: " + TalismanManager.formatNum(hearts) + "!", NamedTextColor.GREEN));
                    openBuilderMenu(player);
                });
            } catch (NumberFormatException e) {
                player.sendMessage(Component.text("Ошибка! Введите число сердец:", NamedTextColor.RED));
            }
            return;
        }

        if (mode == ChatInputMode.LORE) {
            waitingChat.remove(uuid);
            Bukkit.getScheduler().runTask(plugin, () -> {
                TalismanSession session = sessions.get(uuid);
                if (session != null) session.customLore = msg;
                player.sendMessage(Component.text("Описание талисмана обновлено!", NamedTextColor.GREEN));
                openBuilderMenu(player);
            });
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        waitingChat.remove(uuid);
        sessions.remove(uuid);
    }
}
