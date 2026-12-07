package org.example.sclab6.user.telemetry;

import io.grpc.ForwardingServerCallListener;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import org.slf4j.MDC;

public class GrpcMdcServerInterceptor implements ServerInterceptor {

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call,
            Metadata headers,
            ServerCallHandler<ReqT, RespT> next
    ) {
        SpanContext ctx = Span.current().getSpanContext();
        String traceId = ctx.isValid() ? ctx.getTraceId() : "0";
        String spanId = ctx.isValid() ? ctx.getSpanId() : "0";
        putMdc(traceId, spanId);
        ServerCall.Listener<ReqT> delegate = next.startCall(call, headers);
        return new ForwardingServerCallListener.SimpleForwardingServerCallListener<>(delegate) {
            @Override
            public void onMessage(ReqT message) {
                putMdc(traceId, spanId);
                try {
                    super.onMessage(message);
                } finally {
                    clearMdc();
                }
            }

            @Override
            public void onHalfClose() {
                putMdc(traceId, spanId);
                try {
                    super.onHalfClose();
                } finally {
                    clearMdc();
                }
            }

            @Override
            public void onComplete() {
                clearMdc();
                super.onComplete();
            }

            @Override
            public void onCancel() {
                clearMdc();
                super.onCancel();
            }
        };
    }

    private void putMdc(String traceId, String spanId) {
        MDC.put("trace_id", traceId);
        MDC.put("span_id", spanId);
    }

    private void clearMdc() {
        MDC.remove("trace_id");
        MDC.remove("span_id");
    }
}
