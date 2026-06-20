package CLI;

import java.nio.file.Path;

public class CompileSession {
    private CompileOptions options;
    private CompileLog log;
    private CompileReport report;

    public CompileSession(CompileOptions options) {
        this.options = options;
        this.log = new CompileLog(options.dumpLog());
        this.report = new CompileReport(options.dumpReport());

    }

    public CompileOptions getOptions() {
        return options;
    }

    public CompileLog getLog() {
        return log;
    }

    public CompileReport getReport() {
        return report;
    }

    // detail-getter
    public Path getSrcPath() {
        return getOptions().srcPath();
    }

    public Path getDstPath() {
        return getOptions().dstPath();
    }
}
