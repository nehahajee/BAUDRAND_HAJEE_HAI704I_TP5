package hai704i.onboarding;

/** Bounded retry with growing delays. */
final class Retry {
    private Retry() { }

    /**
     * At most 3 attempts. Wait 500 ms then 1000 ms.
     * Retry only on ServiceUnreachable or on a 5xx ServiceRefused.
     */
    static void run(Runnable action) {
        // TODO 3B: for now a single attempt
        action.run();
    }
}
