package br.org.educacao.knowledge.ingestion.domain.model;

import java.util.Set;

public final class FailureCode {

    public static final String NOT_ELIGIBLE = "NOT_ELIGIBLE";
    public static final String REVOKED = "REVOKED";
    public static final String CHECKSUM_MISMATCH = "CHECKSUM_MISMATCH";
    public static final String CONTENT_UNAVAILABLE = "CONTENT_UNAVAILABLE";
    public static final String CONTENT_TOO_LARGE = "CONTENT_TOO_LARGE";
    public static final String UNSUPPORTED_FORMAT = "UNSUPPORTED_FORMAT";
    public static final String CORRUPT_FILE = "CORRUPT_FILE";
    public static final String EMPTY_DOCUMENT = "EMPTY_DOCUMENT";
    public static final String EMBEDDING_FAILED = "EMBEDDING_FAILED";
    public static final String EDUCATION_UNAVAILABLE = "EDUCATION_UNAVAILABLE";

    private static final Set<String> RETRYABLE = Set.of(
            CONTENT_UNAVAILABLE, EMBEDDING_FAILED, EDUCATION_UNAVAILABLE);

    private FailureCode() {
    }

    public static boolean isRetryable(String code) {
        return code != null && RETRYABLE.contains(code);
    }
}
