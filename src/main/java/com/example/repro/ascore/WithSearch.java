package com.example.repro.ascore;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * AsCore-like search interface.
 * Type variable {@code I} here plays the role of the SEARCH CRITERIA.
 */
public interface WithSearch<I, O> {

    @PostMapping("/search")
    default List<O> search(@RequestBody I criteria) {
        // Real impl would delegate to a service. Body is irrelevant for the repro.
        return List.of();
    }
}
