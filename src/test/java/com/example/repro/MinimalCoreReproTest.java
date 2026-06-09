package com.example.repro;

import org.junit.jupiter.api.Test;
import org.springframework.core.GenericTypeResolver;

import java.lang.reflect.Type;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The smallest possible reproducer: NO Spring MVC, NO Jackson, NO web layer — just
 * {@code spring-core}'s {@link GenericTypeResolver#resolveType(Type, Class)}, which is the exact
 * call {@code AbstractJackson2HttpMessageConverter#getJavaType} makes to pick the @RequestBody type.
 *
 * <p>Two unrelated interfaces both name their type variable {@code I}. A class binds them to two
 * DIFFERENT concrete types. Resolving {@code Create.I} against that class returns {@code Search}'s
 * binding ({@code String}) instead of {@code Long}, purely because the variables share the name.
 */
class MinimalCoreReproTest {

    interface Search<I, O> {
    }

    interface Create<I, O> {
        default O create(I body) {
            return null;
        }
    }

    // I = String for Search, I = Long for Create. Independent type variables in Java.
    static class Controller implements Search<String, Long>, Create<Long, Long> {
    }

    @Test
    void resolveType_leaksTheSiblingInterfacesBinding() throws Exception {
        // The TypeVariable "I" declared by Create#create(I).
        Type createBody = Create.class.getMethod("create", Object.class).getGenericParameterTypes()[0];

        Type resolved = GenericTypeResolver.resolveType(createBody, Controller.class);
        System.out.println("[min] resolved Create.I against Controller = " + resolved);

        // Correct answer is Long. Spring returns String (Search<String, ..>) -> the bug.
        assertThat(resolved)
                .as("BUG: Create's I resolves to Search's String because the type variables share the name 'I'")
                .isEqualTo(String.class);
    }
}
