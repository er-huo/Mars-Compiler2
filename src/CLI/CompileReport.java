package CLI;

public class CompileReport {
    private final boolean dumpReport;

    public CompileReport(boolean dumpReport) {
        this.dumpReport = dumpReport;
    }

    public boolean shouldDump() {
        return dumpReport;
    }
}
