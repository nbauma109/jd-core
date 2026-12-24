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
 * Verifies that array initializers returned by switch expression rules are reconstructed as
 * initialized arrays rather than assigning into one fresh array and yielding another empty one.
 */
public class SwitchExpressionArrayTest extends AbstractJdTest {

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
            assertFalse(compiler + "\n" + printed, printed.contains("(new "));

            InMemoryClassLoader rebuilt = new InMemoryClassLoader();
            assertTrue(compiler + "\n" + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));

            Object expected = original.findClassByInternalName(name).getMethod("run").invoke(null);
            Object actual = rebuilt.findClassByInternalName(name).getMethod("run").invoke(null);
            assertEquals(compiler + "\n" + printed, expected, actual);
        }
        return printed;
    }

    @Test
    public void testEnumSwitchExpressionReturningInitializedArrays() throws Exception {
        String source = """
                import java.util.Arrays;

                public class SwitchExprArrayEnum {
                    enum Mode {
                        FIRST, SECOND
                    }

                    private static final String SECOND_NAME = "second.value";

                    public static String[] select(Mode mode) {
                        return switch (mode) {
                            case FIRST -> new String[] {String.class.getName()};
                            case SECOND -> new String[] {SECOND_NAME};
                        };
                    }

                    public static Object run() {
                        return Arrays.toString(select(Mode.FIRST)) + "|" + Arrays.toString(select(Mode.SECOND));
                    }
                }
                """;
        roundTripSame("SwitchExprArrayEnum", source);
    }

    @Test
    public void testIntSwitchExpressionWithMultipleElementsAndSideEffect() throws Exception {
        String source = """
                import java.util.Arrays;

                public class SwitchExprArrayInt {
                    static StringBuilder log = new StringBuilder();

                    static int[] select(int key) {
                        return switch (key) {
                            case 0 -> new int[] {10, 20, 30};
                            case 1 -> {
                                log.append("one");
                                yield new int[] {40, 0, 60};
                            }
                            default -> new int[] {};
                        };
                    }

                    public static Object run() {
                        log.setLength(0);
                        String out = Arrays.toString(select(0))
                                + "|" + Arrays.toString(select(1))
                                + "|" + Arrays.toString(select(2))
                                + "|" + log;
                        return out;
                    }
                }
                """;
        roundTripSame("SwitchExprArrayInt", source);
    }
}
