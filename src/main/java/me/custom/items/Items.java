package me.custom.items;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;

public final class Items {

    private static NamespacedKey key;

    private Items() {}

    public static void init(Plugin plugin) {
        key = new NamespacedKey(plugin, "type");
    }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack make(Material mat, String type, String name, NamedTextColor color, List<String> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(line(name, color));
        meta.lore(lore.stream().map(s -> line(s, NamedTextColor.GRAY)).toList());
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, type);
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack create(String type) {
        switch (type) {
            case "pickaxe" -> {
                ItemStack item = make(Material.NETHERITE_PICKAXE, "pickaxe", "Кирка шахтёра", NamedTextColor.GOLD,
                        List.of("Бур 3x3", "Магнит", "Автоплавка", "Shift - отключить бур"));
                ItemMeta meta = item.getItemMeta();
                meta.addEnchant(Enchantment.EFFICIENCY, 7, true);
                meta.addEnchant(Enchantment.FORTUNE, 3, true);
                meta.setUnbreakable(true);
                item.setItemMeta(meta);
                return item;
            }
            case "trap" -> {
                return make(Material.NETHERITE_SCRAP, "trap", "Трапка", NamedTextColor.DARK_PURPLE,
                        List.of("ПКМ - построить клетку вокруг себя"));
            }
            case "stun" -> {
                return make(Material.NETHER_STAR, "stun", "Стан", NamedTextColor.RED,
                        List.of("ПКМ - игроки рядом не смогут",
                                "летать и юзать фейерверк"));
            }
            default -> {
                return null;
            }
        }
    }

    public static String type(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }
}
