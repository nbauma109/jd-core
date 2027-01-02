/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.visitor;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.apache.bcel.classfile.ClassParser;
import org.apache.bcel.classfile.JavaClass;
import org.jd.core.v1.api.loader.Loader;

/** Reads the class files which the loader, or else the JDK, gives */
final class ClassFiles {

    private final Loader loader;

    ClassFiles(Loader loader) {
        this.loader = loader;
    }

    /** @return the class, or null when the loader does not give it or it cannot be read */
    JavaClass parseClass(String internalName) {
        try {
            if (loader.canLoad(internalName)) {
                return new ClassParser(new ByteArrayInputStream(loader.load(internalName)), internalName).parse();
            }
            // (a class of the JDK, which the loader does not give)
            return new ClassParser(ClassLoader.getSystemResourceAsStream(internalName + ".class"), internalName).parse();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }
}
