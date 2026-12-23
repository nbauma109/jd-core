/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.junit.Test;

import java.util.List;

/**
 * Verifies that records preserve declared static fields (and do not leak synthetic
 * {@code $assertionsDisabled} assignments into their static initializer), while still
 * omitting record component instance fields.
 */
public class RecordStaticFieldAssertTest extends AbstractJdTest {

    private String roundTripSame(String name, String source) throws Exception {
        String printed = null;

        for (String compiler : new String[] {"javac", "ecj", "ecj-build"}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);
            List<String> errors = switch (compiler) {
                case "javac" -> CompilerUtil.compileWithJavac("17", original, file);
                case "ecj" -> CompilerUtil.compileWithEclipse("17", original, file);
                default -> CompilerUtil.compileWithEclipseDiscardingUnusedValues("17", original, file);
            };

            assertEquals(compiler + " compile original", List.of(), errors);

            printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            assertFalse(compiler + "\n" + printed, printed.contains("Decompilation failed"));
            assertFalse(compiler + "\n" + printed, printed.contains("$assertionsDisabled"));

            InMemoryClassLoader rebuilt = new InMemoryClassLoader();
            assertTrue(compiler + "\n" + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));

            Object expected = original.findClassByInternalName(name).getMethod("run").invoke(null);
            Object actual = rebuilt.findClassByInternalName(name).getMethod("run").invoke(null);
            assertEquals(compiler + "\n" + printed, expected, actual);
        }
        return printed;
    }

    @Test
    public void testRecordWithStaticFieldLambdaAndCompactConstructorAssert() throws Exception {
        String source = """
                import java.util.ArrayList;
                import java.util.List;
                import java.util.function.Function;

                public record TaskRecord(String name, boolean cancellable, boolean cancelled) {
                    public static final List<String> FIELDS = new ArrayList<>();
                    public static final Function<String, TaskRecord> PARSER =
                            s -> new TaskRecord(s, true, false);

                    static {
                        FIELDS.add("name");
                        FIELDS.add("cancellable");
                        FIELDS.add("cancelled");
                    }

                    public TaskRecord {
                        assert cancellable || !cancelled : "uncancellable task cannot be cancelled";
                    }

                    public static Object run() {
                        TaskRecord rec = PARSER.apply("job");
                        return rec.name() + ":" + rec.cancellable() + ":" + rec.cancelled() + ":" + FIELDS;
                    }
                }
                """;
        String printed = roundTripSame("TaskRecord", source);
        assertTrue(printed, printed.contains("PARSER"));
        assertTrue(printed, printed.contains("FIELDS"));
        assertTrue(printed, printed.contains("assert "));
    }

    @Test
    public void testRecordWithOnlyAssertInCompactConstructor() throws Exception {
        String source = """
                public record PositivePair(int a, int b) {
                    public PositivePair {
                        assert a >= 0 && b >= 0 : "negative";
                    }

                    public static Object run() {
                        PositivePair p = new PositivePair(3, 4);
                        return p.a() + ":" + p.b();
                    }
                }
                """;
        String printed = roundTripSame("PositivePair", source);
        assertTrue(printed, printed.contains("assert "));
    }
}
