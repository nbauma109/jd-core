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
 * A switch whose last jump leaves it for a block which follows the code of an earlier case ('lbl: { switch (t) { case 1: break lbl; case 2: break;
 * default: break lbl; } a(); } b();'): the code after the last case which only a case reaches belongs to that case, whatever its place. The decompiled
 * source must compile and give the same results as the original class.
 */
public class SwitchCaseAfterTheLastOneTest extends AbstractJdTest {

    /** Compiles with javac, with the Eclipse compiler as the IDE does and as a build does in turn, decompiles, compiles again and compares the results of the two versions */
    private String roundTripSame(String name, String source) throws Exception {
        String printed = null;

        for (String compiler : new String[] {"javac", "ecj", "ecj-build"}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);
            List<String> errors = switch (compiler) {
                case "javac" -> CompilerUtil.compileWithJavac("17", original, file);
                case "ecj" -> CompilerUtil.compileWithEclipse("17", original, file);
                default -> CompilerUtil.compileWithEclipseDiscardingUnusedValues("17", original, file);
            };

            assertEquals(List.of(), errors);

            printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            assertFalse(compiler + "\n" + printed, printed.contains("Decompilation failed"));
            assertFalse(compiler + "\n" + printed, printed.contains("throw null"));

            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertTrue(compiler + "\n" + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
            assertEquals(printed, original.findClassByInternalName(name).getMethod("run").invoke(null), rebuilt.findClassByInternalName(name).getMethod("run").invoke(null));
        }
        return printed;
    }

    /** @return a class whose method 'run' calls 'trace' with every value of the selector and of the flags */
    private static String inClass(String name, String body) {
        return """
                public class %s {
                    StringBuilder s = new StringBuilder();
                    int kind;
                    boolean flag;
                    void a(int i) {
                        s.append(i).append(',');
                    }
                    void trace(int type, Object coll) {
                %s
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (int type = 0; type < 7; type++) {
                            for (int i = 0; i < 8; i++) {
                                %s t = new %s();
                                t.kind = i & 3;
                                t.flag = (i & 4) != 0;
                                t.trace(type, (i & 1) != 0 ? "x" : null);
                                all.append(t.s).append(' ');
                            }
                        }
                        return all.toString();
                    }
                }
                """.formatted(name, body, name, name);
    }

    /** The jumps of 'case 2' and 'default' leave the labeled block, 'case 3' leaves the switch for the code which ends the block */
    @Test
    public void testCaseAfterTheLastOneIsTheCodeOfTheCase() throws Exception {
        String printed = roundTripSame("AfterTheLast", inClass("AfterTheLast", """
                        lbl: {
                            switch (type) {
                                case 2:
                                    a(2);
                                    break lbl;
                                case 3:
                                    break;
                                default:
                                    break lbl;
                            }
                            a(4);
                        }
                        a(5);"""));

        assertFalse(printed, printed.contains("return;"));
        assertTrue(printed, printed.contains("break labelMerge"));
    }

    /** The labeled block is inside a condition, and another switch follows it */
    @Test
    public void testFollowedByAnotherSwitch() throws Exception {
        roundTripSame("FollowedBySwitch", inClass("FollowedBySwitch", """
                        if (coll instanceof String) {
                            lbl: {
                                switch (type) {
                                    case 2:
                                        a(2);
                                        break lbl;
                                    case 3:
                                        break;
                                    default:
                                        break lbl;
                                }
                                a(4);
                            }
                        }
                        switch (kind) {
                            case 1:
                                a(11);
                                break;
                            default:
                                a(13);
                        }"""));
    }

    /** Several labels select the code which follows the last case, and a condition inside it ends in the code of the block */
    @Test
    public void testSeveralLabelsAndACondition() throws Exception {
        roundTripSame("SeveralLabels", inClass("SeveralLabels", """
                        lbl: {
                            switch (type) {
                                case 2:
                                    a(2);
                                    break lbl;
                                case 3:
                                case 4:
                                    break;
                                default:
                                    break lbl;
                            }
                            if (flag) {
                                a(3);
                            } else if (coll == null) {
                                a(4);
                            }
                        }
                        a(5);"""));
    }

    /** A case which leaves the labeled block under a condition reaches the code after the last case by another way as well */
    @Test
    public void testCaseWhichAlsoReachesTheCodeByACondition() throws Exception {
        roundTripSame("ByACondition", inClass("ByACondition", """
                        lbl: {
                            switch (type) {
                                case 2:
                                    a(2);
                                    break lbl;
                                case 3:
                                    if (flag) {
                                        break lbl;
                                    }
                                    break;
                                default:
                                    break lbl;
                            }
                            a(4);
                        }
                        a(5);"""));
    }

    /** The common shape stays as it is: the code after the switch is the end of every case, and the last case is 'default' */
    @Test
    public void testPlainSwitchIsUnchanged() throws Exception {
        String printed = roundTripSame("Plain", inClass("Plain", """
                        switch (type) {
                            case 2:
                                a(2);
                                break;
                            case 3:
                                break;
                            default:
                                a(9);
                        }
                        a(5);"""));

        assertTrue(printed, printed.contains("default:"));
    }

    /** A case which leaves the method is not the end of the switch: the code which follows it is the one of the other cases */
    @Test
    public void testCaseWhichReturns() throws Exception {
        roundTripSame("WhichReturns", inClass("WhichReturns", """
                        switch (type) {
                            case 2:
                                a(2);
                                break;
                            case 3:
                                break;
                            default:
                                return;
                        }
                        a(5);"""));
    }

    /** A test before the switch skips it for the code which follows the cases: that code is reached by something else than the switch */
    @Test
    public void testCodeAlsoReachedBeforeTheSwitch() throws Exception {
        roundTripSame("BeforeTheSwitch", inClass("BeforeTheSwitch", """
                        lbl: {
                            if (kind == 1) {
                                switch (type) {
                                    case 2:
                                        a(2);
                                        break lbl;
                                    case 3:
                                        break;
                                    default:
                                        break lbl;
                                }
                            }
                            a(4);
                        }
                        a(5);"""));
    }

    /** The code which follows the cases does not reach the jump of the last case: the last case has code of its own */
    @Test
    public void testLastCaseWithCode() throws Exception {
        roundTripSame("LastWithCode", inClass("LastWithCode", """
                        lbl: {
                            switch (type) {
                                case 2:
                                    a(2);
                                    break lbl;
                                case 3:
                                    break;
                                default:
                                    a(9);
                                    break lbl;
                            }
                            a(4);
                        }
                        a(5);"""));
    }
}
