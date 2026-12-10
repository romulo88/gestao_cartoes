package com.cartoesgestao.usuario;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** O que o filtro do JWT confere a cada requisição (bloqueio e prazo valem na hora). Em arquivo
 * próprio: o "select new" do Hibernate não resolve classe aninhada pelo nome com ponto. */
public record SituacaoAcesso(LocalDateTime bloqueadoEm, LocalDate acessoAte) {
}
