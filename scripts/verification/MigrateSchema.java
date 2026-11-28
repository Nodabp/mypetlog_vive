import org.flywaydb.core.Flyway;

/**
 * Applies the Flyway migrations to a NEW disposable database (verification / local development).
 * Connection settings come from the environment so credentials never appear in command lines or logs.
 */
class MigrateSchema {
    public static void main(String[] args) {
        String url = System.getenv("MYPETLOG_MIGRATE_URL");
        String user = System.getenv("MYPETLOG_MIGRATE_USER");
        String password = System.getenv("MYPETLOG_MIGRATE_PASSWORD");
        if (url == null || !url.startsWith("jdbc:mysql://127.0.0.1:") || user == null || password == null) {
            throw new IllegalStateException("Migration requires a loopback MySQL URL and credentials in MYPETLOG_MIGRATE_*");
        }
        String locations = System.getenv().getOrDefault("MYPETLOG_MIGRATE_LOCATIONS", "classpath:db/migration");
        var config = Flyway.configure().dataSource(url, user, password).locations(locations.split(","));
        // MYPETLOG_MIGRATE_BASELINE=true mimics an existing pre-Flyway database (same settings as the API default).
        if ("true".equals(System.getenv("MYPETLOG_MIGRATE_BASELINE"))) config.baselineOnMigrate(true).baselineVersion("1");
        var result = config.load().migrate();
        System.out.println("Flyway applied " + result.migrationsExecuted + " migrations; schema version " + result.targetSchemaVersion);
    }
}
