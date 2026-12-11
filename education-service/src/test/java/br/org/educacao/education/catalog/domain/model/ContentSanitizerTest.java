package br.org.educacao.education.catalog.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ContentSanitizerTest {

    private final ContentSanitizer sanitizer = new ContentSanitizer();

    @Test
    void removeScriptEIframe() {
        String cleaned = sanitizer.sanitize(
                "texto <script>alert(1)</script> e <iframe src=\"x\"></iframe> fim");
        assertFalse(cleaned.contains("<script"));
        assertFalse(cleaned.contains("<iframe"));
        assertTrue(cleaned.contains("texto"));
        assertTrue(cleaned.contains("fim"));
    }

    @Test
    void removeAtributoDeEvento() {
        String cleaned = sanitizer.sanitize("<p onclick=\"roubar()\">oi</p>");
        assertFalse(cleaned.contains("onclick"));
        assertTrue(cleaned.contains("oi"));
    }

    @Test
    void removeJavascriptHref() {
        String cleaned = sanitizer.sanitize("<a href=\"javascript:alert(1)\">clique</a>");
        assertFalse(cleaned.contains("javascript:"));
    }

    @Test
    void preservaMarkdownLegitimo() {
        String input = "# Título\n\nTexto com **negrito** e `código`.";
        assertEquals(input, sanitizer.sanitize(input));
    }

    @Test
    void nuloViraVazio() {
        assertEquals("", sanitizer.sanitize(null));
    }
}
