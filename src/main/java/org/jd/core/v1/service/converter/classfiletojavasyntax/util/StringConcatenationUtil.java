/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.jd.core.v1.model.javasyntax.expression.BaseExpression;
import org.jd.core.v1.model.javasyntax.expression.BinaryOperatorExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.MethodInvocationExpression;
import org.jd.core.v1.model.javasyntax.expression.StringConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.IntegerConstantExpression;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.PrimitiveType;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileMethodInvocationExpression;
import org.jd.core.v1.util.DefaultList;
import org.jd.core.v1.util.StringConstants;

import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.StringTokenizer;

public final class StringConcatenationUtil {

    private StringConcatenationUtil() {
    }

    public static Expression create(Expression expression, int lineNumber, String typeName) {
        if (expression.isMethodInvocationExpression()) {
            MethodInvocationExpression mie = (MethodInvocationExpression) expression;

            if (Utils.isSingleton(mie.getParameters()) && "append".equals(mie.getName())) {
                Expression concatenatedStringExpression = operandOf(mie);
                LinkedList<Expression> operands = new LinkedList<>();
                Expression expr = mie.getExpression();
                boolean firstParameterHaveGenericType = false;

                operands.add(concatenatedStringExpression);

                while (expr.isMethodInvocationExpression()) {
                    mie = (MethodInvocationExpression) expr;

                    if (mie.getParameters() == null || mie.getParameters().isList() || !"append".equals(mie.getName())) {
                        break;
                    }

                    firstParameterHaveGenericType = mie.getParameters().getFirst().getType().isGenericType();
                    operands.addFirst(operandOf(mie));
                    concatenatedStringExpression = new BinaryOperatorExpression(mie.getLineNumber(), ObjectType.TYPE_STRING, operands.getFirst(), "+", concatenatedStringExpression, 4);
                    expr = mie.getExpression();
                }

                if (expr.isNewExpression()) {
                    String internalTypeName = expr.getType().getDescriptor();

                    if ("Ljava/lang/StringBuilder;".equals(internalTypeName) || "Ljava/lang/StringBuffer;".equals(internalTypeName)) {
                        if (expr.getParameters() == null) {
                            if (!firstParameterHaveGenericType) {
                                // (the Eclipse compiler for Java 8 starts with 'new StringBuilder()': the first operand which is no string is converted by the concatenation)
                                return needsEmptyStringFirst(operands) ? concatenate(operands) : concatenatedStringExpression;
                            }
                        } else if (!expr.getParameters().isList()) {
                            expr = expr.getParameters().getFirst();

                            if (ObjectType.TYPE_STRING.equals(expr.getType())) {
                                return new BinaryOperatorExpression(expr.getLineNumber(), ObjectType.TYPE_STRING, expr, "+", concatenatedStringExpression, 4);
                            }
                        }
                    }
                }
            }
        }

        return new ClassFileMethodInvocationExpression(lineNumber, ObjectType.TYPE_STRING, expression, typeName, "toString", "()Ljava/lang/String;", null, null);
    }

    /** @return true if the first operand which is no string is not followed by one: the empty string makes '+' a concatenation ('c + i' adds two numbers) */
    private static boolean needsEmptyStringFirst(List<Expression> operands) {
        return !ObjectType.TYPE_STRING.equals(operands.get(0).getType()) && (operands.size() == 1 || !ObjectType.TYPE_STRING.equals(operands.get(1).getType()));
    }

    /** @return '"" + first + second + ...': the operands are added to the empty string one after the other */
    private static Expression concatenate(List<Expression> operands) {
        Iterator<Expression> iterator = operands.iterator();
        Expression expression = createFirstStringConcatenationItem(iterator.next());

        while (iterator.hasNext()) {
            expression = new BinaryOperatorExpression(expression.getLineNumber(), ObjectType.TYPE_STRING, expression, "+", iterator.next(), 6);
        }
        return expression;
    }

    /** 'append(int)' appends a number: the constant must not be taken for a character once the call is turned into a '+' */
    private static Expression operandOf(MethodInvocationExpression append) {
        Expression operand = append.getParameters().getFirst();

        if (operand instanceof IntegerConstantExpression constant && append.getDescriptor().startsWith("(I)")) {
            constant.setType(PrimitiveType.TYPE_INT);
        }
        return operand;
    }

    public static Expression create(String recipe, BaseExpression parameters) {

        StringTokenizer tokenizer = new StringTokenizer(recipe, StringConstants.START_OF_HEADING, true);

        DefaultList<Expression> parameterList = Utils.isList(parameters) ? parameters.getList() : null;
        boolean parametersAreList = parameterList != null;
        int parameterIndex = 0;

        String token = tokenizer.nextToken();
        Expression expression;
        if (StringConstants.START_OF_HEADING.equals(token)) {
            Expression firstParameter = parametersAreList
                    ? getListExpression(parameterList, parameterIndex++)
                    : getSingleExpression(parameters);
            expression = createFirstStringConcatenationItem(firstParameter);
        } else {
            expression = new StringConstantExpression(token);
        }

        while (tokenizer.hasMoreTokens()) {
            token = tokenizer.nextToken();

            Expression nextExpression;
            if (StringConstants.START_OF_HEADING.equals(token)) {
                nextExpression = parametersAreList
                        ? getListExpression(parameterList, parameterIndex++)
                        : getSingleExpression(parameters);
            } else {
                nextExpression = new StringConstantExpression(token);
            }

            expression = new BinaryOperatorExpression(
                    expression.getLineNumber(),
                    ObjectType.TYPE_STRING,
                    expression,
                    "+",
                    nextExpression,
                    6
            );
        }

        return expression;
    }

    private static Expression getSingleExpression(BaseExpression parameters) {
        Expression expression = parameters.getFirst();
        return Optional.ofNullable(expression).orElse(StringConstantExpression.EMPTY_STRING);
    }

    private static Expression getListExpression(DefaultList<Expression> parameterList, int index) {
        Expression expression = parameterList.get(index);
        return Optional.ofNullable(expression).orElse(StringConstantExpression.EMPTY_STRING);
    }


    public static Expression create(BaseExpression parameters) {
        switch (parameters.size()) {
            case 0:
                return StringConstantExpression.EMPTY_STRING;
            case 1:
                return createFirstStringConcatenationItem(parameters.getFirst());
            default:
                Iterator<Expression> iterator = parameters.iterator();
                Expression expression = createFirstStringConcatenationItem(iterator.next());

                while (iterator.hasNext()) {
                    expression = new BinaryOperatorExpression(expression.getLineNumber(), ObjectType.TYPE_STRING, expression, "+", iterator.next(), 6);
                }

                return expression;
        }
    }

    private static Expression createFirstStringConcatenationItem(Expression expression) {
        if (!expression.getType().equals(ObjectType.TYPE_STRING)) {
            expression = new BinaryOperatorExpression(expression.getLineNumber(), ObjectType.TYPE_STRING, StringConstantExpression.EMPTY_STRING, "+", expression, 6);
        }

        return expression;
    }
}
