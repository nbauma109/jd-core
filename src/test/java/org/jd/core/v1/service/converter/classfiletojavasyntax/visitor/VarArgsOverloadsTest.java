package org.jd.core.v1.service.converter.classfiletojavasyntax.visitor;

import org.jd.core.v1.loader.ClassPathLoader;
import org.jd.core.v1.model.javasyntax.declaration.ArrayVariableInitializer;
import org.jd.core.v1.model.javasyntax.declaration.ExpressionVariableInitializer;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.LocalVariableReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.NullExpression;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.PrimitiveType;
import org.jd.core.v1.model.javasyntax.type.Type;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.junit.Test;

import java.io.Serializable;
import java.util.List;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VarArgsOverloadsTest {

    // The tests read the signatures of these methods from the class file: they need no body
    @SuppressWarnings("java:S1186")
    static class Overloads {
        void object(Object value) {}
        void number(Number value) {}
        void serializable(Serializable value) {}
        void primitive(int value) {}
        void cloneable(Cloneable value) {}
        void numbers(Number[] values) {}
        void sequence(CharSequence value) {}
        void spread(Object... values) {}
    }

    private static final String OVERLOADS = Overloads.class.getName().replace('.', '/');

    private final ClassPathLoader loader = new ClassPathLoader();
    private final VarArgsOverloads overloads = new VarArgsOverloads(new TypeMaker(loader), new ClassFiles(loader));

    private static Expression variable(Type type) {
        return new LocalVariableReferenceExpression(type, "value");
    }

    private static ObjectType type(Class<?> type) {
        String internalName = type.getName().replace('.', '/');
        return new ObjectType(internalName, type.getName(), type.getSimpleName());
    }

    private boolean accepts(String name, Expression argument) {
        return overloads.hasFixedArityOverload(OVERLOADS, name, List.of(argument));
    }

    @Test
    public void nullIsPassableToReferencesOnly() {
        Expression nothing = new NullExpression(ObjectType.TYPE_OBJECT);

        assertTrue(accepts("object", nothing));
        assertFalse(accepts("primitive", nothing));
    }

    @Test
    public void primitivesArePassableToThemselvesAndToTheSuperTypesOfTheirBoxes() {
        Expression number = variable(PrimitiveType.TYPE_INT);

        assertTrue(accepts("primitive", number));
        assertTrue(accepts("number", number));
        assertTrue(accepts("serializable", number));
    }

    @Test
    public void referencesAreUnboxedOrWidened() {
        assertTrue(accepts("primitive", variable(type(Integer.class))));
        assertFalse(accepts("primitive", variable(ObjectType.TYPE_STRING)));
        assertTrue(accepts("sequence", variable(ObjectType.TYPE_STRING)));
        assertFalse(accepts("number", variable(ObjectType.TYPE_STRING)));
    }

    @Test
    public void arraysArePassableToTheirSuperTypesOnly() {
        Expression integers = variable(type(Integer.class).createType(1));

        assertTrue(accepts("cloneable", integers));
        assertTrue(accepts("serializable", integers));
        assertTrue(accepts("numbers", integers));
        assertFalse(accepts("sequence", integers));
        assertFalse(accepts("numbers", variable(PrimitiveType.TYPE_INT.createType(1))));
    }

    @Test
    public void methodsWhichCannotBeFoundOrOfVariableArityAreNoOverloads() {
        assertFalse(overloads.hasFixedArityOverload("nonexistent/Missing", "object", List.of()));
        assertFalse(accepts("spread", variable(ObjectType.TYPE_STRING)));
        assertFalse(accepts("absent", variable(ObjectType.TYPE_STRING)));
    }

    @Test
    public void aSingleArrayElementIsAmbiguousWhenItCanBeTheWholeArray() {
        Type objects = ObjectType.TYPE_OBJECT.createType(1);

        assertTrue(isAmbiguous(objects, ObjectType.TYPE_STRING.createType(1)));
        assertTrue(isAmbiguous(objects, ObjectType.TYPE_STRING.createType(2)));
        assertFalse(isAmbiguous(objects, ObjectType.TYPE_STRING));
        assertFalse(isAmbiguous(objects, PrimitiveType.TYPE_INT.createType(1)));
        assertFalse(isAmbiguous(PrimitiveType.TYPE_INT.createType(1), PrimitiveType.TYPE_INT.createType(1)));
    }

    private boolean isAmbiguous(Type arrayType, Type elementType) {
        ArrayVariableInitializer elements = new ArrayVariableInitializer(arrayType);
        elements.add(new ExpressionVariableInitializer(variable(elementType)));
        return overloads.isAmbiguousSingleVarArgElement(elements, arrayType);
    }
}
