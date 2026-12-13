package com.facumc.crates;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;

public class FacuCrates extends JavaPlugin implements CommandExecutor, Listener {

    private NamespacedKey keyCrate;
    private final Random random = new Random();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        keyCrate = new NamespacedKey(this, "crate_id");
        getServer().getPluginManager().registerEvents(this, this);
        registrarComando("crearcrate");
        registrarComando("eliminarcrate");
        registrarComando("vincularllave");
        registrarComando("darllave");
        registrarComando("facucrates");
        getLogger().info("FacuCrates activado correctamente!");
    }

    private void registrarComando(String nombre) {
        PluginCommand cmd = getCommand(nombre);
        if (cmd != null) {
            cmd.setExecutor(this);
        }
    }

    private String obtenerCrateEnBloque(Block block) {
        if (block == null) return null;
        ConfigurationSection crates = getConfig().getConfigurationSection("crates");
        if (crates == null) return null;

        String mundo = block.getWorld().getName();
        int x = block.getX();
        int y = block.getY();
        int z = block.getZ();

        for (String nombre : crates.getKeys(false)) {
            String ruta = "crates." + nombre + ".ubicacion.";
            if (mundo.equals(getConfig().getString(ruta + "world"))
                    && x == getConfig().getInt(ruta + "x")
                    && y == getConfig().getInt(ruta + "y")
                    && z == getConfig().getInt(ruta + "z")) {
                return nombre;
            }
        }
        return null;
    }

    private boolean esLlaveDeCrate(ItemStack item, String nombreCrate) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return false;
        String id = item.getItemMeta().getPersistentDataContainer().get(keyCrate, PersistentDataType.STRING);
        return nombreCrate.equalsIgnoreCase(id);
    }

   private void abrirEditorPremios(Player player, String nombreCrate) {
        Inventory editor = Bukkit.createInventory(null, 54, Component.text("Editar Crate: " + nombreCrate, NamedTextColor.DARK_RED));
        List<?> lista = getConfig().getList("crates." + nombreCrate + ".premios");
        if (lista != null) {
            int slot = 0;
            for (Object obj : lista) {
                if (obj instanceof ItemStack item && slot < 54) {
                    editor.setItem(slot++, item.clone());
                }
            }
        }
        player.openInventory(editor);
    }

    private void abrirVistaPrevia(Player player, String nombreCrate) {
        Inventory preview = Bukkit.createInventory(null, 54, Component.text("Premios Crate: " + nombreCrate, NamedTextColor.DARK_GRAY));
        List<?> lista = getConfig().getList("crates." + nombreCrate + ".premios");
        if (lista != null) {
            int slot = 0;
            for (Object obj : lista) {
                if (obj instanceof ItemStack item && slot < 54) {
                    preview.setItem(slot++, item.clone());
                }
            }
        }
        player.openInventory(preview);
    }

    @EventHandler
    public void alCerrarEditor(InventoryCloseEvent event) {
        String titulo = PlainTextComponentSerializer.plainText().serialize(event.getView().title());
        if (!titulo.startsWith("Editar Crate: ")) return;

        String nombreCrate = titulo.replace("Editar Crate: ", "").trim().toLowerCase();
        if (!getConfig().contains("crates." + nombreCrate)) return;

        List<ItemStack> nuevosPremios = new ArrayList<>();
        for (ItemStack item : event.getInventory().getContents()) {
            if (item != null && !item.getType().isAir()) {
                nuevosPremios.add(item.clone());
            }
        }

        getConfig().set("crates." + nombreCrate + ".premios", nuevosPremios);
        saveConfig();
        event.getPlayer().sendMessage(Component.text("Premios de la caja '" + nombreCrate + "' guardados (" + nuevosPremios.size() + " items).", NamedTextColor.GREEN));
    }

    @EventHandler
    public void alClicEnPreview(InventoryClickEvent event) {
        String titulo = PlainTextComponentSerializer.plainText().serialize(event.getView().title());
        if (titulo.startsWith("Premios Crate: ")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void alRomperCrate(BlockBreakEvent event) {
        String nombreCrate = obtenerCrateEnBloque(event.getBlock());
        if (nombreCrate != null) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(Component.text("No puedes romper la caja '" + nombreCrate + "'. Usa /eliminarcrate " + nombreCrate + " para quitarla.", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void alInteractuarConCrate(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Block block = event.getClickedBlock();
        String nombreCrate = obtenerCrateEnBloque(block);
        if (nombreCrate == null) return;

        event.setCancelled(true);
        Player player = event.getPlayer();

        // Clic izquierdo: ver premios
        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            abrirVistaPrevia(player, nombreCrate);
            return;
        }

        // Clic derecho
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            ItemStack enMano = player.getInventory().getItemInMainHand();

            // Si es admin y hace Shift+Clic derecho (o clic derecho sin llave), edita premios
            if (player.hasPermission("facucrates.admin") && (player.isSneaking() || !esLlaveDeCrate(enMano, nombreCrate))) {
                abrirEditorPremios(player, nombreCrate);
                return;
            }

            // Verificar llave vinculada
            if (!esLlaveDeCrate(enMano, nombreCrate)) {
                player.sendMessage(Component.text("Necesitas la llave de '" + nombreCrate + "' para abrir esta caja.", NamedTextColor.RED));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                return;
            }

            List<?> listaCruda = getConfig().getList("crates." + nombreCrate + ".premios");
            List<ItemStack> premios = new ArrayList<>();
            if (listaCruda != null) {
                for (Object obj : listaCruda) {
                    if (obj instanceof ItemStack item && !item.getType().isAir()) {
                        premios.add(item);
                    }
                }
            }

            if (premios.isEmpty()) {
                player.sendMessage(Component.text("Esta caja aun no tiene premios configurados.", NamedTextColor.YELLOW));
                return;
            }

            // Consumir 1 llave
            enMano.setAmount(enMano.getAmount() - 1);

            // Elegir premio aleatorio
            ItemStack ganado = premios.get(random.nextInt(premios.size())).clone();
            HashMap<Integer, ItemStack> sobrantes = player.getInventory().addItem(ganado);
            for (ItemStack sobrante : sobrantes.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), sobrante);
            }

            Location loc = block.getLocation().add(0.5, 1.0, 0.5);
            player.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, loc, 25, 0.3, 0.3, 0.3, 0.1);
            player.playSound(loc, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
            player.sendMessage(Component.text("Abriste la caja ", NamedTextColor.GREEN)
                    .append(Component.text(nombreCrate.toUpperCase(), NamedTextColor.GOLD))
                    .append(Component.text(" y ganaste x" + ganado.getAmount() + " " + ganado.getType().name() + "!", NamedTextColor.GREEN)));
        }
    }

 @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        String cmd = command.getName().toLowerCase();

        if (!sender.hasPermission("facucrates.admin")) {
            sender.sendMessage(Component.text("No tienes permiso para usar este comando.", NamedTextColor.RED));
            return true;
        }

        if (cmd.equals("facucrates")) {
            if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                sender.sendMessage(Component.text("Configuracion de FacuCrates recargada!", NamedTextColor.GREEN));
                return true;
            }
            sender.sendMessage(Component.text("Uso: /facucrates reload", NamedTextColor.RED));
            return true;
        }

        if (cmd.equals("eliminarcrate")) {
            if (args.length != 1) {
                sender.sendMessage(Component.text("Uso: /eliminarcrate nombre", NamedTextColor.RED));
                return true;
            }
            String nombre = args[0].toLowerCase();
            if (!getConfig().contains("crates." + nombre)) {
                sender.sendMessage(Component.text("Esa caja no existe.", NamedTextColor.RED));
                return true;
            }
            getConfig().set("crates." + nombre, null);
            saveConfig();
            sender.sendMessage(Component.text("Caja '" + nombre + "' eliminada.", NamedTextColor.GREEN));
            return true;
        }

        if (cmd.equals("darllave")) {
            if (args.length < 2 || args.length > 3) {
                sender.sendMessage(Component.text("Uso: /darllave jugador nombre_caja [cantidad]", NamedTextColor.RED));
                return true;
            }
            Player objetivo = Bukkit.getPlayerExact(args[0]);
            if (objetivo == null) {
                sender.sendMessage(Component.text("Jugador no conectado.", NamedTextColor.RED));
                return true;
            }
            String nombre = args[1].toLowerCase();
            ItemStack llaveGuardada = getConfig().getItemStack("crates." + nombre + ".llave");
            if (llaveGuardada == null) {
                sender.sendMessage(Component.text("Esa caja no existe o no tiene una llave vinculada.", NamedTextColor.RED));
                return true;
            }
            int cantidad = 1;
            if (args.length == 3) {
                try {
                    cantidad = Integer.parseInt(args[2]);
                    if (cantidad <= 0) throw new NumberFormatException();
                } catch (NumberFormatException e) {
                    sender.sendMessage(Component.text("Cantidad invalida.", NamedTextColor.RED));
                    return true;
                }
            }
            ItemStack entregar = llaveGuardada.clone();
            entregar.setAmount(cantidad);
            objetivo.getInventory().addItem(entregar);
            sender.sendMessage(Component.text("Entregadas " + cantidad + " llaves de '" + nombre + "' a " + objetivo.getName() + ".", NamedTextColor.GREEN));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Este comando solo se usa en el juego.", NamedTextColor.RED));
            return true;
        }

        if (cmd.equals("crearcrate")) {
            if (args.length != 1) {
                player.sendMessage(Component.text("Uso: /crearcrate nombre", NamedTextColor.RED));
                return true;
            }
            Block bloque = player.getTargetBlockExact(5);
            if (bloque == null || bloque.getType().isAir()) {
                player.sendMessage(Component.text("Debes estar mirando un bloque (ej. un cofre) a menos de 5 bloques.", NamedTextColor.RED));
                return true;
            }
            String nombre = args[0].toLowerCase();
            Location loc = bloque.getLocation();
            getConfig().set("crates." + nombre + ".ubicacion.world", loc.getWorld().getName());
            getConfig().set("crates." + nombre + ".ubicacion.x", loc.getBlockX());
            getConfig().set("crates." + nombre + ".ubicacion.y", loc.getBlockY());
            getConfig().set("crates." + nombre + ".ubicacion.z", loc.getBlockZ());
            saveConfig();

            player.sendMessage(Component.text("Caja '" + nombre + "' creada! Haz clic derecho sobre ella para meter los premios.", NamedTextColor.GREEN));
            return true;
        }

        if (cmd.equals("vincularllave")) {
            if (args.length != 1) {
                player.sendMessage(Component.text("Uso: /vincularllave nombre_caja", NamedTextColor.RED));
                return true;
            }
            String nombre = args[0].toLowerCase();
            if (!getConfig().contains("crates." + nombre)) {
                player.sendMessage(Component.text("La caja '" + nombre + "' no existe. Creala primero con /crearcrate.", NamedTextColor.RED));
                return true;
            }
            ItemStack enMano = player.getInventory().getItemInMainHand();
            if (enMano.getType().isAir()) {
                player.sendMessage(Component.text("Debes tener un item en tu mano para vincularlo como llave.", NamedTextColor.RED));
                return true;
            }

            ItemMeta meta = enMano.getItemMeta();
            meta.getPersistentDataContainer().set(keyCrate, PersistentDataType.STRING, nombre);
            if (!meta.hasDisplayName()) {
                meta.displayName(Component.text("Llave Crate " + nombre.toUpperCase(), NamedTextColor.GOLD)
                        .decoration(TextDecoration.ITALIC, false));
            }
            enMano.setItemMeta(meta);

            ItemStack plantilla = enMano.clone();
            plantilla.setAmount(1);
            getConfig().set("crates." + nombre + ".llave", plantilla);
            saveConfig();

            player.sendMessage(Component.text("Item vinculado como llave oficial de la caja '" + nombre + "'!", NamedTextColor.GREEN));
            return true;
        }

        return false;
    }
}
