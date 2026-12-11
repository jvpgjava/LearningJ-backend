package br.org.educacao.education.catalog.application.query;

import java.util.List;

public record PageResult<T>(List<T> items, long total, int page, int size) {

    public PageResult {
        if (page < 0) {
            throw new IllegalArgumentException("page não pode ser negativo");
        }
        if (size < 1 || size > 50) {
            throw new IllegalArgumentException("size entre 1 e 50");
        }
        if (total < 0) {
            throw new IllegalArgumentException("total não pode ser negativo");
        }
    }
}
