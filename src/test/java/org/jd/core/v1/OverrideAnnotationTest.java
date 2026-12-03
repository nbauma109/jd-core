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

import java.util.Collections;
import java.util.regex.Pattern;

public class OverrideAnnotationTest extends AbstractJdTest {
    private static final String TYPE = "org/jd/core/v1/stub/OverrideAnnotationSample";

    public void testReconstructsOverrides() throws Exception {
        String source = decompileSuccess(new ClassPathLoader(), new PlainTextPrinter(), TYPE, Collections.emptyMap());

        assertOverride(source, "public void run()", true);
        assertOverride(source, "public String toString()", true);
        assertOverride(source, "public void unrelated()", false);
        assertOverride(source, "public static void staticMethod()", false);
    }

    private static void assertOverride(String source, String declaration, boolean expected) {
        String unnumbered = source.replaceAll("(?m)^/\\*[^\\n]*?\\*/\\s*", "");
        Pattern pattern = Pattern.compile("@(?:java\\.lang\\.)?Override\\s+" + Pattern.quote(declaration));
        assertEquals(declaration, expected, pattern.matcher(unnumbered).find());
    }

    public void testPreservesRealignedOutput() throws Exception {
        String source = decompileSuccess(new ClassPathLoader(), new PlainTextPrinter(), TYPE,
                Collections.singletonMap("realignLineNumbers", Boolean.TRUE));

        assertFalse(source.contains("@Override") || source.contains("@java.lang.Override"));
        assertTrue(source.contains("public void run()"));
    }
}
