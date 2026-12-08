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

public class PatternGuardBranchTest {
    @Test
    public void preservesPatternGuardBeforeConditionalExpression() throws Exception {
        String name = "PatternGuard";
        String source = """
                public class PatternGuard {
                    public static int choose(Object owner, boolean skip) {
                        if (skip) return -1;
                        if (!(owner instanceof String[] values)) return -2;
                        String last = values.length > 0 ? values[values.length - 1] : null;
                        if (last != null) {
                            for (int i = values.length; --i >= 0;)
                                if (last.equals(values[i])) return i;
                        }
                        return -3;
                    }
                    public static int direct(Object owner, boolean skip) {
                        if (skip) return -1;
                        if (!(owner instanceof String value)) return -2;
                        return value.isEmpty() ? 0 : value.length();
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
        for (Object input : new Object[] {null, 42, "", "abc", new String[0], new String[] {"a", "b"}, new String[] {null}}) {
            for (boolean skip : new boolean[] {false, true}) {
                for (String method : new String[] {"choose", "direct"}) {
                    assertEquals(before.getMethod(method, Object.class, boolean.class).invoke(null, input, skip),
                            after.getMethod(method, Object.class, boolean.class).invoke(null, input, skip));
                }
            }
        }
    }
}
