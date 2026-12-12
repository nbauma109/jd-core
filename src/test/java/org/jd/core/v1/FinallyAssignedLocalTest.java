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

public class FinallyAssignedLocalTest {
    @Test
    public void preservesAssignmentVisibleAfterFinally() throws Exception {
        String name = "FinallyAssignment";
        String source = """
                public class FinallyAssignment {
                    String value;
                    int calls;
                    public String execute(String input, boolean fail) {
                        String result;
                        try {
                            value = input;
                            step(fail);
                        } finally {
                            result = this.value;
                            this.value = null;
                            if (result != null) calls++;
                        }
                        return result;
                    }
                    void step(boolean fail) { if (fail) throw new IllegalArgumentException(); }
                    public String exercise(String input, boolean fail) {
                        try { return execute(input, fail) + ":" + calls; }
                        catch (IllegalArgumentException e) { return "caught:" + calls; }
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
        for (String value : new String[] {null, "", "text"}) {
            for (boolean fail : new boolean[] {false, true}) {
                assertEquals(before.getMethod("exercise", String.class, boolean.class).invoke(before.getConstructor().newInstance(), value, fail),
                        after.getMethod("exercise", String.class, boolean.class).invoke(after.getConstructor().newInstance(), value, fail));
            }
        }
    }
}
