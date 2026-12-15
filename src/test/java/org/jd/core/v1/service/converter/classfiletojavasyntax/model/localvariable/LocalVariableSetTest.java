package org.jd.core.v1.service.converter.classfiletojavasyntax.model.localvariable;

import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LocalVariableSetTest {
    @Test
    public void testStartsRightAfter() {
        LocalVariableSet set = new LocalVariableSet();

        ObjectLocalVariable first = new ObjectLocalVariable(null, 1, 5, ObjectType.TYPE_STRING, "s");
        ObjectLocalVariable second = new ObjectLocalVariable(null, 1, 20, ObjectType.TYPE_STRING, "s");
        ObjectLocalVariable differentName = new ObjectLocalVariable(null, 1, 20, ObjectType.TYPE_STRING, "other");
        ObjectLocalVariable differentType = new ObjectLocalVariable(null, 1, 20, ObjectType.TYPE_INTEGER, "s");

        assertFalse(set.startsRightAfter(0, 10, first));
        assertFalse(set.startsRightAfter(0, 10, null));

        set.add(1, first);
        set.add(1, second);

        assertFalse(set.startsRightAfter(5, 10, first));
        assertFalse(set.startsRightAfter(100, 10, first));
        assertFalse(set.startsRightAfter(1, 5, first));
        assertFalse(set.startsRightAfter(1, 16, first));
        assertTrue(set.startsRightAfter(1, 17, first));
        assertTrue(set.startsRightAfter(1, 19, first));
        assertFalse(set.startsRightAfter(1, 20, first));
        assertFalse(set.startsRightAfter(1, 17, differentName));
        assertFalse(set.startsRightAfter(1, 17, differentType));
    }
}
