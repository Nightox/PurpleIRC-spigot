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
package com.cnaude.purpleirc.Hooks;

import com.cnaude.purpleirc.PurpleIRC;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;

/**
 *
 * @author Chris Naude
 */
public class PlaceholderApiHook {

    private final PurpleIRC plugin;

    /**
     *
     * @param plugin the PurpleIRC plugin
     */
    public PlaceholderApiHook(PurpleIRC plugin) {
        this.plugin = plugin;
    }

    private static final Pattern TOKEN = Pattern.compile("%\\w+%");

    public String setPlaceholders(Player player, String message) {
        if (player == null || message == null || message.indexOf('%') < 0) {
            return message;
        }
        String m = PlaceholderAPI.setPlaceholders(player, message);
        // put my tokens back to upper case
        Matcher matcher = TOKEN.matcher(m);
        StringBuilder sb = new StringBuilder(m.length());
        while (matcher.find()) {
            matcher.appendReplacement(sb, Matcher.quoteReplacement(matcher.group().toUpperCase()));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
