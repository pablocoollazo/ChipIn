package com.chipin.regalo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@ConditionalOnProperty(name = "chipin.precios.proveedor", havingValue = "kwery")
@Slf4j
@NullMarked
public class ProveedorPreciosKwery implements ProveedorPrecios {
    private static final Pattern ASIN = Pattern.compile("/(?:dp|gp/product)/([A-Z0-9]{10})");

    private final String pais;
    private final RestClient restClient;

    public ProveedorPreciosKwery(
            @Value("${chipin.precios.kwery.api-key}") String apiKey,
            @Value("${chipin.precios.kwery.pais}") String pais) {
        if (apiKey.isBlank()) {
            throw new IllegalStateException("Falta KWERY_API_KEY (en .env o como variable de entorno)");
        }
        this.pais = pais;
        this.restClient = RestClient.builder()
                .baseUrl("https://api.kwery.co")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .build();
    }

    @Override
    public Optional<FichaProducto> consultar(Regalo regalo) {
        Optional<String> asin = extraerAsin(regalo.getUrl());
        if (asin.isEmpty()) {
            log.info("Regalo {}: la URL no es un producto de Amazon, se salta", regalo.getId());
            return Optional.empty();
        }
        PeticionKwery peticion = new PeticionKwery("amazon", pais, "asin", List.of(asin.get()), true);
        @Nullable
        RespuestaKwery respuesta = restClient
                .post()
                .uri("/job")
                .contentType(MediaType.APPLICATION_JSON)
                .body(peticion)
                .retrieve()
                .body(RespuestaKwery.class);

        if (respuesta == null) {
            throw new IllegalStateException("kwery no devolvió respuesta");
        }

        if (respuesta.error() == true) {
            throw new IllegalStateException("kwery devolvió un error: " + respuesta.message());
        }

        List<ResultadoKwery> resultados = respuesta.results();
        if (resultados == null || resultados.isEmpty()) {
            throw new IllegalStateException("kwery no devolvió resultados para " + asin.get());
        }

        ResultadoKwery resultado = resultados.getFirst();
        if (!resultado.success()) {
            throw new IllegalStateException("kwery no pudo consultar " + asin.get() + ": " + resultado.reason());
        }

        ContenidoKwery contenido = resultado.content();
        if (contenido == null) {
            log.info("Regalo {}: kwery no devolvió datos de {} ({}), se salta", regalo.getId(), asin.get(),
                    resultado.reason());
            return Optional.empty();
        }

        // El nombre y la imagen valen aunque no haya precio; el precio solo si hay oferta y en la moneda del regalo
        BuyboxKwery buybox = contenido.buybox();
        BigDecimal precio = buybox == null ? null : buybox.price();
        if (precio == null) {
            log.info("Regalo {}: {} sin oferta disponible en Amazon", regalo.getId(), asin.get());
        } else if (!regalo.getMoneda().equals(contenido.currency())) {
            log.warn(
                    "Regalo {}: kwery devuelve el precio en {} pero el regalo está en {}, se salta el precio",
                    regalo.getId(),
                    contenido.currency(),
                    regalo.getMoneda());
            precio = null;
        }

        return Optional.of(new FichaProducto(contenido.name(), contenido.imageUrl(), precio));
    }

    private static Optional<String> extraerAsin(String url) {
        Matcher matcher = ASIN.matcher(url);
        return matcher.find() ? Optional.of(matcher.group(1)) : Optional.empty();
    }

    record PeticionKwery(
            String source,
            String country,
            String key,
            List<String> values,
            @JsonProperty("wait") boolean esperar) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record BuyboxKwery(@Nullable BigDecimal price) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ContenidoKwery(
            @Nullable String name,
            @JsonProperty("image_url") @Nullable String imageUrl,
            @Nullable String currency,
            @Nullable BuyboxKwery buybox) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ResultadoKwery(
            boolean success,
            @Nullable String reason,
            @Nullable ContenidoKwery content) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RespuestaKwery(
            boolean error,
            @Nullable String message,
            @Nullable List<ResultadoKwery> results) {}
}
