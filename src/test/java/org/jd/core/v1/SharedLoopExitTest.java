package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.printer.PlainTextPrinter;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SharedLoopExitTest {
    @Test(timeout = 10000)
    public void loopExitSharedWithAnOutsideBranchStaysOutsideTheLoop() throws Exception {
        String name = "SharedExit";
        String source = """
                public class SharedExit {
                    public static String build(boolean[] prefix, Boolean parent, boolean[] items) {
                        StringBuilder result = null;
                        if (prefix != null) {
                            result = new StringBuilder(10);
                            for (boolean item : prefix) result.append(item);
                        } else {
                            search: if (parent == null || !parent.booleanValue()) {
                                for (int i = 0, n = items.length; i < n; i++)
                                    if (items[i]) break search;
                                return null;
                            }
                            result = new StringBuilder(10);
                        }
                        if (parent != null) result.append(parent);
                        else result.append("none");
                        for (boolean item : items) result.append(item);
                        return result.toString();
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertEquals(List.of(), CompilerUtil.compileWithEclipse("17", original, new InMemoryJavaSourceFileObject(name, source)));
        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, name, Map.of());
        InMemoryClassLoader rebuilt = new InMemoryClassLoader();
        assertTrue(printer.toString(), CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printer.toString())));
        Class<?> before = original.findClassByInternalName(name);
        Class<?> after = rebuilt.findClassByInternalName(name);
        for (boolean[] prefix : new boolean[][] {null, {}, {true, false}}) {
            for (Boolean parent : new Boolean[] {null, false, true}) {
                for (boolean[] items : new boolean[][] {{}, {false}, {true}, {false, true}, {true, false}}) {
                    assertEquals(before.getMethod("build", boolean[].class, Boolean.class, boolean[].class).invoke(null, prefix, parent, items),
                            after.getMethod("build", boolean[].class, Boolean.class, boolean[].class).invoke(null, prefix, parent, items));
                }
            }
        }
    }
}
