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
 * Verifies that when a compiler without debug info reuses a slot from an earlier loop variable
 * (such as a cached {@code array.length}) for a subsequent enhanced-for loop's synthetic variable,
 * removing the synthetic variable does not leave the earlier variable unnamed ({@code null}).
 */
public class ForEachReusedSlotTest extends AbstractJdTest {

    private String roundTripSame(String name, String source) throws Exception {
        String printed = null;

        for (String compiler : new String[] {"javac", "javac-no-lvt", "ecj", "ecj-build"}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);
            List<String> errors = switch (compiler) {
                case "javac" -> CompilerUtil.compileWithJavac("17", original, file);
                case "javac-no-lvt" -> CompilerUtil.compileWithJavacWithoutLocalVariables("17", original, file);
                case "ecj" -> CompilerUtil.compileWithEclipse("17", original, file);
                default -> CompilerUtil.compileWithEclipseDiscardingUnusedValues("17", original, file);
            };

            assertEquals(compiler + " compile original", List.of(), errors);

            printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            assertFalse(compiler + "\n" + printed, printed.contains("Decompilation failed"));
            assertFalse(compiler + "\n" + printed, printed.contains("null = "));
            assertFalse(compiler + "\n" + printed, printed.contains("< null"));

            InMemoryClassLoader rebuilt = new InMemoryClassLoader();
            assertTrue(compiler + "\n" + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));

            Object expected = original.findClassByInternalName(name).getMethod("run").invoke(null);
            Object actual = rebuilt.findClassByInternalName(name).getMethod("run").invoke(null);
            assertEquals(compiler + "\n" + printed, expected, actual);
        }
        return printed;
    }

    @Test
    public void testCachedArrayLengthFollowedByForEach() throws Exception {
        String source = """
                public class CachedLengthBeforeForEach {
                    String[] columns = {"a", "b", "c"};
                    String[] keys = {"x", "y"};

                    int compute(boolean skip) {
                        long count;
                        if (skip) {
                            count = 0L;
                        } else {
                            int acc = 0;
                            for (int i = 0, l = columns.length; i < l; i++) {
                                acc += columns[i].length() + i;
                            }
                            for (String key : keys) {
                                acc += key.length() * 10;
                            }
                            count = acc;
                        }
                        return (int) count;
                    }

                    public static Object run() {
                        CachedLengthBeforeForEach target = new CachedLengthBeforeForEach();
                        return target.compute(true) + ":" + target.compute(false);
                    }
                }
                """;
        roundTripSame("CachedLengthBeforeForEach", source);
    }
}
