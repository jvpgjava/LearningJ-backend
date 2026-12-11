package br.org.educacao.gateway.bff;

/**
 * Validação de returnUrl do login: só caminhos relativos no mesmo host.
 * Qualquer coisa que possa virar open redirect (URL absoluta, esquema,
 * host relativo {@code //}, barra invertida, caracteres de controle)
 * é rejeitada.
 */
public final class ReturnUrlValidator {

    private ReturnUrlValidator() {
    }

    public static boolean isValid(String returnUrl) {
        if (returnUrl == null || returnUrl.isBlank()) {
            return false;
        }
        if (!returnUrl.startsWith("/")) {
            return false;
        }
        if (returnUrl.startsWith("//") || returnUrl.startsWith("/\\")) {
            return false;
        }
        for (int i = 0; i < returnUrl.length(); i++) {
            char c = returnUrl.charAt(i);
            if (c < 0x20 || c == 0x7f || c == '\\') {
                return false;
            }
        }
        return true;
    }
}
