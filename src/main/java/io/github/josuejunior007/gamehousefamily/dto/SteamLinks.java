package io.github.josuejunior007.gamehousefamily.dto;

import io.github.josuejunior007.gamehousefamily.model.Game;

import java.util.Optional;

/** Monta e normaliza links públicos da Steam a partir do appId (sem chamar a API). */
public final class SteamLinks {

    /** CDN histórico: é o único que responde /steam/apps/{id}/header.jpg (e só para jogos antigos). */
    private static final String CDN_ANTIGO = "https://cdn.cloudflare.steamstatic.com";

    private static final String PASTA = "/steam/apps/";

    private SteamLinks() {}

    public static String imagem(String steamAppId) {
        return CDN_ANTIGO + PASTA + steamAppId + "/header.jpg";
    }

    static String loja(String steamAppId) {
        return "https://store.steampowered.com/app/" + steamAppId;
    }

    /** Prefere a capa que a Steam informou no cadastro; a URL montada é só fallback de jogos antigos. */
    static String imagemDoJogo(Game game) {
        String salva = game.getImageUrl();
        return (salva == null || salva.isBlank()) ? imagem(game.getSteamAppId()) : salva;
    }

    /**
     * Troca a miniatura 231x87 (o que a busca da Steam devolve) pela capa 460x215 dos cartões,
     * mantendo o mesmo CDN e o mesmo estilo de caminho: só o nome do arquivo muda.
     *
     * <p>Isso não vale quando o caminho tem uma pasta entre o appId e o arquivo. Os jogos novos
     * usam {@code /store_item_assets/steam/apps/{appId}/{hash}/capsule_231x87.jpg}, e o hash é do
     * próprio arquivo: o header.jpg daquele jogo tem OUTRO hash. Nesse caso não dá para montar a
     * URL, e o {@link io.github.josuejunior007.gamehousefamily.service.GameService} pergunta a
     * capa ao appdetails. Vazio aqui = "essa URL manda perguntar para a Steam".
     */
    public static Optional<String> capaHeader(String url) {
        if (url == null || url.isBlank()) {
            return Optional.empty();
        }
        int inicio = url.indexOf(PASTA);
        if (inicio < 0) {
            return Optional.empty();
        }
        int fimDoAppId = url.indexOf('/', inicio + PASTA.length());
        if (fimDoAppId < 0) {
            return Optional.empty();
        }
        String appId = url.substring(inicio + PASTA.length(), fimDoAppId);
        String arquivo = url.substring(fimDoAppId + 1);
        if (appId.isBlank() || arquivo.isBlank() || arquivo.indexOf('/') >= 0) {
            return Optional.empty(); // caminho com pasta de hash (jogo novo) ou fora do padrão
        }
        return Optional.of(url.substring(0, inicio) + PASTA + appId + "/header.jpg");
    }
}
