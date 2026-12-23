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
 * Verifies that short-circuit boolean conditions whose operands are separated by multiple comment or blank lines
 * keep their shared target (including a try/catch with an empty handler) instead of splitting the CFG and
 * synthesizing {@code throw null}.
 */
public class MultilineDisjunctionTryCatchTest extends AbstractJdTest {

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
            assertFalse(compiler + "\n" + printed, printed.contains("throw null"));

            InMemoryClassLoader rebuilt = new InMemoryClassLoader();
            assertTrue(compiler + "\n" + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));

            Object expected = original.findClassByInternalName(name).getMethod("run").invoke(null);
            Object actual = rebuilt.findClassByInternalName(name).getMethod("run").invoke(null);
            assertEquals(compiler + "\n" + printed, expected, actual);
        }
        return printed;
    }

    @Test
    public void testStaticInitializerMixedAndOrWithTryCatchAndComments() throws Exception {
        String source = """
                public class MultiLineCondClinit {
                    private static final String RESULT;

                    static int version() {
                        return Integer.parseInt(System.getProperty("test.version", "11"));
                    }

                    static boolean flag() {
                        return Boolean.parseBoolean(System.getProperty("test.flag", "false"));
                    }

                    static String probe(int v, boolean f) {
                        String value = null;
                        if ((v >= 8 &&
                                // Comment line 1
                                // Comment line 2
                                v < 15) || f) {
                            try {
                                if (v == 13) {
                                    throw new RuntimeException("boom");
                                }
                                value = "ok:" + v + ":" + f;
                            } catch (Throwable ignore) {
                            }
                        }
                        return value;
                    }

                    static {
                        String value = null;
                        if ((version() >= 8 &&
                                // First comment line inside condition
                                // Second comment line inside condition
                                version() < 15) || flag()) {
                            try {
                                value = "loaded:" + version() + ":" + flag();
                            } catch (Throwable ignore) {
                            }
                        }
                        RESULT = value;
                    }

                    public static Object run() {
                        StringBuilder sb = new StringBuilder();
                        sb.append(RESULT).append('|');
                        int[] versions = {6, 8, 11, 13, 15, 21};
                        boolean[] flags = {false, true};
                        for (int v : versions) {
                            for (boolean f : flags) {
                                sb.append(probe(v, f)).append(',');
                            }
                        }
                        return sb.toString();
                    }
                }
                """;
        roundTripSame("MultiLineCondClinit", source);
    }

    @Test
    public void testMultilineOrWithBlankAndCommentLines() throws Exception {
        String source = """
                public class MultiLineOrTryCatch {
                    static String eval(boolean a, boolean b, boolean c) {
                        String out = "none";
                        if (a ||
                                // gap line 1
                                // gap line 2

                                (b &&
                                // gap line 3
                                // gap line 4
                                c)) {
                            try {
                                out = "hit";
                            } catch (Throwable ignore) {
                            }
                        }
                        return out;
                    }

                    public static Object run() {
                        StringBuilder sb = new StringBuilder();
                        for (int i = 0; i < 8; i++) {
                            sb.append(eval((i & 1) != 0, (i & 2) != 0, (i & 4) != 0)).append(',');
                        }
                        return sb.toString();
                    }
                }
                """;
        roundTripSame("MultiLineOrTryCatch", source);
    }

    @Test
    public void testNestedIfsSeparatedByCommentsRemainEquivalent() throws Exception {
        String source = """
                public class NestedIfWithComments {
                    static String eval(boolean a, boolean b, boolean c) {
                        String out = "none";
                        if (a) {
                            // comment 1
                            // comment 2
                            if (b) {
                                out = c ? "abc" : "ab";
                            } else {
                                out = "a";
                            }
                        }
                        return out;
                    }

                    public static Object run() {
                        StringBuilder sb = new StringBuilder();
                        for (int i = 0; i < 8; i++) {
                            sb.append(eval((i & 1) != 0, (i & 2) != 0, (i & 4) != 0)).append(',');
                        }
                        return sb.toString();
                    }
                }
                """;
        roundTripSame("NestedIfWithComments", source);
    }
}
