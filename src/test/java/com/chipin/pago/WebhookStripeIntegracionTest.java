package com.chipin.pago;

import com.chipin.aportacion.Aportacion;
import com.chipin.aportacion.AportacionRepository;
import com.chipin.aportacion.EstadoAportacion;
import com.chipin.aportacion.MetodoPago;
import com.chipin.grupo.GrupoRepository;
import com.chipin.usuario.UsuarioRepository;
import com.stripe.net.Webhook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Webhook de Stripe de punta a punta, sin red: los eventos se firman aquí con un secreto de prueba
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {"stripe.secreto-webhook=" + WebhookStripeIntegracionTest.SECRETO, "stripe.clave-secreta="})
class WebhookStripeIntegracionTest {
    static final String SECRETO = "whsec_secreto_de_prueba";
    private static final String SESION = "cs_test_webhook";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AportacionRepository aportacionRepository;

    @Autowired
    private EventoPagoRepository eventoPagoRepository;

    @Autowired
    private GrupoRepository grupoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    private Long aportacionId;

    // Aportación con tarjeta de Jane en el grupo 1, pendiente de pagar en la página SESION
    @BeforeEach
    void crearAportacionConTarjeta() {
        Aportacion aportacion = new Aportacion();
        aportacion.setGrupo(grupoRepository.findById(1L).orElseThrow());
        aportacion.setUsuario(usuarioRepository.findById(2L).orElseThrow());
        aportacion.setImporte(new BigDecimal("15.00"));
        aportacion.setMetodo(MetodoPago.AUTOMATICO);
        aportacion.setClaveIdempotencia("test-webhook");
        aportacion.setReferenciaExterna(SESION);
        aportacionId = aportacionRepository.save(aportacion).getId();
    }

    private static String evento(String id, String tipo, String sesion, String estadoPago) {
        return """
                {"id": "%s", "object": "event", "type": "%s",
                 "data": {"object": {"id": "%s", "object": "checkout.session", "payment_status": "%s"}}}
                """.formatted(id, tipo, sesion, estadoPago);
    }

    // Misma firma que pone Stripe en la cabecera Stripe-Signature
    private static String firmar(String payload) throws Exception {
        long ahora = Webhook.Util.getTimeNow();
        return "t=" + ahora + ",v1=" + Webhook.Util.computeHmacSha256(SECRETO, ahora + "." + payload);
    }

    private ResultActions enviar(String payload) throws Exception {
        return mockMvc.perform(post("/webhooks/stripe")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Stripe-Signature", firmar(payload))
                .content(payload));
    }

    private EstadoAportacion estado() {
        return aportacionRepository.findById(aportacionId).orElseThrow().getEstado();
    }

    @Test
    void sinFirmaOConFirmaFalsaDa400SinPedirToken() throws Exception {
        String payload = evento("evt_1", "checkout.session.completed", SESION, "paid");

        mockMvc.perform(post("/webhooks/stripe").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/webhooks/stripe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Stripe-Signature", "t=1,v1=falsa")
                        .content(payload))
                .andExpect(status().isBadRequest());
        assertEquals(EstadoAportacion.PENDIENTE, estado());
    }

    @Test
    void pagoCompletadoConfirmaLaAportacion() throws Exception {
        enviar(evento("evt_1", "checkout.session.completed", SESION, "paid")).andExpect(status().isNoContent());

        Aportacion aportacion = aportacionRepository.findById(aportacionId).orElseThrow();
        assertEquals(EstadoAportacion.CONFIRMADA, aportacion.getEstado());
        assertNotNull(aportacion.getFechaConfirmacion());
        assertTrue(eventoPagoRepository.existsByIdEventoExterno("evt_1"));
    }

    @Test
    void avisoRepetidoNoSeProcesaDosVeces() throws Exception {
        String payload = evento("evt_1", "checkout.session.completed", SESION, "paid");
        enviar(payload).andExpect(status().isNoContent());
        long eventos = eventoPagoRepository.count();

        enviar(payload).andExpect(status().isNoContent());

        assertEquals(eventos, eventoPagoRepository.count());
        assertEquals(EstadoAportacion.CONFIRMADA, estado());
    }

    @Test
    void pagoCaducadoRechazaLaAportacion() throws Exception {
        enviar(evento("evt_1", "checkout.session.expired", SESION, "unpaid")).andExpect(status().isNoContent());

        assertEquals(EstadoAportacion.RECHAZADA, estado());
    }

    @Test
    void caducadoDespuesDePagarNoCambiaNada() throws Exception {
        enviar(evento("evt_1", "checkout.session.completed", SESION, "paid")).andExpect(status().isNoContent());

        enviar(evento("evt_2", "checkout.session.expired", SESION, "unpaid")).andExpect(status().isNoContent());

        assertEquals(EstadoAportacion.CONFIRMADA, estado());
        assertFalse(eventoPagoRepository.existsByIdEventoExterno("evt_2"));
    }

    @Test
    void pagoAunSinCobrarNoCambiaNada() throws Exception {
        enviar(evento("evt_1", "checkout.session.completed", SESION, "unpaid")).andExpect(status().isNoContent());

        assertEquals(EstadoAportacion.PENDIENTE, estado());
        assertFalse(eventoPagoRepository.existsByIdEventoExterno("evt_1"));
    }

    @Test
    void avisoDeOtroPagoSeIgnora() throws Exception {
        enviar(evento("evt_1", "checkout.session.completed", "cs_test_de_otro", "paid"))
                .andExpect(status().isNoContent());

        assertEquals(EstadoAportacion.PENDIENTE, estado());
        assertFalse(eventoPagoRepository.existsByIdEventoExterno("evt_1"));
    }
}
