package com.example.repro.ascore;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * AsCore-like create interface.
 * Type variable {@code I} here plays the role of the @RequestBody ENTITY to create.
 *
 * <p>Note the type variable is *also* named {@code I}, exactly like {@link WithSearch}.
 * In pure Java these two {@code I} are independent {@code TypeVariable} instances.
 */
public interface WithCreate<I, O> {

    @PostMapping
    default O create(@RequestBody I body) {
        // The body should be deserialized as the entity type I (here: Item).
        @SuppressWarnings("unchecked")
        O out = (O) body;
        return out;
    }
}
