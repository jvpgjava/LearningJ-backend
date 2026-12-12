package br.org.educacao.ai.provider.infrastructure.config;

import br.org.educacao.ai.provider.adapters.out.ExtractiveFallbackProvider;
import br.org.educacao.ai.provider.adapters.out.HttpProviderAdapter;
import br.org.educacao.ai.provider.application.port.out.ProviderPort;
import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ProviderConfig {

    @Bean
    public ProviderPort providerPort(
            @Value("${ai.provider.type:none}") String type,
            @Value("${ai.provider.base-url:${AI_PROVIDER_BASE_URL:}}") String baseUrl,
            @Value("${ai.provider.api-key:${AI_PROVIDER_API_KEY:}}") String apiKey,
            @Value("${ai.provider.model:${AI_PROVIDER_MODEL:}}") String model,
            @Value("${ai.provider.allowed-hosts:${AI_PROVIDER_ALLOWED_HOSTS:}}")
            String allowedHosts,
            @Value("${ai.provider.timeout-seconds:60}") long timeoutSeconds) {
        if ("http".equalsIgnoreCase(type)) {
            Set<String> hosts = Arrays.stream(allowedHosts.split(","))
                    .map(String::trim).filter(h -> !h.isBlank())
                    .collect(Collectors.toSet());
            return new HttpProviderAdapter(baseUrl, apiKey, model, hosts,
                    Duration.ofSeconds(Math.max(5, Math.min(timeoutSeconds, 120))));
        }
        if ("none".equalsIgnoreCase(type) || type.isBlank()) {
            return new ExtractiveFallbackProvider();
        }
        throw new IllegalStateException("ai.provider.type desconhecido: " + type);
    }
}
