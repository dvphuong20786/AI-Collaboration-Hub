package com.dunggio.gametranslate;

import com.sun.source.util.JavacTask;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

// Parse toàn bộ Java Android mà không cần android.jar, để CI PR bắt được
// file nguồn bị cắt cụt trước khi cho phép merge/build APK.
public final class JavaSourceSyntaxTest {
    private JavaSourceSyntaxTest() {}

    public static void main(String[] args) throws Exception {
        if (args.length == 0) throw new AssertionError("Thiếu danh sách nguồn Java");
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new AssertionError("Cần JDK có javac");
        List<Path> paths = new ArrayList<>();
        Arrays.stream(args).forEach(arg -> paths.add(Path.of(arg)));
        DiagnosticCollector<JavaFileObject> reports = new DiagnosticCollector<>();
        try (StandardJavaFileManager manager = compiler.getStandardFileManager(
                reports, null, java.nio.charset.StandardCharsets.UTF_8)) {
            Iterable<? extends JavaFileObject> sources = manager.getJavaFileObjectsFromPaths(paths);
            JavacTask task = (JavacTask) compiler.getTask(null, manager, reports,
                    List.of("-proc:none"), null, sources);
            task.parse();
        }
        for (Diagnostic<? extends JavaFileObject> report : reports.getDiagnostics()) {
            if (report.getKind() == Diagnostic.Kind.ERROR) {
                throw new AssertionError("Java source syntax: " + report);
            }
        }
        System.out.println("Parsed Android Java source files: " + paths.size());
    }
}
