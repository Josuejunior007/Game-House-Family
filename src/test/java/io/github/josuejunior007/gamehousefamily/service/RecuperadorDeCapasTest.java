package io.github.josuejunior007.gamehousefamily.service;

import io.github.josuejunior007.gamehousefamily.dto.SteamGameData;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecuperadorDeCapasTest {

    private static final String CAPA_QUEBRADA =
            "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/4395030/header.jpg";
    private static final String CAPA_CERTA =
            "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/4395030/cece63d6/header.jpg?t=1784942677";

    @Mock GameRepository gameRepository;
    @Mock SteamService steamService;

    RecuperadorDeCapas recuperador;

    @BeforeEach
    void setUp() {
        recuperador = new RecuperadorDeCapas(gameRepository, steamService);
    }

    @Test
    void trocaACapaQueNaoRespondeMaisPelaDoAppdetails() {
        Game jogo = new Game("4395030", "B-Prison Unchain", CAPA_QUEBRADA);
        when(gameRepository.findAll()).thenReturn(List.of(jogo));
        when(steamService.capaResponde(CAPA_QUEBRADA)).thenReturn(false);
        when(steamService.buscarJogo("4395030")).thenReturn(Optional.of(
                new SteamGameData("B-Prison Unchain", 4395030, CAPA_CERTA, null)));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        int consertadas = recuperador.recuperar();

        assertThat(consertadas).isEqualTo(1);
        assertThat(jogo.getImageUrl()).isEqualTo(CAPA_CERTA);
        verify(gameRepository).save(jogo);
    }

    @Test
    void capaQueRespondeNaoEhMexida() {
        Game jogo = new Game("208650", "Batman: Arkham Knight",
                "https://cdn.cloudflare.steamstatic.com/steam/apps/208650/header.jpg");
        when(gameRepository.findAll()).thenReturn(List.of(jogo));
        when(steamService.capaResponde(jogo.getImageUrl())).thenReturn(true);

        int consertadas = recuperador.recuperar();

        assertThat(consertadas).isZero();
        verify(gameRepository, never()).save(any(Game.class));
        verify(steamService, never()).buscarJogo(any());
    }

    @Test
    void jogoSemCapaNaSteamContinuaComoEstava() {
        Game jogo = new Game("999", "Jogo Sem Capa", null);
        when(gameRepository.findAll()).thenReturn(List.of(jogo));
        when(steamService.buscarJogo("999")).thenReturn(Optional.empty());

        int consertadas = recuperador.recuperar();

        assertThat(consertadas).isZero();
        assertThat(jogo.getImageUrl()).isNull();
        verify(gameRepository, never()).save(any(Game.class));
    }

    @Test
    void steamForaDoArInterrompeARevisao() {
        Game jogo = new Game("4395030", "B-Prison Unchain", CAPA_QUEBRADA);
        when(gameRepository.findAll()).thenReturn(List.of(jogo));
        when(steamService.capaResponde(CAPA_QUEBRADA))
                .thenThrow(new SteamIndisponivelException("Steam fora do ar"));

        assertThrows(SteamIndisponivelException.class, () -> recuperador.recuperar());
        verify(gameRepository, never()).save(any(Game.class));
    }
}
