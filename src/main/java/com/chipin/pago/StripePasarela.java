package com.chipin.pago;

import com.chipin.aportacion.Aportacion;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// Pago con Stripe Checkout en modo test: Stripe muestra su propia página de pago, así la app no toca datos de tarjeta
@Component
@NullMarked
public class StripePasarela implements PasarelaPago {
    private static final Logger log = LoggerFactory.getLogger(StripePasarela.class);

    // Stripe exige al menos 30 minutos; al caducar avisa con checkout.session.expired y la aportación se rechaza
    private static final Duration CADUCIDAD = Duration.ofMinutes(31);

    // Null si no hay clave (tests, o un ordenador sin .env): la app arranca, pero no se puede pagar con tarjeta
    private final @Nullable StripeClient stripe;
    private final String urlFrontend;

    public StripePasarela(
            @Value("${stripe.clave-secreta}") String claveSecreta, @Value("${chipin.url-frontend}") String urlFrontend) {
        this.stripe = claveSecreta.isBlank() ? null : new StripeClient(claveSecreta);
        this.urlFrontend = urlFrontend;
    }

    @Override
    public SesionPago crearSesion(Aportacion aportacion) throws PagoNoDisponibleException {
        StripeClient cliente = cliente();
        String id = aportacion.getId().toString();
        String urlBote = urlFrontend + "/botes/" + aportacion.getGrupo().getId();

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setLocale(SessionCreateParams.Locale.ES)
                .setSuccessUrl(urlBote + "?pago=ok")
                .setCancelUrl(urlBote + "?pago=cancelado")
                .setExpiresAt(Instant.now().plus(CADUCIDAD).getEpochSecond())
                // Con esto el webhook sabe qué aportación se ha pagado
                .setClientReferenceId(id)
                .putMetadata("aportacionId", id)
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency("eur")
                                // Stripe trabaja en céntimos: 12.34 € -> 1234
                                .setUnitAmount(aportacion.getImporte().movePointRight(2).longValueExact())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Aportación a " + aportacion.getGrupo().getNombre())
                                        .build())
                                .build())
                        .build())
                .build();
        try {
            Session sesion = cliente.v1().checkout().sessions().create(params);
            return new SesionPago(sesion.getId(), sesion.getUrl());
        } catch (StripeException e) {
            // El detalle va al log, no al cliente: puede incluir datos de la cuenta de Stripe
            log.warn("Stripe no ha creado la sesión de pago de la aportación {}", id, e);
            throw new PagoNoDisponibleException("No se ha podido iniciar el pago con tarjeta. Inténtalo más tarde.");
        }
    }

    @Override
    public @Nullable String urlSesion(String idSesion) throws PagoNoDisponibleException {
        StripeClient cliente = cliente();
        try {
            // Stripe solo da la url mientras se puede pagar; si ya está pagada o caducada, es null
            return cliente.v1().checkout().sessions().retrieve(idSesion).getUrl();
        } catch (StripeException e) {
            log.warn("Stripe no ha devuelto la sesión de pago {}", idSesion, e);
            throw new PagoNoDisponibleException("No se ha podido recuperar el pago con tarjeta. Inténtalo más tarde.");
        }
    }

    private StripeClient cliente() throws PagoNoDisponibleException {
        if (stripe == null) {
            throw new PagoNoDisponibleException(
                    "El pago con tarjeta no está configurado en este servidor. Usa Bizum o efectivo.");
        }
        return stripe;
    }
}
