/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * Generated with OpenAI GPT-6.2.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.ClassFormatException;
import org.apache.bcel.classfile.ClassParser;
import org.apache.bcel.classfile.JavaClass;
import org.apache.bcel.classfile.Method;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.loader.ClassPathLoader;
import org.jd.core.v1.model.classfile.ClassFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Indexes inherited method signatures once per decompilation. */
public final class OverrideMethodFinder {
    private static final int EXCLUDED_FLAGS = Const.ACC_PRIVATE | Const.ACC_STATIC
            | Const.ACC_SYNTHETIC | Const.ACC_BRIDGE;
    private final Loader loader;
    private final Loader classPathLoader = new ClassPathLoader();
    private final Map<String, ParentMethods> parents = new HashMap<>();
    private final Map<String, Set<String>> inherited = new HashMap<>();

    public OverrideMethodFinder(Loader loader) {
        this.loader = loader;
    }

    public boolean overrides(ClassFile owner, Method method) {
        if ((method.getAccessFlags() & EXCLUDED_FLAGS) != 0 || method.getName().startsWith("<")
                || owner.getMajorVersion() < Const.MAJOR_1_5 || owner.isAnnotation()) {
            return false;
        }
        return inherited.computeIfAbsent(owner.getInternalTypeName(), name -> inheritedMethods(owner))
                .contains(key(method));
    }

    private Set<String> inheritedMethods(ClassFile owner) {
        Set<String> signatures = new HashSet<>();
        Set<String> visited = new HashSet<>();
        String ownerPackage = InheritedMethodFinder.packageOf(owner.getInternalTypeName());
        boolean includeInterfaces = owner.getMajorVersion() > Const.MAJOR_1_5;
        if (!owner.isInterface() && owner.getSuperclassNameIndex() != 0) {
            collect(owner.getSuperTypeName(), ownerPackage, true, includeInterfaces, signatures, visited);
        }
        if (includeInterfaces) {
            for (String parent : owner.getInterfaceTypeNames()) {
                collect(parent, ownerPackage, false, true, signatures, visited);
            }
        }
        return signatures;
    }

    private void collect(String name, String ownerPackage, boolean samePackageChain, boolean includeInterfaces,
            Set<String> signatures, Set<String> visited) {
        boolean samePackage = samePackageChain && ownerPackage.equals(InheritedMethodFinder.packageOf(name));
        if (!visited.add(name + ':' + samePackage)) {
            return;
        }
        ParentMethods parent = parents.computeIfAbsent(name, this::load);
        for (InheritedMethod method : parent.methods()) {
            if (method.visible() || samePackage) {
                signatures.add(method.signature());
            }
        }
        if (parent.superclass() != null) {
            collect(parent.superclass(), ownerPackage, samePackage, includeInterfaces, signatures, visited);
        }
        if (includeInterfaces) {
            for (String superInterface : parent.interfaces()) {
                collect(superInterface, ownerPackage, false, true, signatures, visited);
            }
        }
    }

    private ParentMethods load(String name) {
        try {
            Loader source = loader.canLoad(name) ? loader : classPathLoader;
            if (source.canLoad(name)) {
                byte[] bytes = source.load(name);
                if (bytes != null) {
                    return index(new ClassParser(new ByteArrayInputStream(bytes), name).parse());
                }
            }
        } catch (IOException | ClassFormatException e) {
            // Missing or malformed ancestors are not evidence of an override.
        }
        return new ParentMethods(null, List.of(), List.of());
    }

    private static ParentMethods index(JavaClass parent) {
        List<InheritedMethod> methods = new ArrayList<>();
        for (Method method : parent.getMethods()) {
            if ((method.getAccessFlags() & (EXCLUDED_FLAGS | Const.ACC_FINAL)) == 0
                    && !method.getName().startsWith("<")) {
                methods.add(new InheritedMethod(key(method), method.isPublic() || method.isProtected()));
            }
        }
        List<String> interfaces = new ArrayList<>();
        for (String name : parent.getInterfaceNames()) {
            interfaces.add(name.replace('.', '/'));
        }
        String superclass = parent.getSuperclassNameIndex() == 0 || parent.isInterface()
                ? null : parent.getSuperclassName().replace('.', '/');
        return new ParentMethods(superclass, interfaces, methods);
    }

    private static String key(Method method) {
        return method.getName() + method.getSignature();
    }

    private record InheritedMethod(String signature, boolean visible) {
    }

    private record ParentMethods(String superclass, List<String> interfaces, List<InheritedMethod> methods) {
    }
}
