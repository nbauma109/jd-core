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

public class EcjUnusedNewTest extends AbstractJdTest {

    /** the creation of an object which nothing uses is not lost, although the Eclipse compiler leaves no copy of it on the stack */
    @Test
    public void testUnusedObjects() throws Exception {
        String printed;

        try (InputStream is = getClass().getResourceAsStream("/jar/ecj-unused-new-ecj-17.jar")) {
            printed = decompileSuccess(new ZipLoader(is), new NoLineNumberPrinter(), "org/jd/core/v1/stub/EcjUnusedNew");
        }

        String source = printed.replaceAll("\\s+", " ");

        assertTrue(printed, source.contains("try { new InputStreamReader(new ByteArrayInputStream(new byte[0]), value); this.encoding = value; }"));
        assertTrue(printed, source.contains("new StringBuilder(value); this.names.add(new String(value));"));
        assertTrue(printed, source.contains("new Object() {"));
        // the operands of the call are under the object on the stack
        assertTrue(printed, source.contains("new StringBuilder(\"one\"); yield 1;"));
        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject("org/jd/core/v1/stub/EcjUnusedNew", printed)));
    }
}
