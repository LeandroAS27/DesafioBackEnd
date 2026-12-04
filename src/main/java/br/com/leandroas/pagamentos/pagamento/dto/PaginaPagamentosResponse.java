package br.com.leandroas.pagamentos.pagamento.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.data.domain.Page;

public record PaginaPagamentosResponse(
    List<PagamentoResponse> conteudo,
    @Schema(example = "0") int pagina,
    @Schema(example = "20") int tamanho,
    @Schema(example = "1") long totalElementos,
    @Schema(example = "1") int totalPaginas
) {

    public PaginaPagamentosResponse {
        conteudo = List.copyOf(conteudo);
    }

    public static PaginaPagamentosResponse de(Page<PagamentoResponse> pagina) {
        return new PaginaPagamentosResponse(
            pagina.getContent(), pagina.getNumber(), pagina.getSize(),
            pagina.getTotalElements(), pagina.getTotalPages()
        );
    }
}
