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

public class NestedCatchFinallyTest {
    @Test
    public void nestedCatchNormalExitRunsFinallyExactlyOnce() throws Exception {
        String name = "NestedCleanup";
        String source = """
                public class NestedCleanup {
                    int count;
                    public int execute(boolean fail, boolean cleanup) {
                        try {
                            count++;
                            try {
                                step(fail);
                            } catch (IllegalArgumentException ex) {
                                throw ex;
                            } catch (RuntimeException|Error ex) {
                                throw new IllegalArgumentException(ex);
                            }
                        } finally {
                            if (cleanup) count++;
                        }
                        return count;
                    }
                    void step(boolean fail) {
                        if (fail) throw new IllegalStateException();
                        count += 10;
                    }
                    public int exercise(boolean fail, boolean cleanup) {
                        try { return execute(fail, cleanup); }
                        catch (IllegalArgumentException ex) { return -count; }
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
        for (boolean fail : new boolean[] {false, true}) {
            for (boolean cleanup : new boolean[] {false, true}) {
                assertEquals(before.getMethod("exercise", boolean.class, boolean.class)
                                .invoke(before.getConstructor().newInstance(), fail, cleanup),
                        after.getMethod("exercise", boolean.class, boolean.class)
                                .invoke(after.getConstructor().newInstance(), fail, cleanup));
            }
        }
    }
}
