/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.loader.ZipLoader;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.junit.Test;

import java.io.InputStream;

public class EcjYieldInLoopTest extends AbstractJdTest {

    /** the yields of a rule of a switch expression are yields wherever they are, in a loop for instance, and their constants have the type of the switch */
    @Test
    public void testYieldFromALoop() throws Exception {
        String printed;

        try (InputStream is = getClass().getResourceAsStream("/jar/ecj-yield-in-loop-ecj-17.jar")) {
            printed = decompileSuccess(new ZipLoader(is), new NoLineNumberPrinter(), "org/jd/core/v1/stub/EcjYieldInLoop");
        }

        String source = printed.replaceAll("\\s+", " ");

        assertFalse(printed, source.contains("return 8"));
        assertTrue(printed, source.contains("yield 8;"));
        assertTrue(printed, source.contains("yield 0;"));
        // the value which ends the branch of an 'if' is yielded there: the condition before the loop is not split, and nothing is thrown
        assertTrue(printed, source.contains("if (id == 3 && items.isEmpty()) yield 7; for ("));
        assertTrue(printed, source.contains("yield (Integer)supplier.get() + marker.toString().length(); } yield 0;"));
        assertFalse(printed, source.contains("throw null"));
        // in the method 'first', the conditional yield of the inner loop ends before the loop goes on, and the code which follows the switch is kept
        assertTrue(printed, source.contains("for (Integer item : items) { if (item == 10) yield \"ten\"; } yield type; } yield null;"));
        assertTrue(printed, source.contains("if (result != null) return result; }"));
        // the value which follows the loop in 'name' is not lost: the code which the rules share is not a part of the loop
        assertTrue(printed, source.contains("yield \"none\";"));
        assertTrue(printed, source.contains("default -> \"other\";"));
        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject("org/jd/core/v1/stub/EcjYieldInLoop", printed)));
    }
}


