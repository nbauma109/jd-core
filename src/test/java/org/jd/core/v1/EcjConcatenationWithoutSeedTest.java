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

public class EcjConcatenationWithoutSeedTest extends AbstractJdTest {

    /** 'c + i' of two numbers is no concatenation: the empty string starts it, as 'obj' is no string */
    @Test
    public void testFirstOperandWhichIsNoString() throws Exception {
        String printed;

        try (InputStream is = getClass().getResourceAsStream("/jar/ecj-concatenation-without-seed-ecj-8.jar")) {
            printed = decompileSuccess(new ZipLoader(is), new NoLineNumberPrinter(), "org/jd/core/v1/stub/EcjConcatenationWithoutSeed");
        }

        String source = printed.replaceAll("\\s+", " ");

        assertTrue(printed, source.contains("return \"\" + c;"));
        assertTrue(printed, source.contains("return \"\" + c + i;"));
        assertTrue(printed, source.contains("return \"\" + o;"));
        assertTrue(printed, CompilerUtil.compile("1.8", new InMemoryJavaSourceFileObject("org/jd/core/v1/stub/EcjConcatenationWithoutSeed", printed)));
    }
}
