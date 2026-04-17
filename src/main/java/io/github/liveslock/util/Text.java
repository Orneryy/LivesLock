package io.github.liveslock.util;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import me.clip.placeholderapi.PlaceholderAPI;
import io.github.liveslock.config.Settings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class Text {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private Text() {
    }

    public static Component parse(String text) {
        return parse(text, null, Map.of());
    }

    public static Component parse(String text, Map<String, String> placeholders) {
        return parse(text, null, placeholders);
    }

    public static Component parse(String text, OfflinePlayer viewer) {
        return parse(text, viewer, Map.of());
    }

    public static Component parse(String text, OfflinePlayer viewer, Map<String, String> placeholders) {
        return MINI_MESSAGE.deserialize(resolve(text, viewer, placeholders));
    }

    public static List<Component> parseLines(List<String> lines) {
        return parseLines(lines, null, Map.of());
    }

    public static List<Component> parseLines(List<String> lines, Map<String, String> placeholders) {
        return parseLines(lines, null, placeholders);
    }

    public static List<Component> parseLines(List<String> lines, OfflinePlayer viewer) {
        return parseLines(lines, viewer, Map.of());
    }

    public static List<Component> parseLines(List<String> lines, OfflinePlayer viewer, Map<String, String> placeholders) {
        return lines.stream().map(line -> parse(line, viewer, placeholders)).collect(Collectors.toList());
    }

    public static void send(CommandSender sender, Settings.Messages messages, String rawMessage) {
        sender.sendMessage(parse(messages.prefix(), context(sender)).append(parse(rawMessage, context(sender))));
    }

    public static void send(CommandSender sender, Settings.Messages messages, String rawMessage, Map<String, String> placeholders) {
        OfflinePlayer viewer = context(sender);
        sender.sendMessage(parse(messages.prefix(), viewer, placeholders).append(parse(rawMessage, viewer, placeholders)));
    }

    public static void sendPlain(CommandSender sender, String rawMessage) {
        sender.sendMessage(parse(rawMessage, context(sender)));
    }

    public static void sendPlain(CommandSender sender, String rawMessage, Map<String, String> placeholders) {
        sender.sendMessage(parse(rawMessage, context(sender), placeholders));
    }

    private static String resolve(String text, OfflinePlayer viewer, Map<String, String> placeholders) {
        String parsed = text == null ? "" : text;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            parsed = parsed.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        if (viewer != null && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            try {
                parsed = PlaceholderAPI.setPlaceholders(viewer, parsed);
            } catch (NoClassDefFoundError ignored) {
                return parsed;
            }
        }

        return parsed;
    }

    private static OfflinePlayer context(CommandSender sender) {
        return sender instanceof Player player ? player : null;
    }
}
