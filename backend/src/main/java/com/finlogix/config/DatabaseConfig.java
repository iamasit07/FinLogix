package com.finlogix.config;

import com.finlogix.exceptions.DataAccessException;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Loads JDBC connection settings from a classpath properties file with support
 * for
 * system property ({@code -Dfinlogix.db.*}) and environment variable
 * ({@code FINLOGIX_DB_*}) overrides.
 */
public class DatabaseConfig {

    public static final String DEFAULT_PROPERTIES_RESOURCE = "db.properties";

    private static final String SYS_URL = "finlogix.db.url";
    private static final String SYS_USERNAME = "finlogix.db.username";
    private static final String SYS_PASSWORD = "finlogix.db.password";

    private static final String ENV_URL = "FINLOGIX_DB_URL";
    private static final String ENV_USERNAME = "FINLOGIX_DB_USER";
    private static final String ENV_PASSWORD = "FINLOGIX_DB_PASSWORD";

    private final String url;
    private final String username;
    private final String password;

    public DatabaseConfig() {
        this(DEFAULT_PROPERTIES_RESOURCE);
    }

    public DatabaseConfig(String classpathResource) {
        Properties props = loadProperties(classpathResource);
        this.url = resolveRequired(SYS_URL, ENV_URL, props.getProperty("db.url"), "db.url");
        this.username = resolveRequired(SYS_USERNAME, ENV_USERNAME, props.getProperty("db.username"), "db.username");
        this.password = resolveOptional(SYS_PASSWORD, ENV_PASSWORD, props.getProperty("db.password"), "");
    }

    public DatabaseConfig(String url, String username, String password) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("JDBC url must not be blank.");
        }
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("JDBC username must not be blank.");
        }
        this.url = url.trim();
        this.username = username.trim();
        this.password = password == null ? "" : password;
    }

    public Connection openConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    public String getUrl() {
        return url;
    }

    public String getUsername() {
        return username;
    }

    private static Properties loadProperties(String classpathResource) {
        Properties props = new Properties();
        try (InputStream is = DatabaseConfig.class.getClassLoader().getResourceAsStream(classpathResource)) {
            if (is != null) {
                props.load(is);
            }
        } catch (IOException e) {
            throw new DataAccessException("Failed to load database configuration resource: " + classpathResource, e);
        }
        return props;
    }

    private static String resolveRequired(String sysKey, String envKey, String fileValue, String label) {
        String resolved = resolveOptional(sysKey, envKey, fileValue, null);
        if (resolved == null || resolved.isBlank()) {
            throw new DataAccessException("Missing required database setting: " + label);
        }
        return resolved.trim();
    }

    private static String resolveOptional(String sysKey, String envKey, String fileValue, String fallback) {
        String sysVal = System.getProperty(sysKey);
        if (sysVal != null) {
            return sysVal;
        }
        String envVal = System.getenv(envKey);
        if (envVal != null) {
            return envVal;
        }
        if (fileValue != null) {
            return fileValue;
        }
        return fallback;
    }
}
