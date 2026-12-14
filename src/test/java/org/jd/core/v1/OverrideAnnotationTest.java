/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * Generated with OpenAI GPT-6.2.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.loader.ClassPathLoader;
import org.jd.core.v1.printer.PlainTextPrinter;

import java.util.Collections;
import java.util.List;
import java.util.Map;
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

    public void testSkipsNewerJdkInterfaceMethodsOnJava8Class() throws Exception {
        String name = "Java8CharSequenceSample";
        String source = """
                public class Java8CharSequenceSample implements CharSequence {
                    @Override public int length() { return 0; }
                    @Override public char charAt(int index) { return 0; }
                    @Override public CharSequence subSequence(int start, int end) { return this; }
                    public boolean isEmpty() { return true; }
                    public void getChars(int srcBegin, int srcEnd, char[] dst, int dstBegin) {}
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertEquals(List.of(), CompilerUtil.compileWithJavac("1.8", original, new InMemoryJavaSourceFileObject(name, source)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, name, Map.of());
        String decompiled = printer.toString();

        assertOverride(decompiled, "public int length()", true);
        assertOverride(decompiled, "public boolean isEmpty()", false);
        assertOverride(decompiled, "public void getChars(int srcBegin, int srcEnd, char[] dst, int dstBegin)", false);
    }
}
