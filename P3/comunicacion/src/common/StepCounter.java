package common;

import java.util.function.LongSupplier;

/** Contabiliza movimientos confirmados y muestrea su velocidad cada segundo. */
public final class StepCounter {
    private static final long NANOS_PER_SECOND = 1_000_000_000L;
    private final LongSupplier clock;
    private long steps;
    private long sampleSteps;
    private long sampleStarted;
    private double stepsPerSecond;
    private boolean started;

    public StepCounter() {
        this(System::nanoTime);
    }

    public StepCounter(LongSupplier clock) {
        this.clock = clock;
    }

    public synchronized void reset() {
        steps = 0;
        sampleSteps = 0;
        sampleStarted = 0;
        stepsPerSecond = 0;
        started = false;
    }

    public synchronized void start() {
        if (!started) {
            sampleStarted = clock.getAsLong();
            started = true;
        }
    }

    public synchronized void recordStep() {
        start();
        steps++;
        updateRate();
    }

    public synchronized long getSteps() {
        return steps;
    }

    public synchronized double getStepsPerSecond() {
        if (started) {
            updateRate();
        }
        return stepsPerSecond;
    }

    private void updateRate() {
        long now = clock.getAsLong();
        long elapsed = now - sampleStarted;
        if (elapsed >= NANOS_PER_SECOND) {
            stepsPerSecond = (steps - sampleSteps) * (double) NANOS_PER_SECOND / elapsed;
            sampleSteps = steps;
            sampleStarted = now;
        }
    }
}
