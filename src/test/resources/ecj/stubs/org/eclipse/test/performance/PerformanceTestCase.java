/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.eclipse.test.performance;

/** Stand-in for the Eclipse performance framework, which Maven Central does not have: nothing is measured. */
// a base class: the tests are in its subclasses
@SuppressWarnings("java:S2187")
public class PerformanceTestCase extends junit.framework.TestCase {
	public PerformanceTestCase() {
	}

	public PerformanceTestCase(String name) {
		super(name);
	}

	@Override
	protected void setUp() throws Exception {
		// nothing to prepare
	}

	@Override
	protected void tearDown() throws Exception {
		// nothing to release
	}

	public void startMeasuring() {
		// nothing is measured
	}

	public void stopMeasuring() {
		// nothing is measured
	}

	public void commitMeasurements() {
		// there is no measurement to keep
	}

	public void assertPerformance() {
		// there is no measurement to check
	}
}
