package de.stellenlotse.api.company;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Datenbankzugriff für Firmen. Alle Werte als benannte Parameter (:name),
 * nie per String-Zusammenbau.
 */
@Repository
public class CompanyRepository {

    private static final String COLUMNS = "id, name, address, website, created_at, updated_at";

    private final JdbcClient jdbc;

    public CompanyRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Company> findAll() {
        return jdbc.sql("SELECT " + COLUMNS + " FROM company ORDER BY name")
                .query(CompanyRepository::mapRow)
                .list();
    }

    public Optional<Company> findById(long id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM company WHERE id = :id")
                .param("id", id)
                .query(CompanyRepository::mapRow)
                .optional();
    }

    /** Legt die Firma an. Doppelter Name → DuplicateKeyException (company.name ist UNIQUE). */
    public Company insert(CompanyRequest request) {
        return jdbc.sql("""
                        INSERT INTO company (name, address, website)
                        VALUES (:name, :address, :website)
                        RETURNING\s""" + COLUMNS)
                .param("name", request.name().trim())
                .param("address", request.addressOrNull())
                .param("website", request.websiteOrNull())
                .query(CompanyRepository::mapRow)
                .single();
    }

    /** Ersetzt alle Felder. Leeres Optional, wenn es die id nicht gibt. */
    public Optional<Company> update(long id, CompanyRequest request) {
        return jdbc.sql("""
                        UPDATE company
                        SET name = :name, address = :address, website = :website, updated_at = now()
                        WHERE id = :id
                        RETURNING\s""" + COLUMNS)
                .param("id", id)
                .param("name", request.name().trim())
                .param("address", request.addressOrNull())
                .param("website", request.websiteOrNull())
                .query(CompanyRepository::mapRow)
                .optional();
    }

    /**
     * id der Firma mit diesem Namen; legt sie an, falls es sie noch nicht gibt.
     * Das "leere" Update sorgt dafür, dass RETURNING auch bei vorhandener Firma eine Zeile
     * liefert (mit DO NOTHING käme keine zurück). Gleicher Trick wie in job_search/db.py.
     */
    public long findOrCreateByName(String name) {
        return jdbc.sql("""
                        INSERT INTO company (name) VALUES (:name)
                        ON CONFLICT (name) DO UPDATE SET name = EXCLUDED.name
                        RETURNING id
                        """)
                .param("name", name.trim())
                .query(Long.class)
                .single();
    }

    public boolean deleteById(long id) {
        return jdbc.sql("DELETE FROM company WHERE id = :id").param("id", id).update() == 1;
    }

    /** Anzahl der Stellen und Kontakte, die auf die Firma verweisen (für die 409-Prüfung). */
    public long countJobs(long companyId) {
        return count("SELECT count(*) FROM job WHERE company_id = :id", companyId);
    }

    public long countContacts(long companyId) {
        return count("SELECT count(*) FROM contact WHERE company_id = :id", companyId);
    }

    private long count(String sql, long companyId) {
        return jdbc.sql(sql).param("id", companyId).query(Long.class).single();
    }

    private static Company mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new Company(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("address"),
                rs.getString("website"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class));
    }
}
