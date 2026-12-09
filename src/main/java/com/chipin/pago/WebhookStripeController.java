package com.chipin.pago;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@NullMarked
@Tag(name = "Pagos", description = "Pago de aportaciones con tarjeta mediante Stripe")
public class WebhookStripeController {
    private final StripeService stripeService;

    @Autowired
    public WebhookStripeController(StripeService stripeService) {
        this.stripeService = stripeService;
    }

    @PostMapping("/webhooks/stripe")
    @Operation(
            summary = "Recibir un aviso de Stripe",
            description = "Solo lo llama Stripe (en local, a través de `stripe listen`). No usa token: se acepta si " +
                    "la firma `Stripe-Signature` es válida. Si se ha pagado una aportación con tarjeta, pasa a " +
                    "`CONFIRMADA`; si caduca sin pagar, a `RECHAZADA`. Los avisos repetidos, los de pagos " +
                    "que no son de ChipIn y los de aportaciones ya resueltas se ignoran.")
    @SecurityRequirements
    @ApiResponses(
            value = {
                    @ApiResponse(responseCode = "204", description = "Aviso recibido"),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Falta la firma o no es válida",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "503",
                            description = "Los avisos de Stripe no están configurados en este servidor",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<Void> recibir(
            // Se recibe como texto, sin convertir: la firma se calcula sobre el cuerpo exacto que envía Stripe
            @RequestBody String payload,
            @Parameter(description = "Firma del aviso, calculada por Stripe con el secreto del webhook.")
            @RequestHeader("Stripe-Signature") String firma)
            throws FirmaWebhookNoValidaException, PagoNoDisponibleException {
        stripeService.procesarAviso(payload, firma);
        return ResponseEntity.noContent().build();
    }
}
