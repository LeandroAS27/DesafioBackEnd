package br.com.leandroas.pagamentos.pagamento.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CriarPagamentoRequest(
    @NotNull @DecimalMin(value = "0.00", inclusive = false) @Digits(integer = 17, fraction = 2)
    @Schema(description = "Valor positivo com até duas casas decimais", example = "49.90")
    BigDecimal valor,

    @NotBlank @Pattern(regexp = "[A-Z]{3}")
    @Schema(description = "Código da moeda com três letras maiúsculas", example = "BRL")
    String moeda,

    @NotBlank @Size(max = 255)
    @Schema(description = "Descrição do pagamento", example = "Pedido 123")
    String descricao
) {
}
