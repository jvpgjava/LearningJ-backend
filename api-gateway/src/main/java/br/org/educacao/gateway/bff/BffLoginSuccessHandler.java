package br.org.educacao.gateway.bff;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.server.WebFilterExchange;
import org.springframework.security.web.server.authentication.ServerAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Pós-login do BFF: redireciona para o returnUrl guardado na sessão por
 * GET /bff/login, quando válido; sem returnUrl, volta para {@code /}
 * (comportamento anterior). O returnUrl já foi validado no login e é
 * revalidado aqui; nada externo é aceito.
 */
@Component
public class BffLoginSuccessHandler implements ServerAuthenticationSuccessHandler {

    public static final String RETURN_URL_SESSION_ATTRIBUTE = "LEARNINGJ_RETURN_URL";

    @Override
    public Mono<Void> onAuthenticationSuccess(WebFilterExchange exchange,
                                              Authentication authentication) {
        ServerWebExchange webExchange = exchange.getExchange();
        return webExchange.getSession().flatMap(session -> {
            String returnUrl = session.getAttribute(RETURN_URL_SESSION_ATTRIBUTE);
            session.getAttributes().remove(RETURN_URL_SESSION_ATTRIBUTE);
            String target = ReturnUrlValidator.isValid(returnUrl) ? returnUrl : "/";
            webExchange.getResponse().setStatusCode(HttpStatus.FOUND);
            webExchange.getResponse().getHeaders().setLocation(URI.create(target));
            return webExchange.getResponse().setComplete();
        });
    }
}
