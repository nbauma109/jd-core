package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.IntegerConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.StringConstantExpression;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.PrimitiveType;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileMethodInvocationExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileNewExpression;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class SingleAppendStringConversionTest {
    @Test
    public void testPreservesPrimitiveStringConversion() {
        Expression operand = new IntegerConstantExpression(PrimitiveType.TYPE_INT, 42);
        Expression result = concatenate(operand, "(I)Ljava/lang/StringBuilder;");

        assertTrue(result.isBinaryOperatorExpression());
        assertEquals(ObjectType.TYPE_STRING, result.getType());
        assertEquals("+", result.getOperator());
        assertEquals(StringConstantExpression.EMPTY_STRING, result.getLeftExpression());
        assertSame(operand, result.getRightExpression());
    }

    @Test
    public void testKeepsStringOperand() {
        Expression operand = new StringConstantExpression("value");
        assertSame(operand, concatenate(operand, "(Ljava/lang/String;)Ljava/lang/StringBuilder;"));
    }

    private static Expression concatenate(Expression operand, String descriptor) {
        ObjectType builderType = ObjectType.TYPE_STRING_BUILDER;
        ClassFileNewExpression builder = new ClassFileNewExpression(1, builderType, false, false);
        ClassFileMethodInvocationExpression append = new ClassFileMethodInvocationExpression(1, builderType, builder,
                builderType.getInternalName(), "append", descriptor, operand, null);
        return StringConcatenationUtil.create(append, 1, builderType.getInternalName());
    }
}
