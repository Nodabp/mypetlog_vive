package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

/**
 * Resilience4j protection for Toss calls (design section 4.4).
 * <ul>
 *   <li>Every call type has its own circuit breaker. Transport errors, 5xx and 429 count as failures.</li>
 *   <li>Only the GET lookup is retried. Confirm and cancel POSTs are never retried automatically;
 *       their durable ledgers and reconciliation handle lost responses.</li>
 *   <li>Callers that write a ledger first take a {@link Permit} before the ledger write, so an open circuit
 *       rejects the request before anything is recorded.</li>
 * </ul>
 * Time limits come from the HttpURLConnection connect/read timeouts in {@link PaymentConfirmationGateway}.
 */
@Component
public class TossCallGuard {
    public enum Call {CONFIRM, LOOKUP, CANCEL}

    private final Map<Call, CircuitBreaker> breakers = new EnumMap<>(Call.class);
    private final Retry lookupRetry;

    public TossCallGuard() {
        var config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .permittedNumberOfCallsInHalfOpenState(2)
                .build();
        var registry = CircuitBreakerRegistry.of(config);
        for (var call : Call.values()) breakers.put(call, registry.circuitBreaker("toss-" + call.name().toLowerCase()));
        lookupRetry = Retry.of("toss-lookup", RetryConfig.<PaymentConfirmationGateway.Result>custom()
                .maxAttempts(3)
                .intervalFunction(IntervalFunction.ofExponentialBackoff(200, 2))
                .retryExceptions(IOException.class)
                .retryOnResult(result -> result != null && failure(result.status()))
                .build());
    }

    /** A single acquired circuit-breaker permission. Exactly one of {@link #call} or {@link #release} must follow. */
    public final class Permit {
        private final CircuitBreaker breaker;
        private boolean finished;
        private Permit(CircuitBreaker breaker) {this.breaker = breaker;}
        public synchronized void release() {if (!finished) {finished = true; breaker.releasePermission();}}
        private synchronized void finish() {if (finished) throw new IllegalStateException("permit already used"); finished = true;}
    }

    /** Returns null when the circuit is open. */
    public Permit tryAcquire(Call call) {
        var breaker = breakers.get(call);
        return breaker.tryAcquirePermission() ? new Permit(breaker) : null;
    }

    public Permit acquire(Call call) {
        var permit = tryAcquire(call);
        if (permit == null) throw new CustomException(ErrorCode.PAYMENT_PROVIDER_UNAVAILABLE);
        return permit;
    }

    /** Runs one provider request under an acquired permit, without retry. */
    public PaymentConfirmationGateway.Result call(Permit permit, Callable<PaymentConfirmationGateway.Result> request) throws Exception {
        permit.finish();
        long started = System.nanoTime();
        try {
            var result = request.call();
            long elapsed = System.nanoTime() - started;
            if (result == null || failure(result.status())) permit.breaker.onError(elapsed, TimeUnit.NANOSECONDS, new ProviderFailure(result == null ? -1 : result.status()));
            else permit.breaker.onSuccess(elapsed, TimeUnit.NANOSECONDS);
            return result;
        } catch (Exception exception) {
            permit.breaker.onError(System.nanoTime() - started, TimeUnit.NANOSECONDS, exception);
            throw exception;
        }
    }

    /** GET lookup: circuit breaker per attempt, up to 3 attempts with exponential backoff. */
    public PaymentConfirmationGateway.Result lookup(Callable<PaymentConfirmationGateway.Result> request) throws Exception {
        return Retry.decorateCallable(lookupRetry, () -> call(acquire(Call.LOOKUP), request)).call();
    }

    /** Exposed for operations metrics and tests. */
    public CircuitBreaker breaker(Call call) {return breakers.get(call);}

    private static boolean failure(int status) {return status >= 500 || status == 429;}

    private static final class ProviderFailure extends RuntimeException {
        ProviderFailure(int status) {super("Toss responded " + status, null, false, false);}
    }
}
