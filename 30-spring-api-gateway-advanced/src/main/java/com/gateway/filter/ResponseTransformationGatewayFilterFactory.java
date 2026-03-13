package com.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * ResponseTransformationGatewayFilterFactory — adds custom response headers.
 *
 * Unlike a ServerHttpResponseDecorator approach, this uses the simpler
 * beforeCommit hook to safely add headers before the response is written,
 * avoiding UnsupportedOperationException on empty/error responses.
 *
 * YAML usage: {@code - ResponseTransformation=X-Served-By,api-gateway}
 */
@Component
public class ResponseTransformationGatewayFilterFactory
        extends AbstractGatewayFilterFactory<ResponseTransformationGatewayFilterFactory.Config> {

    private static final Logger log =
            LoggerFactory.getLogger(ResponseTransformationGatewayFilterFactory.class);

    public ResponseTransformationGatewayFilterFactory() {
        super(Config.class);
    }

    @Override
    public List<String> shortcutFieldOrder() {
        return Arrays.asList("headerName", "headerValue");
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            exchange.getResponse().beforeCommit(() -> {
                try {
                    exchange.getResponse().getHeaders().set(config.getHeaderName(), config.getHeaderValue());
                    exchange.getResponse().getHeaders().set("X-Gateway-Version", "1.0.0");
                } catch (Exception e) {
                    log.debug("Could not add response headers (already committed): {}", e.getMessage());
                }
                return reactor.core.publisher.Mono.empty();
            });

            log.debug("ResponseTransformation registered for header {}={}", config.getHeaderName(), config.getHeaderValue());
            return chain.filter(exchange);
        };
    }

    public static class Config {
        private String headerName;
        private String headerValue;

        public String getHeaderName()          { return headerName;  }
        public void   setHeaderName(String n)  { this.headerName = n;  }
        public String getHeaderValue()         { return headerValue; }
        public void   setHeaderValue(String v) { this.headerValue = v; }
    }
}
