package com.bootinternals.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.RequiredArgsConstructor;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.time.Instant;

/**
 * ApiResponseWrapper — wraps every @RestController response body in a
 * standard envelope using ResponseBodyAdvice.
 *
 * INTERVIEW KEY POINTS:
 *  1. ResponseBodyAdvice is called AFTER the controller returns, BEFORE serialisation.
 *  2. @RestControllerAdvice = @ControllerAdvice + @ResponseBody.
 *  3. supports() lets you narrow which responses are wrapped (by type, annotation, etc.).
 *  4. Alternative approach: use a custom HttpMessageConverter or AOP @Around.
 *  5. Can be disabled per-controller by checking the handler type in supports().
 */
@RestControllerAdvice(basePackages = "com.bootinternals.controller")
public class ApiResponseWrapper implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType,
                            Class<? extends HttpMessageConverter<?>> converterType) {
        // Wrap all responses except those already wrapped
        return !ApiEnvelope.class.isAssignableFrom(returnType.getParameterType());
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType,
                                  MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        return new ApiEnvelope<>(true, body, null);
    }

    // ------------------------------------------------------------------
    // Envelope POJO
    // ------------------------------------------------------------------

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ApiEnvelope<T>(boolean success, T data, String error) {}
}
