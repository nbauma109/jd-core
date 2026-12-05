/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.eclipse.test.performance;

public class Performance {
	private static final Performance DEFAULT = new Performance();

	public static Performance getDefault() {
		return DEFAULT;
	}

	public String getDefaultScenarioId(junit.framework.TestCase test) {
		return test.getClass().getName() + '#' + test.getName();
	}
}
