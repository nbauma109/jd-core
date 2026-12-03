/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * Generated with OpenAI GPT-6.2.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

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

        assertTrue(source.matches("(?s).*@(?:java\\.lang\\.)?Override\\s+.*public void run\\(\\).*"));
        assertTrue(source.matches("(?s).*@(?:java\\.lang\\.)?Override\\s+.*public String toString\\(\\).*"));
        assertFalse(source.matches("(?s).*@(?:java\\.lang\\.)?Override\\s+[^;{}]*public void unrelated\\(\\).*"));
        assertFalse(source.matches("(?s).*@(?:java\\.lang\\.)?Override\\s+[^;{}]*public static.*"));
    }

    @Test
    public void preservesRealignedOutput() throws Exception {
        String source = decompileSuccess(new ClassPathLoader(), new PlainTextPrinter(), TYPE,
                Collections.singletonMap("realignLineNumbers", Boolean.TRUE));

        assertFalse(source.contains("@Override") || source.contains("@java.lang.Override"));
        assertTrue(source.contains("public void run()"));
    }
}
