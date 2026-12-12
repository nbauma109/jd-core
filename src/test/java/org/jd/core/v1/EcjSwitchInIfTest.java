/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.loader.ClassPathLoader;
import org.jd.core.v1.loader.ZipLoader;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.junit.Test;

import java.io.InputStream;

public class EcjSwitchInIfTest extends AbstractJdTest {

    /** 'if (c) { switch (x) { case 1: continue; default: } } rest': the empty default case is the end of the switch, not a case which holds the code which follows */
    @Test
    public void testCodeAfterASwitchWhichIsInAnIf() throws Exception {
        String printed;

        try (InputStream is = getClass().getResourceAsStream("/jar/ecj-switch-in-if-ecj-17.jar")) {
            printed = decompileSuccess(new ZipLoader(is), new NoLineNumberPrinter(), "org/jd/core/v1/stub/EcjSwitchInIf");
        }

        String source = printed.replaceAll("\\s+", " ");

        // the code which follows the 'if' is not in it: it is reached when the dimensions are none
        assertTrue(printed, source.contains("default: current = current.bound; break; } } Binding first = current.bound;"));
        assertTrue(printed, source.contains("continue; } count += 2;"));
        assertTrue(printed, source.contains("for (int i = 0; i < max; i++)"));
        // the switch of the else branch, whose last case is empty, is not the one of the code which follows the branch
        assertFalse(printed, source.contains("throw null"));
        assertTrue(printed, source.contains("case 1: msecs += 100 * text.charAt(start);"));
        // a case which falls into the default case keeps the code of the latter
        assertTrue(printed, source.contains("case 1: n++; default: n += 2; break; }"));
        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject("org/jd/core/v1/stub/EcjSwitchInIf", printed)));
    }

    /** 'AbstractService.stopAsync' of Guava: the switch of a try, in an if whose test jumps over it, is not the one which the test of the 'if' ends */
    @Test
    public void testSwitchInATryInAnIf() throws Exception {
        String source = decompileSuccess(new ClassPathLoader(), new NoLineNumberPrinter(), "com/google/common/util/concurrent/AbstractService");

        assertTrue(source, source.contains("doCancelStart();"));
        assertTrue(source, source.contains("isStoppable is incorrectly implemented"));
    }

    @Test
    public void testPreservesBreaksBeforeSharedContinuation() throws Exception {
        String name = "SharedContinuation";
        String source = """
                public class SharedContinuation {
                    public static int run(int key, boolean enabled) {
                        int n = 0;
                        if (enabled) {
                            switch (key) {
                                case 1: n += 3; break;
                                case 2: n += 7; break;
                                case 3: n += 11; break;
                            }
                            n *= 2;
                        }
                        return n;
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compileWithEclipse("17", original, new InMemoryJavaSourceFileObject(name, source)).isEmpty());
        String printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
        InMemoryClassLoader rebuilt = new InMemoryClassLoader();
        assertTrue(printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
        var before = original.findClassByInternalName(name).getMethod("run", int.class, boolean.class);
        var after = rebuilt.findClassByInternalName(name).getMethod("run", int.class, boolean.class);
        for (int key = 0; key <= 4; key++) {
            for (boolean enabled : new boolean[] {false, true}) {
                assertEquals(before.invoke(null, key, enabled), after.invoke(null, key, enabled));
            }
        }
    }

    /**
     * Both tests of 'A && B' jump to the same 'else' block. Lines which are apart keep the tests in two 'if' statements: the block
     * follows them, it is not the 'else' of the second one only, or the first one would fall into the next case.
     * Without a shared block ('nested'), the 'if' statements keep their own.
     */
    @Test
    public void testElseSharedByConditionsOnLinesApartInASwitchCase() throws Exception {
        String name = "SharedElse";
        String source = """
                public class SharedElse {
                    private String result = "";
                    public String shared(int op, boolean flag, Object o, int bits) {
                        switch (op) {
                            case 14:
                                if (flag) {
                                    if (o instanceof String) {
                                        result = "string";
                                    } else if (o instanceof Integer &&
                                            // the lines of the tests are apart
                                            bits ==
                                                    14) {
                                        result = "both";
                                    } else {
                                        result = "neither";
                                    }
                                } else {
                                    result = "off";
                                }
                                break;
                            case 4:
                                result = "next";
                                break;
                        }
                        return result;
                    }
                    public String nested(int op, boolean flag, Object o, int bits) {
                        switch (op) {
                            case 14:
                                if (flag) {
                                    if (o instanceof Integer) {
                                        // the lines of the tests are apart
                                        if (bits == 14) {
                                            result = "both";
                                        } else {
                                            result = "first only";
                                        }
                                    }
                                } else {
                                    result = "off";
                                }
                                break;
                            case 4:
                                result = "next";
                                break;
                        }
                        return result;
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compileWithEclipse("17", original, new InMemoryJavaSourceFileObject(name, source)).isEmpty());
        String printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
        InMemoryClassLoader rebuilt = new InMemoryClassLoader();
        assertTrue(printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));

        Class<?> before = original.findClassByInternalName(name);
        Class<?> after = rebuilt.findClassByInternalName(name);

        for (String method : new String[] {"shared", "nested"}) {
            for (int op : new int[] {0, 4, 14}) {
                for (boolean flag : new boolean[] {false, true}) {
                    for (Object o : new Object[] {"s", 1, 'c'}) {
                        for (int bits : new int[] {0, 14}) {
                            assertEquals(printed, run(before, method, op, flag, o, bits), run(after, method, op, flag, o, bits));
                        }
                    }
                }
            }
        }
    }

    private static Object run(Class<?> type, String method, Object... arguments) throws Exception {
        return type.getMethod(method, int.class, boolean.class, Object.class, int.class).invoke(type.getConstructor().newInstance(), arguments);
    }
}
