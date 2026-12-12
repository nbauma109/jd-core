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

public class ArrayAssignmentExpressionTest {
    @Test
    public void preservesConditionalFieldAssignmentsAndArrayIdentity() throws Exception {
        String name = "ArrayAssignments";
        String source = """
                public class ArrayAssignments {
                    private Object[] field;
                    private static int[] numbers;
                    public boolean choose(boolean create) {
                        Object[] result = field != null ? field : create ? (field = new Object[] {"value"}) : null;
                        return result == field && (result == null || "value".equals(result[0]));
                    }
                    public static boolean assign(boolean create) {
                        int[] result = create ? (numbers = new int[] {3, 7}) : numbers;
                        return result == numbers && (result == null || result[1] == 7);
                    }
                    public Object[] read() { return field; }
                    public static int[] readNumbers() { return numbers; }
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
        Object a = before.getConstructor().newInstance();
        Object b = after.getConstructor().newInstance();
        for (boolean create : new boolean[] {false, true, false, true}) {
            assertEquals(before.getMethod("choose", boolean.class).invoke(a, create), after.getMethod("choose", boolean.class).invoke(b, create));
            assertEquals(before.getMethod("assign", boolean.class).invoke(null, create), after.getMethod("assign", boolean.class).invoke(null, create));
            assertEquals(before.getMethod("read").invoke(a) == null, after.getMethod("read").invoke(b) == null);
            assertEquals(before.getMethod("readNumbers").invoke(null) == null, after.getMethod("readNumbers").invoke(null) == null);
        }
    }
}
