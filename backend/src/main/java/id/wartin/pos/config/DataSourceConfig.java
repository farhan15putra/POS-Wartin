package id.wartin.pos.config;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the SQLite file into Spring. The datasource is built by hand rather than from
 * spring.datasource.url so the path can come from WARTIN_DATA_DIR (see {@link DataPaths}),
 * which is the environment variable the Node backend used.
 */
@Configuration
public class DataSourceConfig {

    @Bean
    public DataPaths dataPaths(@Value("${wartin.data-dir:}") String configured) {
        return DataPaths.resolve(configured);
    }

    @Bean
    public DataSource dataSource(DataPaths paths) throws Exception {
        java.nio.file.Files.createDirectories(paths.dataDir());
        java.nio.file.Files.createDirectories(paths.backupDir());
        return DataSourceBuilder.create()
            .driverClassName("org.sqlite.JDBC")
            .url(paths.jdbcUrl())
            .build();
    }
}
