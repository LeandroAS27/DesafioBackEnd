package br.com.leandroas.pagamentos.pagamento;

import br.com.leandroas.pagamentos.cliente.ClienteAutenticado;
import br.com.leandroas.pagamentos.pagamento.dto.CriarPagamentoRequest;
import br.com.leandroas.pagamentos.pagamento.dto.PagamentoResponse;
import br.com.leandroas.pagamentos.pagamento.dto.PaginaPagamentosResponse;
import br.com.leandroas.pagamentos.transacao.FiltroHistoricoTransacoes;
import br.com.leandroas.pagamentos.transacao.HistoricoTransacoesService;
import br.com.leandroas.pagamentos.transacao.TransacaoPagamentoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pagamentos")
public class PagamentoController {

    private static final String ROTA_PAGAMENTOS = "/api/v1/pagamentos/";
    private static final int TAMANHO_MAXIMO_PAGINA = 100;

    private final PagamentoService pagamentoService;
    private final HistoricoTransacoesService historicoService;

    public PagamentoController(PagamentoService pagamentoService, HistoricoTransacoesService historicoService) {
        this.pagamentoService = pagamentoService;
        this.historicoService = historicoService;
    }

    @PostMapping
    @Operation(summary = "Criar pagamento", description = "Repetições idênticas retornam o mesmo pagamento.")
    @ApiResponse(responseCode = "201", description = "Pagamento criado ou recuperado por idempotência; inclui Location")
    @ApiResponse(responseCode = "400", description = "Corpo ou Idempotency-Key inválidos")
    @ApiResponse(responseCode = "401", description = "X-API-Key ausente ou inválida")
    @ApiResponse(responseCode = "409", description = "Idempotency-Key utilizada com outro corpo")
    @ApiResponse(responseCode = "502", description = "Falha no gateway; ERRO_INTEGRACAO registrado")
    public ResponseEntity<PagamentoResponse> criarPagamento(
        @Parameter(hidden = true) @AuthenticationPrincipal ClienteAutenticado clienteAutenticado,
        @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128)
        @Pattern(regexp = "[A-Za-z0-9._:-]+") String chaveIdempotencia,
        @Valid @RequestBody CriarPagamentoRequest requisicao) {
        PagamentoResponse pagamento = pagamentoService
            .criarPagamento(clienteAutenticado, requisicao, chaveIdempotencia);
        return ResponseEntity.created(URI.create(ROTA_PAGAMENTOS + pagamento.id())).body(pagamento);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar pagamento do cliente autenticado")
    @ApiResponse(responseCode = "200", description = "Pagamento encontrado")
    @ApiResponse(responseCode = "400", description = "UUID inválido")
    @ApiResponse(responseCode = "401", description = "X-API-Key ausente ou inválida")
    @ApiResponse(responseCode = "404", description = "Pagamento inexistente ou pertencente a outro cliente")
    public PagamentoResponse buscarPorId(
        @Parameter(hidden = true) @AuthenticationPrincipal ClienteAutenticado clienteAutenticado,
        @PathVariable("id") UUID pagamentoId) {
        return pagamentoService.buscarPorId(clienteAutenticado, pagamentoId);
    }

    @GetMapping
    @Operation(summary = "Consultar histórico paginado",
        description = "Datas inclusivas em UTC, no formato ISO-8601. Ordenação por criadoEm e id decrescentes.")
    @ApiResponse(responseCode = "200", description = "Página de pagamentos do cliente autenticado")
    @ApiResponse(responseCode = "400", description = "Filtros ou paginação inválidos")
    @ApiResponse(responseCode = "401", description = "X-API-Key ausente ou inválida")
    public PaginaPagamentosResponse buscarHistorico(
        @Parameter(hidden = true) @AuthenticationPrincipal ClienteAutenticado clienteAutenticado,
        @RequestParam(required = false) StatusPagamento status,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dataInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dataFim,
        @RequestParam(name = "page", defaultValue = "0") @Min(0) int pagina,
        @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(TAMANHO_MAXIMO_PAGINA) int tamanho) {
        FiltroHistoricoTransacoes filtro = new FiltroHistoricoTransacoes(status, dataInicio, dataFim);
        PageRequest paginacao = PageRequest.of(pagina, tamanho, Sort.by("criadoEm", "id").descending());
        return PaginaPagamentosResponse.de(historicoService.buscarHistorico(clienteAutenticado, filtro, paginacao));
    }

    @PostMapping("/{id}/sincronizar")
    @Operation(summary = "Sincronizar status com o gateway",
        description = "Consulta somente pagamentos pendentes. Uma falha de consulta preserva o estado.")
    @ApiResponse(responseCode = "200", description = "Pagamento consultado")
    @ApiResponse(responseCode = "400", description = "UUID inválido")
    @ApiResponse(responseCode = "401", description = "X-API-Key ausente ou inválida")
    @ApiResponse(responseCode = "404", description = "Pagamento inexistente ou pertencente a outro cliente")
    @ApiResponse(responseCode = "502", description = "Falha na consulta ao gateway; estado preservado")
    public PagamentoResponse sincronizarStatus(
        @Parameter(hidden = true) @AuthenticationPrincipal ClienteAutenticado clienteAutenticado,
        @PathVariable("id") UUID pagamentoId) {
        return pagamentoService.sincronizarStatus(clienteAutenticado, pagamentoId);
    }

    @GetMapping("/{id}/transacoes")
    @Operation(summary = "Consultar linha do tempo de estados")
    @ApiResponse(responseCode = "200", description = "Transações ordenadas por data e id crescentes")
    @ApiResponse(responseCode = "400", description = "UUID inválido")
    @ApiResponse(responseCode = "401", description = "X-API-Key ausente ou inválida")
    @ApiResponse(responseCode = "404", description = "Pagamento inexistente ou pertencente a outro cliente")
    public List<TransacaoPagamentoResponse> buscarTransacoes(
        @Parameter(hidden = true) @AuthenticationPrincipal ClienteAutenticado clienteAutenticado,
        @PathVariable("id") UUID pagamentoId) {
        return historicoService.buscarTransacoes(clienteAutenticado, pagamentoId);
    }
}
