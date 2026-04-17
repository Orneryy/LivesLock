package io.github.liveslock.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import io.github.liveslock.data.PlayerDataStore;
import io.github.liveslock.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

public final class MemorialService {

    private final LanguageService languageService;
    private final PlayerDataStore playerDataStore;
    private final DeathLimitService deathLimitService;

    public MemorialService(LanguageService languageService, PlayerDataStore playerDataStore, DeathLimitService deathLimitService) {
        this.languageService = languageService;
        this.playerDataStore = playerDataStore;
        this.deathLimitService = deathLimitService;
    }

    public void giveTo(Player player) {
        giveTo(player, null);
    }

    public void giveTo(Player player, UUID focusId) {
        player.getInventory().addItem(createBook(player, focusId)).values()
            .forEach(overflow -> player.getWorld().dropItemNaturally(player.getLocation(), overflow));
    }

    public ItemStack createBook(Player viewer, UUID focusId) {
        boolean ptBr = isPtBr(viewer);
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        meta.title(Text.parse(ptBr
            ? "<gradient:#c4b5fd:#93c5fd>Livro dos Ecos</gradient>"
            : "<gradient:#c4b5fd:#93c5fd>Book Of Echoes</gradient>"));
        meta.author(Component.text("LivesLock", NamedTextColor.DARK_PURPLE));
        meta.displayName(Text.parse(ptBr
            ? "<gradient:#c4b5fd:#93c5fd>Livro dos Ecos</gradient>"
            : "<gradient:#c4b5fd:#93c5fd>Book Of Echoes</gradient>"));
        meta.lore(Text.parseLines(List.of(
            ptBr ? "<dark_gray>Registro memorial dos caídos e revividos.</dark_gray>"
                : "<dark_gray>A memorial ledger of fallen and restored lives.</dark_gray>",
            ptBr ? "<dark_gray>Marca eliminações, revives e status atual.</dark_gray>"
                : "<dark_gray>Tracks eliminations, revivals, and current status.</dark_gray>"
        )));
        meta.addPages(
            summaryPage(ptBr),
            leadersPage(viewer, ptBr ? "Mais Eliminados" : "Most Eliminated", rankedByEliminations(), ptBr),
            leadersPage(viewer, ptBr ? "Mais Revividos" : "Most Revived", rankedByRevivals(), ptBr)
        );
        if (focusId != null) {
            meta.addPages(focusPage(viewer, focusId, ptBr));
        }
        book.setItemMeta(meta);
        return book;
    }

    public List<UUID> rankedByEliminations() {
        List<UUID> ranked = new ArrayList<>(playerDataStore.trackedPlayers());
        ranked.sort(Comparator
            .comparingInt((UUID uuid) -> playerDataStore.getEliminations(uuid)).reversed()
            .thenComparing(this::playerName, String.CASE_INSENSITIVE_ORDER));
        return ranked;
    }

    public List<UUID> rankedByRevivals() {
        List<UUID> ranked = new ArrayList<>(playerDataStore.trackedPlayers());
        ranked.sort(Comparator
            .comparingInt((UUID uuid) -> playerDataStore.getRevivals(uuid)).reversed()
            .thenComparing(this::playerName, String.CASE_INSENSITIVE_ORDER));
        return ranked;
    }

    private Component summaryPage(boolean ptBr) {
        return page(List.of(
            heading(ptBr ? "Livro dos Ecos" : "Book Of Echoes"),
            line(ptBr ? "<dark_gray>Um registro vivo de cada vida perdida e restaurada.</dark_gray>"
                : "<dark_gray>A living record of every life lost and restored.</dark_gray>"),
            Component.empty(),
            tocEntry(ptBr ? "Mais Eliminados" : "Most Eliminated", 2,
                ptBr ? "Jogadores que mais caíram" : "Players who have fallen the most"),
            tocEntry(ptBr ? "Mais Revividos" : "Most Revived", 3,
                ptBr ? "Jogadores mais trazidos de volta" : "Players most often returned"),
            line(ptBr ? "<dark_gray>Use <dark_purple>/lifelock memorial [player]</dark_purple></dark_gray>"
                : "<dark_gray>Use <dark_purple>/lifelock memorial [player]</dark_purple></dark_gray>"),
            line(ptBr ? "<dark_gray>para criar uma página focada em um jogador.</dark_gray>"
                : "<dark_gray>to create a focused page for one player.</dark_gray>")
        ));
    }

    private Component leadersPage(Player viewer, String title, List<UUID> ranked, boolean ptBr) {
        List<Component> lines = new ArrayList<>();
        lines.add(heading(title));
        if (ranked.isEmpty()) {
            lines.add(line(ptBr ? "<dark_gray>Ainda não há registros memoriais.</dark_gray>"
                : "<dark_gray>No memorial records yet.</dark_gray>"));
            return page(lines);
        }

        int limit = Math.min(6, ranked.size());
        for (int index = 0; index < limit; index++) {
            UUID uuid = ranked.get(index);
            lines.add(line("<dark_gray>" + (index + 1) + ". <white>" + playerName(uuid) + "</white></dark_gray>"));
            lines.add(line("<dark_gray>"
                + (ptBr ? "Elims" : "Elims") + ": <dark_red>" + playerDataStore.getEliminations(uuid)
                + "</dark_red> | "
                + (ptBr ? "Revives" : "Revives") + ": <dark_aqua>" + playerDataStore.getRevivals(uuid)
                + "</dark_aqua> | "
                + (ptBr ? "Status" : "Status") + ": <dark_purple>"
                + deathLimitService.localizedStatus(viewer, uuid) + "</dark_purple></dark_gray>"));
            lines.add(Component.empty());
        }
        return page(lines);
    }

    private Component focusPage(Player viewer, UUID focusId, boolean ptBr) {
        return page(List.of(
            heading(playerName(focusId)),
            line("<dark_gray>" + (ptBr ? "Status" : "Status") + ": <dark_purple>" + deathLimitService.localizedStatus(viewer, focusId) + "</dark_purple></dark_gray>"),
            line("<dark_gray>" + (ptBr ? "Mortes" : "Deaths") + ": <gold>" + deathLimitService.getDeaths(focusId) + "</gold></dark_gray>"),
            line("<dark_gray>" + (ptBr ? "Vidas restantes" : "Lives left") + ": <dark_aqua>" + deathLimitService.getRemainingLives(focusId) + "</dark_aqua></dark_gray>"),
            line("<dark_gray>" + (ptBr ? "Eliminações" : "Eliminations") + ": <dark_red>" + playerDataStore.getEliminations(focusId) + "</dark_red></dark_gray>"),
            line("<dark_gray>" + (ptBr ? "Revives" : "Revivals") + ": <dark_aqua>" + playerDataStore.getRevivals(focusId) + "</dark_aqua></dark_gray>")
        ));
    }

    private String playerName(UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            playerDataStore.remember(online);
            return online.getName();
        }
        return playerDataStore.getKnownName(uuid);
    }

    private Component heading(String title) {
        return Text.parse("<gradient:#7c3aed:#2563eb>" + title + "</gradient>");
    }

    private Component line(String text) {
        return Text.parse(text);
    }

    private Component page(List<Component> lines) {
        return Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), lines);
    }

    private Component tocEntry(String label, int page, String description) {
        return Component.text("• ", NamedTextColor.DARK_GRAY)
            .append(Component.text(label, NamedTextColor.DARK_AQUA)
                .clickEvent(ClickEvent.changePage(page))
                .hoverEvent(Component.text(description, NamedTextColor.GRAY)));
    }

    private boolean isPtBr(Player viewer) {
        return "pt_br".equals(languageService.resolveLanguage(viewer));
    }
}
