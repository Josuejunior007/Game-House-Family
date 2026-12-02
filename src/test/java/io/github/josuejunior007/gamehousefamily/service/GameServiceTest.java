package io.github.josuejunior007.gamehousefamily.service;

import io.github.josuejunior007.gamehousefamily.dto.GameSearchItem;
import io.github.josuejunior007.gamehousefamily.dto.SteamGameData;
import io.github.josuejunior007.gamehousefamily.dto.SteamSearchResult;
import io.github.josuejunior007.gamehousefamily.exception.SteamIndisponivelException;
import io.github.josuejunior007.gamehousefamily.model.Game;
import io.github.josuejunior007.gamehousefamily.repository.GameRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Regras da capa do jogo salvo pela busca: a miniatura 231x87 vira header.jpg quando o caminho
 * permite; quando o caminho tem hash (jogo novo), a capa só pode vir do appdetails.
 */
@ExtendWith(MockitoExtension.class)
class GameServiceTest {

    @Mock GameRepository repository;
    @Mock SteamService steamService;

    GameService service;

    @BeforeEach
    void setUp() {
        service = new GameService(repository, steamService);
    }

    @Test
    void caminhoAntigoSoTrocaOMesmoArquivoPorHeader() {
        String miniatura = "https://cdn.cloudflare.steamstatic.com/steam/apps/208650/capsule_231x87.jpg";
        prepararBusca("batman", achado(208650, "Batman: Arkham Knight", miniatura));

        List<GameSearchItem> itens = service.buscar("batman");

        assertThat(itens).hasSize(1);
        assertThat(itens.getFirst().imageUrl())
                .isEqualTo("https://cdn.cloudflare.steamstatic.com/steam/apps/208650/header.jpg");
    }

    @Test
    void caminhoSemHashNoCdnNovoMantemOPrefixoDosAssets() {
        String miniatura =
                "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/770810/capsule_231x87_portuguese.jpg?t=1793216500";
        prepararBusca("pizza", achado(770810, "Good Pizza, Great Pizza", miniatura));

        List<GameSearchItem> itens = service.buscar("pizza");

        assertThat(itens.getFirst().imageUrl())
                .isEqualTo("https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/770810/header.jpg");
        verify(steamService, never()).buscarJogo(anyString());
    }

    @Test
    void caminhoComHashPedeACapaAoAppdetails() {
        String miniatura =
                "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/4395030/8e9d5861/capsule_231x87.jpg?t=1784942677";
        String capa = "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/4395030/cece63d6/header.jpg?t=1784942677";
        prepararBusca("prison", achado(4395030, "B-Prison Unchain", miniatura));
        when(steamService.buscarJogo("4395030")).thenReturn(Optional.of(
                new SteamGameData("B-Prison Unchain", 4395030, capa, null)));

        List<GameSearchItem> itens = service.buscar("prison");

        assertThat(itens.getFirst().imageUrl()).isEqualTo(capa);
    }

    @Test
    void steamForaDoArMantemAMiniaturaEmVezDeQuebrarBusca() {
        String miniatura =
                "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/4395030/8e9d5861/capsule_231x87.jpg?t=1784942677";
        prepararBusca("prison", achado(4395030, "B-Prison Unchain", miniatura));
        when(steamService.buscarJogo("4395030"))
                .thenThrow(new SteamIndisponivelException("Steam fora do ar"));

        List<GameSearchItem> itens = service.buscar("prison");

        assertThat(itens.getFirst().imageUrl()).isEqualTo(miniatura);
    }

    @Test
    void jogoSemMiniaturaNemCapaDaSteamRecebeAUrlAntigaComoFallback() {
        prepararBusca("vazio", achado(999, "Jogo Sem Imagem", ""));
        when(steamService.buscarJogo("999")).thenReturn(Optional.of(
                new SteamGameData("Jogo Sem Imagem", 999, null, null)));

        List<GameSearchItem> itens = service.buscar("vazio");

        assertThat(itens.getFirst().imageUrl())
                .isEqualTo("https://cdn.cloudflare.steamstatic.com/steam/apps/999/header.jpg");
    }

    private void prepararBusca(String termo, SteamSearchResult achado) {
        when(repository.findTop10ByNameContainingIgnoreCaseOrderByNameAsc(termo)).thenReturn(List.of());
        when(steamService.buscarJogos(termo, 10)).thenReturn(List.of(achado));
        when(repository.findBySteamAppId(String.valueOf(achado.steamAppId()))).thenReturn(Optional.empty());
        when(repository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static SteamSearchResult achado(int appId, String nome, String imagem) {
        return new SteamSearchResult(appId, nome, imagem, "https://store.steampowered.com/app/" + appId,
                true, "BRL", 1000, 1000, 0);
    }
}
