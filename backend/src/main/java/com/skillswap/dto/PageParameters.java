package com.skillswap.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import java.util.Set;

public record PageParameters(@Min(0) int page, @Min(1) @Max(100) int size,
                             @NotBlank String sort, Sort.Direction direction) {
    public PageRequest toPageRequest(Set<String> allowedSorts) {
        if (!allowedSorts.contains(sort)) throw new IllegalArgumentException("Unsupported sort property");
        return PageRequest.of(page, size, Sort.by(direction == null ? Sort.Direction.ASC : direction, sort)
            .and(sort.equals("id") ? Sort.unsorted() : Sort.by("id")));
    }
}

