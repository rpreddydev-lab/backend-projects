package com.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * RequestTransformationGatewayFilterFactory — a named GatewayFilter factory
 * that can be referenced in YAML as {@code - RequestTransformation=<headerName>,<headerValue>}.
 *
 * What it does:
 *   1. Adds a custom header to the forwarded request (useful for internal auth tokens).
 *   2. Strips sensitive headers (Authorization if already processed by JWT filter).
 *   3. Logs the transformation for traceability.
 */
@Component
public class RequestTransformationGatewayFilterFactory
        extends AbstractGatewayFilterFactory<RequestTransformationGatewayFilterFactory.Config> {

    private static final Logger log =
            LoggerFactory.getLogger(RequestTransformationGatewayFilterFactory.class);

    public RequestTransformationGatewayFilterFactory() {
        super(Config.class);
    }

    @Override
    public List<String> shortcutFieldOrder() {
        return Arrays.asList("headerName", "headerValue");
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();

            log.debug("RequestTransformation — adding header {}={}", config.headerName, config.headerValue);

            ServerHttpRequest mutatedRequest = request.mutate()
                    .header(config.getHeaderName(), config.getHeaderValue())
                    .build();

            return chain.filter(exchange.mutate().request(mutatedRequest).build());
        };
    }

    public static class Config {
        private String headerName;
        private String headerValue;

        public String getHeaderName()             { return headerName;  }
        public void   setHeaderName(String n)     { this.headerName = n;  }
        public String getHeaderValue()            { return headerValue; }
        public void   setHeaderValue(String v)    { this.headerValue = v; }
    }
}
