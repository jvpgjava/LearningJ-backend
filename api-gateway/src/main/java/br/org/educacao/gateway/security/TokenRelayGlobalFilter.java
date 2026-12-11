package br.org.educacao.gateway.security;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.ReactiveOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Token relay com escopo mínimo: sessões web BFF propagam o access token do
 * cliente autorizado; requisições bearer mobile passam adiante sem alteração.
 * Nunca expõe tokens ao JavaScript: a troca acontece só no servidor.
 */
@Component
public class TokenRelayGlobalFilter implements GlobalFilter, Ordered {

    private final ReactiveOAuth2AuthorizedClientService authorizedClientService;

    public TokenRelayGlobalFilter(ReactiveOAuth2AuthorizedClientService authorizedClientService) {
        this.authorizedClientService = authorizedClientService;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION) != null) {
            return chain.filter(exchange);
        }
        return exchange.getPrincipal()
                .cast(Authentication.class)
                .filter(auth -> auth instanceof OAuth2AuthenticationToken)
                .cast(OAuth2AuthenticationToken.class)
                .flatMap(auth -> authorizedClientService
                        .<OAuth2AuthorizedClient>loadAuthorizedClient(
                                auth.getAuthorizedClientRegistrationId(), auth.getName()))
                .map(OAuth2AuthorizedClient::getAccessToken)
                .map(token -> exchange.mutate()
                        .request(builder -> builder.header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + token.getTokenValue()))
                        .build())
                .defaultIfEmpty(exchange)
                .flatMap(chain::filter);
    }

    @Override
    public int getOrder() {
        return -90;
    }
}
