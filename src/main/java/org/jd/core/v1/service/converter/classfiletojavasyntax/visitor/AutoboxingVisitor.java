/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.visitor;

import org.jd.core.v1.model.javasyntax.declaration.BodyDeclaration;
import org.jd.core.v1.model.javasyntax.expression.ConstructorInvocationExpression;
import org.jd.core.v1.model.javasyntax.expression.CastExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.MethodInvocationExpression;
import org.jd.core.v1.model.javasyntax.type.BaseType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.Type;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileBodyDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileMethodInvocationExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.jd.core.v1.util.StringConstants;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import static org.apache.bcel.Const.MAJOR_1_5;

public class AutoboxingVisitor extends AbstractUpdateExpressionVisitor {
    protected static final Map<String, String> VALUEOF_DESCRIPTOR_MAP = new HashMap<>();

    protected static final Map<String, String> VALUE_DESCRIPTOR_MAP = new HashMap<>();
    protected static final Map<String, String> VALUE_METHODNAME_MAP = new HashMap<>();

    static {
        VALUEOF_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_BYTE, "(B)Ljava/lang/Byte;");
        VALUEOF_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_CHARACTER, "(C)Ljava/lang/Character;");
        VALUEOF_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_FLOAT, "(F)Ljava/lang/Float;");
        VALUEOF_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_INTEGER, "(I)Ljava/lang/Integer;");
        VALUEOF_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_LONG, "(J)Ljava/lang/Long;");
        VALUEOF_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_SHORT, "(S)Ljava/lang/Short;");
        VALUEOF_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_DOUBLE, "(D)Ljava/lang/Double;");
        VALUEOF_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_BOOLEAN, "(Z)Ljava/lang/Boolean;");

        VALUE_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_BYTE, "()B");
        VALUE_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_CHARACTER, "()C");
        VALUE_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_FLOAT, "()F");
        VALUE_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_INTEGER, "()I");
        VALUE_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_LONG, "()J");
        VALUE_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_SHORT, "()S");
        VALUE_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_DOUBLE, "()D");
        VALUE_DESCRIPTOR_MAP.put(StringConstants.JAVA_LANG_BOOLEAN, "()Z");

        VALUE_METHODNAME_MAP.put(StringConstants.JAVA_LANG_BYTE, "byteValue");
        VALUE_METHODNAME_MAP.put(StringConstants.JAVA_LANG_CHARACTER, "charValue");
        VALUE_METHODNAME_MAP.put(StringConstants.JAVA_LANG_FLOAT, "floatValue");
        VALUE_METHODNAME_MAP.put(StringConstants.JAVA_LANG_INTEGER, "intValue");
        VALUE_METHODNAME_MAP.put(StringConstants.JAVA_LANG_LONG, "longValue");
        VALUE_METHODNAME_MAP.put(StringConstants.JAVA_LANG_SHORT, "shortValue");
        VALUE_METHODNAME_MAP.put(StringConstants.JAVA_LANG_DOUBLE, "doubleValue");
        VALUE_METHODNAME_MAP.put(StringConstants.JAVA_LANG_BOOLEAN, "booleanValue");
    }

    private final TypeMaker typeMaker;
    private String currentInternalTypeName;
    private String currentMethodName;

    public AutoboxingVisitor(TypeMaker typeMaker) {
        this.typeMaker = typeMaker;
    }

    @Override
    public void visit(BodyDeclaration declaration) {
        ClassFileBodyDeclaration cfbd = (ClassFileBodyDeclaration)declaration;
        boolean autoBoxingSupported = cfbd.getClassFile().getMajorVersion() >= MAJOR_1_5;

        if (autoBoxingSupported) {
            safeAccept(declaration.getMemberDeclarations());
        }
    }

    @Override
    public void visit(org.jd.core.v1.model.javasyntax.declaration.MethodDeclaration declaration) {
        String previousInternalTypeName = currentInternalTypeName;
        String previousMethodName = currentMethodName;

        currentMethodName = declaration.getName();
        if (declaration instanceof org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileMethodDeclaration cfmd) {
            currentInternalTypeName = cfmd.getBodyDeclaration().getInternalTypeName();
        }

        super.visit(declaration);

        currentInternalTypeName = previousInternalTypeName;
        currentMethodName = previousMethodName;
    }

    @Override
    public void visit(CastExpression expression) {
        if (expression.getType().isPrimitiveType() && expression.getExpression().isMethodInvocationExpression()
                && isUnboxingMethod(expression.getExpression())
                && !expression.getType().equals(expression.getExpression().getType())) {
            // A narrowing conversion after unboxing cannot cast the wrapper directly.
            expression.getExpression().accept(this);
        } else if (expression.getType().isGenericType() && isBoxingMethod(expression.getExpression())) {
            // '(T) Integer.valueOf(0)': the primitive cannot be cast to a type variable, only its box can
            expression.getExpression().accept(this);
        } else {
            super.visit(expression);
        }
    }

    /** 'Boolean.valueOf(test);' is a statement which discards the box: without the call, the test alone would be no statement */
    @Override
    public void visit(org.jd.core.v1.model.javasyntax.statement.ExpressionStatement statement) {
        if (isBoxingMethod(statement.getExpression()) || isUnboxingMethod(statement.getExpression())) {
            safeAccept(statement.getExpression());
        } else {
            super.visit(statement);
        }
    }

    @Override
    protected Expression updateExpression(Expression expression) {
        if (isJavaLangMethodInvocation(expression)) {

            if (expression.getExpression().isObjectTypeReferenceExpression()) {
                // static method invocation
                if (isBoxingMethod(expression))
                {
                    return expression.getParameters().getFirst();
                }
            } else // non-static method invocation
            if (isUnboxingMethod(expression))
            {
                return expression.getExpression();
            }
        }

        return expression;
    }

    public static boolean isJavaLangMethodInvocation(Expression expression) {
        return expression != null && expression.isMethodInvocationExpression() && expression.getInternalTypeName().startsWith("java/lang/");
    }

    public static boolean isBoxingMethod(Expression expression) {
        int parameterSize = expression.getParameters() == null ? 0 : expression.getParameters().size();
        String descriptor = VALUEOF_DESCRIPTOR_MAP.get(expression.getInternalTypeName());
        if (parameterSize == 1 &&
                "valueOf".equals(expression.getName()) &&
                expression.getDescriptor().equals(descriptor) &&
                expression instanceof ClassFileMethodInvocationExpression mie) {
            Type expressionType = expression.getParameters().getFirst().getType();
            BaseType parameterTypes = mie.getParameterTypes();
            return Objects.equals(parameterTypes, expressionType);
        }
        return false;
    }

    public static boolean isUnboxingMethod(Expression expression) {
        int parameterSize = expression.getParameters() == null ? 0 : expression.getParameters().size();
        return parameterSize == 0 &&
                expression.getName().equals(VALUE_METHODNAME_MAP.get(expression.getInternalTypeName())) &&
                expression.getDescriptor().equals(VALUE_DESCRIPTOR_MAP.get(expression.getInternalTypeName()));
    }

    @Override
    protected void maybeUpdateParameters(ConstructorInvocationExpression expression) {
        // disable (un)boxing due to possible constructor overloading
    }

    @Override
    protected void maybeUpdateParameters(MethodInvocationExpression expression) {
        BaseType parameterTypes = expression instanceof ClassFileMethodInvocationExpression mie ? mie.getParameterTypes() : null;

        if (parameterTypes == null || expression.getParameters() == null) {
            expression.setParameters(updateBaseExpression(expression.getParameters()));
            return;
        }

        boolean isSelfOverload = isSelfOverload(expression);
        boolean crossOverloadRisk = isOverloaded(expression);

        if (parameterTypes.isList() && expression.getParameters().isList()) {
            for (int i = 0; i < expression.getParameters().getList().size() && i < parameterTypes.getList().size(); i++) {
                Type parameterType = parameterTypes.getList().get(i);
                Expression parameter = expression.getParameters().getList().get(i);
                boolean skip = isSelfOverload || (crossOverloadRisk &&
                        (isRiskyToUnbox(expression, i) || isPrimitiveUnboxing(parameterType, parameter)));
                if (skip && isBoxingOrUnboxing(parameter)) {
                    continue;
                }
                if (shouldUpdateParameter(parameterType)) {
                    expression.getParameters().getList().set(i, updateExpression(expression.getParameters().getList().get(i)));
                }
            }
        } else {
            Type parameterType = parameterTypes.getFirst();
            Expression parameter = expression.getParameters().getFirst();
            boolean skip = isSelfOverload || (crossOverloadRisk &&
                    (isRiskyToUnbox(expression, 0) || isPrimitiveUnboxing(parameterType, parameter)));
            if ((!skip || !isBoxingOrUnboxing(expression.getParameters().getFirst())) && shouldUpdateParameter(parameterTypes.getFirst())) {
                expression.setParameters(updateExpression(expression.getParameters().getFirst()));
            }
        }
    }

    private static boolean isPrimitiveUnboxing(Type parameterType, Expression parameter) {
        return parameterType.isPrimitiveType() && parameter.isMethodInvocationExpression()
                && isUnboxingMethod(parameter);
    }

    private boolean isOverloaded(MethodInvocationExpression expression) {
        return typeMaker.matchCount(expression.getInternalTypeName(), expression.getName(), expression.getParameters().size(), false) > 1;
    }

    private static boolean isRiskyToUnbox(MethodInvocationExpression expression, int parameterIndex) {
        // Only the fully erased java.lang.Object signature (e.g. a generic method like Range<T>.fit(T))
        // is at risk: a sibling overload with a matching primitive parameter would then beat it in
        // overload resolution once the explicit box/unbox call is removed.
        return isObjectErasureParameter(expression.getDescriptor(), parameterIndex);
    }

    private static boolean isObjectErasureParameter(String descriptor, int parameterIndex) {
        int i = descriptor.indexOf('(') + 1;
        int end = descriptor.indexOf(')');
        int index = 0;
        while (i < end) {
            int start = i;
            while (descriptor.charAt(i) == '[') {
                i++;
            }
            char c = descriptor.charAt(i);
            String parameterDescriptor;
            if (c == 'L') {
                int semi = descriptor.indexOf(';', i);
                parameterDescriptor = descriptor.substring(start, semi + 1);
                i = semi + 1;
            } else {
                parameterDescriptor = descriptor.substring(start, i + 1);
                i++;
            }
            if (index == parameterIndex) {
                return "Ljava/lang/Object;".equals(parameterDescriptor);
            }
            index++;
        }
        return false;
    }

    private static boolean shouldUpdateParameter(Type parameterType) {
        if (parameterType == null) {
            return true;
        }
        if (parameterType.isGenericType()) {
            return false;
        }
        if (parameterType.isObjectType()) {
            return !ObjectType.TYPE_OBJECT.equals(parameterType);
        }
        return true;
    }

    private static boolean isBoxingOrUnboxing(Expression expression) {
        if (!isJavaLangMethodInvocation(expression)) {
            return false;
        }
        return isBoxingMethod(expression) || isUnboxingMethod(expression);
    }

    private boolean isSelfOverload(MethodInvocationExpression expression) {
        if (currentInternalTypeName == null || currentMethodName == null) {
            return false;
        }
        return currentMethodName.equals(expression.getName())
                && currentInternalTypeName.equals(expression.getInternalTypeName());
    }
}
