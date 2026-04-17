package io.github.liveslock.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Map;
import io.github.liveslock.config.ConfigService;
import io.github.liveslock.service.DeathLimitService;
import io.github.liveslock.service.LanguageService;
import io.github.liveslock.util.Text;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public final class SpectatorChatListener implements Listener {

    private final ConfigService configService;
    private final LanguageService languageService;
    private final DeathLimitService deathLimitService;

    public SpectatorChatListener(ConfigService configService, LanguageService languageService, DeathLimitService deathLimitService) {
        this.configService = configService;
        this.languageService = languageService;
        this.deathLimitService = deathLimitService;
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (!deathLimitService.isPluginEnabled() || !deathLimitService.isLocked(player.getUniqueId()) || deathLimitService.isGodMode(player)) {
            return;
        }

        String plainMessage = PlainTextComponentSerializer.plainText().serialize(event.message());
        event.renderer((source, sourceDisplayName, message, viewer) -> {
            OfflinePlayer viewerContext = viewer instanceof Player targetViewer ? targetViewer : player;
            return Text.parse(
                languageService.translate(viewerContext, "messages.spectator-chat-format",
                    "<gray>[</gray><gradient:#c4b5fd:#93c5fd>Spirit</gradient><gray>]</gray> <white>{player}</white><gray>:</gray> <gray><italic>{message}</italic></gray>"),
                viewerContext,
                Map.of("player", source.getName(), "message", plainMessage)
            );
        });
    }
}
