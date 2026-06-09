package com.example.repro;

import com.fasterxml.jackson.databind.JavaType;
import org.junit.jupiter.api.Test;
import org.springframework.core.GenericTypeResolver;
import org.springframework.core.MethodParameter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;

import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins down the EXACT mechanism, isolating each layer Spring MVC uses to pick the Jackson
 * target type for a {@code @RequestBody}.
 *
 * <p>Finding: the generic core ({@link GenericTypeResolver}) resolves the body CORRECTLY to
 * {@code Item}. The wrong {@code String} is produced by the Jackson converter's OWN
 * type-variable resolution ({@code AbstractJackson2HttpMessageConverter#getJavaType}), which
 * walks the controller's interfaces and matches the shared type-variable NAME {@code I} against
 * the first interface that declares it — the search interface, where {@code I = String}.
 *
 * <p>=> This is NOT issue #28904 (that one is {@code GenericTypeResolver}'s bounds fallback).
 */
class ResolutionMechanismTest {

    /** The inherited default method {@code create(I body)} — erased param type is Object. */
    private static MethodParameter createBodyParam(Class<?> controller) throws Exception {
        Method create = controller.getMethod("create", Object.class);
        return new MethodParameter(create, 0);
    }

    /** Subclass only to expose the protected {@code getJavaType(Type, Class)} hook. */
    private static final class ExposedConverter extends MappingJackson2HttpMessageConverter {
        JavaType resolve(Type type, Class<?> contextClass) {
            return getJavaType(type, contextClass);
        }
    }

    @Test
    void genericCoreResolvesBodyCorrectly_butJacksonConverterLeaksToString() throws Exception {
        MethodParameter mp = createBodyParam(BuggyItemController.class);

        Type generic = mp.getGenericParameterType();
        assertThat(generic).isInstanceOf(TypeVariable.class);
        TypeVariable<?> tv = (TypeVariable<?>) generic;
        System.out.println("[diag] create() body generic type        = " + generic
                + "  (name='" + tv.getName() + "', declaredBy=" + tv.getGenericDeclaration() + ")");

        // LAYER 1a — GenericTypeResolver#resolveParameterType(MethodParameter, Class).
        // Keeps the method-parameter context (declaring interface WithCreate) -> CORRECT.
        Class<?> viaParam = GenericTypeResolver.resolveParameterType(createBodyParam(BuggyItemController.class),
                BuggyItemController.class);
        System.out.println("[diag] LAYER1a resolveParameterType       = " + viaParam.getName());
        assertThat(viaParam)
                .as("resolveParameterType keeps the method context and is CORRECT -> NOT #28904")
                .isEqualTo(Item.class);

        // LAYER 1b — GenericTypeResolver#resolveType(Type, Class). THIS is the exact call made by
        // AbstractJackson2HttpMessageConverter#getJavaType in spring-web 6.2.x. Given only the bare
        // TypeVariable "I" + the controller, it matches "I" BY NAME against the controller's
        // interfaces and returns the search interface's binding -> String. THE BUG.
        java.lang.reflect.Type viaType = GenericTypeResolver.resolveType(generic, BuggyItemController.class);
        System.out.println("[diag] LAYER1b resolveType (Jackson path) = " + viaType);
        assertThat(viaType)
                .as("resolveType(Type,Class) loses the method context and leaks String from WithSearch<String,..>")
                .isEqualTo(String.class);

        // LAYER 2 — the real converter end-to-end: getJavaType(type, contextClass) -> JavaType.
        JavaType buggy = new ExposedConverter().resolve(generic, BuggyItemController.class);
        System.out.println("[diag] LAYER2 Jackson getJavaType (BUGGY) = " + buggy);
        assertThat(buggy.getRawClass())
                .as("THE BUG: the Jackson converter resolves create's body to String, "
                        + "leaked by NAME from WithSearch<String, Item>")
                .isEqualTo(String.class);
    }

    @Test
    void okController_jacksonConverterResolvesToItem() throws Exception {
        Type generic = createBodyParam(OkItemController.class).getGenericParameterType();
        JavaType ok = new ExposedConverter().resolve(generic, OkItemController.class);
        System.out.println("[diag] OK Jackson getJavaType             = " + ok);
        assertThat(ok.getRawClass())
                .as("no competing interface declares I -> body resolves to the real entity")
                .isEqualTo(Item.class);
    }

    /**
     * The crux distinguishing this from #28904: BOTH {@code I}s are fully bound to a CONCRETE
     * type (String and Item) — there is never any "fallback to bounds". They only share the
     * NAME "I", and they are distinct {@code TypeVariable} instances in Java.
     */
    @Test
    void theTwoTypeVariablesAreDistinctInJava_onlyTheNameIsShared() {
        TypeVariable<?> searchI = com.example.repro.ascore.WithSearch.class.getTypeParameters()[0];
        TypeVariable<?> createI = com.example.repro.ascore.WithCreate.class.getTypeParameters()[0];

        System.out.println("[diag] WithSearch type var : name='" + searchI.getName()
                + "' decl=" + searchI.getGenericDeclaration());
        System.out.println("[diag] WithCreate type var : name='" + createI.getName()
                + "' decl=" + createI.getGenericDeclaration());

        assertThat(searchI.getName()).isEqualTo("I");
        assertThat(createI.getName()).isEqualTo("I");
        assertThat(searchI).isNotEqualTo(createI);
        assertThat(searchI.getGenericDeclaration()).isNotEqualTo(createI.getGenericDeclaration());
    }
}
