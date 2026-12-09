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

        TalismanSession(String rawName) {
            this.rawName = rawName;
        }
    }

    private enum ChatInputMode {
        EFFECTS, DAMAGE, HEARTS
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

        ItemStack potionBtn = new ItemStack(Material.POTION);
        if (potionBtn.getItemMeta() instanceof PotionMeta pMeta) {
            pMeta.setBasePotionType(PotionType.STRENGTH);
            pMeta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            pMeta.displayName(Component.text("Настроить эффекты", NamedTextColor.AQUA, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("Нажмите, чтобы написать эффекты в чат", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text("Пример: Прыжок 2, Регенерация, скорость 2", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false));
            if (!session.effects.isEmpty()) {
                lore.add(Component.empty());
                lore.add(Component.text("Выбранные эффекты:", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false));
                for (EffectEntry eff : session.effects) {
                    lore.add(Component.text(" • " + eff.displayName(), NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false));
                }
            }
            pMeta.lore(lore);
            potionBtn.setItemMeta(pMeta);
        }

        String dmgSign = session.damageDelta > 0 ? "+" : "";
        ItemStack swordBtn = createButton(Material.IRON_SWORD,
                Component.text("Настроить урон (" + dmgSign + TalismanManager.formatNum(session.damageDelta) + ")", NamedTextColor.GOLD, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false),
                List.of(
                        Component.text("Нажмите, чтобы ввести бонус к урону в чат", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                        Component.text("Например: 4 (даст +4 урона в руке)", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false)
                ));

        String hpSign = session.heartsDelta > 0 ? "+" : "";
        ItemStack woolBtn = createButton(Material.RED_WOOL,
                Component.text("Настроить сердца (" + hpSign + TalismanManager.formatNum(session.heartsDelta) + " ❤)", NamedTextColor.RED, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false),
                List.of(
                        Component.text("Нажмите, чтобы ввести число сердец в чат", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                        Component.text("Например: 2 (добавит) или -2 (заберёт)", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false)
                ));

        Component previewName = LegacyComponentSerializer.legacyAmpersand().deserialize(session.rawName);
        ItemStack confirmBtn = createButton(Material.EMERALD_BLOCK,
                Component.text("СОЗДАТЬ И ПОЛУЧИТЬ ТАЛИСМАН", NamedTextColor.GREEN, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false),
                List.of(
                        Component.text("Название: ", NamedTextColor.GRAY).append(previewName).decoration(TextDecoration.ITALIC, false),
                        Component.text("Нажмите, чтобы получить в инвентарь", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false)
                ));

        inv.setItem(11, potionBtn);
        inv.setItem(13, swordBtn);
        inv.setItem(15, woolBtn);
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

        if (slot == 11) {
            player.closeInventory();
            waitingChat.put(uuid, ChatInputMode.EFFECTS);
            player.sendMessage(Component.text("Напишите в чат эффекты (например: Прыжок 2, Регенерация, скорость 2):", NamedTextColor.YELLOW));
        } else if (slot == 13) {
            player.closeInventory();
            waitingChat.put(uuid, ChatInputMode.DAMAGE);
            player.sendMessage(Component.text("Напишите в чат бонус к урону (например: 4 или -2):", NamedTextColor.YELLOW));
        } else if (slot == 15) {
            player.closeInventory();
            waitingChat.put(uuid, ChatInputMode.HEARTS);
            player.sendMessage(Component.text("Напишите в чат число сердец (например: 2 или -2):", NamedTextColor.YELLOW));
        } else if (slot == 26) {
            TalismanSession session = sessions.remove(uuid);
            if (session != null) {
                ItemStack talisman = talismanManager.createTalismanItem(session.rawName, session.effects, session.damageDelta, session.heartsDelta);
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
                player.sendMessage(Component.text("Не удалось распознать эффекты! Напишите, например: Прыжок 2, Регенерация, скорость 2", NamedTextColor.RED));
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
                player.sendMessage(Component.text("Ошибка! Введите число для урона (например: 4 или -2):", NamedTextColor.RED));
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
                player.sendMessage(Component.text("Ошибка! Введите число сердец (например: 2 или -2):", NamedTextColor.RED));
            }
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        waitingChat.remove(uuid);
        sessions.remove(uuid);
    }
}
