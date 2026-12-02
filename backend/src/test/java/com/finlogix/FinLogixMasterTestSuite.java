package com.finlogix;

import org.junit.platform.suite.api.IncludeClassNamePatterns;
import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;
import org.junit.platform.suite.api.SuiteDisplayName;

/**
 * Single-go JUnit 5 master suite executing all unit, DAO PostgreSQL
 * integration, and cross-module end-to-end tests across {@code com.finlogix}.
 */
@Suite
@SuiteDisplayName("FinLogix Pure Java + JDBC Master Test Suite")
@SelectPackages("com.finlogix")
@IncludeClassNamePatterns(".*Test")
public class FinLogixMasterTestSuite {
}
