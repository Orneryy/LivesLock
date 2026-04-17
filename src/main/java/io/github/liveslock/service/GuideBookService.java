package io.github.liveslock.service;

import java.util.List;
import io.github.liveslock.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

public final class GuideBookService {

    private final LanguageService languageService;

    public GuideBookService(LanguageService languageService) {
        this.languageService = languageService;
    }

    public ItemStack createAdminGuideBook(Player viewer) {
        boolean ptBr = isPtBr(viewer);
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        meta.title(Text.parse(ptBr
            ? "<gradient:#c4b5fd:#93c5fd>Manual Admin LivesLock</gradient>"
            : "<gradient:#c4b5fd:#93c5fd>LivesLock Admin Manual</gradient>"));
        meta.author(Component.text("LivesLock", NamedTextColor.DARK_AQUA));
        meta.displayName(Text.parse(ptBr
            ? "<gradient:#c4b5fd:#93c5fd>Manual Admin LivesLock</gradient>"
            : "<gradient:#c4b5fd:#93c5fd>LivesLock Admin Manual</gradient>"));
        meta.lore(Text.parseLines(List.of(
            ptBr ? "<dark_gray>Guia administrativo do plugin.</dark_gray>"
                : "<dark_gray>Administrative handbook for the plugin.</dark_gray>",
            ptBr ? "<dark_gray>Comandos, ritual, altar e manutenção.</dark_gray>"
                : "<dark_gray>Commands, ritual, altar, and maintenance.</dark_gray>"
        )));
        meta.addPages(
            adminSummaryPage(ptBr),
            adminCommandsPage(ptBr),
            adminAltarPage(ptBr),
            adminRitualPage(ptBr),
            adminConfigPage(ptBr),
            adminTestingPage(ptBr)
        );
        book.setItemMeta(meta);
        return book;
    }

    public ItemStack createPlayerGuideBook(Player viewer) {
        boolean ptBr = isPtBr(viewer);
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        meta.title(Text.parse(ptBr
            ? "<gradient:#c4b5fd:#93c5fd>Compêndio das Vidas</gradient>"
            : "<gradient:#c4b5fd:#93c5fd>Lives Compendium</gradient>"));
        meta.author(Component.text("LivesLock", NamedTextColor.DARK_AQUA));
        meta.displayName(Text.parse(ptBr
            ? "<gradient:#c4b5fd:#93c5fd>Compêndio das Vidas</gradient>"
            : "<gradient:#c4b5fd:#93c5fd>Lives Compendium</gradient>"));
        meta.lore(Text.parseLines(List.of(
            ptBr ? "<dark_gray>Anotações sobre vidas, queda e retorno.</dark_gray>"
                : "<dark_gray>Notes on lives, loss, and return.</dark_gray>",
            ptBr ? "<dark_gray>Parte memória, parte superstição.</dark_gray>"
                : "<dark_gray>Part memory, part superstition.</dark_gray>"
        )));
        meta.addPages(
            playerSummaryPage(ptBr),
            playerLivesPage(ptBr),
            playerEliminationPage(ptBr),
            playerReviveHintsPage(ptBr),
            playerRitualPage(ptBr)
        );
        book.setItemMeta(meta);
        return book;
    }

    public ItemStack createGuideBook(Player viewer) {
        return createAdminGuideBook(viewer);
    }

    public void giveTo(Player player) {
        giveAdminGuide(player);
    }

    public void giveAdminGuide(Player player) {
        player.getInventory().addItem(createAdminGuideBook(player)).values()
            .forEach(overflow -> player.getWorld().dropItemNaturally(player.getLocation(), overflow));
    }

    public void givePlayerGuide(Player player) {
        player.getInventory().addItem(createPlayerGuideBook(player)).values()
            .forEach(overflow -> player.getWorld().dropItemNaturally(player.getLocation(), overflow));
    }

    private Component adminSummaryPage(boolean ptBr) {
        return page(List.of(
            heading(ptBr ? "Manual Admin" : "Admin Manual"),
            line(ptBr ? "<dark_gray>Índice rápido. Clique para navegar.</dark_gray>"
                : "<dark_gray>Quick index. Click to jump.</dark_gray>"),
            Component.empty(),
            tocEntry(ptBr ? "Comandos" : "Commands", 2, ptBr ? "Administração e moderação" : "Administration and moderation"),
            tocEntry(ptBr ? "Altar" : "Altar", 3, ptBr ? "Núcleo de Luto e construção automática" : "Mourning Core and automatic placement"),
            tocEntry(ptBr ? "Ritual" : "Ritual", 4, ptBr ? "Revive, cicatriz e restauração" : "Revive, scar, and restoration"),
            tocEntry(ptBr ? "Config" : "Config", 5, ptBr ? "Seções principais e recarga" : "Main sections and reload behavior"),
            tocEntry(ptBr ? "Testes" : "Testing", 6, ptBr ? "Fluxos de teste e debug" : "Test and debug flows")
        ));
    }

    private Component adminCommandsPage(boolean ptBr) {
        return page(List.of(
            heading(ptBr ? "Comandos" : "Commands"),
            line("<dark_gray>/lifelock gui</dark_gray>"),
            line(ptBr ? "<dark_gray>Abre o painel administrativo completo.</dark_gray>" : "<dark_gray>Opens the full admin console.</dark_gray>"),
            line("<dark_gray>/lifelock status [player]</dark_gray>"),
            line("<dark_gray>/lifelock set|add|reset <player> ...</dark_gray>"),
            line("<dark_gray>/lifelock godmode <player></dark_gray>"),
            line("<dark_gray>/lifelock toggle</dark_gray>"),
            line("<dark_gray>/lifelock language [player] <en_us|pt_br></dark_gray>"),
            line("<dark_gray>/lifelock giverevive [player] [amount]</dark_gray>"),
            line("<dark_gray>/lifelock altarcore [player] [amount]</dark_gray>"),
            line("<dark_gray>/lifelock buildaltar [force]</dark_gray>"),
            line("<dark_gray>/lifelock guide <admin|player> [player]</dark_gray>"),
            line("<dark_gray>/lifelock restorealtar [all]</dark_gray>"),
            line("<dark_gray>/lifelock memorial [player]</dark_gray>"),
            backToSummary(ptBr)
        ));
    }

    private Component adminAltarPage(boolean ptBr) {
        return page(List.of(
            heading(ptBr ? "Altar" : "Altar"),
            line(ptBr ? "<dark_gray>Jogadores podem criar o altar com o <white>Núcleo de Luto</white>.</dark_gray>"
                : "<dark_gray>Players can create the altar with the <white>Mourning Core</white>.</dark_gray>"),
            line(ptBr ? "<dark_gray>Ao usar o item no chão, o plugin verifica espaço, mostra uma prévia em partículas e pede confirmação no chat.</dark_gray>"
                : "<dark_gray>Using the item on the ground checks space, shows a particle preview, and asks for chat confirmation.</dark_gray>"),
            line(ptBr ? "<dark_gray>Se o local estiver bloqueado, o motivo aparece na mensagem.</dark_gray>"
                : "<dark_gray>If the area is blocked, the reason is shown in the feedback message.</dark_gray>"),
            Component.empty(),
            line(ptBr ? "<dark_gray>Fluxo de admin:</dark_gray>" : "<dark_gray>Admin flow:</dark_gray>"),
            line("<dark_gray>/lifelock altarcore</dark_gray>"),
            line("<dark_gray>/lifelock buildaltar</dark_gray>"),
            line(ptBr ? "<dark_gray>Use <white>force</white> apenas para debug ou montagem forçada.</dark_gray>"
                : "<dark_gray>Use <white>force</white> only for debug or forced placement.</dark_gray>"),
            backToSummary(ptBr)
        ));
    }

    private Component adminRitualPage(boolean ptBr) {
        return page(List.of(
            heading(ptBr ? "Ritual" : "Ritual"),
            line(ptBr ? "<dark_gray>Rituais válidos consomem uma <white>Revive Star</white> e revivem jogadores eliminados.</dark_gray>"
                : "<dark_gray>Valid rituals consume a <white>Revive Star</white> and revive eliminated players.</dark_gray>"),
            line(ptBr ? "<dark_gray>Rituais de teste não consomem a estrela.</dark_gray>"
                : "<dark_gray>Test rituals do not consume the star.</dark_gray>"),
            line(ptBr ? "<dark_gray>A cicatriz da desolação agora permanece até ser restaurada manualmente.</dark_gray>"
                : "<dark_gray>The desolation scar now persists until manually restored.</dark_gray>"),
            line(ptBr ? "<dark_gray>Use <white>/lifelock restorealtar</white> para limpar a cicatriz mais próxima.</dark_gray>"
                : "<dark_gray>Use <white>/lifelock restorealtar</white> to clean the nearest scar.</dark_gray>"),
            line(ptBr ? "<dark_gray>Use <white>/lifelock restorealtar all</white> para restaurar todas as cicatrizes salvas nesta sessão.</dark_gray>"
                : "<dark_gray>Use <white>/lifelock restorealtar all</white> to restore every saved scar from this session.</dark_gray>"),
            backToSummary(ptBr)
        ));
    }

    private Component adminConfigPage(boolean ptBr) {
        return page(List.of(
            heading(ptBr ? "Config" : "Config"),
            line(ptBr ? "<dark_gray><dark_purple>gameplay</dark_purple> controla vidas, aviso, espectador e permissões.</dark_gray>"
                : "<dark_gray><dark_purple>gameplay</dark_purple> controls lives, warning thresholds, spectator lock, and permissions.</dark_gray>"),
            line(ptBr ? "<dark_gray><dark_purple>revival</dark_purple> controla duração, alcance da desolação, limite de blocos, mundos e testes.</dark_gray>"
                : "<dark_gray><dark_purple>revival</dark_purple> controls duration, desolation reach, block cap, worlds, and testing.</dark_gray>"),
            line(ptBr ? "<dark_gray><dark_purple>effects</dark_purple> e <dark_purple>messages</dark_purple> podem ser alterados em jogo e recarregados sem restart.</dark_gray>"
                : "<dark_gray><dark_purple>effects</dark_purple> and <dark_purple>messages</dark_purple> can be edited in game and reloaded without a restart.</dark_gray>"),
            line(ptBr ? "<dark_gray><dark_purple>language</dark_purple> define o padrão e os idiomas por jogador.</dark_gray>"
                : "<dark_gray><dark_purple>language</dark_purple> controls the default and per-player languages.</dark_gray>"),
            line("<dark_gray>/lifelock reload</dark_gray>"),
            line(ptBr ? "<dark_gray>Recarrega config, idiomas, GUI e estados online.</dark_gray>"
                : "<dark_gray>Reloads config, languages, GUI state, and online player state.</dark_gray>"),
            backToSummary(ptBr)
        ));
    }

    private Component adminTestingPage(boolean ptBr) {
        return page(List.of(
            heading(ptBr ? "Testes" : "Testing"),
            line("<dark_gray>/lifelock preview all</dark_gray>"),
            line("<dark_gray>/lifelock preview ritual</dark_gray>"),
            line("<dark_gray>/lifelock testrevive [player]</dark_gray>"),
            line(ptBr ? "<dark_gray>Admins também veem o botão de teste dentro da UI de revive.</dark_gray>"
                : "<dark_gray>Admins also see the ritual test action inside the revive UI.</dark_gray>"),
            line(ptBr ? "<dark_gray>O preview ritual usa o altar próximo e deixa a cicatriz persistente até restauração manual.</dark_gray>"
                : "<dark_gray>The ritual preview uses the nearby altar and leaves a persistent scar until manual restoration.</dark_gray>"),
            backToSummary(ptBr)
        ));
    }

    private Component playerSummaryPage(boolean ptBr) {
        return page(List.of(
            heading(ptBr ? "Compêndio das Vidas" : "Lives Compendium"),
            line(ptBr ? "<dark_gray>Notas para quem ainda caminha entre os vivos.</dark_gray>"
                : "<dark_gray>Notes for those still walking among the living.</dark_gray>"),
            Component.empty(),
            tocEntry(ptBr ? "Vidas" : "Lives", 2, ptBr ? "Como a contagem funciona" : "How the count works"),
            tocEntry(ptBr ? "Queda" : "Falling Out", 3, ptBr ? "O que acontece quando tudo acaba" : "What happens when the count runs out"),
            tocEntry(ptBr ? "Retorno" : "Return", 4, ptBr ? "Pistas sobre trazer alguém de volta" : "Hints about bringing someone back"),
            tocEntry(ptBr ? "Ritual" : "Ritual", 5, ptBr ? "O que esperar do processo" : "What the process feels like")
        ));
    }

    private Component playerLivesPage(boolean ptBr) {
        return page(List.of(
            heading(ptBr ? "Vidas" : "Lives"),
            line(ptBr ? "<dark_gray>Cada pessoa carrega um número finito de vidas.</dark_gray>"
                : "<dark_gray>Each person carries a finite number of lives.</dark_gray>"),
            line(ptBr ? "<dark_gray>Cada morte consome uma delas.</dark_gray>"
                : "<dark_gray>Each death consumes one of them.</dark_gray>"),
            line(ptBr ? "<dark_gray>Seu nome denuncia o que ainda resta.</dark_gray>"
                : "<dark_gray>Your name reveals what still remains.</dark_gray>"),
            line(ptBr ? "<dark_gray>Verde traz calma. Amarelo é aviso. Vermelho é o fim se aproximando.</dark_gray>"
                : "<dark_gray>Green is calm. Yellow is warning. Red means the end is close.</dark_gray>"),
            backToSummary(ptBr)
        ));
    }

    private Component playerEliminationPage(boolean ptBr) {
        return page(List.of(
            heading(ptBr ? "Queda" : "Falling Out"),
            line(ptBr ? "<dark_gray>Quando a última vida se vai, o corpo não volta como antes.</dark_gray>"
                : "<dark_gray>When the last life is spent, the body does not return as before.</dark_gray>"),
            line(ptBr ? "<dark_gray>Você continua vendo o mundo, mas já não participa dele do mesmo jeito.</dark_gray>"
                : "<dark_gray>You still witness the world, but you no longer belong to it in the same way.</dark_gray>"),
            line(ptBr ? "<dark_gray>Alguns chamam isso de espera. Outros chamam de eco.</dark_gray>"
                : "<dark_gray>Some call it waiting. Others call it becoming an echo.</dark_gray>"),
            backToSummary(ptBr)
        ));
    }

    private Component playerReviveHintsPage(boolean ptBr) {
        return page(List.of(
            heading(ptBr ? "Retorno" : "Return"),
            line(ptBr ? "<dark_gray>Existe um jeito de chamar alguém de volta.</dark_gray>"
                : "<dark_gray>There is a way to call someone back.</dark_gray>"),
            line(ptBr ? "<dark_gray>Ele pede uma estrela tocada pela perda.</dark_gray>"
                : "<dark_gray>It asks for a star touched by loss.</dark_gray>"),
            line(ptBr ? "<dark_gray>Também pede um lugar erguido com riqueza, luto e insistência.</dark_gray>"
                : "<dark_gray>It also asks for a place built from wealth, grief, and insistence.</dark_gray>"),
            line(ptBr ? "<dark_gray>Não espere respostas claras. Observe os sinais e os materiais raros.</dark_gray>"
                : "<dark_gray>Do not expect clear answers. Watch the signs and the rare materials.</dark_gray>"),
            backToSummary(ptBr)
        ));
    }

    private Component playerRitualPage(boolean ptBr) {
        return page(List.of(
            heading(ptBr ? "Ritual" : "Ritual"),
            line(ptBr ? "<dark_gray>Quando o rito começa, o chão ao redor parece perder a própria vida.</dark_gray>"
                : "<dark_gray>When the rite begins, the ground around it seems to lose its life.</dark_gray>"),
            line(ptBr ? "<dark_gray>Ficar perto é testemunhar o preço. Ficar longe é preservar o lugar.</dark_gray>"
                : "<dark_gray>Staying close means witnessing the cost. Staying away means preserving the place.</dark_gray>"),
            line(ptBr ? "<dark_gray>Se der certo, alguém volta marcado pelo que o altar tomou em troca.</dark_gray>"
                : "<dark_gray>If it succeeds, someone returns marked by what the altar took in return.</dark_gray>"),
            backToSummary(ptBr)
        ));
    }

    private boolean isPtBr(Player viewer) {
        return "pt_br".equals(languageService.resolveLanguage(viewer));
    }

    private Component heading(String title) {
        return Text.parse("<gradient:#7c3aed:#2563eb>" + title + "</gradient>");
    }

    private Component line(String text) {
        return Text.parse(text);
    }

    private Component tocEntry(String label, int page, String description) {
        return Component.text("• ", NamedTextColor.DARK_GRAY)
            .append(Component.text(label, NamedTextColor.DARK_AQUA).clickEvent(ClickEvent.changePage(page)))
            .append(Component.text(" - " + description, NamedTextColor.BLACK));
    }

    private Component backToSummary(boolean ptBr) {
        return Component.text(ptBr ? "Voltar ao índice" : "Back to summary", NamedTextColor.DARK_AQUA)
            .clickEvent(ClickEvent.changePage(1));
    }

    private Component page(List<Component> lines) {
        Component page = Component.empty();
        for (int index = 0; index < lines.size(); index++) {
            page = page.append(lines.get(index));
            if (index < lines.size() - 1) {
                page = page.append(Component.newline());
            }
        }
        return page;
    }
}
