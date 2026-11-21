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
package com.cnaude.purpleirc.Utilities;

import com.cnaude.purpleirc.PlayerList;
import com.cnaude.purpleirc.PurpleBot;
import com.cnaude.purpleirc.PurpleIRC;
import com.cnaude.purpleirc.TemplateName;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.pircbotx.User;

/**
 * Message template token expanding methods.
 *
 * Expensive lookups (Vault, PlaceholderAPI, reverse DNS, player list) are
 * only performed when the template actually contains the matching token.
 *
 * @author Chris Naude
 */
public class ChatTokenizer {

    private static final String ZWS = "​";

    PurpleIRC plugin;

    /**
     * Class initializer
     *
     * @param plugin the PurpleIRC plugin
     */
    public ChatTokenizer(PurpleIRC plugin) {
        this.plugin = plugin;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    /**
     * IRC to game chat tokenizer without a message
     *
     * @param ircBot
     * @param user
     * @param channel
     * @param template
     * @return
     */
    public String chatIRCTokenizer(PurpleBot ircBot, User user, org.pircbotx.Channel channel, String template) {
        return plugin.colorConverter.ircColorsToGame(
                ircUserTokenizer(template, user, ircBot)
                        .replace("%NICKPREFIX%", ircBot.getNickPrefix(user, channel))
                        .replace("%CHANNELPREFIX%", ircBot.getChannelPrefix(channel))
                        .replace("%CHANNEL%", channel.getName())
        );
    }

    /**
     *
     * @param template
     * @param user
     * @param ircBot
     * @return
     */
    public String ircUserTokenizer(String template, User user, PurpleBot ircBot) {
        String customPrefix = ircBot.defaultCustomPrefix;
        if (template.contains("%CUSTOMPREFIX%") && !ircBot.userPrefixes.isEmpty()) {
            for (String key : ircBot.userPrefixes.keySet()) {
                if (key.equalsIgnoreCase(user.getNick()) || ircBot.checkUserMask(user, key)) {
                    customPrefix = ircBot.userPrefixes.get(key);
                    break;
                }
            }
        }
        return template.replace("%HOST%", nz(user.getHostmask()))
                .replace("%CUSTOMPREFIX%", customPrefix)
                .replace("%NAME%", user.getNick())
                .replace("%SERVER%", nz(user.getServer()))
                .replace("%AWAY%", nz(user.getAwayMessage()));
    }

    /**
     *
     * @param user
     * @param oldNick
     * @param newNick
     * @param channelName
     * @param ircBot
     * @return
     */
    public String ircNickChangeTokenizer(User user, String oldNick, String newNick, String channelName, PurpleBot ircBot) {
        String template = plugin.getMessageTemplate(ircBot.botNick, channelName, TemplateName.IRC_NICK_CHANGE);
        String message = template.replace("%NEWNICK%", newNick)
                .replace("%OLDNICK%", oldNick)
                .replace("%CHANNEL%", channelName);
        return plugin.colorConverter.ircColorsToGame(ircUserTokenizer(message, user, ircBot));
    }

    /**
     *
     * @param template
     * @param recipient
     * @param kicker
     * @param ircBot
     * @return
     */
    public String ircUserTokenizer(String template, User recipient, User kicker, PurpleBot ircBot) {
        return ircUserTokenizer(template, recipient, ircBot)
                .replace("%KICKERHOST%", nz(kicker.getHostmask()))
                .replace("%KICKER%", kicker.getNick())
                .replace("%KICKERSERVER%", nz(kicker.getServer()))
                .replace("%KICKERAWAY%", nz(kicker.getAwayMessage()));
    }

    private String ircNickPlayerTokenizer(String ircNick, String template) {
        Player player = this.getPlayer(ircNick);
        if (player != null) {
            return playerTokenizer(player, template);
        }
        return playerTokenizer(ircNick, template);
    }

    /**
     * IRC to Hero chat tokenizer without a message
     *
     * @param ircBot
     * @param user
     * @param channel
     * @param template
     * @param heroChannel
     * @return
     */
    public String ircChatToHeroChatTokenizer(PurpleBot ircBot, User user, org.pircbotx.Channel channel, String template, String heroChannel) {
        String tmpl = ircNickPlayerTokenizer(user.getNick(), template);
        return plugin.colorConverter.ircColorsToGame(ircUserTokenizer(tmpl, user, ircBot)
                .replace("%HEROCHANNEL%", heroChannel)
                .replace("%HERONICK%", plugin.herochatHook.getHeroNick(heroChannel))
                .replace("%HEROCOLOR%", plugin.herochatHook.getHeroColor(heroChannel))
                .replace("%NICKPREFIX%", ircBot.getNickPrefix(user, channel))
                .replace("%CHANNELPREFIX%", ircBot.getChannelPrefix(channel))
                .replace("%CHANNEL%", channel.getName()));
    }

    /**
     * Normal IRC to game chat tokenizer
     *
     * @param ircBot
     * @param user
     * @param channel
     * @param template
     * @param message
     * @return
     */
    public String ircChatToGameTokenizer(PurpleBot ircBot, User user, org.pircbotx.Channel channel, String template, String message) {
        String tmpl = ircNickPlayerTokenizer(user.getNick(), template);
        return plugin.colorConverter.ircColorsToGame(ircUserTokenizer(tmpl, user, ircBot)
                .replace("%NICKPREFIX%", nz(ircBot.getNickPrefix(user, channel)))
                .replace("%CHANNELPREFIX%", nz(ircBot.getChannelPrefix(channel)))
                .replace("%MESSAGE%", message)
                .replace("%CHANNEL%", channel.getName()));
    }

    /**
     * IRC to Hero chat channel tokenizer
     *
     * @param ircBot
     * @param user
     * @param channel
     * @param template
     * @param message
     * @param hChannel
     * @return
     */
    public String ircChatToHeroChatTokenizer(PurpleBot ircBot, User user, org.pircbotx.Channel channel, String template, String message, String hChannel) {
        String heroNick = "";
        String heroColor = "";
        if (!plugin.herochatHook.isValidChannel(hChannel)) {
            plugin.logError("Herochat channel is invalid: " + hChannel);
        } else {
            heroNick = plugin.herochatHook.getHeroNick(hChannel);
            heroColor = plugin.herochatHook.getHeroColor(hChannel);
        }
        String tmpl = ircNickPlayerTokenizer(user.getNick(), template);
        return plugin.colorConverter.ircColorsToGame(ircUserTokenizer(tmpl, user, ircBot)
                .replace("%HEROCHANNEL%", hChannel)
                .replace("%HERONICK%", heroNick)
                .replace("%HEROCOLOR%", heroColor)
                .replace("%NICKPREFIX%", ircBot.getNickPrefix(user, channel))
                .replace("%CHANNELPREFIX%", ircBot.getChannelPrefix(channel))
                .replace("%MESSAGE%", message)
                .replace("%CHANNEL%", channel.getName()));
    }

    /**
     * IRC kick message
     *
     * @param ircBot
     * @param recipient
     * @param kicker
     * @param reason
     * @param channel
     * @param template
     * @return
     */
    public String ircKickTokenizer(PurpleBot ircBot, User recipient, User kicker, String reason, org.pircbotx.Channel channel, String template) {
        return plugin.colorConverter.ircColorsToGame(ircUserTokenizer(template, recipient, kicker, ircBot)
                .replace("%NICKPREFIX%", ircBot.getNickPrefix(kicker, channel))
                .replace("%CHANNELPREFIX%", ircBot.getChannelPrefix(channel))
                .replace("%REASON%", reason)
                .replace("%CHANNEL%", channel.getName()));
    }

    /**
     * IRC to hero kick message
     *
     * @param ircBot
     * @param recipient
     * @param kicker
     * @param reason
     * @param channel
     * @param template
     * @param hChannel
     * @return
     */
    public String ircKickToHeroChatTokenizer(PurpleBot ircBot, User recipient, User kicker, String reason, org.pircbotx.Channel channel, String template, String hChannel) {
        return plugin.colorConverter.ircColorsToGame(ircUserTokenizer(template, recipient, kicker, ircBot)
                .replace("%HEROCHANNEL%", hChannel)
                .replace("%HERONICK%", plugin.herochatHook.getHeroNick(hChannel))
                .replace("%HEROCOLOR%", plugin.herochatHook.getHeroColor(hChannel))
                .replace("%NICKPREFIX%", ircBot.getNickPrefix(kicker, channel))
                .replace("%CHANNELPREFIX%", ircBot.getChannelPrefix(channel))
                .replace("%REASON%", reason)
                .replace("%CHANNEL%", channel.getName()));
    }

    /**
     * IRC mode change messages
     *
     * @param ircBot
     * @param user
     * @param mode
     * @param channel
     * @param template
     * @return
     */
    public String ircModeTokenizer(PurpleBot ircBot, User user, String mode, org.pircbotx.Channel channel, String template) {
        return plugin.colorConverter.ircColorsToGame(ircUserTokenizer(template, user, ircBot)
                .replace("%MODE%", mode)
                .replace("%NICKPREFIX%", ircBot.getNickPrefix(user, channel))
                .replace("%CHANNELPREFIX%", ircBot.getChannelPrefix(channel))
                .replace("%CHANNEL%", channel.getName()));
    }

    /**
     * IRC notice messages
     *
     * @param ircBot
     * @param user
     * @param message
     * @param notice
     * @param channel
     * @param template
     * @return
     */
    public String ircNoticeTokenizer(PurpleBot ircBot, User user, String message, String notice, org.pircbotx.Channel channel, String template) {
        return plugin.colorConverter.ircColorsToGame(ircUserTokenizer(template, user, ircBot)
                .replace("%NICKPREFIX%", ircBot.getNickPrefix(user, channel))
                .replace("%CHANNELPREFIX%", ircBot.getChannelPrefix(channel))
                .replace("%MESSAGE%", message)
                .replace("%NOTICE%", notice)
                .replace("%CHANNEL%", channel.getName()));
    }

    /**
     * Game chat to IRC
     *
     * @param pName
     * @param template
     * @param message
     * @return
     */
    public String gameChatToIRCTokenizer(String pName, String template, String message) {
        return plugin.colorConverter.gameColorsToIrc(template
                .replace("%NAME%", pName)
                .replace("%MESSAGE%", plugin.colorConverter.gameColorsToIrc(message))
                .replace("%RAWMESSAGE%", ChatColor.stripColor(message))
        );
    }

    /**
     * Game chat to game (private messages)
     *
     * @param sender
     * @param target
     * @param template
     * @param message
     * @return
     */
    public String gameChatTokenizer(CommandSender sender, String target, String template, String message) {
        if (sender instanceof Player) {
            return playerTokenizer((Player) sender, template)
                    .replace("%TARGET%", target)
                    .replace("%MESSAGE%", message);
        } else {
            return template.replace("%NAME%", sender.getName())
                    .replace("%TARGET%", target)
                    .replace("%MESSAGE%", message);
        }
    }

    /**
     * Game chat to IRC
     *
     * @param player
     * @param template
     * @param message
     * @return
     */
    public String gameChatToIRCTokenizer(Player player, String template, String message) {
        if (message == null) {
            message = "";
        }
        return plugin.colorConverter.gameColorsToIrc(
                playerTokenizer(player, template)
                        .replace("%MESSAGE%", message)
                        .replace("%RAWMESSAGE%", ChatColor.stripColor(message))
        );
    }

    /**
     * Game join/quit to IRC
     *
     * @param ircBot
     * @param channelName
     * @param player
     * @param template
     * @param message
     * @return
     */
    public String gameChatToIRCTokenizer(PurpleBot ircBot, String channelName, Player player, String template, String message) {
        if (message == null) {
            message = "";
        }
        String result = playerTokenizer(player, template)
                .replace("%MESSAGE%", message)
                .replace("%RAWMESSAGE%", ChatColor.stripColor(message));
        if (result.contains("%COUNT%") || result.contains("%MAX%") || result.contains("%PLAYERS%")) {
            PlayerList pl = plugin.getMCPlayerList(ircBot, channelName);
            result = result.replace("%COUNT%", Integer.toString(pl.count))
                    .replace("%MAX%", Integer.toString(pl.max))
                    .replace("%PLAYERS%", pl.list);
        }
        return plugin.colorConverter.gameColorsToIrc(result);
    }

    /**
     * Herochat to IRC
     *
     * @param player
     * @param message
     * @param hColor
     * @param hChannel
     * @param hNick
     * @param template
     * @return
     */
    public String chatHeroTokenizer(Player player, String message, String hColor, String hChannel, String hNick, String template) {
        return gameChatToIRCTokenizer(player, template, message)
                .replace("%HEROCHANNEL%", hChannel)
                .replace("%HERONICK%", hNick)
                .replace("%HEROCOLOR%", plugin.colorConverter.gameColorsToIrc(hColor))
                .replace("%CHANNEL%", hChannel);
    }

    /**
     * Game chat to IRC
     *
     * @param template
     * @param message
     * @return
     */
    public String gameChatToIRCTokenizer(String template, String message) {
        return plugin.colorConverter.gameColorsToIrc(template
                .replace("%MESSAGE%", message)
                .replace("%RAWMESSAGE%", ChatColor.stripColor(message))
        );
    }

    /**
     * Expand player tokens for an online player.
     *
     * @param player
     * @param message
     * @return
     */
    public String playerTokenizer(Player player, String message) {
        if (message.indexOf('%') < 0) {
            return message;
        }
        String pName = player.getName();
        if (plugin.pingFixTemplate) {
            pName = addZeroWidthSpace(pName);
        }
        if (message.contains("%DISPLAYNAME%")) {
            String displayName = nz(player.getDisplayName());
            if (plugin.pingFixTemplate) {
                displayName = displayName.replace(player.getName(), pName);
            }
            message = message.replace("%DISPLAYNAME%", displayName);
        }
        if (message.contains("%PLAYERIP%") || message.contains("%HOST%")) {
            String playerIP = "";
            try {
                playerIP = player.getAddress().getAddress().getHostAddress();
            } catch (Exception ex) {
                plugin.logDebug(ex.getMessage());
            }
            message = message.replace("%PLAYERIP%", playerIP)
                    .replace("%HOST%", plugin.getPlayerHost(playerIP));
        }
        if (message.contains("%PLAYERPREFIX%")) {
            message = message.replace("%PLAYERPREFIX%", plugin.getPlayerPrefix(player));
        }
        if (message.contains("%PLAYERSUFFIX%")) {
            message = message.replace("%PLAYERSUFFIX%", plugin.getPlayerSuffix(player));
        }
        if (message.contains("%GROUPPREFIX%")) {
            message = message.replace("%GROUPPREFIX%", plugin.getGroupPrefix(player));
        }
        if (message.contains("%GROUPSUFFIX%")) {
            message = message.replace("%GROUPSUFFIX%", plugin.getGroupSuffix(player));
        }
        if (message.contains("%GROUP%")) {
            message = message.replace("%GROUP%", plugin.getPlayerGroup(player));
        }
        String worldName = player.getWorld().getName();
        if (plugin.placeholderApiHook != null) {
            message = plugin.placeholderApiHook.setPlaceholders(player, message);
        }
        return message
                .replace("%NICKNAME%", "")
                .replace("%UUID%", player.getUniqueId().toString())
                .replace("%JOBS%", "")
                .replace("%JOBSSHORT%", "")
                .replace("%NAME%", pName)
                .replace("%WORLDALIAS%", worldName)
                .replace("%WORLDCOLOR%", worldName)
                .replace("%WORLD%", worldName);
    }

    /**
     * Expand player tokens for an IRC nick that is not an online player.
     */
    private String playerTokenizer(String playerName, String message) {
        if (message.indexOf('%') < 0) {
            return message;
        }
        String worldName = plugin.defaultPlayerWorld;

        if (message.contains("%PLAYERSUFFIX%")) {
            String s = plugin.getPlayerSuffix(worldName, playerName);
            message = message.replace("%PLAYERSUFFIX%", s.isEmpty() ? plugin.defaultPlayerSuffix : s);
        }
        if (message.contains("%PLAYERPREFIX%")) {
            String s = plugin.getPlayerPrefix(worldName, playerName);
            message = message.replace("%PLAYERPREFIX%", s.isEmpty() ? plugin.defaultPlayerPrefix : s);
        }
        if (message.contains("%GROUPSUFFIX%")) {
            String s = plugin.getGroupSuffix(worldName, playerName);
            message = message.replace("%GROUPSUFFIX%", s.isEmpty() ? plugin.defaultGroupSuffix : s);
        }
        if (message.contains("%GROUPPREFIX%")) {
            String s = plugin.getGroupPrefix(worldName, playerName);
            message = message.replace("%GROUPPREFIX%", s.isEmpty() ? plugin.defaultGroupPrefix : s);
        }
        if (message.contains("%GROUP%")) {
            String s = plugin.getPlayerGroup(worldName, playerName);
            message = message.replace("%GROUP%", s.isEmpty() ? plugin.defaultPlayerGroup : s);
        }
        if (message.contains("%DISPLAYNAME%")) {
            message = message.replace("%DISPLAYNAME%", plugin.getDisplayName(playerName));
        }
        if (plugin.placeholderApiHook != null && message.indexOf('%') >= 0) {
            message = plugin.placeholderApiHook.setPlaceholders(getPlayer(playerName), message);
        }
        return message
                .replace("%NICKNAME%", "")
                .replace("%UUID%", "")
                .replace("%JOBS%", "")
                .replace("%JOBSSHORT%", "")
                .replace("%NAME%", playerName)
                .replace("%WORLDALIAS%", worldName)
                .replace("%WORLDCOLOR%", worldName)
                .replace("%WORLD%", worldName);
    }

    private Player getPlayer(String name) {
        if (plugin.exactNickMatch) {
            return plugin.getServer().getPlayerExact(name);
        }
        return plugin.getServer().getPlayer(name);
    }

    /**
     *
     * @param nick
     * @param target
     * @param message
     * @param template
     * @return
     */
    public String targetChatResponseTokenizer(String nick, String target, String message, String template) {
        return plugin.colorConverter.gameColorsToIrc(template
                .replace("%NICK%", nick)
                .replace("%TARGET%", target)
                .replace("%MESSAGE%", message)
                .replace("%RAWMESSAGE%", ChatColor.stripColor(message))
        );
    }

    /**
     *
     * @param sender
     * @param target
     * @param message
     * @param template
     * @return
     */
    public String msgChatResponseTokenizer(CommandSender sender, String target, String message, String template) {
        if (sender instanceof Player) {
            return plugin.colorConverter.ircColorsToGame(
                    playerTokenizer((Player) sender, template)
                            .replace("%TARGET%", target)
                            .replace("%MESSAGE%", message)
            );
        }
        return plugin.colorConverter.ircColorsToGame(template
                .replace("%NAME%", sender.getName())
                .replace("%TARGET%", target)
                .replace("%MESSAGE%", message)
        );
    }

    /**
     *
     * @param nick
     * @param target
     * @param message
     * @param template
     * @return
     */
    public String msgChatResponseTokenizer(String nick, String target, String message, String template) {
        return plugin.colorConverter.ircColorsToGame(template
                .replace("%NICK%", nick)
                .replace("%TARGET%", target)
                .replace("%MESSAGE%", message)
        );
    }

    /**
     *
     * @param sender
     * @param targetPlayer
     * @param message
     * @param template
     * @return
     */
    public String msgChatResponseTokenizer(CommandSender sender, Player targetPlayer, String message, String template) {
        return template.replace("%NAME%", sender.getName())
                .replace("%TARGET%", targetPlayer.getName())
                .replace("%MESSAGE%", message);
    }

    public String addZeroWidthSpace(String s) {
        if (s.contains(ZWS) || s.length() <= 1) {
            return s;
        }
        return s.charAt(0) + ZWS + s.substring(1);
    }
}
