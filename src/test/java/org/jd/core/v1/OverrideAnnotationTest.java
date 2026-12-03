package org.jd.core.v1;

import org.jd.core.v1.loader.ClassPathLoader;
import org.jd.core.v1.printer.PlainTextPrinter;
import org.junit.Test;

import java.util.Collections;

public class OverrideAnnotationTest extends AbstractJdTest {
    private static final String TYPE = "org/jd/core/v1/stub/OverrideAnnotationSample";

    @Test
    public void reconstructsOverrides() throws Exception {
        String source = decompileSuccess(new ClassPathLoader(), new PlainTextPrinter(), TYPE, Collections.emptyMap());

        assertTrue(source.contains("@java.lang.Override public void run()"));
        assertTrue(source.contains("@java.lang.Override public String toString()"));
        assertFalse(source.contains("@java.lang.Override public void unrelated()"));
        assertFalse(source.contains("@java.lang.Override public static"));
    }

    @Test
    public void preservesRealignedOutput() throws Exception {
        String source = decompileSuccess(new ClassPathLoader(), new PlainTextPrinter(), TYPE,
                Collections.singletonMap("realignLineNumbers", Boolean.TRUE));

        assertFalse(source.contains("@java.lang.Override"));
        assertTrue(source.contains("public void run()"));
    }
}
