package com.chipin.pago;

import com.chipin.aportacion.Aportacion;
import com.chipin.aportacion.AportacionRepository;
import com.chipin.aportacion.EstadoAportacion;
import com.stripe.StripeClient;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Pago con tarjeta mediante Stripe Checkout (modo test). Dos partes:
// 1. crearPago: crea en Stripe la página de pago de una aportación y devuelve su url
// 2. procesarAviso: cuando Stripe avisa (webhook), la aportación pasa a CONFIRMADA (pagada) o RECHAZADA (caducada)
@Service
@NullMarked
public class StripeService {
    private static final Logger log = LoggerFactory.getLogger(StripeService.class);

    // Stripe exige al menos 30 minutos. Si no se paga antes, avisa de que ha caducado
    private static final Duration CADUCIDAD = Duration.ofMinutes(31);

    // Las dos claves salen del .env. Si faltan, la app arranca igual, pero no se puede pagar con tarjeta
    private final String claveSecreta;
    private final String secretoWebhook;
    private final String urlFrontend;
    private final AportacionRepository aportacionRepository;
    private final EventoPagoRepository eventoPagoRepository;
    private final JsonMapper jsonMapper;

    @Autowired
    public StripeService(
            @Value("${stripe.clave-secreta}") String claveSecreta,
            @Value("${stripe.secreto-webhook}") String secretoWebhook,
            @Value("${chipin.url-frontend}") String urlFrontend,
            AportacionRepository aportacionRepository,
            EventoPagoRepository eventoPagoRepository,
            JsonMapper jsonMapper) {
        this.claveSecreta = claveSecreta;
        this.secretoWebhook = secretoWebhook;
        this.urlFrontend = urlFrontend;
        this.aportacionRepository = aportacionRepository;
        this.eventoPagoRepository = eventoPagoRepository;
        this.jsonMapper = jsonMapper;
    }

    // 1. Crea la página de pago de una aportación ya guardada y devuelve su url, a la que el frontend redirige
    public String crearPago(Aportacion aportacion) throws PagoNoDisponibleException {
        if (claveSecreta.isBlank()) {
            throw new PagoNoDisponibleException(
                    "El pago con tarjeta no está configurado en este servidor. Usa Bizum o efectivo.");
        }
        String urlBote = urlFrontend + "/botes/" + aportacion.getGrupo().getId();

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setLocale(SessionCreateParams.Locale.ES)
                // Adónde vuelve el usuario después de pagar o de cancelar
                .setSuccessUrl(urlBote + "?pago=ok")
                .setCancelUrl(urlBote + "?pago=cancelado")
                .setExpiresAt(Instant.now().plus(CADUCIDAD).getEpochSecond())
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
            Session sesion = new StripeClient(claveSecreta).v1().checkout().sessions().create(params);
            // Se guarda el id de la página de pago para reconocer la aportación cuando llegue el aviso de Stripe
            aportacion.setReferenciaExterna(sesion.getId());
            return sesion.getUrl();
        } catch (StripeException e) {
            // El detalle va al log y no al cliente, porque puede incluir datos de la cuenta de Stripe
            log.warn("Stripe no ha creado el pago de la aportación {}", aportacion.getId(), e);
            throw new PagoNoDisponibleException("No se ha podido iniciar el pago con tarjeta. Inténtalo más tarde.");
        }
    }

    // 2. Procesa un aviso de Stripe: pagado -> CONFIRMADA, caducado -> RECHAZADA. El resto de avisos se ignoran
    @Transactional(rollbackFor = Exception.class)
    public void procesarAviso(String payload, String firma)
            throws FirmaWebhookNoValidaException, PagoNoDisponibleException {
        if (secretoWebhook.isBlank()) {
            throw new PagoNoDisponibleException("Los avisos de Stripe no están configurados en este servidor.");
        }
        // El endpoint es público: la firma demuestra que el aviso lo envía Stripe y no cualquiera
        try {
            Webhook.Signature.verifyHeader(payload, firma, secretoWebhook, Webhook.DEFAULT_TOLERANCE);
        } catch (SignatureVerificationException e) {
            throw new FirmaWebhookNoValidaException();
        }

        // Del aviso solo interesan su id, su tipo y la página de pago a la que se refiere
        JsonNode aviso = jsonMapper.readTree(payload);
        String idAviso = aviso.path("id").asString();
        String tipo = aviso.path("type").asString();
        JsonNode sesion = aviso.path("data").path("object");

        EstadoAportacion nuevoEstado;
        if (tipo.equals("checkout.session.completed") && sesion.path("payment_status").asString().equals("paid")) {
            nuevoEstado = EstadoAportacion.CONFIRMADA;
        } else if (tipo.equals("checkout.session.expired")) {
            nuevoEstado = EstadoAportacion.RECHAZADA;
        } else {
            return;
        }

        // Stripe puede repetir un aviso: si ya se procesó, no se hace nada
        if (eventoPagoRepository.existsByIdEventoExterno(idAviso)) {
            return;
        }
        // Solo cambian las aportaciones que siguen pendientes (si no es de ChipIn o ya está resuelta, se ignora)
        Optional<Aportacion> encontrada = aportacionRepository.findByReferenciaExterna(sesion.path("id").asString());
        if (encontrada.isEmpty() || encontrada.get().getEstado() != EstadoAportacion.PENDIENTE) {
            return;
        }

        Aportacion aportacion = encontrada.get();
        aportacion.setEstado(nuevoEstado);
        if (nuevoEstado == EstadoAportacion.CONFIRMADA) {
            aportacion.setFechaConfirmacion(Instant.now());
        }

        // Se guarda el aviso procesado, para reconocerlo si Stripe lo vuelve a enviar
        EventoPago eventoPago = new EventoPago();
        eventoPago.setIdEventoExterno(idAviso);
        eventoPago.setTipo(tipo);
        eventoPago.setAportacion(aportacion);
        eventoPagoRepository.save(eventoPago);
    }
}
