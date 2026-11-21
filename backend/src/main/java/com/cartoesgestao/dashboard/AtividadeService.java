package com.cartoesgestao.dashboard;

import com.cartoesgestao.compra.Compra;
import com.cartoesgestao.compra.CompraRepository;
import com.cartoesgestao.conta.Transferencia;
import com.cartoesgestao.conta.TransferenciaRepository;
import com.cartoesgestao.dashboard.dto.AtividadeResponse;
import com.cartoesgestao.dashboard.dto.AtividadeResponse.Sentido;
import com.cartoesgestao.dashboard.dto.AtividadeResponse.Tipo;
import com.cartoesgestao.movimento.Movimento;
import com.cartoesgestao.movimento.MovimentoRepository;
import com.cartoesgestao.movimento.TipoMovimento;
import com.cartoesgestao.orcamento.PagamentoFatura;
import com.cartoesgestao.orcamento.PagamentoFaturaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Últimos dias" do painel: o que aconteceu de fato - compras no cartão (pela data da compra),
 * receitas/despesas pagas (pela data do pagamento, não do vencimento), faturas pagas e
 * transferências. Pendentes e ajustes de saldo ficam de fora.
 */
@Service
public class AtividadeService {

    private record ComMomento(AtividadeResponse atividade, LocalDateTime criadoEm) {
    }

    private final CompraRepository compraRepository;
    private final MovimentoRepository movimentoRepository;
    private final PagamentoFaturaRepository pagamentoRepository;
    private final TransferenciaRepository transferenciaRepository;

    public AtividadeService(
            CompraRepository compraRepository,
            MovimentoRepository movimentoRepository,
            PagamentoFaturaRepository pagamentoRepository,
            TransferenciaRepository transferenciaRepository) {
        this.compraRepository = compraRepository;
        this.movimentoRepository = movimentoRepository;
        this.pagamentoRepository = pagamentoRepository;
        this.transferenciaRepository = transferenciaRepository;
    }

    /** De {@code dias - 1} dias atrás até hoje (7 = hoje e os 6 anteriores), mais recentes primeiro. */
    @Transactional(readOnly = true)
    public List<AtividadeResponse> recentes(Integer usuarioId, int dias) {
        LocalDate ate = LocalDate.now();
        LocalDate de = ate.minusDays(dias - 1L);
        List<ComMomento> itens = new ArrayList<>();

        for (Compra c : compraRepository.findByUsuarioIdAndDataCompraBetween(usuarioId, de, ate)) {
            String detalhe = juntar(c.getCartao().getNome(), c.getCategoria() == null ? null : c.getCategoria().getNome(),
                    c.getQtdParcelas() > 1 ? c.getQtdParcelas() + "x" : null,
                    c.getRecorrenciaId() != null ? "recorrente" : null);
            itens.add(new ComMomento(new AtividadeResponse(Tipo.COMPRA, c.getId(), c.getDataCompra(), c.getDescricao(),
                    detalhe, c.getValorTotal(), Sentido.SAIDA, c.getCartao().getCor()), c.getCreatedAt()));
        }
        for (Movimento m : movimentoRepository.pagosDoUsuario(usuarioId, de, ate)) {
            boolean receita = m.getTipo() == TipoMovimento.RECEITA;
            String cor = m.getCategoria() != null ? m.getCategoria().getCor() : m.getConta() != null ? m.getConta().getCor() : null;
            itens.add(new ComMomento(new AtividadeResponse(receita ? Tipo.RECEITA : Tipo.DESPESA, m.getId(), m.getPagoEm(),
                    m.getDescricao(),
                    juntar(m.getConta() == null ? null : m.getConta().getNome(), m.getCategoria() == null ? null : m.getCategoria().getNome()),
                    m.getValor(), receita ? Sentido.ENTRADA : Sentido.SAIDA, cor), m.getCreatedAt()));
        }
        for (PagamentoFatura p : pagamentoRepository.pagosNoPeriodo(usuarioId, de, ate)) {
            itens.add(new ComMomento(new AtividadeResponse(Tipo.FATURA, p.getId(), p.getDataPagamento(),
                    "Fatura " + p.getCartao().getNome(), "paga pela conta " + p.getConta().getNome(),
                    p.getValor(), Sentido.SAIDA, p.getCartao().getCor()), p.getCreatedAt()));
        }
        for (Transferencia t : transferenciaRepository.doUsuario(usuarioId, de, ate)) {
            itens.add(new ComMomento(new AtividadeResponse(Tipo.TRANSFERENCIA, t.getId(), t.getData(),
                    t.getDescricao() != null ? t.getDescricao() : "Transferência",
                    t.getOrigem().getNome() + " → " + t.getDestino().getNome(),
                    t.getValor(), Sentido.NEUTRO, t.getDestino().getCor()), t.getCreatedAt()));
        }

        return itens.stream()
                .sorted(Comparator.comparing((ComMomento i) -> i.atividade().data())
                        .thenComparing(ComMomento::criadoEm, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .reversed())
                .map(ComMomento::atividade)
                .toList();
    }

    private static String juntar(String... partes) {
        String s = Stream.of(partes).filter(Objects::nonNull).collect(Collectors.joining(" · "));
        return s.isEmpty() ? null : s;
    }
}
