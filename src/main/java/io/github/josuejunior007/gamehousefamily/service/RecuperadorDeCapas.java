package io.github.josuejunior007.gamehousefamily.service;

import io.github.josuejunior007.gamehousefamily.dto.SteamGameData;
import io.github.josuejunior007.gamehousefamily.exception.SteamIndisponivelException;
import io.github.josuejunior007.gamehousefamily.model.Game;
import io.github.josuejunior007.gamehousefamily.repository.GameRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Conserta as capas quebradas do catálogo, uma vez por subida.
 *
 * <p>O código antigo montava a capa como {@code /steam/apps/{appId}/header.jpg}. A Steam passou a
 * servir os jogos novos em {@code /store_item_assets/steam/apps/{appId}/{hash}/...}, onde o hash é
 * do arquivo — a URL montada responde 404 e o cartão fica sem capa, mesmo com o jogo existindo.
 * Como a URL quebrada tem o mesmo formato de uma URL boa, não dá para achar o problema pelo
 * texto: aqui cada capa é conferida no CDN e, se não responder, a capa certa é pedida ao
 * appdetails e gravada.
 *
 * <p>Na subida seguinte todas já respondem, então o custo é só uma conferência por jogo (e nada
 * de escrita). Sem transação de propósito: as chamadas de rede não podem segurar conexão do pool.
 */
@Component
public class RecuperadorDeCapas implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RecuperadorDeCapas.class);

    /** Teto por subida: catálogo grande não pode virar minutos de espera a cada restart. */
    private static final int LIMITE = 100;

    private final GameRepository gameRepository;
    private final SteamService steamService;

    public RecuperadorDeCapas(GameRepository gameRepository, SteamService steamService) {
        this.gameRepository = gameRepository;
        this.steamService = steamService;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            int consertadas = recuperar();
            if (consertadas > 0) {
                log.info("{} capa(s) do catálogo estavam quebradas e foram corrigidas na Steam", consertadas);
            }
        } catch (SteamIndisponivelException e) {
            log.warn("Steam indisponível: as capas do catálogo não foram revisadas nesta subida ({})", e.getMessage());
        } catch (RuntimeException e) {
            log.warn("Não foi possível revisar as capas do catálogo ({}: {})",
                    e.getClass().getSimpleName(), e.getMessage());
        }
    }

    /** Devolve quantas capas mudaram. Público para o teste chamar sem subir o contexto do Spring. */
    public int recuperar() {
        int conferidas = 0;
        int consertadas = 0;

        for (Game jogo : gameRepository.findAll()) {
            if (conferidas >= LIMITE) {
                log.info("Limite de {} capas por subida atingido; as demais são conferidas na próxima", LIMITE);
                break;
            }
            conferidas++;

            if (capaResponde(jogo)) {
                continue;
            }

            Optional<String> capa = capaDaSteam(jogo);
            if (capa.isEmpty() || capa.get().equals(jogo.getImageUrl())) {
                continue; // a Steam não sabe de capa melhor: não vale reescrever a linha
            }

            jogo.atualizarImagem(capa.get());
            gameRepository.save(jogo);
            consertadas++;
            log.info("Capa de \"{}\" (app {}) corrigida", jogo.getName(), jogo.getSteamAppId());
        }

        return consertadas;
    }

    private boolean capaResponde(Game jogo) {
        String url = jogo.getImageUrl();
        return url != null && !url.isBlank() && steamService.capaResponde(url);
    }

    private Optional<String> capaDaSteam(Game jogo) {
        return steamService.buscarJogo(jogo.getSteamAppId())
                .map(SteamGameData::headerImage)
                .filter(capa -> capa != null && !capa.isBlank());
    }
}
