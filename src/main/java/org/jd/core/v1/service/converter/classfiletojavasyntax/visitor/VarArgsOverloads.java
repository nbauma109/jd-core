/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.visitor;

import org.jd.core.v1.model.javasyntax.declaration.ArrayVariableInitializer;
import org.jd.core.v1.model.javasyntax.declaration.VariableInitializer;
import org.jd.core.v1.model.javasyntax.expression.AbstractLambdaExpression;
import org.jd.core.v1.model.javasyntax.expression.BaseExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.Expressions;
import org.jd.core.v1.model.javasyntax.expression.MethodReferenceExpression;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.Type;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.jd.core.v1.util.StringConstants;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.apache.bcel.Const;
import org.apache.bcel.classfile.JavaClass;

/** Tells whether the way a variable arity argument is written selects the method or constructor which the bytecode calls */
final class VarArgsOverloads {

    private final TypeMaker typeMaker;
    private final ClassFiles classFiles;

    VarArgsOverloads(TypeMaker typeMaker, ClassFiles classFiles) {
        this.typeMaker = typeMaker;
        this.classFiles = classFiles;
    }

    private static final Set<String> BOXED_TYPES = Set.of("Ljava/lang/Boolean;", "Ljava/lang/Byte;", "Ljava/lang/Character;", "Ljava/lang/Short;",
            "Ljava/lang/Integer;", "Ljava/lang/Long;", "Ljava/lang/Float;", "Ljava/lang/Double;");

    /** @return the arguments of the call once the elements of the array take its place */
    static Expressions spelledArguments(BaseExpression parameters, ArrayVariableInitializer elements) {
        Expressions spelled = new Expressions();

        if (parameters.isList()) {
            spelled.addAll(parameters.getList().subList(0, parameters.size() - 1));
        }
        for (VariableInitializer element : elements) {
            spelled.add(element.getExpression());
        }
        return spelled;
    }

    /** @return true if the class, or one which it extends, has a method of that name and of a fixed arity which takes the arguments */
    boolean hasFixedArityOverload(String internalName, String name, List<Expression> arguments) {
        for (JavaClass owner = classFiles.parseClass(internalName); owner != null && owner.getSuperclassNameIndex() != 0; owner = classFiles.parseClass(owner.getSuperclassName().replace('.', '/'))) {
            if (Arrays.stream(owner.getMethods()).anyMatch(method -> method.getName().equals(name) && (method.getAccessFlags() & Const.ACC_VARARGS) == 0
                    && takes(method.getArgumentTypes(), arguments))) {
                return true;
            }
        }
        return false;
    }

    private boolean takes(org.apache.bcel.generic.Type[] parameterTypes, List<Expression> arguments) {
        return parameterTypes.length == arguments.size()
                && IntStream.range(0, parameterTypes.length).allMatch(i -> isPassable(arguments.get(i), parameterTypes[i].getSignature()));
    }

    /** @return true if the argument can be passed to a parameter of that descriptor, boxed or unboxed if need be */
    private boolean isPassable(Expression argument, String parameter) {
        Type argumentType = argument.getType();

        if (argument.isNullExpression()) {
            return parameter.length() > 1;
        }
        if (argumentType.isPrimitiveType() && argumentType.getDimension() == 0) {
            // the primitive type itself, or a super type of its box
            return parameter.length() == 1 || parameter.startsWith("Ljava/lang/") || "Ljava/io/Serializable;".equals(parameter);
        }
        if (parameter.length() == 1) {
            return BOXED_TYPES.contains(argumentType.getDescriptor());
        }
        if (parameter.equals(argumentType.getDescriptor())) {
            return true;
        }
        if ("Ljava/lang/Object;".equals(parameter)) {
            // a lambda or a method reference has no type of its own: 'Object' cannot be its target
            return !(argument instanceof AbstractLambdaExpression) && !(argument instanceof MethodReferenceExpression);
        }
        if (argumentType.getDimension() > 0) {
            return isArrayPassableTo(argumentType, parameter);
        }
        return argumentType instanceof ObjectType objectType && objectType.getDimension() == 0 && parameter.startsWith("L")
                && typeMaker.isRawTypeAssignable(typeMaker.makeFromInternalTypeName(parameter.substring(1, parameter.length() - 1)), objectType);
    }

    private boolean isArrayPassableTo(Type argumentType, String parameter) {
        if (parameter.startsWith("L")) {
            return isArraySuperType(typeMaker.makeFromInternalTypeName(parameter.substring(1, parameter.length() - 1)));
        }
        return parameter.startsWith("[") && isArrayTypeAssignable(argumentType, typeMaker.makeFromSignature(parameter));
    }

    /** @return true if the class, or one which it extends, has a method of that name whose parameter types are the ones of the descriptor without the last one */
    boolean hasOverloadWithoutTheLastParameterType(String internalName, String name, String descriptor) {
        org.apache.bcel.generic.Type[] types = org.apache.bcel.generic.Type.getArgumentTypes(descriptor);
        org.apache.bcel.generic.Type[] others = Arrays.copyOf(types, types.length - 1);

        for (JavaClass owner = classFiles.parseClass(internalName); owner != null && owner.getSuperclassNameIndex() != 0; owner = classFiles.parseClass(owner.getSuperclassName().replace('.', '/'))) {
            if (Arrays.stream(owner.getMethods()).anyMatch(method -> method.getName().equals(name) && Arrays.equals(method.getArgumentTypes(), others))) {
                return true;
            }
        }
        return false;
    }

    boolean hasOtherVarArgsConstructorOverload(String internalName, String descriptor, List<Expression> spelled) {
        JavaClass owner = classFiles.parseClass(internalName);
        return owner != null && Arrays.stream(owner.getMethods()).anyMatch(method ->
                StringConstants.INSTANCE_CONSTRUCTOR.equals(method.getName())
                        && (method.getAccessFlags() & Const.ACC_VARARGS) != 0
                        && !method.getSignature().equals(descriptor)
                        && (takes(method.getArgumentTypes(), spelled) || takesVarArgs(method.getArgumentTypes(), spelled)));
    }

    private boolean takesVarArgs(org.apache.bcel.generic.Type[] parameterTypes, List<Expression> arguments) {
        int fixedCount = parameterTypes.length - 1;
        if (fixedCount < 0 || arguments.size() < fixedCount) {
            return false;
        }
        String varArgSignature = parameterTypes[fixedCount].getSignature();
        return varArgSignature.startsWith("[")
                && IntStream.range(0, fixedCount).allMatch(i -> isPassable(arguments.get(i), parameterTypes[i].getSignature()))
                && IntStream.range(fixedCount, arguments.size()).allMatch(i -> isPassable(arguments.get(i), varArgSignature.substring(1)));
    }

    private static boolean isArraySuperType(ObjectType type) {
        String internalName = type.getInternalName();
        return StringConstants.JAVA_LANG_OBJECT.equals(internalName)
                || "java/lang/Cloneable".equals(internalName)
                || "java/io/Serializable".equals(internalName);
    }

    boolean isAmbiguousSingleVarArgElement(ArrayVariableInitializer elements, Type varArgsArrayType) {
        if (elements.size() != 1) {
            return false;
        }
        Expression single = elements.getFirst().getExpression();
        if (single == null || single.isNullExpression()) {
            return true;
        }
        return isArrayTypeAssignable(single.getType(), varArgsArrayType);
    }

    private boolean isArrayTypeAssignable(Type sourceType, Type targetType) {
        Type targetElementType = targetType.createType(0);
        if (sourceType.getDimension() == 0 || !targetElementType.isObjectType()) {
            return false;
        }
        if (sourceType.getDimension() > targetType.getDimension()) {
            return isArraySuperType((ObjectType) targetElementType);
        }
        Type sourceElementType = sourceType.createType(0);
        return sourceType.getDimension() == targetType.getDimension()
                && sourceElementType.isObjectType()
                && typeMaker.isRawTypeAssignable((ObjectType) targetElementType, (ObjectType) sourceElementType);
    }
}
