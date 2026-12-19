package id.wartin.pos.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.boot.context.properties.ConfigurationProperties;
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
    @ConfigurationProperties("spring.datasource.hikari")
    public HikariDataSource dataSource(DataPaths paths) throws Exception {
        java.nio.file.Files.createDirectories(paths.dataDir());
        java.nio.file.Files.createDirectories(paths.backupDir());
        return DataSourceBuilder.create()
            .type(HikariDataSource.class)
            .driverClassName("org.sqlite.JDBC")
            .url(paths.jdbcUrl())
            .build();
    }
}
