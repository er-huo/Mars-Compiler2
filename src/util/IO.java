package util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class IO {
    private static boolean testMode = false;
    private static Path testSrcPath = null;

    public enum Type {
        TOKEN("token"),
        AST("ast"),
        IR("ir"),
        TARGET("target"),
        LOG("log"),
        REPORT("report"),
        ERROR("error");

        private final String directory;

        Type(String directory) {
            this.directory = directory;
        }

        public String directory() {
            return directory;
        }
    }

    public static void write(Path path, String content) throws IOException {
        Path target = path.isAbsolute()
                ? path.normalize()
                : Paths.get("output").resolve(path).normalize();
        Files.createDirectories(target.getParent());
        Files.writeString(target, content, StandardCharsets.UTF_8);
    }

    public static void directWrite(Path path, String content) throws IOException {
        Files.writeString(path, content, StandardCharsets.UTF_8);
    }

    public static void configure(boolean testMode, Path srcPath) {
        IO.testMode = testMode;
        IO.testSrcPath = srcPath;
    }

    public static void write(IO.Type type, String content) throws IOException {
        Path target;
        if (testMode && testSrcPath != null) {
            Path typeDir = Paths.get("test").resolve(type.directory());
            Files.createDirectories(typeDir);
            Path parent = testSrcPath.getParent();
            String baseName;
            if (parent != null && parent.getFileName() != null) {
                baseName = parent.getFileName().toString();
            } else {
                String fileName = testSrcPath.getFileName().toString();
                int dot = fileName.lastIndexOf('.');
                baseName = dot >= 0 ? fileName.substring(0, dot) : fileName;
            }
            target = typeDir.resolve(baseName + ".txt");
        } else {
            Path outputRoot = Paths.get("output");
            Path typeDir = outputRoot.resolve(type.directory());
            Files.createDirectories(typeDir);
            String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            target = typeDir.resolve(type.directory() + "_" + time + ".txt");
        }
        Files.writeString(target, content, StandardCharsets.UTF_8);
    }
}
