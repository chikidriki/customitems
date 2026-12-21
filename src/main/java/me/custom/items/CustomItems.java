package me.custom.items;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public final class CustomItems extends JavaPlugin implements TabExecutor {

    private TrapStunListener trapStun;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Items.init(this);
        Bukkit.getPluginManager().registerEvents(new PickaxeListener(this), this);
        trapStun = new TrapStunListener(this);
        Bukkit.getPluginManager().registerEvents(trapStun, this);
        getCommand("cgive").setExecutor(this);
        getCommand("cgive").setTabCompleter(this);
    }

    @Override
    public void onDisable() {
        if (trapStun != null) trapStun.restoreAll();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length < 1) return false;
        ItemStack item = Items.create(args[0].toLowerCase());
        if (item == null) {
            sender.sendMessage("Неизвестный предмет. Доступно: pickaxe, trap, stun");
            return true;
        }
        Player target = null;
        if (args.length > 1) target = Bukkit.getPlayer(args[1]);
        else if (sender instanceof Player p) target = p;
        if (target == null) {
            sender.sendMessage("Игрок не найден.");
            return true;
        }
        final Player t = target;
        t.getInventory().addItem(item).values()
                .forEach(left -> t.getWorld().dropItemNaturally(t.getLocation(), left));
        sender.sendMessage("Выдано: " + args[0] + " -> " + t.getName());
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("pickaxe", "trap", "stun"))
                if (s.startsWith(args[0].toLowerCase())) out.add(s);
        } else if (args.length == 2) {
            for (Player p : Bukkit.getOnlinePlayers())
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) out.add(p.getName());
        }
        return out;
    }
}
