package com.chipin.config;

import com.chipin.auth.UsuarioActual;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Configuration;

@Configuration
@SecurityScheme(name = "jwt", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
@OpenAPIDefinition(
        info =
                @Info(
                        title = "ChipIn API",
                        version = "0.0.1",
                        description =
                                "API REST de botes compartidos para regalos y gastos en grupo. Autenticación con JWT:"
                                        + " haz login en POST /tokens y pega el token en \"Authorize\"."),
        security = {@SecurityRequirement(name = "jwt")})
public class OpenApiConfig {
    static {
        SpringDocUtils.getConfig().addAnnotationsToIgnore(UsuarioActual.class);
    }
}
