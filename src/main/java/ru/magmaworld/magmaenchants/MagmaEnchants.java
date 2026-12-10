package ru.magmaworld.magmaenchants;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class MagmaEnchants extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    public enum CustomEnchant {
        TRENCH("trench", "Траншея", 2, "pickaxe,shovel"),
        MAGNET("magnet", "Магнит", 1, "pickaxe,shovel,axe,hoe"),
        MOB_MAGNET("mob_magnet", "Магнитчик", 1, "sword"),
        LAVA_WALKER("lava_walker", "Лаваход", 1, "boots"),
        FILTER("filter", "Фильтр", 1, "sword,pickaxe,axe,shovel,hoe"),
        DROP_MULT("drop_mult", "Умножитель дропа", 3, "hoe"),
        SMELTER("smelter", "Плавитель", 1, "pickaxe,shovel,axe"),
        WARNER("warner", "Предупреждатель", 1, "pickaxe,shovel,axe,hoe"),
        UNBREAKABLE("unbreakable", "Нерушимый", 1, "helmet,chestplate,leggings,boots"),
        LAVA_LOVER("lava_lover", "Любитель лавы", 1, "helmet,chestplate,leggings,boots"),
        NIGHT_VISION("night_vision", "Ночное зрение", 1, "helmet"),
        HASTE("haste", "Спешка", 2, "pickaxe,shovel,axe"),
        SPEED("speed", "Скоростной", 3, "boots"),
        AUTO_PLANTER("auto_planter", "Авто-посадчик", 1, "hoe"),
        EXPERIENCED("experienced", "Опытный", 3, "pickaxe"),
        MOB_EXP("mob_exp", "Опытный мобства", 1, "sword"),
        PATRON("patron", "Покровитель", 1, "sword"),
        WITHER("wither", "Иссушитель", 1, "sword");

        public final String id;
        public final String displayName;
        public final int maxLevel;
        public final String allowedTypes;

        CustomEnchant(String id, String displayName, int maxLevel, String allowedTypes) {
            this.id = id;
            this.displayName = displayName;
            this.maxLevel = maxLevel;
            this.allowedTypes = allowedTypes;
        }

        public static CustomEnchant byId(String id) {
            for (CustomEnchant ce : values()) {
                if (ce.id.equalsIgnoreCase(id)) return ce;
            }
            return null;
        }

        public boolean canApply(Material mat) {
            String name = mat.name().toLowerCase();
            for (String type : allowedTypes.split(",")) {
                if (name.endsWith("_" + type)) return true;
            }
            return false;
        }
    }

    private final Map<UUID, Set<Material>> playerFilters = new HashMap<>();
    private final Set<Location> breakingBlocks = new HashSet<>();
    private final Random random = new Random();

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
        getCommand("magmaenchant").setExecutor(this);
        getCommand("magmaenchant").setTabCompleter(this);
        getCommand("setfilter").setExecutor(this);

        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    applyPassiveEffects(p);
                }
            }
        }.runTaskTimer(this, 20L, 40L);
    }

    private void applyPassiveEffects(Player p) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        int hasteLvl = getEnchantLevel(hand, CustomEnchant.HASTE);
        if (hasteLvl > 0) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 80, hasteLvl - 1, true, false));
        }

        boolean hasLavaLover = false;
        for (ItemStack armor : p.getInventory().getArmorContents()) {
            if (getEnchantLevel(armor, CustomEnchant.LAVA_LOVER) > 0) {
                hasLavaLover = true;
            }
        }
        if (hasLavaLover) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 80, 0, true, false));
        }

        ItemStack helmet = p.getInventory().getHelmet();
        if (getEnchantLevel(helmet, CustomEnchant.NIGHT_VISION) > 0) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 260, 0, true, false));
        }

        ItemStack boots = p.getInventory().getBoots();
        int speedLvl = getEnchantLevel(boots, CustomEnchant.SPEED);
        if (speedLvl > 0) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, speedLvl - 1, true, false));
        }
    }
      @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (breakingBlocks.contains(block.getLocation())) return;

        Player p = event.getPlayer();
        ItemStack tool = p.getInventory().getItemInMainHand();
        if (tool.getType() == Material.AIR) return;

        // 8. Предупреждатель (блокирует на 3 прочности и меньше)
        if (getEnchantLevel(tool, CustomEnchant.WARNER) > 0 && isAlmostBroken(tool)) {
            event.setCancelled(true);
            p.sendMessage(Component.text("Мало прочности!", NamedTextColor.RED));
            return;
        }

        // 14. Авто-посадчик (не ломает незрелые культуры, а зрелые пересаживает)
        if (getEnchantLevel(tool, CustomEnchant.AUTO_PLANTER) > 0 && block.getBlockData() instanceof Ageable ageable) {
            if (ageable.getAge() < ageable.getMaximumAge()) {
                event.setCancelled(true);
                return;
            }
            Material cropType = block.getType();
            Bukkit.getScheduler().runTaskLater(this, () -> {
                if (block.getType() == Material.AIR) {
                    block.setType(cropType);
                }
            }, 2L);
        }

        // 1. Траншея 1 (3x3 = 9 блоков) и Траншея 2 (3x3x2 = 18 блоков)
        int trenchLvl = getEnchantLevel(tool, CustomEnchant.TRENCH);
        if (trenchLvl > 0) {
            List<Block> blocksToBreak = getTrenchBlocks(block, p, trenchLvl);
            for (Block b : blocksToBreak) {
                if (b.equals(block)) continue;
                if (b.getType() == Material.BEDROCK || b.getType().isAir() || b.isLiquid()) continue;
                breakingBlocks.add(b.getLocation());
                p.breakBlock(b);
                breakingBlocks.remove(b.getLocation());
            }
        }

        // 15. Опытный (умножение опыта с руд на кирке: 20%, 30%, 40%)
        int expLvl = getEnchantLevel(tool, CustomEnchant.EXPERIENCED);
        if (expLvl > 0 && event.getExpToDrop() > 0) {
            double mult = 1.0 + (0.1 + expLvl * 0.1);
            event.setExpToDrop((int) Math.ceil(event.getExpToDrop() * mult));
        }

        boolean hasMagnet = getEnchantLevel(tool, CustomEnchant.MAGNET) > 0 && block.isPreferredTool(tool);
        boolean hasSmelter = getEnchantLevel(tool, CustomEnchant.SMELTER) > 0;
        boolean hasFilter = getEnchantLevel(tool, CustomEnchant.FILTER) > 0;
        int dropMultLvl = getEnchantLevel(tool, CustomEnchant.DROP_MULT);

        if (hasMagnet || hasSmelter || hasFilter || dropMultLvl > 0) {
            Collection<ItemStack> drops = block.getDrops(tool, p);
            event.setDropItems(false);

            Set<Material> filtered = playerFilters.getOrDefault(p.getUniqueId(), Collections.emptySet());
            int multChance = dropMultLvl == 1 ? 20 : (dropMultLvl == 2 ? 50 : (dropMultLvl == 3 ? 75 : 0));

            for (ItemStack drop : drops) {
                ItemStack processed = drop.clone();

                // 7. Плавитель
                if (hasSmelter) {
                    processed.setType(smeltMaterial(processed.getType()));
                }

                // 6. Умножитель дропа на грядках
                if (multChance > 0 && block.getBlockData() instanceof Ageable && random.nextInt(100) < multChance) {
                    processed.setAmount(processed.getAmount() * 2);
                }

                // 5. Фильтр
                if (hasFilter && filtered.contains(processed.getType())) {
                    continue;
                }

                // 2. Магнит (в инвентарь, если предмет подходит для блока)
                if (hasMagnet) {
                    HashMap<Integer, ItemStack> left = p.getInventory().addItem(processed);
                    for (ItemStack item : left.values()) {
                        block.getWorld().dropItemNaturally(block.getLocation(), item);
                    }
                } else {
                    block.getWorld().dropItemNaturally(block.getLocation(), processed);
                }
            }
        }
    }

    private List<Block> getTrenchBlocks(Block center, Player p, int level) {
        List<Block> list = new ArrayList<>();
        BlockFace facing = p.getFacing();
        float pitch = p.getLocation().getPitch();

        int depth = (level >= 2) ? 2 : 1;
        for (int d = 0; d < depth; d++) {
            Block stepCenter = center;
            if (pitch > 45) stepCenter = center.getRelative(0, -d, 0);
            else if (pitch < -45) stepCenter = center.getRelative(0, d, 0);
            else stepCenter = center.getRelative(facing, d);

            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (Math.abs(pitch) > 45) {
                        list.add(stepCenter.getRelative(a, 0, b));
                    } else if (facing == BlockFace.NORTH || facing == BlockFace.SOUTH) {
                        list.add(stepCenter.getRelative(a, b, 0));
                    } else {
                        list.add(stepCenter.getRelative(0, b, a));
                    }
                }
            }
        }
        return list;
    }

    private Material smeltMaterial(Material mat) {
        return switch (mat) {
            case COBBLESTONE -> Material.STONE;
            case SAND, RED_SAND -> Material.GLASS;
            case RAW_IRON, IRON_ORE, DEEPSLATE_IRON_ORE -> Material.IRON_INGOT;
            case RAW_GOLD, GOLD_ORE, DEEPSLATE_GOLD_ORE -> Material.GOLD_INGOT;
            case RAW_COPPER, COPPER_ORE, DEEPSLATE_COPPER_ORE -> Material.COPPER_INGOT;
            case ANCIENT_DEBRIS -> Material.NETHERITE_SCRAP;
            case CLAY_BALL -> Material.BRICK;
            case NETHERRACK -> Material.NETHER_BRICK;
            case OAK_LOG, BIRCH_LOG, SPRUCE_LOG, JUNGLE_LOG, ACACIA_LOG, DARK_OAK_LOG -> Material.CHARCOAL;
            default -> mat;
        };
    }

    // 4. Лаваход на ботинки (превращает лаву вокруг ног в обсидиан)
    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (event.getFrom().getBlockX() == event.getTo().getBlockX() &&
            event.getFrom().getBlockY() == event.getTo().getBlockY() &&
            event.getFrom().getBlockZ() == event.getTo().getBlockZ()) return;

        Player p = event.getPlayer();
        ItemStack boots = p.getInventory().getBoots();
        if (getEnchantLevel(boots, CustomEnchant.LAVA_WALKER) <= 0) return;

        Block center = p.getLocation().getBlock().getRelative(BlockFace.DOWN);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                Block b = center.getRelative(x, 0, z);
                if (b.getType() == Material.LAVA && b.getBlockData().getAsString().contains("level=0")) {
                    b.setType(Material.OBSIDIAN);
                }
            }
        }
    }

    // 17. Покровитель и 18. Иссушитель на меч
    @EventHandler(ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player p)) return;
        if (!(event.getEntity() instanceof LivingEntity target)) return;

        ItemStack sword = p.getInventory().getItemInMainHand();
        if (getEnchantLevel(sword, CustomEnchant.PATRON) > 0 && random.nextInt(100) < 2) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 40, 0));
        }
        if (getEnchantLevel(sword, CustomEnchant.WITHER) > 0 && random.nextInt(100) < 2) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 40, 0));
        }
    }

    // 3. Магнитчик, 5. Фильтр и 16. Опытный мобства на меч
    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) return;

        ItemStack sword = killer.getInventory().getItemInMainHand();
        if (getEnchantLevel(sword, CustomEnchant.MOB_EXP) > 0) {
            event.setDroppedExp(event.getDroppedExp() * 2);
        }

        boolean hasMobMagnet = getEnchantLevel(sword, CustomEnchant.MOB_MAGNET) > 0;
        boolean hasFilter = getEnchantLevel(sword, CustomEnchant.FILTER) > 0;

        if (hasMobMagnet || hasFilter) {
            Set<Material> filtered = playerFilters.getOrDefault(killer.getUniqueId(), Collections.emptySet());
            Iterator<ItemStack> it = event.getDrops().iterator();
            while (it.hasNext()) {
                ItemStack drop = it.next();
                if (hasFilter && filtered.contains(drop.getType())) {
                    it.remove();
                    continue;
                }
                if (hasMobMagnet) {
                    HashMap<Integer, ItemStack> left = killer.getInventory().addItem(drop);
                    if (left.isEmpty()) {
                        it.remove();
                    } else {
                        drop.setAmount(left.values().iterator().next().getAmount());
                    }
                }
            }
        }
    }

    // 8. Предупреждатель (уведомление на 3 прочности) и 9. Нерушимый (-25% поломки брони)
    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        ItemStack item = event.getItem();
        Player p = event.getPlayer();

        if (getEnchantLevel(item, CustomEnchant.UNBREAKABLE) > 0 && random.nextInt(100) < 25) {
            event.setCancelled(true);
            return;
        }

        if (getEnchantLevel(item, CustomEnchant.WARNER) > 0 && item.getItemMeta() instanceof Damageable dmg) {
            int max = item.getType().getMaxDurability();
            int remaining = max - (dmg.getDamage() + event.getDamage());
            if (remaining <= 3) {
                p.sendMessage(Component.text("Мало прочности!", NamedTextColor.RED));
            }
        }
    }

    private boolean isAlmostBroken(ItemStack item) {
        if (item.getItemMeta() instanceof Damageable dmg) {
            return (item.getType().getMaxDurability() - dmg.getDamage()) <= 3;
        }
        return false;
                                                                }
      // Стол зачарований (шанс 15% на кастомный чар при зачаровании на 20+ уровень)
    @EventHandler(ignoreCancelled = true)
    public void onEnchantItem(EnchantItemEvent event) {
        if (event.getExpLevelCost() < 20 || random.nextInt(100) >= 15) return;

        ItemStack item = event.getItem();
        List<CustomEnchant> pool = new ArrayList<>();
        for (CustomEnchant ce : CustomEnchant.values()) {
            if (item.getType() == Material.BOOK || ce.canApply(item.getType())) {
                pool.add(ce);
            }
        }
        if (pool.isEmpty()) return;

        CustomEnchant chosen = pool.get(random.nextInt(pool.size()));
        int lvl = (chosen.maxLevel > 1 && event.getExpLevelCost() >= 30 && random.nextBoolean()) ? 2 : 1;

        if (item.getType() == Material.BOOK) {
            ItemStack customBook = createEnchantedBook(chosen, lvl);
            event.getEnchanter().getInventory().addItem(customBook);
            event.getEnchanter().sendMessage(Component.text("Вам повезло! Вы получили книгу: " + chosen.displayName, NamedTextColor.GOLD));
        } else {
            addCustomEnchant(item, chosen, lvl);
        }
    }

    // Наковальня (соединение книг 1+1=2, 2+2=3 и наложение книг на предметы)
    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        ItemStack first = event.getInventory().getItem(0);
        ItemStack second = event.getInventory().getItem(1);
        if (first == null || second == null) return;

        Map<CustomEnchant, Integer> secondEnchants = getAllEnchants(second);
        if (secondEnchants.isEmpty()) return;

        ItemStack result = event.getResult() != null ? event.getResult().clone() : first.clone();
        boolean changed = false;

        for (Map.Entry<CustomEnchant, Integer> entry : secondEnchants.entrySet()) {
            CustomEnchant ce = entry.getKey();
            int lvl2 = entry.getValue();

            if (result.getType() == Material.ENCHANTED_BOOK || ce.canApply(result.getType())) {
                int lvl1 = getEnchantLevel(result, ce);
                int newLvl = (lvl1 == lvl2 && lvl1 < ce.maxLevel) ? lvl1 + 1 : Math.max(lvl1, lvl2);
                if (newLvl > lvl1) {
                    addCustomEnchant(result, ce, newLvl);
                    changed = true;
                }
            }
        }

        if (changed) {
            event.setResult(result);
            event.getInventory().setRepairCost(5);
        }
    }

    public NamespacedKey getKey(CustomEnchant ce) {
        return new NamespacedKey(this, ce.id);
    }

    public int getEnchantLevel(ItemStack item, CustomEnchant ce) {
        if (item == null || !item.hasItemMeta()) return 0;
        return item.getItemMeta().getPersistentDataContainer().getOrDefault(getKey(ce), PersistentDataType.INTEGER, 0);
    }

    public Map<CustomEnchant, Integer> getAllEnchants(ItemStack item) {
        Map<CustomEnchant, Integer> map = new LinkedHashMap<>();
        if (item == null || !item.hasItemMeta()) return map;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        for (CustomEnchant ce : CustomEnchant.values()) {
            int lvl = pdc.getOrDefault(getKey(ce), PersistentDataType.INTEGER, 0);
            if (lvl > 0) map.put(ce, lvl);
        }
        return map;
    }

    public void addCustomEnchant(ItemStack item, CustomEnchant ce, int level) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        meta.getPersistentDataContainer().set(getKey(ce), PersistentDataType.INTEGER, level);
        updateLore(meta);
        item.setItemMeta(meta);
    }

    public ItemStack createEnchantedBook(CustomEnchant ce, int level) {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta meta = book.getItemMeta();
        meta.displayName(Component.text("Книга зачарования: " + ce.displayName, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        meta.getPersistentDataContainer().set(getKey(ce), PersistentDataType.INTEGER, level);
        updateLore(meta);
        book.setItemMeta(meta);
        return book;
    }

    private void updateLore(ItemMeta meta) {
        List<Component> lore = new ArrayList<>();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        for (CustomEnchant ce : CustomEnchant.values()) {
            int lvl = pdc.getOrDefault(getKey(ce), PersistentDataType.INTEGER, 0);
            if (lvl > 0) {
                String roman = ce.maxLevel == 1 ? "" : (lvl == 1 ? " I" : (lvl == 2 ? " II" : " III"));
                lore.add(Component.text(ce.displayName + roman, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            }
        }
        meta.lore(lore);
    }
      @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("setfilter")) {
            if (!(sender instanceof Player p)) return true;
            if (args.length == 0) {
                p.sendMessage(Component.text("Использование: /setfilter <предмет | clear | list>", NamedTextColor.YELLOW));
                return true;
            }
            Set<Material> set = playerFilters.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>());
            if (args[0].equalsIgnoreCase("clear")) {
                set.clear();
                p.sendMessage(Component.text("Фильтр ресурсов очищен.", NamedTextColor.GREEN));
                return true;
            }
            if (args[0].equalsIgnoreCase("list")) {
                p.sendMessage(Component.text("В фильтре: " + set, NamedTextColor.AQUA));
                return true;
            }
            Material mat = Material.matchMaterial(args[0]);
            if (mat == null) {
                p.sendMessage(Component.text("Неизвестный предмет! Укажите ID на английском (например: COBBLESTONE, DIRT, GRANITE).", NamedTextColor.RED));
                return true;
            }
            if (set.contains(mat)) {
                set.remove(mat);
                p.sendMessage(Component.text("Предмет " + mat.name() + " убран из фильтра.", NamedTextColor.YELLOW));
            } else {
                set.add(mat);
                p.sendMessage(Component.text("Предмет " + mat.name() + " добавлен в фильтр (больше не будет подбираться).", NamedTextColor.GREEN));
            }
            return true;
        }

        if (command.getName().equalsIgnoreCase("magmaenchant")) {
            if (args.length < 3 || !args[0].equalsIgnoreCase("give")) {
                sender.sendMessage(Component.text("Использование: /magmaenchant give <игрок> <чар> [уровень]", NamedTextColor.RED));
                return true;
            }
            Player target = Bukkit.getPlayer(args[1]);
            if (target == null) {
                sender.sendMessage(Component.text("Игрок не в сети.", NamedTextColor.RED));
                return true;
            }
            CustomEnchant ce = CustomEnchant.byId(args[2]);
            if (ce == null) {
                sender.sendMessage(Component.text("Неверное название зачарования.", NamedTextColor.RED));
                return true;
            }
            int lvl = 1;
            if (args.length >= 4) {
                try {
                    lvl = Math.min(ce.maxLevel, Math.max(1, Integer.parseInt(args[3])));
                } catch (NumberFormatException ignored) {}
            }
            target.getInventory().addItem(createEnchantedBook(ce, lvl));
            sender.sendMessage(Component.text("Книга " + ce.displayName + " выдана игроку " + target.getName(), NamedTextColor.GREEN));
            return true;
        }
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("magmaenchant")) {
            if (args.length == 1) return List.of("give");
            if (args.length == 2) return null;
            if (args.length == 3) {
                List<String> ids = new ArrayList<>();
                for (CustomEnchant ce : CustomEnchant.values()) ids.add(ce.id);
                return ids;
            }
            if (args.length == 4) return List.of("1", "2", "3");
        }
        return Collections.emptyList();
    }
}
