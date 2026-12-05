/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.eclipse.test.performance;

/** Stand-in for the Eclipse performance framework, which Maven Central does not have: nothing is measured. */
public class PerformanceTestCase extends junit.framework.TestCase {
	public PerformanceTestCase() {
	}

	public PerformanceTestCase(String name) {
		super(name);
	}

	@Override
	protected void setUp() throws Exception {
	}

	@Override
	protected void tearDown() throws Exception {
	}

	public void startMeasuring() {
	}

	public void stopMeasuring() {
	}

	public void commitMeasurements() {
	}

	public void assertPerformance() {
	}
}
