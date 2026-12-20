package com.makerverse.platform.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RequestValidationApiTest {
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new RequestFixture())
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new RequestTraceFilter())
                .build();
    }

    @Test
    void malformedJsonReturnsSafeValidationProblemWithTraceId() throws Exception {
        String privateInput = "private-input-sentinel";
        mvc.perform(post("/api/v1/test/validated-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + privateInput + "\", broken"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail").value("Correct the highlighted fields and try again."))
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors").isArray())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(privateInput))));
    }

    @Test
    void beanValidationReturnsSafeFieldPointerAndTraceId() throws Exception {
        mvc.perform(post("/api/v1/test/validated-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("/name"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("INVALID_VALUE"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("Enter a valid value."))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void nestedCollectionValidationReturnsSeparateJsonPointerIndexToken() throws Exception {
        mvc.perform(post("/api/v1/test/nested-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"name\":\" \"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("/items/0/name"));
    }

    @Test
    void jsonPointerEscapesTildeAndSlashWithinTokens() {
        assertEquals("/a~0b/0/c~1d", ApiExceptionHandler.toJsonPointer("a~b[0].c/d"));
    }

    @Test
    void independentFieldErrorsAreDeduplicatedAndSortedByUnicodeScalarPointer() throws Exception {
        mvc.perform(post("/api/v1/test/multiple-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"zeta\":\"\",\"alpha\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(2))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("/alpha"))
                .andExpect(jsonPath("$.fieldErrors[1].field").value("/zeta"));
        assertEquals(-1, ApiExceptionHandler.compareUnicodeScalars("/\uE000", "/\uD800\uDC00"));
    }

    @Test
    void unknownStudioEnumReturnsSafeValidationProblemWithTraceId() throws Exception {
        mvc.perform(post("/api/v1/test/studio-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studio\":\"UNKNOWN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors").isArray())
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("UNKNOWN"))));
    }

    @RestController
    static class RequestFixture {
        @PostMapping("/api/v1/test/validated-requests")
        void accept(@Valid @RequestBody ValidatedRequest request) {
        }

        @PostMapping("/api/v1/test/studio-requests")
        void acceptStudio(@RequestBody StudioRequest request) {
        }

        @PostMapping("/api/v1/test/nested-requests")
        void acceptNested(@Valid @RequestBody NestedRequest request) {
        }

        @PostMapping("/api/v1/test/multiple-requests")
        void acceptMultiple(@Valid @RequestBody MultipleRequest request) {
        }
    }

    record ValidatedRequest(@NotBlank String name) {
    }

    record StudioRequest(StudioType studio) {
    }

    record NestedRequest(List<@Valid NestedItem> items) {
    }

    record MultipleRequest(@NotBlank @Size(min = 2) String zeta,
                           @NotBlank @Size(min = 2) String alpha) {
    }

    record NestedItem(@NotBlank String name) {
    }

    enum StudioType {
        PAPER, BOOK, BRICK
    }
}
