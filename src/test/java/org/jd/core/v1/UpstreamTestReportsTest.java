package org.jd.core.v1;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class UpstreamTestReportsTest {
    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    private Path report(String attributes) throws IOException {
        Path root = temporary.getRoot().toPath();
        Path reports = Files.createDirectories(root.resolve("module/target/surefire-reports"));
        Files.writeString(reports.resolve("TEST-example.xml"), "<testsuite " + attributes + " />");
        return root;
    }

    @Test
    public void acceptsExecutedTestsInReactorModule() throws IOException {
        UpstreamTestReports.verifyExecutedTests(report("tests='2' skipped='1' failures='0' errors='0'"));
    }

    @Test(expected = IOException.class)
    public void rejectsMissingReports() throws IOException {
        UpstreamTestReports.verifyExecutedTests(temporary.getRoot().toPath());
    }

    @Test(expected = IOException.class)
    public void rejectsAllSkipped() throws IOException {
        UpstreamTestReports.verifyExecutedTests(report("tests='2' skipped='2' failures='0' errors='0'"));
    }

    @Test(expected = IOException.class)
    public void rejectsIgnoredFailures() throws IOException {
        UpstreamTestReports.verifyExecutedTests(report("tests='2' skipped='0' failures='1' errors='0'"));
    }

    private void report(String module, String attributes) throws IOException {
        Path reports = Files.createDirectories(temporary.getRoot().toPath().resolve(module).resolve("target/surefire-reports"));
        Files.writeString(reports.resolve("TEST-example.xml"), "<testsuite " + attributes + " />");
    }

    private void sources(String module, String directory) throws IOException {
        sources(module, directory, "ExampleTest.java");
    }

    private void sources(String module, String directory, String fileName) throws IOException {
        Files.writeString(Files.createDirectories(temporary.getRoot().toPath().resolve(module).resolve(directory)).resolve(fileName), "class Example {}");
    }

    @Test
    public void acceptsTestsExecutedInTheRequestedModules() throws IOException {
        sources("library-tests", "src/test/java");
        sources("other-tests", "test");
        sources("library-java9", "src/main/java");
        // a module which only compiles an empty class, as 'log4j-core-java9' does, runs no test
        sources("library-empty", "src/test/java", "Dummy.java");
        report("library-tests", "tests='2' skipped='0' failures='0' errors='0'");
        report("other-tests", "tests='1' skipped='0' failures='0' errors='0'");
        // a module without tests of its own needs no report
        UpstreamTestReports.verifyExecutedTests(temporary.getRoot().toPath(), List.of("library-java9", "library-empty", "library-tests", "other-tests"));
    }

    @Test(expected = IOException.class)
    public void testsOfADependencyDoNotStandForTheRequestedModule() throws IOException {
        sources("library-tests", "src/test/java");
        report("dependency", "tests='5' skipped='0' failures='0' errors='0'");
        UpstreamTestReports.verifyExecutedTests(temporary.getRoot().toPath(), List.of("library-tests"));
    }

    @Test(expected = IOException.class)
    public void rejectsRequestedModulesWithoutTestSources() throws IOException {
        sources("library-java9", "src/main/java");
        report("dependency", "tests='5' skipped='0' failures='0' errors='0'");
        UpstreamTestReports.verifyExecutedTests(temporary.getRoot().toPath(), List.of("library-java9"));
    }
}
