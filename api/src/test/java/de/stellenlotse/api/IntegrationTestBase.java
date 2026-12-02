package de.stellenlotse.api;

import de.stellenlotse.api.webhook.StubMockService;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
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
@SpringBootTest(properties = {
        // Fester Token für die Tests und kurze Wartezeiten, damit Retry-Tests nicht 7 s dauern
        "webhook.token=" + IntegrationTestBase.WEBHOOK_TOKEN,
        "webhook.forward.backoff=10ms,10ms,10ms",
        "webhook.forward.read-timeout=2s"
})
@Import(TestcontainersConfiguration.class)
@Sql(scripts = {"file:../db/schema.sql", "file:../db/test_data.sql"}, config = @SqlConfig(encoding = "UTF-8"))
public abstract class IntegrationTestBase {

    protected static final String WEBHOOK_TOKEN = "test-token";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    protected JdbcClient jdbc;

    protected MockMvc mockMvc;

    /** Weiterleitungen gehen in allen Integrationstests an den Stub statt an den echten Mock-Service. */
    @DynamicPropertySource
    static void webhookTarget(DynamicPropertyRegistry registry) {
        registry.add("webhook.forward.url", () -> StubMockService.instance().url());
    }

    @BeforeEach
    void setUpMockMvc() {
        // MockMvc schickt Requests direkt an die Controller, ohne echten Server und Port
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        StubMockService.instance().reset();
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
