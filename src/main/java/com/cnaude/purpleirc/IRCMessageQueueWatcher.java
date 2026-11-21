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

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.pircbotx.Channel;
import org.pircbotx.User;

/**
 * Outgoing IRC message queue. A single daemon thread blocks on the queue, so
 * it costs nothing while idle (no polling). PircBotX applies the configured
 * message-delay itself.
 *
 * @author Chris Naude
 */
public class IRCMessageQueueWatcher {

    private static final Pattern CLEAN = Pattern.compile("^[\\r\\n]|[\\r\\n]$");
    private static final Pattern SPLIT = Pattern.compile("\\r?\\n");

    private final PurpleIRC plugin;
    private final PurpleBot ircBot;
    private final BlockingQueue<IRCMessage> queue = new LinkedBlockingQueue<>(1000);
    private final Thread worker;
    private volatile boolean running = true;

    /**
     *
     * @param plugin the PurpleIRC plugin
     * @param ircBot
     */
    public IRCMessageQueueWatcher(final PurpleBot ircBot, final PurpleIRC plugin) {
        this.plugin = plugin;
        this.ircBot = ircBot;
        this.worker = new Thread(this::run, "PurpleIRC-Sender-" + ircBot.getFileName());
        this.worker.setDaemon(true);
        this.worker.start();
    }

    private void run() {
        while (running) {
            try {
                IRCMessage ircMessage = queue.take();
                send(ircMessage);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception ex) {
                plugin.logDebug("IRC send failed: " + ex.getMessage());
            }
        }
    }

    private void send(IRCMessage ircMessage) {
        if (!ircBot.isConnected() || ircBot.bot == null) {
            return;
        }
        for (String s : cleanupAndSplitMessage(ircMessage.message)) {
            if (s.isEmpty()) {
                continue;
            }
            switch (ircMessage.type) {
                case MESSAGE:
                    ircBot.bot.sendIRC().message(ircMessage.target, s);
                    break;
                case CTCP:
                    ircBot.bot.sendIRC().ctcpResponse(ircMessage.target, s);
                    break;
                case NOTICE:
                    ircBot.bot.sendIRC().notice(ircMessage.target, s);
                    break;
            }
        }
    }

    private String pingFix(String message) {
        try {
            String lower = message.toLowerCase();
            for (Channel channel : ircBot.bot.getUserBot().getChannels()) {
                for (User user : channel.getUsers()) {
                    String nick = user.getNick();
                    if (nick.equalsIgnoreCase(ircBot.botNick) || !lower.contains(nick.toLowerCase())) {
                        continue;
                    }
                    message = message.replaceAll("(?i)" + Pattern.quote(nick),
                            Matcher.quoteReplacement(plugin.tokenizer.addZeroWidthSpace(nick)));
                    lower = message.toLowerCase();
                }
            }
        } catch (Exception ex) {
            plugin.logDebug(ex.getMessage());
        }
        return message;
    }

    private String[] cleanupAndSplitMessage(String message) {
        if (ircBot.pingFixFull) {
            message = pingFix(message);
        }
        return SPLIT.split(CLEAN.matcher(message).replaceAll(""));
    }

    public void cancel() {
        running = false;
        worker.interrupt();
        queue.clear();
    }

    public String clearQueue() {
        int size = queue.size();
        queue.clear();
        return "Elements removed from message queue: " + size;
    }

    /**
     *
     * @param ircMessage
     */
    public void add(IRCMessage ircMessage) {
        if (!queue.offer(ircMessage)) {
            plugin.logDebug("IRC message queue full, dropping message to " + ircMessage.target);
        }
    }

}
