package com.cartoesgestao.importacao;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaBase64PdfSource;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.cartoesgestao.common.InvalidRequestException;
import com.cartoesgestao.common.ServicoIndisponivelException;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Lê o PDF da fatura com a API do Claude e devolve as linhas de lançamento (structured output).
 * Sem {@code ANTHROPIC_API_KEY} a importação fica desligada (503 com mensagem). Nunca registra no
 * log o conteúdo da fatura - só o tamanho, a quantidade de linhas e os tokens gastos.
 */
@Component
public class LeitorFaturaIa {

    private static final Logger log = LoggerFactory.getLogger(LeitorFaturaIa.class);

    private static final String INSTRUCOES = """
            Você lê faturas de cartão de crédito brasileiras (PDF) e extrai os lançamentos.

            Regras:
            - Liste TODOS os lançamentos cobrados nesta fatura, de todos os cartões (titular e adicionais).
            - Não liste: totais, subtotais, saldo anterior, pagamento mínimo, limites, simulações de
              parcelamento da fatura, nem seções de "lançamentos futuros" / "próximas faturas" (o que
              ainda não foi cobrado nesta fatura).
            - Parcela: quando a linha indicar a parcela (ex.: "03/10", "PARC 03/10", "3 de 10"), preencha
              parcelaAtual e totalParcelas e tire essa indicação da descrição. À vista: 0 e 0.
            - Pagamentos, estornos, créditos e ajustes a favor do cliente: credito = true.
            - Juros, IOF, anuidade e tarifas cobrados entram como lançamentos normais.
            - Valores em reais, positivos, com ponto decimal (1.234,56 vira 1234.56).
            - Se o documento não for uma fatura de cartão de crédito, devolva a lista vazia.
            """;

    private final String chave;
    private final String modelo;
    private volatile AnthropicClient client;

    public LeitorFaturaIa(@Value("${app.ia.chave:}") String chave, @Value("${app.ia.modelo}") String modelo) {
        this.chave = chave == null ? "" : chave.trim();
        this.modelo = modelo;
    }

    public boolean disponivel() {
        return !chave.isEmpty();
    }

    public FaturaLida ler(byte[] pdf) {
        if (!disponivel()) {
            throw new ServicoIndisponivelException("A importação de fatura não está configurada neste servidor.");
        }
        MessageCreateParams.Builder base = MessageCreateParams.builder()
                .model(modelo)
                .maxTokens(16000L)
                .system(INSTRUCOES)
                .addUserMessageOfContentBlockParams(List.of(
                        BetaContentBlockParam.ofDocument(BetaBase64PdfSource.builder()
                                .data(Base64.getEncoder().encodeToString(pdf))
                                .build()),
                        BetaContentBlockParam.ofText("Extraia os lançamentos desta fatura.")))
                // Recusa do modelo principal: a API refaz no modelo de reserva (escolhido por ela).
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault();
        StructuredMessage<FaturaLida> resposta;
        try {
            resposta = cliente().beta().messages().create(
                    base.outputConfig(FaturaLida.class, BetaOutputConfig.Effort.MEDIUM).build());
        } catch (AnthropicException e) {
            log.warn("Leitura de fatura falhou na API: {}", e.getClass().getSimpleName());
            throw new ServicoIndisponivelException("Não deu para ler a fatura agora. Tente de novo em alguns minutos.");
        }

        Optional<BetaStopReason> parada = resposta.stopReason();
        if (parada.isPresent() && parada.get().equals(BetaStopReason.REFUSAL)) {
            throw new InvalidRequestException("Não foi possível ler este arquivo como fatura de cartão.");
        }
        if (parada.isPresent() && parada.get().equals(BetaStopReason.MAX_TOKENS)) {
            throw new InvalidRequestException("Fatura grande demais para ler de uma vez. Envie só as páginas de lançamentos.");
        }
        FaturaLida lida = resposta.content().stream()
                .flatMap(b -> b.text().stream())
                .map(t -> t.text())
                .findFirst()
                .orElseThrow(() -> new InvalidRequestException("Não foi possível ler os lançamentos desta fatura."));
        log.info("Fatura lida: {} KB, {} linhas, tokens entrada={} saída={}",
                pdf.length / 1024,
                lida.lancamentos() == null ? 0 : lida.lancamentos().size(),
                resposta.usage().inputTokens(),
                resposta.usage().outputTokens());
        return lida;
    }

    private AnthropicClient cliente() {
        AnthropicClient c = client;
        if (c == null) {
            synchronized (this) {
                if (client == null) {
                    client = AnthropicOkHttpClient.builder()
                            .apiKey(chave)
                            .timeout(Duration.ofMinutes(3))
                            .build();
                }
                c = client;
            }
        }
        return c;
    }
}
