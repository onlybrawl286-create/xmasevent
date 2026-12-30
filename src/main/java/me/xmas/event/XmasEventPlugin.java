package me.xmas.event;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class XmasEventPlugin extends JavaPlugin implements CommandExecutor, TabCompleter {

    private BukkitTask eventTask;
    private BossBar bossBar;
    private final Random random = new Random();

    // Координаты центра ивента
    private final double X = 1000056.5;
    private final double Y = 153.0;
    private final double Z = 1000183.5;
    private final int DURATION_SECONDS = 30;

    // Пул предметов (общие лимиты на весь ивент)
    private final List<ItemStack> lootPool = new ArrayList<>();

    @Override
    public void onEnable() {
        getCommand("xmasevent").setExecutor(this);
        getCommand("xmasevent").setTabCompleter(this);
        getLogger().info("XmasEvent успешно запущен!");
    }

    @Override
    public void onDisable() {
        stopEvent();
    }

    // Заполняем пул ресурсов согласно твоим лимитам
    private void fillLootPool() {
        lootPool.clear();
        addItems(Material.ELYTRA, 3);                     // 3 элитры
        addItems(Material.FIREWORK_ROCKET, 64 * 4);       // 4 стака фейерверков
        addItems(Material.ENCHANTED_GOLDEN_APPLE, 10);    // 10 зачарованных гэплов
        addItems(Material.GOLDEN_APPLE, 32);              // 32 простых гэпла
        addItems(Material.DIAMOND, 48);                   // Алмазы
        addItems(Material.NETHERITE_INGOT, 6);            // Незеритовые слитки
        addItems(Material.TOTEM_OF_UNDYING, 4);           // Тотемы бессмертия
        addItems(Material.EXPERIENCE_BOTTLE, 64);         // Пузырьки опыта
        addItems(Material.EMERALD, 32);                   // Изумруды
    }

    private void addItems(Material material, int totalAmount) {
        for (int i = 0; i < totalAmount; i++) {
            lootPool.add(new ItemStack(material, 1));
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("xmasevent.admin")) {
            sender.sendMessage(ChatColor.RED + "У вас нет прав на использование этой команды!");
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(ChatColor.YELLOW + "Использование: /xmasevent <start|stop>");
            return true;
        }

        if (args[0].equalsIgnoreCase("start")) {
            if (eventTask != null) {
                sender.sendMessage(ChatColor.RED + "Ивент уже запущен!");
                return true;
            }
            startEvent();
            sender.sendMessage(ChatColor.GREEN + "Новогодний ивент запущен!");
            return true;
        }

        if (args[0].equalsIgnoreCase("stop")) {
            if (eventTask == null) {
                sender.sendMessage(ChatColor.RED + "Ивент сейчас не идет!");
                return true;
            }
            stopEvent();
            sender.sendMessage(ChatColor.YELLOW + "Ивент принудительно остановлен.");
            return true;
        }

        return false;
    }

    private void startEvent() {
        // Берем основной мир (если нужен другой, замени "world" на название мира)
        World world = Bukkit.getWorld("world");
        if (world == null) {
            world = Bukkit.getWorlds().get(0);
        }

        final Location center = new Location(world, X, Y, Z);
        fillLootPool();

        // Создаем красивый BossBar
        bossBar = Bukkit.createBossBar(
                formatBossBarTitle(DURATION_SECONDS),
                BarColor.RED,
                BarStyle.SEGMENTED_10
        );
        bossBar.setProgress(1.0);

        for (Player player : Bukkit.getOnlinePlayers()) {
            bossBar.addPlayer(player);
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        }

        Bukkit.broadcastMessage("");
        Bukkit.broadcastMessage(ChatColor.translateAlternateColorCodes('&', "&c&l❄ &f&lНОВОГОДНИЙ ДРОП НАЧАЛСЯ! &c&l❄"));
        Bukkit.broadcastMessage(ChatColor.translateAlternateColorCodes('&', "&7Телепортируйся прямо сейчас: &e&l/warp xmas"));
        Bukkit.broadcastMessage("");

        eventTask = new BukkitRunnable() {
            int timeLeft = DURATION_SECONDS;
            int ticks = 0;

            @Override
            public void run() {
                // Добавляем игроков в BossBar, если кто-то перезашел
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (!bossBar.getPlayers().contains(p)) {
                        bossBar.addPlayer(p);
                    }
                }

                // Каждые 10 тиков (0.5 сек) выкидываем пачку предметов
                if (ticks % 10 == 0 && !lootPool.isEmpty()) {
                    spawnRandomLootBatch(center);
                }

                // Снежные частицы вокруг центра
                center.getWorld().spawnParticle(Particle.SNOWFLAKE, center, 15, 2.0, 1.0, 2.0, 0.05);

                // Обновление таймера раз в секунду (20 тиков)
                if (ticks > 0 && ticks % 20 == 0) {
                    timeLeft--;

                    if (timeLeft <= 0) {
                        // Выкидываем остатки, если что-то осталось в пуле
                        while (!lootPool.isEmpty()) {
                            spawnRandomLootBatch(center);
                        }
                        Bukkit.broadcastMessage(ChatColor.translateAlternateColorCodes('&', "&c&l❄ &fНовогодний ивент на &e/warp xmas &fзавершен!"));
                        stopEvent();
                        return;
                    }

                    // Меняем цвет полоски для красоты (красный -> зеленый)
                    bossBar.setColor(timeLeft % 2 == 0 ? BarColor.RED : BarColor.GREEN);
                    bossBar.setTitle(formatBossBarTitle(timeLeft));
                    bossBar.setProgress(Math.max(0.0, (double) timeLeft / DURATION_SECONDS));
                }

                ticks++;
            }
        }.runTaskTimer(this, 0L, 1L);
    }

    private void spawnRandomLootBatch(Location center) {
        if (lootPool.isEmpty()) return;

        // Выбираем случайное количество предметов за один залп (от 1 до 5)
        int count = Math.min(random.nextInt(5) + 1, lootPool.size());

        for (int i = 0; i < count; i++) {
            int randomIndex = random.nextInt(lootPool.size());
            ItemStack itemToDrop = lootPool.remove(randomIndex);

            Item droppedItem = center.getWorld().dropItem(center, itemToDrop);

            // Расчет вектора полета для разброса примерно в радиусе 15 блоков
            double angle = random.nextDouble() * 2 * Math.PI;
            double speed = 0.4 + (random.nextDouble() * 0.75); // Сила броска (0.4 - 1.15 покрывает радиус ~15 блоков)
            double vx = Math.cos(angle) * speed;
            double vz = Math.sin(angle) * speed;
            double vy = 0.45 + (random.nextDouble() * 0.35); // Подброс вверх

            droppedItem.setVelocity(new Vector(vx, vy, vz));
        }

        center.getWorld().playSound(center, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.8f, 1.2f);
    }

    private String formatBossBarTitle(int seconds) {
        return ChatColor.translateAlternateColorCodes('&',
                "&c&l❄ &f&lИВЕНТ НА &e&l/warp xmas &8| &fОсталось: &a&l" + seconds + " сек. &c&l❄");
    }

    private void stopEvent() {
        if (eventTask != null) {
            eventTask.cancel();
            eventTask = null;
        }
        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1 && sender.hasPermission("xmasevent.admin")) {
            return Arrays.asList("start", "stop");
        }
        return new ArrayList<>();
    }
}
