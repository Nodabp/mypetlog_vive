import java.nio.file.*;
import java.util.*;
import jakarta.persistence.*;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.tool.schema.spi.SchemaManagementToolCoordinator;
import org.hibernate.tool.schema.spi.DelayedDropRegistryNotAvailableImpl;
import org.hibernate.boot.spi.MetadataImplementor;
import org.springframework.boot.hibernate.SpringImplicitNamingStrategy;
import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy;

/** Offline schema candidate for a new disposable verification database only. */
class GenerateSchema {
    public static void main(String[] args) throws Exception {
        Path classes = Path.of(args[0]);
        Path output = Path.of(args[1]);
        if (Files.exists(output)) throw new IllegalStateException("Refusing to replace an existing schema");
        var settings = new HashMap<String, Object>();
        settings.put("hibernate.dialect", "org.hibernate.dialect.MySQLDialect");
        settings.put("hibernate.boot.allow_jdbc_metadata_access", "false");
        settings.put("jakarta.persistence.schema-generation.database.action", "none");
        settings.put("jakarta.persistence.schema-generation.scripts.action", "create");
        settings.put("jakarta.persistence.schema-generation.scripts.create-target", output.toString());
        settings.put("hibernate.hbm2ddl.delimiter", ";");
        settings.put("hibernate.implicit_naming_strategy", SpringImplicitNamingStrategy.class.getName());
        settings.put("hibernate.physical_naming_strategy", CamelCaseToUnderscoresNamingStrategy.class.getName());
        var registry = new StandardServiceRegistryBuilder().applySettings(settings).build();
        try {
            var sources = new MetadataSources(registry);
            int entities = 0;
            try (var paths = Files.walk(classes.resolve("com/mypetlog/entity"))) {
                for (Path path : paths.filter(p -> p.toString().endsWith(".class")).sorted().toList()) {
                    String name = classes.relativize(path).toString().replace('\\', '.').replace('/', '.').replaceAll("\\.class$", "");
                    Class<?> type = Class.forName(name, false, GenerateSchema.class.getClassLoader());
                    if (type.isAnnotationPresent(Entity.class) || type.isAnnotationPresent(Embeddable.class)
                            || type.isAnnotationPresent(MappedSuperclass.class)) {
                        sources.addAnnotatedClass(type);
                        if (type.isAnnotationPresent(Entity.class)) entities++;
                    }
                }
            }
            var metadata = (MetadataImplementor) sources.buildMetadata();
            metadata.validate();
            SchemaManagementToolCoordinator.process(metadata, registry, settings, DelayedDropRegistryNotAvailableImpl.INSTANCE);
            System.out.println("Offline verification DDL generated for " + entities + " entities");
        } finally { StandardServiceRegistryBuilder.destroy(registry); }
    }
}
