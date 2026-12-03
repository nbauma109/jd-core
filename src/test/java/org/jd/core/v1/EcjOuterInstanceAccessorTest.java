/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.loader.ClassPathLoader;
import org.jd.core.v1.loader.ZipLoader;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.jd.core.v1.stub.AccessorLookalike;
import org.junit.Test;

import java.io.InputStream;

public class EcjOuterInstanceAccessorTest extends AbstractJdTest {

    /** 'access$1(this$1)' is the outer instance: it has no receiver of its own to print */
    @Test
    public void testAccessorWhichReturnsTheOuterInstance() throws Exception {
        String printed;

        try (InputStream is = getClass().getResourceAsStream("/jar/ecj-outer-instance-accessor-ecj-17.jar")) {
            printed = decompileSuccess(new ZipLoader(is), new NoLineNumberPrinter(), "org/jd/core/v1/stub/EcjOuterInstanceAccessor");
        }

        String source = printed.replaceAll("\\s+", " ");

        assertFalse(printed, source.contains("access$"));
        assertTrue(printed, source.contains("expectedModCount = EcjOuterInstanceAccessor.this.modCount;"));
        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject("org/jd/core/v1/stub/EcjOuterInstanceAccessor", printed)));
    }

    /** A method which reads more than a field of its argument is no accessor: its call is not replaced with a part of what it reads */
    @Test
    public void testMethodNamedLikeAnAccessorWhichReadsFurther() throws Exception {
        String internalClassName = AccessorLookalike.class.getName().replace('.', '/');
        String printed = decompileSuccess(new ClassPathLoader(), new NoLineNumberPrinter(), internalClassName);

        assertTrue(printed, printed.contains("access$000(lookalike)"));
    }
}
