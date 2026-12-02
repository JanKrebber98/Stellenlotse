package de.stellenlotse.api;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Basis für alle Integrationstests: komplette Anwendung + PostgreSQL in Docker.
 *
 * Vor JEDEM Test werden db/schema.sql und db/test_data.sql ausgeführt. Das Schema
 * löscht und erstellt alle Tabellen neu, dadurch beeinflussen sich die Tests nicht.
 * Es sind dieselben Dateien wie für die echte Datenbank: Ändert sich das Schema,
 * testen die Tests automatisch gegen das neue.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Sql(scripts = {"file:../db/schema.sql", "file:../db/test_data.sql"}, config = @SqlConfig(encoding = "UTF-8"))
public abstract class IntegrationTestBase {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    protected JdbcClient jdbc;

    protected MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        // MockMvc schickt Requests direkt an die Controller, ohne echten Server und Port
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    // Die ids aus test_data.sql folgen nicht der Reihenfolge in der Datei (INSERT ... SELECT
    // mit JOIN fügt in beliebiger Reihenfolge ein). Deshalb ids immer über Namen nachschlagen.

    protected long companyId(String name) {
        return jdbc.sql("SELECT id FROM company WHERE name = :name").param("name", name).query(Long.class).single();
    }

    protected long jobId(String company, String title) {
        return jdbc.sql("""
                        SELECT j.id FROM job j JOIN company c ON c.id = j.company_id
                        WHERE c.name = :company AND j.title = :title
                        """)
                .param("company", company).param("title", title).query(Long.class).single();
    }

    protected long contactId(String name) {
        return jdbc.sql("SELECT id FROM contact WHERE name = :name").param("name", name).query(Long.class).single();
    }

    protected long channelId(String name) {
        return jdbc.sql("SELECT id FROM channel WHERE name = :name").param("name", name).query(Long.class).single();
    }

    protected long roleCategoryId(String name) {
        return jdbc.sql("SELECT id FROM role_category WHERE name = :name").param("name", name).query(Long.class).single();
    }

    /** Bewerbung zu einer Stelle (nur für Stellen mit genau einer Bewerbung). */
    protected long applicationId(String company, String title) {
        return jdbc.sql("SELECT id FROM application WHERE job_id = :jobId")
                .param("jobId", jobId(company, title)).query(Long.class).single();
    }

    /** Höchste vergebene id + 1, also die id des nächsten neuen Eintrags. */
    protected long nextId(String table) {
        // Tabellenname ist fest im Test, nie Nutzereingabe
        return jdbc.sql("SELECT coalesce(max(id), 0) + 1 FROM " + table).query(Long.class).single();
    }
}
