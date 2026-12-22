/*
 * Copyright (c) 2012-2025 - @FabioZumbi12
 * Last Modified: 16/07/2025 18:07
 *
 * This class is provided 'as-is', without any express or implied warranty. In no event will the authors be held liable for any
 *  damages arising from the use of this class.
 *
 * Permission is granted to anyone to use this class for any purpose, including commercial plugins, and to alter it and
 * redistribute it freely, subject to the following restrictions:
 * 1 - The origin of this class must not be misrepresented; you must not claim that you wrote the original software. If you
 * use this class in other plugins, an acknowledgment in the plugin documentation would be appreciated but is not required.
 * 2 - Altered source versions must be plainly marked as such, and must not be misrepresented as being the original class.
 * 3 - This notice may not be removed or altered from any source distribution.
 *
 * Esta classe é fornecida "como está", sem qualquer garantia expressa ou implícita. Em nenhum caso os autores serão
 * responsabilizados por quaisquer danos decorrentes do uso desta classe.
 *
 * É concedida permissão a qualquer pessoa para usar esta classe para qualquer finalidade, incluindo plugins pagos, e para
 * alterá-lo e redistribuí-lo livremente, sujeito às seguintes restrições:
 * 1 - A origem desta classe não deve ser deturpada; você não deve afirmar que escreveu a classe original. Se você usar esta
 *  classe em um plugin, uma confirmação de autoria na documentação do plugin será apreciada, mas não é necessária.
 * 2 - Versões de origem alteradas devem ser claramente marcadas como tal e não devem ser deturpadas como sendo a
 * classe original.
 * 3 - Este aviso não pode ser removido ou alterado de qualquer distribuição de origem.
 */

package br.net.fabiozumbi12.UltimateChat.Bukkit.util;

import org.bukkit.ChatColor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class UChatColor {

    public static final String HEX_PATTERN = "&?#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{3})";

    // Pre-compiled: this runs on every colored message, never compile per call.
    // Keep in sync with the nested UChatColor inside UltimateFancy.
    private static final Pattern HEX = Pattern.compile(HEX_PATTERN);
    private static final Pattern BUNGEE_HEX = Pattern.compile("(?i)\u00A7x(\u00A7[0-9A-F]){6}");
    private static final Pattern SECTION_HEX = Pattern.compile("(?i)\u00A7#[0-9A-F]{6}");

    public static String stripColor(String text) {
        // Remove hex sequences first: ChatColor.stripColor alone can leave
        // the section-x marker or the digits of a section-#RRGGBB behind.
        text = BUNGEE_HEX.matcher(text).replaceAll("");
        text = SECTION_HEX.matcher(text).replaceAll("");
        text = ChatColor.stripColor(text);
        text = HEX.matcher(text).replaceAll("");
        return text;
    }

    public static String translateAlternateColorCodes(String text) {
        Matcher matcher = HEX.matcher(text);
        StringBuilder buffer = new StringBuilder();
        while (matcher.find()) {
            String find = matcher.group(1);
            if (find.length() == 3) {
                find = "" + find.charAt(0) + find.charAt(0)
                        + find.charAt(1) + find.charAt(1)
                        + find.charAt(2) + find.charAt(2);
            }
            // BungeeCord hex (§x§R§R§G§G§B§B) is the form Bukkit/Paper and
            // the console understand. The old "§#RRGGBB" output was only
            // parsed by UltimateFancy and showed up broken everywhere else
            // (spy messages, console, plain sendMessage calls).
            StringBuilder hex = new StringBuilder("§x");
            for (char digit : find.toCharArray()) {
                hex.append('§').append(digit);
            }
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(hex.toString()));
        }
        matcher.appendTail(buffer);
        return ChatColor.translateAlternateColorCodes('&', buffer.toString());
    }
}
