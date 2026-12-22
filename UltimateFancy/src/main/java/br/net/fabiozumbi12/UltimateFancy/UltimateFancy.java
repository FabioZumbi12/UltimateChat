/*
 * Copyright (c) 2012-2025 - @FabioZumbi12
 * Last Modified: 02/12/2025 15:59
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

package br.net.fabiozumbi12.UltimateFancy;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.api.BinaryTagHolder;
import net.kyori.adventure.platform.bukkit.BukkitAudiences;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.net.URI;
import java.net.URL;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * UltimateFancy
 *
 * - Internals use Component only (no unsafe casting)
 * - Hover/click built with Adventure events
 * - SNBT for hover items via reflection (keeps compatibility)
 *
 * NOTE:
 *   - No init/shutdown call is required: just create an instance with your plugin.
 *   - One instance per message, single thread: the builder is NOT thread-safe
 *     and must not be shared between threads or reused for another message.
 *   - text() interprets section-sign (\u00A7) codes and hex (&amp;#RRGGBB, #RGB,
 *     \u00A7x\u00A7R\u00A7R\u00A7G\u00A7G\u00A7B\u00A7B); coloredText() also translates '&amp;' codes first.
 *     hoverShowText() always translates '&amp;' codes.
 *
 * Author: FabioZumbi12 (refactor)
 */

public class UltimateFancy implements Listener {

    private BukkitAudiences audiences;

    private final List<Component> constructor;
    private List<Component> workingGroup;
    private List<ExtraElement> pendentElements;
    private final JavaPlugin plugin;

    public UltimateFancy(JavaPlugin plugin) {
        this.plugin = plugin;
        this.constructor = new ArrayList<>();
        this.workingGroup = new ArrayList<>();
        this.pendentElements = new ArrayList<>();

        this.audiences = BukkitAudiences.create(plugin);

        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent e) {
        if (e.getPlugin() == plugin) {
            if (audiences != null) {
                audiences.close();
                audiences = null;
            }
        }
    }

    public UltimateFancy(JavaPlugin plugin, String text) {
        this(plugin);
        text(text);
    }

    public UltimateFancy coloredTextAndNext(String text) {
        text = UChatColor.translateAlternateColorCodes(text);
        return textAndNext(text);
    }

    public UltimateFancy textAndNext(String text) {
        this.text(text);
        return next();
    }

    public UltimateFancy coloredText(String text) {
        text = UChatColor.translateAlternateColorCodes(text);
        return this.text(text);
    }

    public UltimateFancy text(String text) {
        List<Component> parts = parseColorsToComponents(text);
        workingGroup.addAll(parts);
        return this;
    }

    public UltimateFancy textAtStart(String text) {
        List<Component> parts = parseColorsToComponents(text);
        List<Component> newList = new ArrayList<>(parts);
        newList.addAll(this.constructor);
        this.constructor.clear();
        this.constructor.addAll(newList);
        return this;
    }

    public UltimateFancy appendObject(Component comp) {
        workingGroup.add(comp);
        return this;
    }

    public UltimateFancy appendString(String json) {
        try {
            Component c = GsonComponentSerializer.gson().deserialize(json);
            workingGroup.add(c);
        } catch (Throwable ignored) {}
        return this;
    }

    public List<Component> getWorkingElements() {
        // Copy, like getStoredElements(): callers must not mutate builder state.
        return new ArrayList<>(this.workingGroup);
    }

    public List<Component> getStoredElements() {
        return new ArrayList<>(this.constructor);
    }

    public UltimateFancy removeObject(Component comp) {
        this.workingGroup.remove(comp);
        this.constructor.remove(comp);
        return this;
    }

    public UltimateFancy appendAtFirst(Component comp) {
        List<Component> newList = new ArrayList<>();
        newList.add(comp);
        newList.addAll(getStoredElements());
        constructor.clear();
        constructor.addAll(newList);
        return this;
    }

    public UltimateFancy appendAtEnd(Component comp) {
        List<Component> newList = new ArrayList<>(getWorkingElements());
        newList.add(comp);
        this.workingGroup = newList;
        return this;
    }

    public List<UltimateFancy> getFancyElements() {
        next();
        List<UltimateFancy> list = new ArrayList<>();
        for (Component c : this.constructor) {
            UltimateFancy f = new UltimateFancy(plugin);
            f.appendAtEnd(c);
            list.add(f);
        }
        return list;
    }

    public UltimateFancy appendFancy(UltimateFancy fancy) {
        this.appendAtEnd(fancy.toComponent());
        return this;
    }

    private List<Component> parseColorsToComponents(String text) {
        List<Component> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;

        // Legacy formatting is stateful: a color or decoration applies to all
        // following text until another color or a reset replaces it. Keep that
        // state while scanning, so e.g. "§#FF0000§l[Admin]" stays red and bold
        // instead of losing the color at the §l boundary. The state is local to
        // this call: separate text()/next() segments do not inherit from each
        // other.
        TextColor color = null;
        Set<TextDecoration> decorations = EnumSet.noneOf(TextDecoration.class);
        StringBuilder raw = new StringBuilder();

        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);

            // BungeeCord hex: §x§R§R§G§G§B§B
            if (c == '§' && i + 14 <= text.length() && (text.charAt(i + 1) == 'x' || text.charAt(i + 1) == 'X')
                    && isBungeeHex(text, i)) {
                addStyledComponent(out, raw, color, decorations);
                StringBuilder hex = new StringBuilder();
                for (int k = 0; k < 6; k++) hex.append(text.charAt(i + 3 + 2 * k));
                color = TextColor.color(Integer.parseInt(hex.toString(), 16));
                decorations.clear();
                i += 14;
                continue;
            }

            // Hex: §#RRGGBB (older UChatColor output), &#RRGGBB or bare #RRGGBB,
            // each also in the short #RGB form.
            int hexStart = -1;
            if ((c == '§' || c == '&') && i + 1 < text.length() && text.charAt(i + 1) == '#') {
                hexStart = i + 2;
            } else if (c == '#') {
                hexStart = i + 1;
            }
            if (hexStart >= 0) {
                int hexLength = hexLengthAt(text, hexStart);
                if (hexLength > 0) {
                    addStyledComponent(out, raw, color, decorations);
                    String hex = text.substring(hexStart, hexStart + hexLength);
                    if (hexLength == 3) {
                        hex = "" + hex.charAt(0) + hex.charAt(0)
                                + hex.charAt(1) + hex.charAt(1)
                                + hex.charAt(2) + hex.charAt(2);
                    }
                    color = TextColor.color(Integer.parseInt(hex, 16));
                    decorations.clear();
                    i = hexStart + hexLength;
                    continue;
                }
            }

            // Legacy code: §<color>, §<decoration> or §r (reset)
            if (c == '§' && i + 1 < text.length()) {
                ChatColor cc = ChatColor.getByChar(Character.toLowerCase(text.charAt(i + 1)));
                if (cc != null) {
                    addStyledComponent(out, raw, color, decorations);
                    if (cc == ChatColor.RESET) {
                        color = null;
                        decorations.clear();
                    } else if (cc.isColor()) {
                        // Vanilla: a color code also clears active decorations.
                        color = mapNamedColor(cc);
                        decorations.clear();
                    } else {
                        TextDecoration dec = mapDecoration(cc);
                        if (dec != null) decorations.add(dec);
                    }
                    i += 2;
                    continue;
                }
            }

            raw.append(c);
            i++;
        }
        addStyledComponent(out, raw, color, decorations);
        return out;
    }

    private void addStyledComponent(List<Component> out, StringBuilder raw, TextColor color, Set<TextDecoration> decorations) {
        if (raw.length() == 0) return;
        Component comp = Component.text(raw.toString());
        if (color != null) comp = comp.color(color);
        for (TextDecoration dec : decorations) comp = comp.decorate(dec);
        out.add(comp);
        raw.setLength(0);
    }

    private boolean isBungeeHex(String text, int start) {
        for (int k = 0; k < 6; k++) {
            if (text.charAt(start + 2 + 2 * k) != '§'
                    || Character.digit(text.charAt(start + 3 + 2 * k), 16) == -1) {
                return false;
            }
        }
        return true;
    }

    // Length of the hex value starting at start: 6 (RRGGBB), 3 (RGB) or 0.
    private int hexLengthAt(String text, int start) {
        int available = 0;
        while (start + available < text.length() && available < 6
                && Character.digit(text.charAt(start + available), 16) != -1) {
            available++;
        }
        if (available >= 6) return 6;
        if (available >= 3) return 3;
        return 0;
    }

    private NamedTextColor mapNamedColor(ChatColor cc) {
        if (cc == null) return null;
        try {
            switch (cc) {
                case BLACK: return NamedTextColor.BLACK;
                case DARK_BLUE: return NamedTextColor.DARK_BLUE;
                case DARK_GREEN: return NamedTextColor.DARK_GREEN;
                case DARK_AQUA: return NamedTextColor.DARK_AQUA;
                case DARK_RED: return NamedTextColor.DARK_RED;
                case DARK_PURPLE: return NamedTextColor.DARK_PURPLE;
                case GOLD: return NamedTextColor.GOLD;
                case GRAY: return NamedTextColor.GRAY;
                case DARK_GRAY: return NamedTextColor.DARK_GRAY;
                case BLUE: return NamedTextColor.BLUE;
                case GREEN: return NamedTextColor.GREEN;
                case AQUA: return NamedTextColor.AQUA;
                case RED: return NamedTextColor.RED;
                case LIGHT_PURPLE: return NamedTextColor.LIGHT_PURPLE;
                case YELLOW: return NamedTextColor.YELLOW;
                case WHITE: return NamedTextColor.WHITE;
                default: return null;
            }
        } catch (Throwable ignored) {
            return null;
        }
    }

    private TextDecoration mapDecoration(ChatColor cc) {
        if (cc == null) return null;
        switch (cc) {
            case BOLD: return TextDecoration.BOLD;
            case ITALIC: return TextDecoration.ITALIC;
            case STRIKETHROUGH: return TextDecoration.STRIKETHROUGH;
            case UNDERLINE: return TextDecoration.UNDERLINED;
            case MAGIC: return TextDecoration.OBFUSCATED;
            default: return null;
        }
    }

    public UltimateFancy next() {
        if (!workingGroup.isEmpty()) {
            for (Component base : workingGroup) {
                Component withExtras = base;
                for (ExtraElement ex : pendentElements) {
                    if (ex.type == ExtraElement.Type.CLICK || ex.type == ExtraElement.Type.CLICK_SUGGEST || ex.type == ExtraElement.Type.CLICK_URL) {
                        withExtras = applyClick(withExtras, ex.type, ex.clickPayload);
                    } else if (ex.type == ExtraElement.Type.HOVER_TEXT) {
                        withExtras = applyHoverText(withExtras, ex.hoverComponent);
                    } else if (ex.type == ExtraElement.Type.HOVER_ITEM) {
                        withExtras = applyHoverItem(withExtras, ex.hoverEvent);
                    }
                }
                constructor.add(withExtras);
            }
        }
        workingGroup = new ArrayList<>();
        pendentElements = new ArrayList<>();
        return this;
    }

    private Component applyClick(Component base, ExtraElement.Type kind, String payload) {
        try {
            return switch (kind) {
                case CLICK -> base.clickEvent(ClickEvent.runCommand(payload));
                case CLICK_SUGGEST -> base.clickEvent(ClickEvent.suggestCommand(payload));
                case CLICK_URL -> base.clickEvent(ClickEvent.openUrl(URI.create(payload).toURL()));
                default -> base;
            };
        } catch (Throwable ignored) {
        }
        return base;
    }

    private Component applyHoverItem(Component base, HoverEvent hover) {
        try {
            return base.hoverEvent(hover);
        } catch (Throwable ignored) {
            // fallback to text
            try {
                return base.hoverEvent(HoverEvent.showText(Component.text(hover.toString())));
            } catch (Throwable ex) {
                return base;
            }
        }
    }

    private Component applyHoverText(Component base, Component hover) {
        try {
            return base.hoverEvent(HoverEvent.showText(hover));
        } catch (Throwable ignored) {
            // fallback to text
            try {
                return base.hoverEvent(HoverEvent.showText(Component.text(hover.toString())));
            } catch (Throwable ex) {
                return base;
            }
        }
    }

    public UltimateFancy clickRunCmd(String cmd) {
        pendentElements.add(ExtraElement.click(cmd));
        return this;
    }

    public UltimateFancy clickSuggestCmd(String cmd) {
        pendentElements.add(ExtraElement.clickSuggest(cmd));
        return this;
    }

    public UltimateFancy clickOpenURL(URL url) {
        pendentElements.add(ExtraElement.clickUrl(url.toString()));
        return this;
    }

    public UltimateFancy hoverShowText(String text) {
        String t = UChatColor.translateAlternateColorCodes(text);
        Component hover = mergeComponents(parseColorsToComponents(t));
        pendentElements.add(ExtraElement.hoverText(hover));
        return this;
    }

    public UltimateFancy hoverShowItem(ItemStack item) {
        String snbt = toManualSNBT(item);
        Key key = Key.key("minecraft:" + item.getType().name().toLowerCase());

        pendentElements.add(
                ExtraElement.hoverItem(
                        HoverEvent.showItem(
                                key,
                                item.getAmount(),
                                BinaryTagHolder.binaryTagHolder(snbt)
                        )
                )
        );
        return this;
    }

    private Component mergeComponents(List<Component> parts) {
        Component acc = Component.empty();
        for (Component c : parts) acc = acc.append(c);
        return acc;
    }

    public void send(CommandSender to) {
        next();
        Component comp = toComponent();
        if (to instanceof Player) performSend((Player) to, comp);
        else performSendConsole(comp);
    }

    public void send(CommandSender to, boolean json) {
        next();
        Component comp = toComponent();
        if (to instanceof Player) {
            if (json) performSend((Player) to, comp);
            else to.sendMessage(toOldFormat());
        } else {
            performSendConsole(comp);
        }
    }

    public Component toComponent() {
        next();
        return mergeComponents(constructor);
    }

    /**
     * Serialize this message as an Adventure JSON text component, the format
     * expected by the proxy (bungee:uchat) and Redis transports and by
     * {@link #appendString(String)} / {@link #sendJson(JavaPlugin, Player, String)}.
     * Like {@link #send(CommandSender)} and {@link #toOldFormat()}, this finalizes
     * the current working group (pending click/hover elements are applied).
     */
    public String toJson() {
        return GsonComponentSerializer.gson().serialize(toComponent());
    }

    /**
     * Deserialize a JSON text component produced by {@link #toJson()} and send it
     * to a player through Adventure. This replaces the legacy {@code tellraw}
     * command dispatch, whose JSON argument is no longer accepted as-is by
     * Minecraft 1.21.5+ (text components moved to SNBT there). Invalid payloads
     * are logged and dropped instead of being sent as a broken command.
     */
    public static void sendJson(JavaPlugin plugin, Player to, String json) {
        if (plugin == null || to == null || json == null || json.isEmpty()) {
            return;
        }
        try {
            Component comp = GsonComponentSerializer.gson().deserialize(json);
            UltimateFancy fancy = new UltimateFancy(plugin);
            fancy.appendObject(comp);
            fancy.send(to);
        } catch (Throwable t) {
            plugin.getLogger().warning("Failed to deserialize chat component JSON, message dropped: " + t.getMessage());
        }
    }

    /**
     * Plain-text rendering of a JSON text component produced by {@link #toJson()},
     * for console logging. Returns the raw payload when it cannot be parsed, so
     * broken payloads stay visible in the log instead of disappearing.
     */
    public static String jsonToPlainText(String json) {
        if (json == null || json.isEmpty()) {
            return "";
        }
        try {
            Component comp = GsonComponentSerializer.gson().deserialize(json);
            String legacy = LegacyComponentSerializer.legacySection().serialize(comp);
            return ChatColor.stripColor(legacy).replace('\n', ' ').replace('\r', ' ');
        } catch (Throwable t) {
            return json.replace('\n', ' ').replace('\r', ' ');
        }
    }

    private void performSend(Player to, Component comp) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Audience aud = audiences.player(to);
            aud.sendMessage(comp);
        });
    }

    private void performSendConsole(Component comp) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Audience aud = audiences.console();
            aud.sendMessage(comp);
        });
    }

    public String toOldFormat() {
        try {
            Component merged = toComponent();
            return LegacyComponentSerializer.legacySection().serialize(merged);
        } catch (Throwable t) {
            StringBuilder sb = new StringBuilder();
            for (Component c : constructor) {
                try {
                    sb.append(GsonComponentSerializer.gson().serialize(c));
                } catch (Throwable ignored) {
                    sb.append(c.toString());
                }
            }
            return sb.toString();
        }
    }

    static class ExtraElement {
        enum Type { CLICK, CLICK_SUGGEST, CLICK_URL, HOVER_TEXT, HOVER_ITEM }

        final Type type;

        String clickPayload;
        Component hoverComponent;
        HoverEvent<?> hoverEvent;

        private ExtraElement(Type type) {
            this.type = type;
        }


        static ExtraElement click(String payload) {
            ExtraElement e = new ExtraElement(Type.CLICK);
            e.clickPayload = payload;
            return e;
        }

        static ExtraElement clickSuggest(String payload) {
            ExtraElement e = new ExtraElement(Type.CLICK_SUGGEST);
            e.clickPayload = payload;
            return e;
        }

        static ExtraElement clickUrl(String payload) {
            ExtraElement e = new ExtraElement(Type.CLICK_URL);
            e.clickPayload = payload;
            return e;
        }

        static ExtraElement hoverText(Component c) {
            ExtraElement e = new ExtraElement(Type.HOVER_TEXT);
            e.hoverComponent = c;
            return e;
        }

        static ExtraElement hoverItem(HoverEvent<?> event) {
            ExtraElement e = new ExtraElement(Type.HOVER_ITEM);
            e.hoverEvent = event;
            return e;
        }
    }

    static class UChatColor {
        public static final String HEX_PATTERN = "&?#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{3})";

        // Pre-compiled: this runs on every colored message, never compile per call.
        // Keep in sync with Bukkit/util/UChatColor (same behavior, two modules).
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
                matcher.appendReplacement(buffer, "§x§" + find.charAt(0) + "§" +
                        find.charAt(1) + "§" + find.charAt(2) + "§" +
                        find.charAt(3) + "§" + find.charAt(4) + "§" +
                        find.charAt(5));
            }
            matcher.appendTail(buffer);
            return ChatColor.translateAlternateColorCodes('&', buffer.toString());
        }
    }

    public static String toManualSNBT(ItemStack item) {
        StringBuilder sb = new StringBuilder();
        String id = "minecraft:" + item.getType().name().toLowerCase();
        sb.append("{");
        sb.append("id:\"").append(id).append("\",");
        sb.append("Count:").append(item.getAmount()).append("b");

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            List<String> tagParts = new ArrayList<>();

            try {
                Component nameComponent;
                if ((getBukkitVersion() >= 1112 || getBukkitVersion() == 0) && meta.hasLocalizedName()) {
                    nameComponent = LegacyComponentSerializer.legacySection().deserialize(meta.getLocalizedName());
                } else if (meta.hasDisplayName()) {
                    nameComponent = LegacyComponentSerializer.legacySection().deserialize(meta.getDisplayName());
                } else {
                    nameComponent = LegacyComponentSerializer.legacySection().deserialize(capitalize(item.getType().toString()));
                }

                List<String> loreJsonList = new ArrayList<>();

                if (meta.hasLore()) {
                    List<String> loreStrings = meta.getLore();
                    if (loreStrings != null) {
                        for (String s : loreStrings) {
                            Component c = LegacyComponentSerializer.legacySection().deserialize(s);
                            loreJsonList.add(escapeForSNBT(GsonComponentSerializer.gson().serialize(c)));
                        }
                    }
                }

                List<String> displayParts = new ArrayList<>();
                String nameJson = GsonComponentSerializer.gson().serialize(nameComponent);
                displayParts.add("Name:'" + escapeForSNBT(nameJson) + "'");
                if (!loreJsonList.isEmpty()) {
                    displayParts.add("Lore:[" + String.join(",", wrapWithQuotes(loreJsonList)) + "]");
                }
                tagParts.add("display:{" + String.join(",", displayParts) + "}");
            } catch (Throwable t) {
                t.printStackTrace();
            }

            try {
                if (meta.hasEnchants()) {
                    List<String> enchParts = new ArrayList<>();
                    for (Map.Entry<Enchantment, Integer> e : meta.getEnchants().entrySet()) {
                        String enchId;
                        try {
                            enchId = e.getKey().getKey().toString();
                        } catch (Throwable ex) {
                            enchId = "minecraft:" + e.getKey().getName().toLowerCase();
                        }
                        enchParts.add("{id:\"" + enchId + "\",lvl:" + e.getValue() + "}");
                    }
                    tagParts.add("Enchantments:[" + String.join(",", enchParts) + "]");
                }
            } catch (Throwable ignored) {}

            try {
                if (meta instanceof Damageable) {
                    int damage = ((Damageable) meta).getDamage();
                    tagParts.add("Damage:" + damage);
                }
            } catch (Throwable ignored) {}

            if (!tagParts.isEmpty()) {
                sb.append(",tag:{").append(String.join(",", tagParts)).append("}");
            }
        }

        sb.append("}");
        return sb.toString();
    }

    public static int getBukkitVersion() {
        String name = Bukkit.getServer().getClass().getPackage().getName();
        String v = name.substring(name.lastIndexOf('.') + 1) + ".";
        String[] version = v.replace('_', '.').split("\\.");

        if (Objects.equals(version[0], "craftbukkit")) return 0;

        int lesserVersion = 0;
        try {
            lesserVersion = Integer.parseInt(version[2]);
        } catch (NumberFormatException ignored) {
        }
        return Integer.parseInt((version[0] + version[1]).substring(1) + lesserVersion);
    }

    public static String capitalize(String text) {
        StringBuilder cap = new StringBuilder();
        text = text.replace("_", " ");
        for (String t : text.split(" ")) {
            if (t.length() > 2) {
                cap.append(t.substring(0, 1).toUpperCase()).append(t.substring(1).toLowerCase()).append(" ");
            } else {
                cap.append(t).append(" ");
            }
        }
        return cap.substring(0, cap.length() - 1);
    }

    private static String escapeForSNBT(String json) {
        return json.replace("\\", "\\\\").replace("'", "\\'");
    }

    private static List<String> wrapWithQuotes(List<String> raw) {
        List<String> out = new ArrayList<>();
        for (String s : raw) {
            out.add("'" + s + "'");
        }
        return out;
    }
}
