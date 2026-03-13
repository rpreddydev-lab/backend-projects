package com.grpc.interceptor;

import io.grpc.*;
import net.devh.boot.grpc.server.interceptor.GrpcGlobalServerInterceptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Server-side gRPC interceptor for logging every RPC call.
 *
 * Demonstrates:
 * - Intercepting all inbound RPC calls before they reach the service
 * - Extracting metadata (headers) from the gRPC context
 * - Timing RPC calls for basic metrics
 * - Proper error/status logging on completion
 */
@GrpcGlobalServerInterceptor
public class LoggingServerInterceptor implements ServerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(LoggingServerInterceptor.class);

    // Metadata key for a client-provided request ID (optional)
    public static final Metadata.Key<String> REQUEST_ID_KEY =
            Metadata.Key.of("x-request-id", Metadata.ASCII_STRING_MARSHALLER);

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call,
            Metadata headers,
            ServerCallHandler<ReqT, RespT> next) {

        String method = call.getMethodDescriptor().getFullMethodName();
        String requestId = headers.get(REQUEST_ID_KEY);
        long startNs = System.nanoTime();

        log.info("gRPC → {} [requestId={}]", method, requestId);

        ServerCall<ReqT, RespT> wrappedCall = new ForwardingServerCall.SimpleForwardingServerCall<>(call) {
            @Override
            public void close(Status status, Metadata trailers) {
                long durationMs = (System.nanoTime() - startNs) / 1_000_000;
                if (status.isOk()) {
                    log.info("gRPC ← {} OK [{}ms]", method, durationMs);
                } else {
                    log.warn("gRPC ← {} {} [{}ms] — {}", method, status.getCode(), durationMs, status.getDescription());
                }
                super.close(status, trailers);
            }
        };

        return next.startCall(wrappedCall, headers);
    }
}
