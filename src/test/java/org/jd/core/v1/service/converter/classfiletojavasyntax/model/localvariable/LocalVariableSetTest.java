package org.jd.core.v1.service.converter.classfiletojavasyntax.model.localvariable;

import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LocalVariableSetTest {
    @Test
    public void testStartsRightAfter() {
        LocalVariableSet set = new LocalVariableSet();

        assertFalse(set.startsRightAfter(0, 10));

        ObjectLocalVariable first = new ObjectLocalVariable(null, 1, 5, ObjectType.TYPE_STRING, "s");
        ObjectLocalVariable second = new ObjectLocalVariable(null, 1, 20, ObjectType.TYPE_STRING, "s");
        set.add(1, first);
        set.add(1, second);

        assertFalse(set.startsRightAfter(5, 10));
        assertFalse(set.startsRightAfter(100, 10));
        assertFalse(set.startsRightAfter(1, 5));
        assertFalse(set.startsRightAfter(1, 16));
        assertTrue(set.startsRightAfter(1, 17));
        assertTrue(set.startsRightAfter(1, 19));
        assertFalse(set.startsRightAfter(1, 20));
    }
}
