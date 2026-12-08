package org.jd.core.v1;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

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
}
