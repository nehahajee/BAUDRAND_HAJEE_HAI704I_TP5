package hai704i.onboarding;

/** Bounded retry with growing delays. */
final class Retry {
    private Retry() { }

    private static final long[] DELAYS_MS = { 500, 1000 };

    /**
     * At most 3 attempts. Wait 500 ms then 1000 ms.
     * Retry only on ServiceUnreachable or on a 5xx ServiceRefused.
     */
    static void run(Runnable action) {
        for (int attempt = 0; ; attempt++) {
            try {
                action.run();
                return;
            } catch (ServiceUnreachable | ServiceRefused e) {
                // A 4xx is a refusal: retrying would give the same answer
                boolean transientFailure = e instanceof ServiceUnreachable
                        || ((ServiceRefused) e).status() >= 500;
                if (!transientFailure || attempt == DELAYS_MS.length) {
                    throw e;
                }
                sleep(DELAYS_MS[attempt]);
            }
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("retry interrupted", e);
        }
    }
}
