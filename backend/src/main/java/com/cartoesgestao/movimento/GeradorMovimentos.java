package com.cartoesgestao.movimento;

import java.time.YearMonth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Gera o mês atual e o seguinte das contas fixas: ao subir e todo dia (pega a virada do mês). */
@Component
public class GeradorMovimentos {

    private static final Logger log = LoggerFactory.getLogger(GeradorMovimentos.class);

    private final MovimentoRecorrenteRepository repository;
    private final MovimentoService service;

    public GeradorMovimentos(MovimentoRecorrenteRepository repository, MovimentoService service) {
        this.repository = repository;
        this.service = service;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void aoSubir() {
        gerar();
    }

    @Scheduled(cron = "0 10 0 * * *")
    public void diariamente() {
        gerar();
    }

    void gerar() {
        for (Integer id : repository.idsParaGerar(YearMonth.now().plusMonths(1).atDay(1))) {
            try {
                service.gerarPendentes(id);
            } catch (RuntimeException e) {
                log.error("Falha ao gerar a conta fixa {}", id, e);
            }
        }
    }
}
