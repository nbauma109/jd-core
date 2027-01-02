package org.jd.core.v1.service.converter.classfiletojavasyntax.visitor;

import org.jd.core.v1.loader.ClassPathLoader;
import org.jd.core.v1.model.javasyntax.expression.BaseExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.Expressions;
import org.jd.core.v1.model.javasyntax.expression.LocalVariableReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.NullExpression;
import org.jd.core.v1.model.javasyntax.type.BaseTypeArgument;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.TypeArguments;
import org.jd.core.v1.model.javasyntax.type.WildcardExtendsTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardTypeArgument;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileMethodInvocationExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class WildcardCapturesTest {

    // The tests read the signatures of these methods from the class file: they need no body
    @SuppressWarnings("java:S1186")
    static class Box<T> {
        void put(T value) {}
        void putAll(List<? extends T> values) {}
        void consume(List<? super T> values) {}
        void putMap(Map<String, T> values) {}
        void putStrings(Map<String, String> values) {}
        <T> void shadow(T value) {}
        T get() { return null; }
        Set<Map.Entry<T, String>> entries() { return null; }
    }

    // The tests read the signatures of these methods from the class file: they need no body
    @SuppressWarnings("java:S1186")
    static class Bounded<N extends Number> {
        void put(N value) {}
    }

    // The tests read the signatures of these methods from the class file: they need no body
    @SuppressWarnings("java:S1186")
    static class Several<N extends Number & Runnable> {
        void put(N value) {}
    }

    // The tests read the signatures of these methods from the class file: they need no body
    @SuppressWarnings("java:S1186")
    static class Pair<K, V> {
        void put(K key, V value) {}
    }

    // The tests read the signatures of these methods from the class file: they need no body
    @SuppressWarnings("java:S1186")
    static class Mixed<K, V extends Number & Runnable> {
        void put(K key) {}
    }

    // Only the signature of the method is read
    @SuppressWarnings("java:S1186")
    static class Plain {
        void put(Object value) {}
    }

    private static final String OWNER = WildcardCapturesTest.class.getName().replace('.', '/') + '$';

    private final TypeMaker typeMaker = new TypeMaker(new ClassPathLoader());
    private final WildcardCaptures captures = new WildcardCaptures(typeMaker);

    private ObjectType type(String name, BaseTypeArgument arguments) {
        return typeMaker.makeFromInternalTypeName(OWNER + name).createType(arguments);
    }

    private ClassFileMethodInvocationExpression call(ObjectType receiver, String name, String descriptor, BaseExpression arguments) {
        return new ClassFileMethodInvocationExpression(1, ObjectType.TYPE_OBJECT,
                new LocalVariableReferenceExpression(receiver, "receiver"), receiver.getInternalName(), name, descriptor, arguments, null);
    }

    private ObjectType castOf(ObjectType receiver, String name, String descriptor) {
        Expression argument = new LocalVariableReferenceExpression(ObjectType.TYPE_OBJECT, "value");
        return captures.resolveWildcardCaptureCastType(call(receiver, name, descriptor, argument), receiver);
    }

    private static final String TAKES_OBJECT = "(Ljava/lang/Object;)V";
    private static final String TAKES_LIST = "(Ljava/util/List;)V";

    @Test
    public void anArgumentInACapturedPositionNeedsACast() {
        ObjectType unknown = type("Box", WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT);

        assertEquals(ObjectType.TYPE_OBJECT, castOf(unknown, "put", TAKES_OBJECT).getTypeArguments());
        assertNotNull(castOf(unknown, "putAll", TAKES_LIST));
        assertNull(castOf(unknown, "consume", TAKES_LIST));
        assertNull(castOf(unknown, "shadow", TAKES_OBJECT));
        assertNull(castOf(type("Box", ObjectType.TYPE_STRING), "put", TAKES_OBJECT));
    }

    @Test
    public void aNullArgumentNeedsNoCast() {
        ObjectType unknown = type("Box", WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT);

        assertNull(captures.resolveWildcardCaptureCastType(
                call(unknown, "put", TAKES_OBJECT, new NullExpression(ObjectType.TYPE_OBJECT)), unknown));
    }

    @Test
    public void theWildcardIsReplacedByTheBoundWhenItCanBeWritten() {
        ObjectType number = typeMaker.makeFromInternalTypeName("java/lang/Number");

        assertEquals(number, castOf(type("Bounded", WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT), "put", "(Ljava/lang/Number;)V").getTypeArguments());
        assertEquals(ObjectType.TYPE_STRING,
                castOf(type("Box", new WildcardExtendsTypeArgument(ObjectType.TYPE_STRING)), "put", TAKES_OBJECT).getTypeArguments());
        assertNull(castOf(type("Several", WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT), "put", "(Ljava/lang/Number;)V").getTypeArguments());
    }

    @Test
    public void onlyTheWildcardsOfAListAreReplaced() {
        TypeArguments arguments = new TypeArguments(2);
        arguments.add(ObjectType.TYPE_STRING);
        arguments.add(WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT);

        ObjectType pair = type("Pair", arguments);
        Expressions values = new Expressions();
        values.add(new LocalVariableReferenceExpression(ObjectType.TYPE_OBJECT, "key"));
        values.add(new LocalVariableReferenceExpression(ObjectType.TYPE_OBJECT, "value"));

        TypeArguments cast = (TypeArguments) captures.resolveWildcardCaptureCastType(
                call(pair, "put", "(Ljava/lang/Object;Ljava/lang/Object;)V", values), pair).getTypeArguments();

        assertEquals(ObjectType.TYPE_STRING, cast.getFirst());
        assertEquals(ObjectType.TYPE_OBJECT, cast.getLast());
    }

    @Test
    public void typeVariablesNestedInTheParameterTypeNeedACast() {
        ObjectType unknown = type("Box", WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT);

        assertNotNull(castOf(unknown, "putMap", "(Ljava/util/Map;)V"));
        assertNull(castOf(unknown, "putStrings", "(Ljava/util/Map;)V"));
    }

    @Test
    public void aWildcardOfAListWithoutAWritableBoundMakesTheCastRaw() {
        TypeArguments arguments = new TypeArguments(2);
        arguments.add(WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT);
        arguments.add(WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT);

        assertNull(castOf(type("Mixed", arguments), "put", TAKES_OBJECT).getTypeArguments());
    }

    @Test
    public void unknownMethodsAndClassesWhichAreNotGenericNeedNoCast() {
        ObjectType unknown = type("Box", WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT);

        assertNull(castOf(unknown, "absent", TAKES_OBJECT));
        assertNull(castOf(type("Plain", WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT), "put", TAKES_OBJECT));
        assertFalse(captures.returnsCapturedTypeVariable(call(unknown, "absent", "()Ljava/lang/Object;", null)));
    }

    @Test
    public void callsWhichReturnTheCapturedTypeAreRecognised() {
        ObjectType unknown = type("Box", WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT);
        ObjectType strings = type("Box", new WildcardExtendsTypeArgument(ObjectType.TYPE_STRING));

        assertTrue(captures.returnsCapturedTypeVariable(call(unknown, "get", "()Ljava/lang/Object;", null)));
        assertFalse(captures.returnsCapturedTypeVariable(call(type("Box", ObjectType.TYPE_STRING), "get", "()Ljava/lang/Object;", null)));
        assertFalse(captures.returnsCapturedTypeVariable(call(type("Box", null), "get", "()Ljava/lang/Object;", null)));
        assertTrue(captures.producesCapturesOfWildcardReceiver(call(strings, "entries", "()Ljava/util/Set;", null)));
        assertFalse(captures.producesCapturesOfWildcardReceiver(call(strings, "get", "()Ljava/lang/Object;", null)));
    }
}
