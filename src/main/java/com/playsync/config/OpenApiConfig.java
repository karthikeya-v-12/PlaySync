package com.playsync.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI playSyncOpenApi() {
        SecurityScheme bearerScheme = new SecurityScheme()
                .name(BEARER_AUTH_SCHEME)
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .description("Provide the JWT access token obtained from POST /api/v1/auth/login.");

        return new OpenAPI()
                .info(new Info()
                        .title("PlaySync API")
                        .version("1.0.0")
                        .description("Multi-Activity Booking, Quorum Matchmaking Lobbies, and Self-Healing FIFO Waitlist Engine."))
                .components(new Components().addSecuritySchemes(BEARER_AUTH_SCHEME, bearerScheme));
    }
}
