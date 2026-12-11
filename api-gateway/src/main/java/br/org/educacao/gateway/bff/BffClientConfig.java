package br.org.educacao.gateway.bff;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Builder do WebClient para os clientes HTTP do BFF (identity-service).
 * A autoconfiguração do Boot não registra um {@code WebClient.Builder}
 * neste aplicativo (gateway WebFlux); sem este bean o contexto não sobe.
 */
@Configuration
public class BffClientConfig {

    @Bean
    @ConditionalOnMissingBean(WebClient.Builder.class)
    WebClient.Builder webClientBuilder() {
        return WebClient.builder();
    }
}
