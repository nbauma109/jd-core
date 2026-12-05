/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.ControlFlowGraph;
import org.junit.Test;

import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class WatchDogTest {

    private final ControlFlowGraph cfg = new ControlFlowGraph(null);
    private final BasicBlock parent = cfg.newBasicBlock(BasicBlock.TYPE_STATEMENTS, 0, 1);
    private final BasicBlock child = cfg.newBasicBlock(BasicBlock.TYPE_STATEMENTS, 1, 2);

    @Test
    public void testALinkIsWalkedOnce() {
        WatchDog watchdog = new WatchDog();
        Set<WatchDog.Link> before = watchdog.snapshot();
        watchdog.check(parent, child);
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> watchdog.check(parent, child));
        assertTrue(e.getMessage(), e.getMessage().startsWith("CFG watchdog: parent="));

        // the links walked since a snapshot are forgotten when it is restored
        watchdog.restore(before);
        watchdog.check(parent, child);
        assertEquals(1, watchdog.snapshot().size());
    }

    // the contract of equals is under test: a link equals itself, and no object of another class
    @SuppressWarnings({"java:S5863", "java:S5845"})
    @Test
    public void testLinks() {
        WatchDog.Link link = new WatchDog.Link(parent, child);
        assertEquals(link, link);
        assertEquals(link, new WatchDog.Link(parent, child));
        assertEquals(link.hashCode(), new WatchDog.Link(parent, child).hashCode());
        assertNotEquals(link, new WatchDog.Link(child, parent));
        assertNotEquals(link, new WatchDog.Link(parent, parent));
        assertNotEquals(link, null);
        assertNotEquals(link, parent);
    }
}
