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

public class EcjForVariableUsedAfterTheLoopTest extends AbstractJdTest {

    @Test
    public void testVariableWhichTheCodeAfterTheLoopReads() throws Exception {
        String printed;

        try (InputStream is = getClass().getResourceAsStream("/jar/ecj-for-variable-used-after-the-loop-ecj-17.jar")) {
            printed = decompileSuccess(new ZipLoader(is), new NoLineNumberPrinter(), "org/jd/core/v1/stub/EcjForVariableUsedAfterTheLoop");
        }

        String source = printed.replaceAll("\\s+", " ");

        assertTrue(printed, source.contains("int i; for (i = 0; i < n; i++)"));
        assertTrue(printed, source.contains("int i; for (i = 0; i < 20; i++)"));
        assertTrue(printed, source.contains("for (int j = 0; j < n; j++)"));
        assertTrue(printed, source.contains("for (int j = 0; j < n; j++) System.out.println(j); for (int i = 0; i < n; i++) System.out.println(-i);"));
        assertTrue(printed, source.contains("int i; for (i = 0; i < n; i++) System.out.println(i); for (; i < 20; i++)"));
        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject("org/jd/core/v1/stub/EcjForVariableUsedAfterTheLoop", printed)));
    }
}
