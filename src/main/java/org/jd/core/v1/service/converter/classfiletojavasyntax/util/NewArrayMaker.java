/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 *
 * Modified in 2026 by Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.jd.core.v1.model.javasyntax.declaration.ArrayVariableInitializer;
import org.jd.core.v1.model.javasyntax.declaration.ExpressionVariableInitializer;
import org.jd.core.v1.model.javasyntax.declaration.VariableInitializer;
import org.jd.core.v1.model.javasyntax.expression.BaseExpression;
import org.jd.core.v1.model.javasyntax.expression.DoubleConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.FloatConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.IntegerConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.LongConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.NewInitializedArray;
import org.jd.core.v1.model.javasyntax.expression.NullExpression;
import org.jd.core.v1.model.javasyntax.statement.Statement;
import org.jd.core.v1.model.javasyntax.statement.Statements;
import org.jd.core.v1.model.javasyntax.type.PrimitiveType;
import org.jd.core.v1.model.javasyntax.type.Type;

import java.util.Collections;
import java.util.ListIterator;

public final class NewArrayMaker {

    private NewArrayMaker() {
    }

    /**
     * The code of a method is at most 65535 bytes long (JVMS 4.7.3) and its stores are all there is to read, so the elements of an
     * initializer which has more are the ones which a compiler leaves out: an array which is longer is not expanded, its stores
     * stay statements, instead of being filled with as many default values as a crafted class file declares.
     */
    private static final int MAX_INITIALIZER_LENGTH = 0xFFFF;

    private static final ArrayVariableInitializer EMPTY_ARRAY = new ArrayVariableInitializer(PrimitiveType.TYPE_VOID);

    public static Expression make(Statements statements, Expression newArray) {
        if (! statements.isEmpty() && isInitializable(newArray)) {
            Expression ae = statements.getLast().getExpression().getLeftExpression();

            if (ae.getExpression() == newArray && hasIncreasingStores(statements, newArray)) {
                return new NewInitializedArray(newArray.getLineNumber(), newArray.getType(), createVariableInitializer(statements.listIterator(statements.size()), newArray));
            }
        }

        return newArray;
    }

    /**
     * Whether every store into the array can be read into its initializer: reading only the last ones would lose the others, so
     * the array is left as it is when the index of one of them is not below the one of the store after it
     */
    private static boolean hasIncreasingStores(Statements statements, Expression newArray) {
        ListIterator<Statement> li = statements.listIterator(statements.size());
        int limit = getLength(newArray);

        while (li.hasPrevious()) {
            Expression left = li.previous().getExpression().getLeftExpression();

            if (left.getExpression() == newArray) {
                if (!isIndexBelow(left, limit)) {
                    return false;
                }
                limit = left.getIndex().getIntegerValue();
            } else if (!left.isArrayExpression() || !left.getExpression().isNewArray()) {
                // neither an element of this initializer nor one of a nested initializer
                break;
            }
        }

        return true;
    }

    private static ArrayVariableInitializer createVariableInitializer(ListIterator<Statement> li, Expression newArray) {
        Statement statement = li.previous();

        li.remove();

        Type type = newArray.getType();
        Expression boe = statement.getExpression();
        ArrayVariableInitializer array = new ArrayVariableInitializer(type.createType(type.getDimension()-1));
        int index = boe.getLeftExpression().getIndex().getIntegerValue();

        // The Eclipse compiler stores no element which has the default value of its type: the elements of an initializer
        // which are missing (the loop reads the stores backwards) are the ones after the last store, between two stores and
        // before the first store
        addDefaultValues(array, type, getLength(newArray) - 1 - index);
        array.add(new ExpressionVariableInitializer(boe.getRightExpression()));

        while (li.hasPrevious()) {
            boe = li.previous().getExpression();

            if (boe.getLeftExpression().isArrayExpression()) {
                Expression ae = boe.getLeftExpression();

                if (ae.getIndex().isIntegerConstantExpression()) {
                    if (ae.getExpression() == newArray && isIndexBelow(ae, index)) {
                        int previousIndex = ae.getIndex().getIntegerValue();
                        addDefaultValues(array, type, index - 1 - previousIndex);
                        index = previousIndex;
                        array.add(new ExpressionVariableInitializer(boe.getRightExpression()));
                        li.remove();
                        continue;
                    }
                    if (ae.getExpression().isNewArray()) {
                        Expression lastE = array.getLast().getExpression();

                        if (lastE.isNewArray() && ae.getExpression() == lastE && isInitializable(lastE) && isIndexBelow(ae, getLength(lastE))) {
                            array.removeLast();
                            li.next();
                            array.add(createVariableInitializer(li, lastE));
                            continue;
                        }
                    }
                }
            }

            li.next();
            break;
        }

        // Replace 'new XXX[0][]' with '{}'
        ListIterator<VariableInitializer> vii = array.listIterator();

        while (vii.hasNext()) {
            Expression expression = vii.next().getExpression();

            if (expression.isNewArray()) {
                BaseExpression del = expression.getDimensionExpressionList();

                if (del.isIntegerConstantExpression() && del.getIntegerValue() == 0) {
                    Type t = expression.getType();

                    if (type.getDimension() == t.getDimension() + 1 && type.getDescriptor().length() == t.getDescriptor().length() + 1 && type.getDescriptor().endsWith(t.getDescriptor())) {
                        vii.set(EMPTY_ARRAY);
                    }
                }
            }
        }

        addDefaultValues(array, type, index);

        Collections.reverse(array);

        return array;
    }

    /** The length of the array of an initializer is a constant, which is not larger than what can be stored: any other array is not one, whatever it is filled with */
    private static boolean isInitializable(Expression newArray) {
        return newArray.getDimensionExpressionList().isIntegerConstantExpression() && getLength(newArray) <= MAX_INITIALIZER_LENGTH;
    }

    /** The stores are read backwards: the index of one must be a constant, which is not negative and is less than the one of the store after it (or than the length), or the padding is not the number of missing elements */
    private static boolean isIndexBelow(Expression arrayExpression, int limit) {
        Expression index = arrayExpression.getIndex();

        return index.isIntegerConstantExpression() && index.getIntegerValue() >= 0 && index.getIntegerValue() < limit;
    }

    private static int getLength(Expression newArray) {
        return newArray.getDimensionExpressionList().getIntegerValue();
    }

    private static void addDefaultValues(ArrayVariableInitializer array, Type arrayType, int count) {
        if (count > 0) {
            Type type = arrayType.createType(arrayType.getDimension()-1);
            ExpressionVariableInitializer evi = new ExpressionVariableInitializer(createDefaultValue(type));

            while (count-- > 0) {
                array.add(evi);
            }
        }
    }

    private static Expression createDefaultValue(Type type) {
        if (type.getDimension() != 0 || !type.isPrimitiveType()) {
            return new NullExpression(type);
        }
        if (PrimitiveType.TYPE_LONG.equals(type)) {
            return new LongConstantExpression(0L);
        }
        if (PrimitiveType.TYPE_FLOAT.equals(type)) {
            return new FloatConstantExpression(0.0F);
        }
        if (PrimitiveType.TYPE_DOUBLE.equals(type)) {
            return new DoubleConstantExpression(0.0D);
        }
        return new IntegerConstantExpression(type, 0);
    }
}
