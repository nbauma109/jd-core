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

public class LabelledConstructorTest {
    @Test
    public void keepsConstructorInitializationOutsideSyntheticLabel() throws Exception {
        String name = "LabelCtor";
        String source = """
                public class LabelCtor {
                    int result;
                    public LabelCtor(int seed, int[] first, int[] second) {
                        this.result = seed;
                        search: {
                            if (seed != 0) break search;
                            for (int i = 0; i < first.length; i++) {
                                if (first[i] > 0) { this.result += first[i]; break search; }
                            }
                            for (int j = 0; j < second.length; j++) {
                                if (second[j] > 0) { this.result += second[j]; break search; }
                            }
                        }
                        this.result += 100;
                    }
                    public int value() { return result; }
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
        for (int seed : new int[] {0, 3, -1}) {
            for (int[] first : new int[][] {{}, {-1}, {2, 5}}) {
                for (int[] second : new int[][] {{}, {0}, {4, 9}}) {
                    Object a = before.getConstructor(int.class, int[].class, int[].class).newInstance(seed, first, second);
                    Object b = after.getConstructor(int.class, int[].class, int[].class).newInstance(seed, first, second);
                    assertEquals(before.getMethod("value").invoke(a), after.getMethod("value").invoke(b));
                }
            }
        }
    }
}
