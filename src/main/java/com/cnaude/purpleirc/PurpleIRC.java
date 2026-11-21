/*
 * Copyright (C) 2014 cnaude
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.cnaude.purpleirc;

import com.cnaude.purpleirc.Events.IRCMessageEvent;
import com.cnaude.purpleirc.GameListeners.GamePlayerJoinListener;
import com.cnaude.purpleirc.GameListeners.GamePlayerQuitListener;
import com.cnaude.purpleirc.GameListeners.HeroChatListener;
import com.cnaude.purpleirc.Hooks.HerochatHook;
import com.cnaude.purpleirc.Hooks.PlaceholderApiHook;
import com.cnaude.purpleirc.Hooks.VanishHook;
import com.cnaude.purpleirc.Hooks.VaultHook;
import com.cnaude.purpleirc.Utilities.CaseInsensitiveMap;
import com.cnaude.purpleirc.Utilities.ChatTokenizer;
import com.cnaude.purpleirc.Utilities.ColorConverter;
import com.cnaude.purpleirc.Utilities.RegexGlobber;
import com.google.common.base.Joiner;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.pircbotx.IdentServer;

/**
 * Lightweight Herochat <-> IRC bridge.
 *
 * @author Chris Naudé
 */
public class PurpleIRC extends JavaPlugin {

    private static final String ZWS = "​";

    public String LOG_HEADER;
    public String LOG_HEADER_F;
    private final String sampleFileName;
    private final String MAINCONFIG;
    private File pluginFolder;
    public File botsFolder;
    private File configFile;
    public static long startTime;
    public boolean identServerEnabled;
    public boolean identServerStarted = false;
    private boolean autoSave;
    public boolean pingFixTemplate;
    private final CaseInsensitiveMap<CaseInsensitiveMap<String>> messageTmpl;
    private final CaseInsensitiveMap<CaseInsensitiveMap<String>> ircHeroChannelMessages;
    private final CaseInsensitiveMap<CaseInsensitiveMap<String>> ircHeroActionChannelMessages;
    private final CaseInsensitiveMap<CaseInsensitiveMap<String>> heroChannelMessages;
    private final CaseInsensitiveMap<CaseInsensitiveMap<String>> heroActionChannelMessages;
    private final Map<String, String> hostCache;
    public String defaultPlayerSuffix,
            defaultPlayerPrefix,
            defaultPlayerGroup,
            defaultGroupPrefix,
            defaultPlayerWorld,
            defaultGroupSuffix,
            heroChatEmoteFormat,
            heroPrivateChatFormat,
            listFormat,
            listSeparator,
            listPlayer,
            ircNickPrefixIrcOp,
            ircNickPrefixOwner,
            ircNickPrefixSuperOp,
            ircNickPrefixOp,
            ircNickPrefixHalfOp,
            ircNickPrefixVoice;
    private final Map<String, String> displayNameCache;
    public final Map<String, UUID> uuidCache;

    public final String invalidBotName = ChatColor.RED + "Invalid bot name: "
            + ChatColor.WHITE + "%BOT%"
            + ChatColor.RED + ". Type '" + ChatColor.WHITE + "/irc listbots"
            + ChatColor.RED + "' to see valid bots.";

    public final String invalidChannelName = ChatColor.RED + "Invalid channel name: "
            + ChatColor.WHITE + "%CHANNEL%";

    public final String invalidChannel = ChatColor.RED + "Invalid channel: "
            + ChatColor.WHITE + "%CHANNEL%";
    public final String noPermission = ChatColor.RED + "You do not have permission to use this command.";

    private volatile boolean debugEnabled;
    private boolean stripGameColors;
    private boolean stripIRCColors;
    private boolean stripIRCBackgroundColors;
    protected boolean stripGameColorsFromIrc;
    public boolean broadcastChatToConsole;
    private boolean listSortByName;
    public boolean exactNickMatch;
    public Long ircConnCheckInterval;
    public Long joinDelay;
    public long quitDelay;
    public ColorConverter colorConverter;
    public RegexGlobber regexGlobber;
    public CaseInsensitiveMap<PurpleBot> ircBots;
    public PlaceholderApiHook placeholderApiHook;
    public CommandHandlers commandHandlers;
    public PurpleTabCompleter ircTabCompleter;
    private BotWatcher botWatcher;
    public IRCMessageHandler ircMessageHandler;

    public ChatTokenizer tokenizer;
    public VaultHook vaultHelpers;
    public VanishHook vanishHook;
    public HerochatHook herochatHook;
    private final File cacheFile;
    private final File uuidCacheFile;
    public int reconnectSuppression;

    final String PL_HEROCHAT = "Herochat";
    final String PL_PLACEHOLDERAPI = "PlaceholderAPI";
    final String PL_VAULT = "Vault";
    List<String> hookList = new ArrayList<>();

    public final LegacyComponentSerializer serializer = LegacyComponentSerializer.builder()
            .extractUrls(Pattern.compile("((?:https?://)?[\\w-_\\.]{2,})\\.([a-zA-Z]{2,3}(?:/\\S+)?)"))
            .useUnusualXRepeatedCharacterHexFormat()
            .hexColors()
            .build();

    public PurpleIRC() {
        this.MAINCONFIG = "MAIN-CONFIG";
        this.sampleFileName = "SampleBot.yml";
        this.ircBots = new CaseInsensitiveMap<>();
        this.messageTmpl = new CaseInsensitiveMap<>();
        this.ircHeroChannelMessages = new CaseInsensitiveMap<>();
        this.ircHeroActionChannelMessages = new CaseInsensitiveMap<>();
        this.heroChannelMessages = new CaseInsensitiveMap<>();
        this.heroActionChannelMessages = new CaseInsensitiveMap<>();
        this.displayNameCache = new ConcurrentHashMap<>();
        this.uuidCache = new ConcurrentHashMap<>();
        this.hostCache = new ConcurrentHashMap<>();
        this.cacheFile = new File("plugins/PurpleIRC/displayName.cache");
        this.uuidCacheFile = new File("plugins/PurpleIRC/uuid.cache");
        this.reconnectSuppression = 0;
    }

    /**
     * Very first method that gets called when starting the plugin.
     */
    @Override
    public void onEnable() {
        startTime = System.currentTimeMillis();
        LOG_HEADER = "[" + this.getName() + "]";
        LOG_HEADER_F = ChatColor.LIGHT_PURPLE + "[" + this.getName() + "]" + ChatColor.RESET;
        pluginFolder = getDataFolder();
        botsFolder = new File(pluginFolder, "bots");
        configFile = new File(pluginFolder, "config.yml");
        createConfigDirs();
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();
        loadConfig();
        loadDisplayNameCache();
        loadUuidCache();
        if (identServerEnabled) {
            logInfo("Starting Ident Server ...");
            try {
                IdentServer.startServer();
                identServerStarted = true;
            } catch (Exception ex) {
                logError(ex.getMessage());
            }
        }
        getServer().getPluginManager().registerEvents(new GamePlayerJoinListener(this), this);
        getServer().getPluginManager().registerEvents(new GamePlayerQuitListener(this), this);
        vanishHook = new VanishHook(this);
        setupVault();
        detectHooks();
        if (debugEnabled) {
            getPurpleHooks(getServer().getConsoleSender(), false);
        }
        commandHandlers = new CommandHandlers(this);
        ircTabCompleter = new PurpleTabCompleter(this);
        getCommand("irc").setExecutor(commandHandlers);
        getCommand("irc").setTabCompleter(ircTabCompleter);
        regexGlobber = new RegexGlobber();
        tokenizer = new ChatTokenizer(this);
        ircMessageHandler = new IRCMessageHandler(this);
        loadBots();
        createSampleBot();
        botWatcher = new BotWatcher(this);
    }

    /**
     * Called when plugin is told to stop.
     */
    @Override
    public void onDisable() {
        if (botWatcher != null) {
            botWatcher.cancel();
        }
        if (ircBots.isEmpty()) {
            logInfo("No IRC bots to disconnect.");
        } else {
            logInfo("Disconnecting IRC bots.");
            for (PurpleBot ircBot : ircBots.values()) {
                if (autoSave) {
                    ircBot.saveConfig(getServer().getConsoleSender());
                }
                ircBot.shutdown();
            }
            ircBots.clear();
        }
        if (identServerEnabled && identServerStarted) {
            logInfo("Stopping Ident Server");
            try {
                IdentServer.stopServer();
            } catch (IOException ex) {
                logError(ex.getMessage());
            }
        }
        saveDisplayNameCache();
        saveUuidCache();
    }

    /**
     *
     * @param debug
     */
    public void debugMode(boolean debug) {
        debugEnabled = debug;
        getConfig().set("Debug", debug);
        try {
            getConfig().save(configFile);
        } catch (IOException ex) {
            logError("Problem saving to " + configFile.getName() + ": " + ex.getMessage());
        }
    }

    /**
     * Return the current debug mode status
     *
     * @return
     */
    public boolean debugMode() {
        return debugEnabled;
    }

    private Component toComponent(String message) {
        return serializer.deserialize(message.replace(ZWS, ""));
    }

    /**
     * Send a message to every online player holding the permission. Must be
     * called on the main thread.
     */
    public void sendMessageToPlayers(String message, String permission) {
        Component component = toComponent(message);
        for (Player player : getServer().getOnlinePlayers()) {
            if (player.hasPermission(permission)) {
                player.sendMessage(component);
            }
        }
    }

    public void sendMessageToConsole(String message) {
        getServer().getConsoleSender().sendMessage(toComponent(message));
    }

    public String getHeroMsgTemplate(String botName, String tmpl) {
        if (messageTmpl.containsKey(botName)) {
            if (messageTmpl.get(botName).containsKey(tmpl)) {
                return messageTmpl.get(botName).get(tmpl);
            }
        }
        if (messageTmpl.get(MAINCONFIG).containsKey(tmpl)) {
            return messageTmpl.get(MAINCONFIG).get(tmpl);
        }
        return "";
    }

    /**
     *
     * @param botName
     * @param channelName
     * @param template
     * @return
     */
    public String getMessageTemplate(String botName, String channelName, String template) {
        CaseInsensitiveMap<String> map = messageTmpl.get(botName + "." + channelName);
        if (map != null && map.containsKey(template)) {
            return map.get(template);
        }
        map = messageTmpl.get(botName);
        if (map != null && map.containsKey(template)) {
            return map.get(template);
        }
        map = messageTmpl.get(MAINCONFIG);
        if (map != null && map.containsKey(template)) {
            return map.get(template);
        }
        logDebug("No such template: " + template);
        return "";
    }

    public String getMessageTemplate(String template) {
        return getMessageTemplate(MAINCONFIG, "", template);
    }

    /**
     * Get message template for HeroChat based on channel name
     */
    private String getMessageTemplate(CaseInsensitiveMap<CaseInsensitiveMap<String>> templateMap,
            String botName, String channel, String template) {
        CaseInsensitiveMap<String> map = templateMap.get(botName);
        if (map != null && map.containsKey(channel)) {
            return map.get(channel);
        }
        map = templateMap.get(MAINCONFIG);
        if (map != null && map.containsKey(channel)) {
            return map.get(channel);
        }
        return getMessageTemplate(MAINCONFIG, "", template);
    }

    public String getHeroChatTemplate(String botName, String channel) {
        return getMessageTemplate(heroChannelMessages, botName, channel, TemplateName.HERO_CHAT);
    }

    public String getHeroActionTemplate(String botName, String channel) {
        return getMessageTemplate(heroActionChannelMessages, botName, channel, TemplateName.HERO_ACTION);
    }

    public String getIrcHeroChatTemplate(String botName, String channel) {
        return getMessageTemplate(ircHeroChannelMessages, botName, channel, TemplateName.IRC_HERO_CHAT);
    }

    public String getIrcHeroActionTemplate(String botName, String channel) {
        return getMessageTemplate(ircHeroActionChannelMessages, botName, channel, TemplateName.IRC_HERO_ACTION);
    }

    public void loadCustomColors(YamlConfiguration config) {
        for (String t : config.getConfigurationSection("irc-color-map").getKeys(false)) {
            colorConverter.addIrcColorMap(t, config.getString("irc-color-map." + t));
        }
        for (String t : config.getConfigurationSection("game-color-map").getKeys(false)) {
            colorConverter.addGameColorMap(t, config.getString("game-color-map." + t));
        }
    }

    private void loadChannelTemplates(YamlConfiguration config, String section, String key,
            CaseInsensitiveMap<String> target) {
        String path = section + "." + key;
        if (config.isConfigurationSection(path)) {
            for (String hChannelName : config.getConfigurationSection(path).getKeys(false)) {
                target.put(hChannelName, ChatColor.translateAlternateColorCodes('&',
                        config.getString(path + "." + hChannelName, "")));
            }
        }
    }

    public void loadTemplates(YamlConfiguration config, String configName, String section) {
        CaseInsensitiveMap<String> templates = new CaseInsensitiveMap<>();
        CaseInsensitiveMap<String> ircHero = new CaseInsensitiveMap<>();
        CaseInsensitiveMap<String> ircHeroAction = new CaseInsensitiveMap<>();
        CaseInsensitiveMap<String> hero = new CaseInsensitiveMap<>();
        CaseInsensitiveMap<String> heroAction = new CaseInsensitiveMap<>();

        if (config.contains(section)) {
            for (String t : config.getConfigurationSection(section).getKeys(false)) {
                if (!config.isConfigurationSection(section + "." + t)) {
                    templates.put(t, ChatColor.translateAlternateColorCodes('&',
                            config.getString(section + "." + t, "")));
                }
            }
            loadChannelTemplates(config, section, "irc-hero-channels", ircHero);
            loadChannelTemplates(config, section, "irc-hero-action-channels", ircHeroAction);
            loadChannelTemplates(config, section, "hero-channels", hero);
            loadChannelTemplates(config, section, "hero-action-channels", heroAction);
        } else {
            logDebug("No message-format section found for " + configName);
        }

        messageTmpl.put(configName, templates);
        ircHeroChannelMessages.put(configName, ircHero);
        ircHeroActionChannelMessages.put(configName, ircHeroAction);
        heroChannelMessages.put(configName, hero);
        heroActionChannelMessages.put(configName, heroAction);
    }

    private void loadConfig() {
        try {
            getConfig().load(configFile);
        } catch (IOException | InvalidConfigurationException ex) {
            logError(ex.getMessage());
        }
        autoSave = getConfig().getBoolean("save-on-shutdown", false);
        pingFixTemplate = getConfig().getBoolean("chat-ping-fix", false);
        debugEnabled = getConfig().getBoolean("Debug");
        identServerEnabled = getConfig().getBoolean("enable-ident-server");
        logDebug("Debug enabled");
        stripGameColors = getConfig().getBoolean("strip-game-colors", false);
        stripIRCColors = getConfig().getBoolean("strip-irc-colors", false);
        stripIRCBackgroundColors = getConfig().getBoolean("strip-irc-bg-colors", true);
        stripGameColorsFromIrc = getConfig().getBoolean("strip-game-colors-from-irc", true);
        exactNickMatch = getConfig().getBoolean("nick-exact-match", true);
        colorConverter = new ColorConverter(this, stripGameColors, stripIRCColors, stripIRCBackgroundColors, stripGameColorsFromIrc);

        String msgFormatSection = "message-format";
        loadTemplates((YamlConfiguration) this.getConfig(), MAINCONFIG, msgFormatSection);
        loadCustomColors((YamlConfiguration) this.getConfig());

        defaultPlayerSuffix = ChatColor.translateAlternateColorCodes('&', getConfig().getString(msgFormatSection + ".default-player-suffix", ""));
        defaultPlayerPrefix = ChatColor.translateAlternateColorCodes('&', getConfig().getString(msgFormatSection + ".default-player-prefix", ""));
        defaultPlayerGroup = ChatColor.translateAlternateColorCodes('&', getConfig().getString(msgFormatSection + ".default-player-group", ""));
        defaultGroupSuffix = ChatColor.translateAlternateColorCodes('&', getConfig().getString(msgFormatSection + ".default-group-suffix", ""));
        defaultGroupPrefix = ChatColor.translateAlternateColorCodes('&', getConfig().getString(msgFormatSection + ".default-group-prefix", ""));
        defaultPlayerWorld = ChatColor.translateAlternateColorCodes('&', getConfig().getString(msgFormatSection + ".default-player-world", ""));

        ircNickPrefixIrcOp = ChatColor.translateAlternateColorCodes('&', getConfig().getString("nick-prefixes.ircop", "~"));
        ircNickPrefixOwner = ChatColor.translateAlternateColorCodes('&', getConfig().getString("nick-prefixes.owner", "@"));
        ircNickPrefixSuperOp = ChatColor.translateAlternateColorCodes('&', getConfig().getString("nick-prefixes.ircsuperop", "&&"));
        ircNickPrefixOp = ChatColor.translateAlternateColorCodes('&', getConfig().getString("nick-prefixes.op", "@"));
        ircNickPrefixHalfOp = ChatColor.translateAlternateColorCodes('&', getConfig().getString("nick-prefixes.halfop", "%"));
        ircNickPrefixVoice = ChatColor.translateAlternateColorCodes('&', getConfig().getString("nick-prefixes.voice", "+"));

        listFormat = ChatColor.translateAlternateColorCodes('&', getConfig().getString("list-format", ""));
        listSeparator = ChatColor.translateAlternateColorCodes('&', getConfig().getString("list-separator", ""));
        listPlayer = ChatColor.translateAlternateColorCodes('&', getConfig().getString("list-player", ""));
        listSortByName = getConfig().getBoolean("list-sort-by-name", true);

        ircConnCheckInterval = Math.max(200L, getConfig().getLong("conn-check-interval", 1000L));
        reconnectSuppression = getConfig().getInt("reconnect-fail-message-count", 10);
        joinDelay = getConfig().getLong("join-delay", 20);
        quitDelay = getConfig().getLong("quit-delay", 20);
        broadcastChatToConsole = getConfig().getBoolean("broadcast-chat-to-console", true);
    }

    private void loadBots() {
        if (botsFolder.exists()) {
            logInfo("Checking for bot files in " + botsFolder);
            File[] files = botsFolder.listFiles();
            if (files == null) {
                return;
            }
            for (final File file : files) {
                if (file.getName().toLowerCase().endsWith(".yml")) {
                    loadBot(getServer().getConsoleSender(), file);
                }
            }
        }
    }

    public void loadBot(CommandSender sender, File file) {
        String fileName = file.getName();
        if (fileName.toLowerCase().endsWith(".yml")) {
            if (file.exists()) {
                String bot = fileName.replaceAll("(?i).yml", "");
                if (ircBots.containsKey(bot)) {
                    sender.sendMessage(ChatColor.RED + "Sorry that bot is already loaded. Try to unload it first.");
                    return;
                }
                sender.sendMessage(ChatColor.WHITE + "Loading " + fileName + "...");
                PurpleBot ircBot = new PurpleBot(file, this);
                if (ircBot.goodBot) {
                    ircBots.put(bot, ircBot);
                    sender.sendMessage(LOG_HEADER_F + " " + ChatColor.WHITE + "Bot loaded from " + fileName
                            + ChatColor.LIGHT_PURPLE + " [" + ChatColor.WHITE + ircBot.botNick + ChatColor.LIGHT_PURPLE + "/"
                            + ChatColor.WHITE + ircBot.botServer + ChatColor.LIGHT_PURPLE + ":"
                            + ChatColor.WHITE + ircBot.botServerPort + ChatColor.LIGHT_PURPLE + "]");
                } else {
                    logError("Unable to load " + fileName);
                }
            } else {
                sender.sendMessage(ChatColor.RED + "No such bot file: " + ChatColor.WHITE + fileName);
            }
        } else {
            sender.sendMessage(ChatColor.RED + "Invalid file name.");
        }
    }

    public boolean isPluginEnabled(String pluginName) {
        Plugin p = getServer().getPluginManager().getPlugin(pluginName);
        return p != null && p.isEnabled();
    }

    private void createSampleBot() {
        File file = new File(pluginFolder, sampleFileName);
        try (InputStream in = PurpleIRC.class.getResourceAsStream("/" + sampleFileName)) {
            if (in != null) {
                Files.copy(in, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            logError("Problem creating sample bot: " + ex.getMessage());
        }
    }

    /**
     *
     * @param sender
     */
    public void reloadMainConfig(CommandSender sender) {
        sender.sendMessage(LOG_HEADER_F + " Reloading config.yml ...");
        reloadConfig();
        getConfig().options().copyDefaults(false);
        loadConfig();
        sender.sendMessage(LOG_HEADER_F + " Done.");
    }

    private void createConfigDirs() {
        if (!pluginFolder.exists() && !pluginFolder.mkdirs()) {
            logError("Unable to create " + pluginFolder.getAbsolutePath());
        }
        if (!botsFolder.exists() && !botsFolder.mkdirs()) {
            logError("Unable to create " + botsFolder.getAbsolutePath());
        }
    }

    public void logInfo(String message) {
        getLogger().info(message);
    }

    public void logError(String message) {
        getLogger().severe(message);
    }

    public void logDebug(String message) {
        if (debugEnabled) {
            getLogger().log(Level.INFO, "[DEBUG] {0}", message);
        }
    }

    public String getMCUptime() {
        long jvmUptime = ManagementFactory.getRuntimeMXBean().getUptime();
        return "Server uptime: " + (int) (jvmUptime / 86400000L) + " days"
                + " " + (int) (jvmUptime / 3600000L % 24L) + " hours"
                + " " + (int) (jvmUptime / 60000L % 60L) + " minutes"
                + " " + (int) (jvmUptime / 1000L % 60L) + " seconds.";
    }

    public String getServerMotd() {
        return "MOTD: " + getServer().getMotd();
    }

    public String getMCPlayers(PurpleBot ircBot, String channelName) {
        PlayerList pl = getMCPlayerList(ircBot, channelName);
        String msg = listFormat
                .replace("%COUNT%", Integer.toString(pl.count))
                .replace("%MAX%", Integer.toString(pl.max))
                .replace("%PLAYERS%", pl.list);
        return colorConverter.gameColorsToIrc(msg);
    }

    public PlayerList getMCPlayerList(PurpleBot ircBot, String channelName) {
        PlayerList pl = new PlayerList();
        boolean hideVanished = Boolean.TRUE.equals(ircBot.hideListWhenVanished.get(channelName));
        Map<String, String> playerList = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Player player : new ArrayList<>(getServer().getOnlinePlayers())) {
            if (hideVanished && vanishHook.isVanished(player)) {
                continue;
            }
            playerList.put(player.getName(), tokenizer.playerTokenizer(player, listPlayer));
        }

        String pList;
        if (!listSortByName) {
            ArrayList<String> tmp = new ArrayList<>(playerList.values());
            Collections.sort(tmp, Collator.getInstance());
            pList = Joiner.on(listSeparator).join(tmp);
        } else {
            pList = Joiner.on(listSeparator).join(playerList.values());
        }

        pl.count = playerList.size();
        pl.max = getServer().getMaxPlayers();
        pl.list = pList;
        return pl;
    }

    public void setupVault() {
        if (isPluginEnabled(PL_VAULT)) {
            vaultHelpers = new VaultHook(this);
            logInfo("Hooked into Vault v" + getServer().getPluginManager().getPlugin(PL_VAULT).getPluginMeta().getVersion());
        } else {
            logInfo("Not hooked into Vault!");
        }
    }

    private static String colorize(String s) {
        return s == null ? "" : ChatColor.translateAlternateColorCodes('&', s);
    }

    private boolean hasVaultChat() {
        return vaultHelpers != null && vaultHelpers.chat != null;
    }

    private boolean hasVaultPerms() {
        return vaultHelpers != null && vaultHelpers.permission != null;
    }

    private OfflinePlayer offlinePlayer(String player) {
        UUID uuid = getPlayerUuid(player);
        return uuid == null ? null : getServer().getOfflinePlayer(uuid);
    }

    public UUID getPlayerUuid(String player) {
        return player == null ? null : uuidCache.get(player.toLowerCase());
    }

    public String getPlayerGroup(Player player) {
        try {
            if (hasVaultPerms()) {
                return colorize(vaultHelpers.permission.getPrimaryGroup(player));
            }
        } catch (Exception ex) {
            logDebug("getPlayerGroup (" + player.getName() + "): " + ex.getMessage());
        }
        return "";
    }

    public String getPlayerGroup(String worldName, String player) {
        try {
            OfflinePlayer op = offlinePlayer(player);
            if (hasVaultPerms() && op != null) {
                return colorize(vaultHelpers.permission.getPrimaryGroup(worldName, op));
            }
        } catch (Exception ex) {
            logDebug("getPlayerGroup (" + player + "): " + ex.getMessage());
        }
        return "";
    }

    public String getPlayerPrefix(Player player) {
        try {
            if (hasVaultChat()) {
                return colorize(vaultHelpers.chat.getPlayerPrefix(player));
            }
        } catch (Exception ex) {
            logDebug("getPlayerPrefix (" + player.getName() + "): " + ex.getMessage());
        }
        return "";
    }

    public String getPlayerPrefix(String worldName, String player) {
        try {
            OfflinePlayer op = offlinePlayer(player);
            if (hasVaultChat() && op != null) {
                return colorize(vaultHelpers.chat.getPlayerPrefix(worldName, op));
            }
        } catch (Exception ex) {
            logDebug("getPlayerPrefix (" + player + "): " + ex.getMessage());
        }
        return "";
    }

    public String getPlayerSuffix(Player player) {
        try {
            if (hasVaultChat()) {
                return colorize(vaultHelpers.chat.getPlayerSuffix(player));
            }
        } catch (Exception ex) {
            logDebug("getPlayerSuffix (" + player.getName() + "): " + ex.getMessage());
        }
        return "";
    }

    public String getPlayerSuffix(String worldName, String player) {
        try {
            OfflinePlayer op = offlinePlayer(player);
            if (hasVaultChat() && op != null) {
                return colorize(vaultHelpers.chat.getPlayerSuffix(worldName, op));
            }
        } catch (Exception ex) {
            logDebug("getPlayerSuffix (" + player + "): " + ex.getMessage());
        }
        return "";
    }

    public String getGroupPrefix(Player player) {
        try {
            if (hasVaultChat() && hasVaultPerms()) {
                String group = vaultHelpers.permission.getPrimaryGroup(player);
                return colorize(vaultHelpers.chat.getGroupPrefix(player.getWorld(), group == null ? "" : group));
            }
        } catch (Exception ex) {
            logDebug("getGroupPrefix (" + player.getName() + "): " + ex.getMessage());
        }
        return "";
    }

    public String getGroupPrefix(String worldName, String player) {
        try {
            OfflinePlayer op = offlinePlayer(player);
            if (hasVaultChat() && hasVaultPerms() && op != null) {
                String group = vaultHelpers.permission.getPrimaryGroup(worldName, op);
                return colorize(vaultHelpers.chat.getGroupPrefix(worldName, group == null ? "" : group));
            }
        } catch (Exception ex) {
            logDebug("getGroupPrefix (" + player + "): " + ex.getMessage());
        }
        return "";
    }

    public String getGroupSuffix(Player player) {
        try {
            if (hasVaultChat() && hasVaultPerms()) {
                String group = vaultHelpers.permission.getPrimaryGroup(player);
                return colorize(vaultHelpers.chat.getGroupSuffix(player.getWorld(), group == null ? "" : group));
            }
        } catch (Exception ex) {
            logDebug("getGroupSuffix (" + player.getName() + "): " + ex.getMessage());
        }
        return "";
    }

    public String getGroupSuffix(String worldName, String player) {
        try {
            OfflinePlayer op = offlinePlayer(player);
            if (hasVaultChat() && hasVaultPerms() && op != null) {
                String group = vaultHelpers.permission.getPrimaryGroup(worldName, op);
                return colorize(vaultHelpers.chat.getGroupSuffix(worldName, group == null ? "" : group));
            }
        } catch (Exception ex) {
            logDebug("getGroupSuffix (" + player + "): " + ex.getMessage());
        }
        return "";
    }

    public String getDisplayName(String pName) {
        Player player = this.getServer().getPlayerExact(pName);
        if (player != null) {
            String displayName = player.getDisplayName();
            displayNameCache.put(pName.toLowerCase(), displayName);
            return displayName;
        }
        String cached = displayNameCache.get(pName.toLowerCase());
        return cached != null ? cached : pName;
    }

    public void updateDisplayNameCache(Player player) {
        displayNameCache.put(player.getName().toLowerCase(), player.getDisplayName());
    }

    public void updateDisplayNameCache(String player, String displayName) {
        displayNameCache.put(player.toLowerCase(), displayName);
    }

    public void updateUuidCache(Player player) {
        uuidCache.put(player.getName().toLowerCase(), player.getUniqueId());
    }

    public void updateUuidCache(String player, UUID uuid) {
        uuidCache.put(player.toLowerCase(), uuid);
    }

    private void writeCache(File file, Map<String, ?> cache) {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            for (Map.Entry<String, ?> e : cache.entrySet()) {
                writer.write(e.getKey() + "\t" + e.getValue() + "\n");
            }
        } catch (IOException ex) {
            logError(ex.getMessage());
        }
    }

    public void saveDisplayNameCache() {
        writeCache(cacheFile, displayNameCache);
    }

    public void saveUuidCache() {
        writeCache(uuidCacheFile, uuidCache);
    }

    public void loadDisplayNameCache() {
        if (!cacheFile.exists()) {
            return;
        }
        try (BufferedReader in = new BufferedReader(new FileReader(cacheFile))) {
            String line;
            while ((line = in.readLine()) != null) {
                String[] parts = line.split("\t", 2);
                if (parts.length == 2) {
                    updateDisplayNameCache(parts[0], parts[1]);
                }
            }
        } catch (IOException ex) {
            logError(ex.getMessage());
        }
    }

    public void loadUuidCache() {
        if (!uuidCacheFile.exists()) {
            return;
        }
        try (BufferedReader in = new BufferedReader(new FileReader(uuidCacheFile))) {
            String line;
            while ((line = in.readLine()) != null) {
                String[] parts = line.split("\t", 2);
                if (parts.length == 2) {
                    try {
                        updateUuidCache(parts[0], UUID.fromString(parts[1]));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
        } catch (IOException ex) {
            logError(ex.getMessage());
        }
    }

    /**
     * Reverse DNS lookup for %HOST%. The lookup runs asynchronously and is
     * cached; the IP is returned until the lookup is done.
     */
    public String getPlayerHost(final String playerIP) {
        if (playerIP == null || playerIP.isEmpty()) {
            return "unknown";
        }
        String cached = hostCache.get(playerIP);
        if (cached != null) {
            return cached;
        }
        hostCache.put(playerIP, playerIP);
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            try {
                hostCache.put(playerIP, InetAddress.getByName(playerIP).getHostName());
            } catch (UnknownHostException ex) {
                logDebug(ex.getMessage());
            }
        });
        return playerIP;
    }

    public void clearHostCache(final Player player) {
        try {
            hostCache.remove(player.getAddress().getAddress().getHostAddress());
        } catch (Exception ignored) {
        }
    }

    private String hookFormat(String name, boolean enabled) {
        String message;
        if (enabled) {
            String version = getServer().getPluginManager().getPlugin(name).getPluginMeta().getVersion();
            logInfo("Hook enabled: " + name);
            message = ChatColor.WHITE + "[" + ChatColor.GREEN + "Y" + ChatColor.WHITE + "]";
            message = message + " [" + ChatColor.GOLD + name + ChatColor.WHITE + "] ["
                    + ChatColor.GOLD + "v" + version + ChatColor.WHITE + "]";
        } else {
            logInfo("Hook NOT enabled: " + name);
            message = ChatColor.WHITE + "[" + ChatColor.RED + "N" + ChatColor.WHITE + "]";
            message = message + " [" + ChatColor.GRAY + name + ChatColor.WHITE + "]";
        }
        return message;
    }

    private void detectHooks() {
        logInfo("Detecting plugin hooks...");
        if (isPluginEnabled(PL_HEROCHAT)) {
            hookList.add(hookFormat(PL_HEROCHAT, true));
            herochatHook = new HerochatHook(this);
            getServer().getPluginManager().registerEvents(new HeroChatListener(this), this);
            YamlConfiguration heroConfig = new YamlConfiguration();
            File heroConfigFile = new File(getServer().getPluginManager()
                    .getPlugin(PL_HEROCHAT).getDataFolder(), "config.yml");
            try {
                heroConfig.load(heroConfigFile);
            } catch (IOException | InvalidConfigurationException ex) {
                logError(ex.getMessage());
            }
            heroChatEmoteFormat = heroConfig.getString("format.emote", "");
            heroPrivateChatFormat = heroConfig.getString("format.private-message", "");
        } else {
            hookList.add(hookFormat(PL_HEROCHAT, false));
            logError("Herochat not found! Game chat will not be relayed to IRC.");
        }
        hookList.add(hookFormat(PL_VAULT, vaultHelpers != null));
        if (isPluginEnabled(PL_PLACEHOLDERAPI)) {
            hookList.add(hookFormat(PL_PLACEHOLDERAPI, true));
            placeholderApiHook = new PlaceholderApiHook(this);
        } else {
            hookList.add(hookFormat(PL_PLACEHOLDERAPI, false));
        }
        Collections.sort(hookList);
    }

    public void getPurpleHooks(CommandSender sender, boolean colors) {
        String header = ChatColor.LIGHT_PURPLE + "-----[" + ChatColor.WHITE
                + " PurpleIRC " + ChatColor.LIGHT_PURPLE
                + "-" + ChatColor.WHITE + " Plugin Hooks " + ChatColor.LIGHT_PURPLE + "]-----";
        String footer = ChatColor.LIGHT_PURPLE + "-------------------------------------";
        sender.sendMessage(colors ? header : ChatColor.stripColor(header));
        for (String s : hookList) {
            sender.sendMessage(colors ? s : ChatColor.stripColor(s));
        }
        sender.sendMessage(colors ? footer : ChatColor.stripColor(footer));
    }

    /**
     * Deliver an IRC message to the game. Runs on the main thread (scheduled
     * once per message, no polling).
     */
    public void broadcastToGame(final String message, final String channel, final String permission) {
        runSync(() -> deliver(new IRCMessageEvent(message, channel, permission)));
    }

    public void broadcastToPlayer(final String message, final String channel, final String permission, final Player player) {
        runSync(() -> deliver(new IRCMessageEvent(message, channel, permission, player)));
    }

    /**
     * Run a task on the main thread (directly if already on it).
     */
    public void runSync(Runnable task) {
        if (getServer().isPrimaryThread()) {
            task.run();
        } else if (isEnabled()) {
            getServer().getScheduler().runTask(this, task);
        }
    }

    private void deliver(IRCMessageEvent event) {
        getServer().getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        String permission = event.getPermission();
        Player player = event.getPlayer();
        if (player != null) {
            if (player.isOnline() && player.hasPermission(permission)) {
                player.sendMessage(toComponent(event.getMessage()));
            }
            return;
        }
        sendMessageToPlayers(event.getMessage(), permission);
        if (broadcastChatToConsole) {
            sendMessageToConsole(event.getMessage());
        }
    }

    public int getOnlinePlayerCount() {
        return getServer().getOnlinePlayers().size();
    }

}
