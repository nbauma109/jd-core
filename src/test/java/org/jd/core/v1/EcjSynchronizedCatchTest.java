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

public class EcjSynchronizedCatchTest extends AbstractJdTest {

    /** the 'catch' clauses of the 'try' of a 'synchronized' block are not dropped */
    @Test
    public void testCatchInsideASynchronizedBlock() throws Exception {
        String printed;

        try (InputStream is = getClass().getResourceAsStream("/jar/ecj-synchronized-catch-ecj-17.jar")) {
            printed = decompileSuccess(new ZipLoader(is), new NoLineNumberPrinter(), "org/jd/core/v1/stub/EcjSynchronizedCatch");
        }

        String source = printed.replaceAll("\\s+", " ");

        assertTrue(printed, source.contains("synchronized (this.lock) { try { return read(); } catch (IOException e) { throw new IllegalStateException(e); } }"));
        assertTrue(printed, source.contains("synchronized (this.lock) { try { value = read(); } catch (IOException ")
                && source.contains(") { value = -1; } } return value;"));
        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject("org/jd/core/v1/stub/EcjSynchronizedCatch", printed)));
    }
}
