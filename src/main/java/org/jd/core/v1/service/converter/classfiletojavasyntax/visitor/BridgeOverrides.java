/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.visitor;

import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileBodyDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileConstructorOrMethodDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.InheritedMethodFinder;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.bcel.generic.ConstantPoolGen;
import org.apache.bcel.generic.InstructionHandle;
import org.apache.bcel.generic.InstructionList;
import org.apache.bcel.generic.InvokeInstruction;

import static org.apache.bcel.Const.ACC_BRIDGE;
import static org.apache.bcel.Const.ACC_PRIVATE;
import static org.apache.bcel.Const.ACC_SYNTHETIC;

/** Tells whether the methods of a class body override inherited ones */
final class BridgeOverrides {

    private final TypeMaker typeMaker;
    private final InheritedMethodFinder inheritedMethodFinder;

    BridgeOverrides(TypeMaker typeMaker, InheritedMethodFinder inheritedMethodFinder) {
        this.typeMaker = typeMaker;
        this.inheritedMethodFinder = inheritedMethodFinder;
    }

    /** @return the name and the descriptor of the method which a bridge method calls, null if it cannot be found */
    private static String bridgedMethod(org.apache.bcel.classfile.Method bridge) {
        if (bridge.getCode() == null) {
            return null;
        }

        ConstantPoolGen constants = new ConstantPoolGen(bridge.getConstantPool());

        for (InstructionHandle handle : new InstructionList(bridge.getCode().getCode()).getInstructionHandles()) {
            if (handle.getInstruction() instanceof InvokeInstruction invocation) {
                return invocation.getName(constants) + invocation.getSignature(constants);
            }
        }
        return null;
    }

    private static String packageOf(String internalName) {
        int index = internalName.lastIndexOf('/');

        return index < 0 ? "" : internalName.substring(0, index);
    }

    static boolean overridesWithABridgeMethod(ClassFileBodyDeclaration body) {
        return Optional.ofNullable(body.getMethodDeclarations()).stream().flatMap(List::stream).anyMatch(declaration -> (declaration.getFlags() & ACC_BRIDGE) != 0);
    }

    boolean declaresNewMethod(ClassFileBodyDeclaration body, ObjectType superType) {
        if (body.getMethodDeclarations() == null) {
            return false;
        }

        // The methods which a bridge method of the class delegates to override a generic method
        Set<String> bridgedMethods = body.getMethodDeclarations().stream()
                .filter(declaration -> (declaration.getFlags() & ACC_BRIDGE) != 0)
                .map(declaration -> bridgedMethod(declaration.getMethod()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        for (ClassFileConstructorOrMethodDeclaration declaration : body.getMethodDeclarations()) {
            org.apache.bcel.classfile.Method method = declaration.getMethod();

            if ((declaration.getFlags() & (ACC_PRIVATE | ACC_SYNTHETIC | ACC_BRIDGE)) == 0 && method.getName().charAt(0) != '<'
                    && !overridesInheritedMethod(method, superType, bridgedMethods, packageOf(body.getInternalTypeName()))) {
                return true;
            }
        }
        return false;
    }

    private boolean overridesInheritedMethod(org.apache.bcel.classfile.Method method, ObjectType superType, Set<String> bridgedMethods, String inheritingPackage) {
        if (typeMaker.matchCount(superType.getInternalName(), method.getName(), method.getArgumentTypes().length, false) == 0) {
            return false;
        }
        if (inheritedMethodFinder == null || bridgedMethods.contains(method.getName() + method.getSignature())) {
            // (a bridge method is the proof that a method overrides one whose parameter types are generic)
            return true;
        }

        Set<String> inherited = inheritedMethodFinder.parameterDescriptors(superType.getInternalName(), method.getName(), inheritingPackage);
        String signature = method.getSignature();

        // Unknown inherited methods: the name and the number of parameters decide
        return inherited == null || inherited.contains(signature.substring(0, signature.indexOf(')') + 1));
    }
}
