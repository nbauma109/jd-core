/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 */

package org.jd.core.v1;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;

final class UpstreamTestReports {
    private UpstreamTestReports() {}

    /** A successful Maven invocation is not sufficient if Surefire silently runs no tests. */
    static void verifyExecutedTests(Path directory) throws IOException {
        verifyExecutedTests(directory, List.of());
    }

    /**
     * Tests which a dependency module ran ('-am') do not stand for the ones of the modules which were asked for ('-pl'): each of
     * these which has test sources must have executed some. Without such modules, the tests of the directory are counted.
     */
    static void verifyExecutedTests(Path directory, List<String> requestedModules) throws IOException {
        List<Path> scopes = new ArrayList<>();

        for (String module : requestedModules) {
            Path moduleDirectory = directory.resolve(module);

            if (hasTestSources(moduleDirectory)) {
                scopes.add(moduleDirectory);
            }
        }
        if (requestedModules.isEmpty()) {
            scopes.add(directory);
        } else if (scopes.isEmpty()) {
            throw new IOException("None of the modules " + requestedModules + " has test sources in " + directory);
        }

        long total = 0;

        for (Path scope : scopes) {
            long executed = countExecutedTests(scope);

            if (executed <= 0) {
                throw new IOException("Maven succeeded without executing any tests in " + scope);
            }
            total += executed;
        }
        System.out.println("Verified " + total + " executed upstream tests in " + directory);
    }

    /**
     * @return true if the module has test classes, which Surefire runs by default: 'Test*.java', '*Test.java', '*Tests.java' and '*TestCase.java',
     *         in 'src/test' or in a directory 'test' of the module (a module which only compiles an empty class does not run tests)
     */
    private static boolean hasTestSources(Path module) throws IOException {
        if (!Files.isDirectory(module)) {
            return false;
        }
        try (Stream<Path> paths = Files.walk(module)) {
            return paths.filter(path -> isTestClassName(path.getFileName().toString())).map(module::relativize)
                    .anyMatch(path -> path.startsWith("test") || path.startsWith(Path.of("src", "test")));
        }
    }

    private static boolean isTestClassName(String fileName) {
        return fileName.endsWith(".java") && (fileName.startsWith("Test") || fileName.endsWith("Test.java")
                || fileName.endsWith("Tests.java") || fileName.endsWith("TestCase.java"));
    }

    /** @return the tests which the reports below the directory count as executed; a failure or an error in any of them is fatal */
    private static long countExecutedTests(Path directory) throws IOException {
        long executed = 0;
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path report : paths.filter(Files::isRegularFile)
                    .filter(path -> path.getParent().getFileName().toString().equals("surefire-reports"))
                    .filter(path -> path.getFileName().toString().startsWith("TEST-") && path.toString().endsWith(".xml"))
                    .toList()) {
                try {
                    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                    Element suite = factory.newDocumentBuilder().parse(report.toFile()).getDocumentElement();
                    long tests = Long.parseLong(suite.getAttribute("tests"));
                    long skipped = suite.hasAttribute("skipped") ? Long.parseLong(suite.getAttribute("skipped")) : 0;
                    if (Long.parseLong(suite.getAttribute("failures")) != 0 || Long.parseLong(suite.getAttribute("errors")) != 0) {
                        throw new IOException("Failed tests in " + report);
                    }
                    executed += tests - skipped;
                } catch (javax.xml.parsers.ParserConfigurationException | org.xml.sax.SAXException | NumberFormatException e) {
                    throw new IOException("Cannot verify test report " + report, e);
                }
            }
        }
        return executed;
    }

}
