package com.bluemoon;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class SchemaResourceTest {
    @Test void canonicalDatabaseSqlIsPackagedUnchangedUnderItsStableFlywayName() throws Exception {
        Path source = Path.of("../database/database.sql");
        assertThat(source).isRegularFile();
        assertThat(Path.of("../database/B11__database.sql")).doesNotExist();
        try (var packaged = getClass().getResourceAsStream("/db/migration/B11__database.sql")) {
            assertThat(packaged).isNotNull();
            assertThat(packaged.readAllBytes()).isEqualTo(Files.readAllBytes(source));
        }
        assertThat(getClass().getResource("/db/migration/database.sql")).isNull();
    }
}
