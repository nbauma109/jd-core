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

public class GuardedTernaryAssignmentTest {
    @Test
    public void keepsCastInSelectedTernaryArm() throws Exception {
        String name = "GuardedTernary";
        String source = """
                public class GuardedTernary {
                    Object value;
                    public String positive(Object input) {
                        this.value = input;
                        return value instanceof String text ? text : null;
                    }
                    public String negative(Object input) {
                        this.value = input;
                        return !(value instanceof String text) ? "fallback" : text;
                    }
                    public String explicit(Object input) {
                        String text;
                        return input instanceof String ? (text = (String) input) : "fallback";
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
        Object a = before.getConstructor().newInstance();
        Object b = after.getConstructor().newInstance();
        for (String method : List.of("positive", "negative", "explicit")) {
            for (Object value : new Object[] {null, 42, "", "text"}) {
                assertEquals(before.getMethod(method, Object.class).invoke(a, value), after.getMethod(method, Object.class).invoke(b, value));
            }
        }
    }
}
