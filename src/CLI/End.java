package CLI;

import util.IO;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class End {
    private final CompileSession session;
    private boolean permit = true;
    private long startNanos = -1L;

    public End(CompileSession session) {
        this.session = session;
    }

    public CompileSession getSession() {
        return session;
    }

    public void run() throws IOException {
        if (permit()) {
            startNanos = System.nanoTime();
            start();
            try {
                work();
            } finally {
                finish();
            }
        }
    }

    public void start() {
        session.getLog().log(buildStageLine("START", null));
    }

    public void finish() {
        session.getLog().log(buildStageLine("FINISH", formatElapsedTime()));
    }

    public void work() throws IOException {
        System.err.println("You need to override work function in " + getClass().getName() + "!!!");
    }

    public boolean permit() {
        return permit;
    }

    public void log(Object o) {
        getSession().getLog().log(o.toString());
    }

    public void dump(IO.Type type, Object o) throws IOException {
        IO.write(type, o.toString());
    }

    public void setPermit(boolean permit) {
        this.permit = permit;
    }

    private String buildStageLine(String stage, String extra) {
        String name = getClass().getSimpleName();
        StringBuilder sb = new StringBuilder();
        sb.append('[').append(name).append("] ").append(stage);
        if (extra != null && !extra.trim().isEmpty()) {
            sb.append(" | ").append(extra);
        }
        return sb.toString();
    }

    private String formatElapsedTime() {
        if (startNanos < 0) {
            return "elapsed=unknown";
        }

        long elapsedNanos = System.nanoTime() - startNanos;
        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(elapsedNanos);
        long seconds = elapsedMillis / 1000;
        long millis = elapsedMillis % 1000;

        if (seconds > 0) {
            return String.format("elapsed=%d.%03ds", seconds, millis);
        }
        return String.format("elapsed=%d ms", elapsedMillis);
    }
}
