package de.stellenlotse.api.job;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Unit-Test des dynamischen WHERE-Teils, ohne Datenbank. */
class JobRepositoryTest {

    @Test
    void noFiltersGiveNoWhere() {
        JobRepository.Where where = JobRepository.buildWhere(new JobSearchCriteria(null, " ", null, null, false));

        assertThat(where.sql()).isEmpty();
        assertThat(where.params()).isEmpty();
    }

    @Test
    void allFiltersAreCombinedWithAnd() {
        JobRepository.Where where = JobRepository.buildWhere(new JobSearchCriteria("java", "Köln", 4L, 3L, true));

        assertThat(where.sql()).startsWith(" WHERE ").contains(" AND ").contains("NOT EXISTS");
        assertThat(where.params()).containsKeys("query", "location", "channelId", "roleCategoryId");
    }

    @Test
    void userInputNeverEndsUpInSql() {
        String evil = "x'; DROP TABLE job; --";
        JobRepository.Where where = JobRepository.buildWhere(new JobSearchCriteria(evil, null, null, null, false));

        assertThat(where.sql()).doesNotContain("DROP");
        assertThat(where.params().get("query")).isEqualTo("%" + evil + "%");
    }

    @Test
    void likeWildcardsAreEscaped() {
        assertThat(JobRepository.containsPattern("100%")).isEqualTo("%100\\%%");
        assertThat(JobRepository.containsPattern("a_b")).isEqualTo("%a\\_b%");
        assertThat(JobRepository.containsPattern("c:\\temp")).isEqualTo("%c:\\\\temp%");
        assertThat(JobRepository.containsPattern("  java ")).isEqualTo("%java%");
    }
}
