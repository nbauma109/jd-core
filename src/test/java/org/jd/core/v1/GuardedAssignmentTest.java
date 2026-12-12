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

public class GuardedAssignmentTest {
    @Test
    public void preservesGuardBeforeStandaloneAssignment() throws Exception {
        String name = "GuardedAssignment";
        String source = """
                public class GuardedAssignment {
                    static int cursor;
                    public static int guardedPop(Object value) {
                        cursor = 1;
                        int[] values = {3, 5};
                        int result = 0;
                        if (check(value)) {
                            result = values[cursor--];
                            int next;
                            if ((next = values[cursor--]) != 0) result += next;
                        }
                        return result + cursor;
                    }
                    static boolean check(Object value) { return value instanceof String; }
                    public static int guarded(Object value) {
                        if (check(value)) {
                            String text = (String)value;
                            String copy;
                            if ((copy = text.trim()) != null) return copy.length();
                        }
                        return -1;
                    }
                    public static int inline(Object value) {
                        String text;
                        if (check(value) && (text = (String)value) != null) return text.length();
                        return -1;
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
        for (String method : List.of("guarded", "inline", "guardedPop")) {
            for (Object value : new Object[] {null, 42, "", " hi "}) {
                assertEquals(before.getMethod(method, Object.class).invoke(null, value), after.getMethod(method, Object.class).invoke(null, value));
            }
        }
    }
}
