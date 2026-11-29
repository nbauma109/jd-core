package org.jd.core.v1.service.converter.classfiletojavasyntax.model.localvariable;

import org.jd.core.v1.model.javasyntax.expression.BinaryOperatorExpression;
import org.jd.core.v1.model.javasyntax.expression.IntegerConstantExpression;
import org.jd.core.v1.model.javasyntax.statement.ReturnStatement;
import org.jd.core.v1.model.javasyntax.statement.Statements;
import org.jd.core.v1.model.javasyntax.type.PrimitiveType;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileLocalVariableReferenceExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.statement.ClassFileForStatement;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class LoopVariableFrameCoverageTest {
    @Test
    public void testStopsAtParentWithoutStatements() {
        PrimitiveLocalVariable variable = new PrimitiveLocalVariable(1, 5, PrimitiveType.TYPE_INT, "index");
        variable.setFromToOffset(20);
        ClassFileLocalVariableReferenceExpression reference = new ClassFileLocalVariableReferenceExpression(1, 10, variable);
        BinaryOperatorExpression initializer = new BinaryOperatorExpression(1, PrimitiveType.TYPE_INT, reference, "=",
                new IntegerConstantExpression(PrimitiveType.TYPE_INT, 0), 16);
        ClassFileForStatement loop = new ClassFileForStatement(10, 20, initializer, null, null, new Statements());
        Frame frame = new Frame(new Frame(null, null), new Statements(loop, ReturnStatement.RETURN));
        frame.addLocalVariable(variable);

        frame.updateLocalVariableInForStatements(null);

        assertSame(variable, reference.getLocalVariable());
        assertEquals(10, variable.getFromOffset());
        assertEquals(20, variable.getToOffset());
    }
}
