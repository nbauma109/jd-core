package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.printer.PlainTextPrinter;
import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MultipleForInitializersTest {
    private static final String NAME = "LoopInitializers";
    private static final String SOURCE = """
            public class LoopInitializers {
                public static int consecutive(int[] first, int[] second) {
                    int sum = 0;
                    try {
                        for (int i = 0, max = first.length; i < max; i++) sum += first[i];
                        for (int i = 0, max = second.length; i < max; i++) sum += second[i];
                        for (int value : first) sum += value;
                        for (int value : second) sum += value;
                        return sum;
                    } catch (RuntimeException e) { throw new IllegalStateException(e); }
                }
                public static int compound(int limit) {
                    int sum = 0;
                    int i;
                    for (i = 0, i += 2; i < limit; i++) sum += i;
                    return sum;
                }
                public static int repeated(int limit) {
                    int sum = 0;
                    int i;
                    for (i = 0, i = 2; i < limit; i++) sum += i;
                    return sum;
                }
                public static int mixed(int limit) {
                    int i, sum = 0;
                    for (i = 0, sum += 2; i < limit; i++) sum += i;
                    return sum + i;
                }
            }
            """;

    @Test
    public void preservesEveryInitializerAndRuntimeBehavior() throws Exception {
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertEquals(java.util.List.of(), CompilerUtil.compileWithEclipse("17", original, new InMemoryJavaSourceFileObject(NAME, SOURCE)));
        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, NAME, Map.of());
        InMemoryClassLoader rebuilt = new InMemoryClassLoader();
        assertTrue(printer.toString(), CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(NAME, printer.toString())));
        Class<?> before = original.findClassByInternalName(NAME);
        Class<?> after = rebuilt.findClassByInternalName(NAME);
        for (int[] first : new int[][] { {}, {1, 2} }) {
            for (int[] second : new int[][] { {}, {3, 4, 5} }) {
                assertEquals(before.getMethod("consecutive", int[].class, int[].class).invoke(null, first, second),
                        after.getMethod("consecutive", int[].class, int[].class).invoke(null, first, second));
            }
        }
        for (int limit : new int[] {0, 1, 5}) {
            for (String method : new String[] {"compound", "repeated"}) {
                assertEquals(before.getMethod(method, int.class).invoke(null, limit), after.getMethod(method, int.class).invoke(null, limit));
            }
            assertEquals(before.getMethod("mixed", int.class).invoke(null, limit), after.getMethod("mixed", int.class).invoke(null, limit));
        }
    }
}
