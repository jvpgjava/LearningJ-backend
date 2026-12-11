package br.org.educacao.identity.shared.application.port.out;

import java.util.List;

public record PageResult<T>(List<T> items, long total, int page, int size) {
}
