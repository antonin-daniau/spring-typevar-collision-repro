package com.example.repro;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Reproduces the AsCore bug: a controller that combines a String-criteria search interface
 * with a create interface fails to deserialize the create @RequestBody, because the shared
 * type-variable name {@code I} gets resolved to {@code String}.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TypeVariableCollisionTest {

    private static final String JSON_BODY = "{\"name\":\"foo\"}";

    @Autowired
    MockMvc mockMvc;

    /**
     * CONTROL: create-only controller works. The body deserializes to {@code Item}
     * and the entity is echoed back. This is the expected behaviour everywhere.
     */
    @Test
    void createOnlyController_works() throws Exception {
        mockMvc.perform(post("/ok")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_BODY))
                .andExpect(result -> {
                    assertThat(result.getResponse().getStatus())
                            .as("create-only controller should accept the JSON object")
                            .isEqualTo(200);
                    assertThat(result.getResponse().getContentAsString()).contains("foo");
                });
    }

    /**
     * BUG: search+create controller rejects a perfectly valid JSON object.
     *
     * <p>EXPECTED (correct) behaviour: status 200 and the Item echoed back, exactly like
     * {@link #createOnlyController_works()}.
     *
     * <p>ACTUAL (buggy) behaviour on Spring Boot 3.5.7 / Spring Framework 6.2.x: status 400,
     * because Spring resolved the create @RequestBody to {@code java.lang.String} (leaked from
     * {@code WithSearch<String, ...>}) and Jackson cannot read a String from a START_OBJECT.
     *
     * <p>This test asserts the CURRENT (buggy) outcome so it stays green and pins the bug.
     * Flip the assertions to {@code isEqualTo(200)} / {@code contains("foo")} to turn it into a
     * failing reproducer suitable for a Spring Framework issue.
     */
    @Test
    void searchPlusCreateController_isBroken() throws Exception {
        MvcResult result = mockMvc.perform(post("/buggy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_BODY))
                .andReturn();

        int status = result.getResponse().getStatus();
        Exception ex = result.getResolvedException();

        System.out.println("[repro] /buggy status = " + status);
        System.out.println("[repro] /buggy resolvedException = " + ex);

        assertThat(status)
                .as("BUG: the search hierarchy pins I=String, so create's @RequestBody is read as String")
                .isEqualTo(400);
        assertThat(ex)
                .isNotNull()
                .hasMessageContaining("java.lang.String");
    }
}
