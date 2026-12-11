package br.org.educacao.education.path.domain.model;

import java.net.URI;

/**
 * Link de portfólio validado por formato, sem fetch arbitrário (sem SSRF):
 * só https, sem credenciais na URL, sem host local ou IP privado/link-local.
 * A URL nunca é buscada pelo servidor.
 */
public record PortfolioUrl(String value) {

    public PortfolioUrl {
        if (value == null || value.isBlank() || value.length() > 500) {
            throw new IllegalArgumentException("URL de portfólio inválida");
        }
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("URL de portfólio inválida");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo() != null
                || uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("URL de portfólio deve ser https sem credenciais");
        }
        String host = uri.getHost().toLowerCase();
        if (host.equals("localhost") || host.endsWith(".localhost")
                || isPrivateOrLoopbackIp(host)) {
            throw new IllegalArgumentException("URL de portfólio não pode apontar para rede local");
        }
    }

    private static boolean isPrivateOrLoopbackIp(String host) {
        String[] parts = host.split("\\.");
        if (parts.length == 4) {
            try {
                int[] octets = new int[4];
                for (int i = 0; i < 4; i++) {
                    octets[i] = Integer.parseInt(parts[i]);
                    if (octets[i] < 0 || octets[i] > 255) {
                        return false;
                    }
                }
                if (octets[0] == 10 || octets[0] == 127) {
                    return true;
                }
                if (octets[0] == 172 && octets[1] >= 16 && octets[1] <= 31) {
                    return true;
                }
                if (octets[0] == 192 && octets[1] == 168) {
                    return true;
                }
                if (octets[0] == 169 && octets[1] == 254) {
                    return true;
                }
                return false;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return host.equals("::1") || host.equals("[::1]");
    }
}
