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
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Indexes inherited method signatures once per decompilation. */
public final class OverrideMethodFinder {
    private static final int EXCLUDED_FLAGS = Const.ACC_PRIVATE | Const.ACC_STATIC
            | Const.ACC_SYNTHETIC | Const.ACC_BRIDGE;
    private static final int CLASS_MAJOR_OFFSET = 44;
    private static final int MIN_CT_SYM_FEATURE = 8;
    private static final Path CT_SYM_PATH = Path.of(System.getProperty("java.home"), "lib", "ct.sym");
    private static final Map<Character, Map<String, String>> CT_SYM_INDEX = new ConcurrentHashMap<>();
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
        int targetRelease = targetJdkRelease(owner.getMajorVersion());
        if (!owner.isInterface() && owner.getSuperclassNameIndex() != 0) {
            collect(owner.getSuperTypeName(), ownerPackage, true, includeInterfaces, targetRelease, signatures, visited);
        }
        if (includeInterfaces) {
            for (String parent : owner.getInterfaceTypeNames()) {
                collect(parent, ownerPackage, false, true, targetRelease, signatures, visited);
            }
        }
        return signatures;
    }

    private void collect(String name, String ownerPackage, boolean samePackageChain, boolean includeInterfaces,
            int targetRelease, Set<String> signatures, Set<String> visited) {
        boolean samePackage = samePackageChain && ownerPackage.equals(InheritedMethodFinder.packageOf(name));
        if (!visited.add(name + ':' + samePackage)) {
            return;
        }
        ParentMethods parent = parents.computeIfAbsent(targetRelease + ":" + name, k -> load(name, targetRelease));
        for (InheritedMethod method : parent.methods()) {
            if (method.visible() || samePackage) {
                signatures.add(method.signature());
            }
        }
        if (parent.superclass() != null) {
            collect(parent.superclass(), ownerPackage, samePackage, includeInterfaces, targetRelease, signatures, visited);
        }
        if (includeInterfaces) {
            for (String superInterface : parent.interfaces()) {
                collect(superInterface, ownerPackage, false, true, targetRelease, signatures, visited);
            }
        }
    }

    private ParentMethods load(String name, int targetRelease) {
        try {
            if (loader.canLoad(name)) {
                byte[] bytes = loader.load(name);
                if (bytes != null) {
                    return index(new ClassParser(new ByteArrayInputStream(bytes), name).parse());
                }
            } else if (targetRelease > 0 && isJdkType(name)) {
                byte[] bytes = loadFromCtSym(name, targetRelease);
                if (bytes != null) {
                    return index(new ClassParser(new ByteArrayInputStream(bytes), name).parse());
                }
                if (!Files.isRegularFile(CT_SYM_PATH) && "java/lang/Object".equals(name)
                        && classPathLoader.canLoad(name)) {
                    byte[] objBytes = classPathLoader.load(name);
                    if (objBytes != null) {
                        return index(new ClassParser(new ByteArrayInputStream(objBytes), name).parse());
                    }
                }
                return new ParentMethods(null, List.of(), List.of());
            } else if (classPathLoader.canLoad(name)) {
                byte[] bytes = classPathLoader.load(name);
                if (bytes != null) {
                    return index(new ClassParser(new ByteArrayInputStream(bytes), name).parse());
                }
            }
        } catch (IOException | ClassFormatException e) {
            // Missing or malformed ancestors are not evidence of an override.
        }
        return new ParentMethods(null, List.of(), List.of());
    }

    private static int targetJdkRelease(int majorVersion) {
        int ownerFeature = majorVersion - CLASS_MAJOR_OFFSET;
        int runningFeature = Runtime.version().feature();
        if (ownerFeature >= runningFeature) {
            return 0;
        }
        return Math.max(MIN_CT_SYM_FEATURE, ownerFeature);
    }

    private static boolean isJdkType(String internalName) {
        return internalName.startsWith("java/")
                || internalName.startsWith("javax/")
                || internalName.startsWith("jdk/")
                || internalName.startsWith("sun/")
                || internalName.startsWith("com/sun/")
                || internalName.startsWith("org/ietf/")
                || internalName.startsWith("org/omg/")
                || internalName.startsWith("org/w3c/")
                || internalName.startsWith("org/xml/");
    }

    private static byte[] loadFromCtSym(String internalName, int targetRelease) throws IOException {
        if (!Files.isRegularFile(CT_SYM_PATH) || targetRelease < MIN_CT_SYM_FEATURE || targetRelease > 35) {
            return null;
        }
        char releaseChar = Character.toUpperCase(Character.forDigit(targetRelease, 36));
        Map<String, String> entries = CT_SYM_INDEX.computeIfAbsent(releaseChar, OverrideMethodFinder::indexCtSym);
        String entryName = entries.get(internalName);
        if (entryName == null) {
            return null;
        }
        try (ZipFile zip = new ZipFile(CT_SYM_PATH.toFile())) {
            ZipEntry entry = zip.getEntry(entryName);
            if (entry == null) {
                return null;
            }
            try (InputStream in = zip.getInputStream(entry)) {
                return in.readAllBytes();
            }
        }
    }

    private static Map<String, String> indexCtSym(char releaseChar) {
        Map<String, String> entries = new HashMap<>();
        try (ZipFile zip = new ZipFile(CT_SYM_PATH.toFile())) {
            Enumeration<? extends ZipEntry> all = zip.entries();
            while (all.hasMoreElements()) {
                String entryName = all.nextElement().getName();
                if (!entryName.endsWith(".sig")) {
                    continue;
                }
                int firstSlash = entryName.indexOf('/');
                if (firstSlash <= 0 || entryName.substring(0, firstSlash).indexOf(releaseChar) < 0) {
                    continue;
                }
                int secondSlash = entryName.indexOf('/', firstSlash + 1);
                if (secondSlash < 0) {
                    continue;
                }
                String internalName = entryName.substring(secondSlash + 1, entryName.length() - 4);
                entries.put(internalName, entryName);
            }
        } catch (IOException ignored) {
            // Fall back to empty index when ct.sym cannot be read.
        }
        return entries;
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
