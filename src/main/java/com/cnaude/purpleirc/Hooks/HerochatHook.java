/*
 * Copyright (C) 2017 cnaude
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
package com.cnaude.purpleirc.Hooks;

import com.cnaude.purpleirc.PurpleIRC;
import com.dthielke.herochat.Channel;
import com.dthielke.herochat.ChannelManager;
import com.dthielke.herochat.Herochat;

/**
 *
 * @author cnaude
 */
public class HerochatHook {

    private final PurpleIRC plugin;

    /**
     *
     * @param plugin the PurpleIRC plugin
     */
    public HerochatHook(PurpleIRC plugin) {
        this.plugin = plugin;
    }

    /**
     * Send a raw message to a Herochat channel. IRC events arrive on the IRC
     * thread, so the actual send is handed to the main thread.
     *
     * @param heroChannel channel name or nick
     * @param message already formatted message
     */
    public void sendHeroMessage(final String heroChannel, final String message) {
        if (heroChannel == null || message == null || message.isEmpty()) {
            return;
        }
        plugin.runSync(() -> {
            Channel channel = getChannel(heroChannel);
            if (channel != null) {
                channel.sendRawMessage(message);
            } else {
                plugin.logError("Herochat channel is invalid: " + heroChannel);
            }
        });
    }

    public String getHeroNick(String channel) {
        Channel c = getChannel(channel);
        return c == null ? "" : c.getNick();
    }

    public String getHeroColor(String channel) {
        Channel c = getChannel(channel);
        return c == null || c.getColor() == null ? "" : c.getColor().toString();
    }

    public boolean isValidChannel(String channel) {
        ChannelManager cm = getChannelManager();
        return channel != null && cm != null && cm.hasChannel(channel);
    }

    public String getChannelName(String channel) {
        Channel c = getChannel(channel);
        return c == null ? channel : c.getName();
    }

    private Channel getChannel(String channel) {
        ChannelManager cm = getChannelManager();
        if (channel == null || cm == null) {
            return null;
        }
        return cm.getChannel(channel);
    }

    private ChannelManager getChannelManager() {
        return Herochat.getChannelManager();
    }

}
