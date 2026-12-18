package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.junit.Test;

import java.util.List;

public class ProbeLabelTest extends AbstractJdTest {

    private void probe(String name, String body) throws Exception {
        String source = """
                public class %s {
                    static String trace(int kind, boolean a, boolean b, boolean c) {
                        StringBuilder s = new StringBuilder();
                %s
                        return s.toString();
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (int kind = 0; kind < 4; kind++) {
                            for (int i = 0; i < 8; i++) {
                                all.append(trace(kind, (i & 1) != 0, (i & 2) != 0, (i & 4) != 0)).append(' ');
                            }
                        }
                        return all.toString();
                    }
                }
                """.formatted(name, body);
        for (boolean eclipse : new boolean[] {false, true}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);
            assertEquals(List.of(), eclipse ? CompilerUtil.compileWithEclipse("17", original, file) : CompilerUtil.compileWithJavac("17", original, file));
            String printed;
            try {
                printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            } catch (Throwable t) {
                System.out.println("PROBE " + name + (eclipse ? " ecj " : " javac ") + "EXC " + String.valueOf(t.getMessage()).substring(0, Math.min(40, String.valueOf(t.getMessage()).length())));
                continue;
            }
            InMemoryClassLoader rebuilt = new InMemoryClassLoader();
            boolean ok = CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed));
            Object x = original.findClassByInternalName(name).getMethod("run").invoke(null);
            Object y = ok ? rebuilt.findClassByInternalName(name).getMethod("run").invoke(null) : "NOCOMPILE";
            System.out.println("PROBE " + name + (eclipse ? " ecj " : " javac ") + (x.equals(y) ? "SAME" : "DIFFERENT") + (printed.contains("throw null") ? " throw-null" : ""));
            if (!x.equals(y)) {
                System.out.println("PROBE-SRC\n" + printed);
            }
        }
    }

    @Test
    public void testN5() throws Exception {
        probe("N5", """
boolean bnull = a; boolean used = b; boolean priv = c; int tag = kind; boolean enc = kind == 1 || kind == 3;
checkUnused: {
  if (priv) { if ((tag & 1) == 0) break checkUnused; } else if (!enc) { break checkUnused; }
  s.append('C');
}
s.append('e');
                """);
    }

    @Test
    public void testN6() throws Exception {
        probe("N6", """
boolean bnull = a; boolean used = b; boolean priv = c; int tag = kind; boolean enc = kind == 1 || kind == 3;
checkUnused: {
  if (bnull) break checkUnused;
  if (used) break checkUnused;
  if (priv) { if ((tag & 1) == 0) break checkUnused; } else if (!enc) { break checkUnused; }
  s.append('C');
}
s.append('e');
                """);
    }

    @Test
    public void testN7() throws Exception {
        probe("N7", """
boolean bnull = a; boolean used = b; boolean priv = c; int tag = kind; boolean enc = kind == 1 || kind == 3;
checkUnused: {
  if (priv) { if ((tag & 1) == 0) break checkUnused; } else if (!enc) { break checkUnused; }
  s.append('C');
}
if (used) s.append('x');
s.append('e');
                """);
    }

    @Test
    public void testN8() throws Exception {
        probe("N8", """
boolean bnull = a; boolean used = b; boolean priv = c; int tag = kind; boolean enc = kind == 1 || kind == 3;
checkUnused: {
  if (bnull) break checkUnused;
  if (priv) { if ((tag & 1) == 0) break checkUnused; } else if (!enc) { break checkUnused; }
  if (used) break checkUnused;
  if (kind > 2) { s.append('k'); if (kind == 3) break checkUnused; }
  s.append('C');
}
if (c) s.append('x');
s.append('e');
                """);
    }

}
