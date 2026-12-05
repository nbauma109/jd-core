/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.loader.ZipLoader;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.junit.Test;

import java.io.InputStream;

public class EcjSharedTailTest extends AbstractJdTest {

    /** the code which several conditions reach is not lost by the paths which do not enter the branch which took it */
    @Test
    public void testCodeWhichSeveralConditionsReach() throws Exception {
        String printed;

        try (InputStream is = getClass().getResourceAsStream("/jar/ecj-shared-tail-ecj-17.jar")) {
            printed = decompileSuccess(new ZipLoader(is), new NoLineNumberPrinter(), "org/jd/core/v1/stub/EcjSharedTail");
        }

        String source = printed.replaceAll("\\s+", " ");

        assertTrue(printed, source.contains("if (!c) this.out = 2; this.out += 10; }"));
        assertTrue(printed, source.contains("if (!d) this.out = 5; this.out += 20; }"));
        assertTrue(printed, source.contains("if (!c) this.out = 7; this.out += 30; } finally"));
        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject("org/jd/core/v1/stub/EcjSharedTail", printed)));
    }
}
