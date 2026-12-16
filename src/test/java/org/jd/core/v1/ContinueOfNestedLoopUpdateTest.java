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

import java.util.List;

/**
 * 'continue' of a loop from a nested loop, when the body of the loop never goes on to its update: the update ('j++') is only reached by
 * the 'continue' of the loop, so the ones of the nested loops have to run it too, or the loop never ends. The decompiled source must
 * compile and give the same results as the original (a timeout stops a loop which never ends).
 */
public class ContinueOfNestedLoopUpdateTest extends AbstractJdTest {

    private void roundTrip(String name, String body) throws Exception {
        String source = """
                public class %s {
                    public static Object run() {
                        StringBuilder s = new StringBuilder();
                        int[] values = {-1, 0, 2, 3};
                        for (int kind = 0; kind < 4; kind++) {
                            for (int mask = 0; mask < 256; mask++) {
                                int[] types = {values[mask & 3], values[(mask >> 2) & 3], values[(mask >> 4) & 3], values[(mask >> 6) & 3]};
                                int[][] stack = {{kind, 1, 0}, {mask & 3, 2, 3, 0}};
                                s.append(find(types, stack)).append(' ');
                            }
                        }
                        return s.toString();
                    }
                %s
                }
                """.formatted(name, body);

        for (boolean eclipse : new boolean[] {false, true}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);

            assertEquals(List.of(), eclipse ? CompilerUtil.compileWithEclipse("17", original, file) : CompilerUtil.compileWithJavac("17", original, file));

            String printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertTrue((eclipse ? "ecj\n" : "javac\n") + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
            assertEquals(printed, original.findClassByInternalName(name).getMethod("run").invoke(null), rebuilt.findClassByInternalName(name).getMethod("run").invoke(null));
        }
    }

    /** The body of the loop ends with a 'continue' of the enclosing loop: it never goes on to the update 'j++', and the loop is left by a 'return' */
    @Test(timeout = 120000)
    public void testBodyEndingWithAContinueOfTheEnclosingLoop() throws Exception {
        roundTrip("EndsWithContinue", """
                    static int find(int[] types, int[][] stack) {
                        int typeLength = types.length;
                        nextStack: for (int i = 0; i < stack.length; i++) {
                            int[] known = stack[i];
                            if (known.length < typeLength) continue nextStack;
                            nextType: for (int j = 0; j < typeLength; j++) {
                                int type = types[j];
                                if (type == 0) continue nextType;
                                for (int k = 0; k < known.length; k++) {
                                    int value = known[k];
                                    if (value == 0) continue;
                                    if (value == type || value == type + 1) continue nextType;
                                }
                                continue nextStack;
                            }
                            return -1;
                        }
                        return 0;
                    }
                """);
    }

    /** The body of the loop ends with a 'return' */
    @Test(timeout = 120000)
    public void testBodyEndingWithAReturn() throws Exception {
        roundTrip("EndsWithReturn", """
                    static int find(int[] types, int[][] stack) {
                        for (int i = 0; i < stack.length; i++) {
                            int[] known = stack[i];
                            nextType: for (int j = 0; j < types.length; j++) {
                                int type = types[j];
                                if (type == 0) continue nextType;
                                for (int k = 0; k < known.length; k++) {
                                    if (known[k] == type) continue nextType;
                                }
                                return i + 1;
                            }
                        }
                        return -1;
                    }
                """);
    }

    /** Where the body goes on to the update, the update is written once: it must not run twice for a 'continue' of the nested loop */
    @Test(timeout = 120000)
    public void testBodyGoingOnToTheUpdate() throws Exception {
        roundTrip("GoesOnToUpdate", """
                    static int find(int[] types, int[][] stack) {
                        int count = 0;
                        nextType: for (int j = 0; j < types.length; j++) {
                            int type = types[j];
                            for (int[] known : stack) {
                                for (int k = 0; k < known.length; k++) {
                                    if (known[k] == type) continue nextType;
                                }
                            }
                            count += j + 1;
                        }
                        return count;
                    }
                """);
    }

    /** The update 'index++' of a 'for' is also the one which a 'continue' of a nested loop runs: it is not written before that 'continue' too */
    @Test(timeout = 120000)
    public void testForWithTheUpdateRunByAContinueOfANestedLoop() throws Exception {
        roundTrip("ForWithUpdate", """
                    static int find(int[] types, int[][] stack) {
                        int end = types.length;
                        int index;
                        outer: for (index = 0; index < end - 1; index++) {
                            if (types[index] > 0 && types[index + 1] >= 0) {
                                for (int other = index + 2; other < end; ) {
                                    int c = types[other];
                                    if (c == 0) {
                                        break;
                                    }
                                    if (c >= 1) {
                                        if (c > 2) {
                                            continue outer;
                                        }
                                        other++;
                                        continue;
                                    }
                                    continue outer;
                                }
                                end = index;
                                break;
                            }
                        }
                        return end * 10 + index + stack.length;
                    }
                """);
    }
}
