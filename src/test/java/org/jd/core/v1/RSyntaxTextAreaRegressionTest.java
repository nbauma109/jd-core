/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.apache.commons.math3.geometry.partitioning.AbstractRegion;
import com.fasterxml.jackson.databind.JavaType;
import org.jd.core.v1.loader.ZipLoader;
import org.jd.core.v1.printer.PlainTextPrinter;
import org.junit.Test;

import java.io.InputStream;
import java.util.Map;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RSyntaxTextAreaRegressionTest {
    private String decompile(String name) throws Exception {
        try (InputStream in = RSyntaxTextArea.class.getProtectionDomain().getCodeSource().getLocation().openStream()) {
            PlainTextPrinter printer = new PlainTextPrinter();
            new ClassFileToJavaSourceDecompiler().decompile(new ZipLoader(in), printer, "org/fife/ui/" + name, Map.of());
            return printer.toString();
        }
    }

    @Test
    public void testUnboxingBeforeNarrowing() throws Exception {
        assertTrue(decompile("rsyntaxtextarea/RtfToText").contains(".intValue()"));
    }

    @Test
    public void testInheritedInnerClassConstructor() throws Exception {
        String source = decompile("rsyntaxtextarea/RSyntaxDocument");
        assertTrue(source.contains("DefaultDocumentEvent(firstLine, line,"));
        assertFalse(source.contains("DefaultDocumentEvent(this,"));
    }

    @Test
    public void testRawCollectionWithHeterogeneousValues() throws Exception {
        String source = decompile("rtextarea/SearchEngine");
        // the class file declares no type arguments for it: the type of its first value is not its type argument
        assertTrue(source.contains("ArrayList matches = new ArrayList()"));
        assertFalse(source.contains("ArrayList<Point> matches"));
    }

    @Test
    public void testCompatibleParameterizedCollectionValues() throws Exception {
        try (InputStream in = AbstractRegion.class.getProtectionDomain().getCodeSource().getLocation().openStream()) {
            PlainTextPrinter printer = new PlainTextPrinter();
            new ClassFileToJavaSourceDecompiler().decompile(new ZipLoader(in), printer,
                    "org/apache/commons/math3/geometry/partitioning/AbstractRegion", Map.of());
            String source = printer.toString();
            assertTrue(source.contains("ArrayList<SubHyperplane<S>> plusList"));
            assertTrue(source.contains("ArrayList<SubHyperplane<S>> minusList"));
        }
    }

    @Test
    public void testNullDoesNotWidenCollectionElementType() throws Exception {
        try (InputStream in = JavaType.class.getProtectionDomain().getCodeSource().getLocation().openStream()) {
            PlainTextPrinter printer = new PlainTextPrinter();
            new ClassFileToJavaSourceDecompiler().decompile(new ZipLoader(in), printer,
                    "com/fasterxml/jackson/databind/introspect/AnnotatedCreatorCollector", Map.of());
            String source = printer.toString();
            assertTrue(source.contains("List<AnnotatedConstructor> result;"));
            assertTrue(source.contains("result = Collections.emptyList();"));
            assertTrue(source.contains("List<AnnotatedMethod> result = new ArrayList"));
        }
    }

    @Test
    public void testOuterInstanceAfterAnonymousClass() throws Exception {
        String source = decompile("rtextarea/ClipboardHistoryPopup");
        assertTrue(source.contains("ClipboardHistoryPopup.this.list.getInputMap()"));
        assertFalse(source.contains("this$0"));
    }

    @Test
    public void testSuperMethodWithoutOverride() throws Exception {
        assertTrue(decompile("rtextarea/RTextAreaBase").contains("super.setUI("));
    }

    @Test
    public void testWideningWithOverloadedMethod() throws Exception {
        assertTrue(decompile("rsyntaxtextarea/RtfGenerator").contains(".append((int)ch)"));
    }
}
