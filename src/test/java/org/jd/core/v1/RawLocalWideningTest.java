/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.junit.Test;

/** A raw collection which holds values of several types: the source which is decompiled must compile, and give the same results. */
public class RawLocalWideningTest extends AbstractJdTest {

    private void roundTrip(String name, String source, String expected) throws Exception {
        for (boolean eclipse : new boolean[] {false, true}) {
            InMemoryClassLoader original = new InMemoryClassLoader();

            if (eclipse) {
                assertTrue(CompilerUtil.compileWithEclipse("17", original, new InMemoryJavaSourceFileObject(name, source)).isEmpty());
            } else {
                assertTrue(CompilerUtil.compile("17", original, new InMemoryJavaSourceFileObject(name, source)));
            }

            String printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertTrue((eclipse ? "ecj\n" : "javac\n") + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
            assertEquals(expected, rebuilt.findClassByInternalName(name).getMethod("run").invoke(null));
            assertEquals(expected, original.findClassByInternalName(name).getMethod("run").invoke(null));
        }
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void testValueReadBeforeALaterValueOfAnotherType() throws Exception {
        roundTrip("ReadThenWiden", """
                import java.util.ArrayList;
                public class ReadThenWiden {
                    public static Object run() {
                        ArrayList xs = new ArrayList();
                        xs.add("a");
                        String s = (String) xs.get(0);
                        xs.add(Integer.valueOf(1));
                        return s + xs.size();
                    }
                }
                """, "a2");
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void testValuesOfSeveralTypes() throws Exception {
        roundTrip("Heterogeneous", """
                import java.util.ArrayList;
                public class Heterogeneous {
                    public static Object run() {
                        ArrayList xs = new ArrayList();
                        xs.add("a");
                        xs.add(Integer.valueOf(1));
                        return xs.get(0) + "" + xs.get(1);
                    }
                }
                """, "a1");
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void testValuesOfOneType() throws Exception {
        roundTrip("Homogeneous", """
                import java.util.ArrayList;
                public class Homogeneous {
                    public static Object run() {
                        ArrayList xs = new ArrayList();
                        xs.add("a");
                        xs.add("b");
                        String s = (String) xs.get(0);
                        return s + xs.get(1);
                    }
                }
                """, "ab");
    }
}
