-- Abfragen für den Bewerbungs-Tracker
-- Voraussetzung: schema.sql und test_data.sql (optional own_data.sql) wurden ausgeführt.
--
-- Begriffe:
--   "sent"     = Status ist nicht 'planned'
--   "response" = Status ist 'interview', 'rejected' oder 'offer'
--                   (über den Status, nicht über response_at, weil das Antwortdatum
--                    bei echten Bewerbungen oft fehlt)


-- 1. Rücklaufquote pro Kanal
--    Wie viel Prozent der abgeschickten Bewerbungen haben eine Antwort bekommen?
--    Übt: JOIN über zwei Tabellen, GROUP BY, FILTER, Division mit Nachkommastellen
SELECT
    ch.name                                                        AS channel,
    count(*)                                                       AS sent,
    count(*) FILTER (WHERE a.status IN ('interview', 'rejected', 'offer')) AS with_response,
    round(
        100.0 * count(*) FILTER (WHERE a.status IN ('interview', 'rejected', 'offer'))
        / count(*),
        1
    )                                                              AS response_rate_pct
FROM application a
JOIN job j      ON j.id = a.job_id
JOIN channel ch ON ch.id = j.channel_id
WHERE a.status <> 'planned'
GROUP BY ch.name
ORDER BY response_rate_pct DESC, channel;


-- 2. Offene Bewerbungen, die älter als 14 Tage sind
--    Bei welchen Bewerbungen sollte ich nachfassen?
--    Übt: WHERE mit Datumsrechnung, JOIN
SELECT
    c.name                       AS company,
    j.title                      AS job_title,
    a.applied_at,
    current_date - a.applied_at  AS days_without_response
FROM application a
JOIN job j     ON j.id = a.job_id
JOIN company c ON c.id = j.company_id
WHERE a.status = 'applied'
  AND a.applied_at < current_date - 14
ORDER BY a.applied_at;


-- 3. Bewerbungen pro Woche
--    Wie viele Bewerbungen habe ich pro Kalenderwoche abgeschickt?
--    Übt: date_trunc, GROUP BY, Formatierung mit to_char
SELECT
    date_trunc('week', a.applied_at)::date        AS week_start,
    to_char(a.applied_at, 'IYYY"-W"IW')           AS calendar_week,
    count(*)                                      AS total
FROM application a
WHERE a.applied_at IS NOT NULL
GROUP BY week_start, calendar_week
ORDER BY week_start;


-- 4. Alle Bewerbungen mit Firma, Stelle, Kanal und Ansprechpartner
--    Gesamtübersicht wie in der Notion-Liste
--    Übt: JOIN über mehrere Tabellen, LEFT JOIN für optionale Werte
SELECT
    c.name                                   AS company,
    j.title                                  AS job_title,
    coalesce(rc.name, '(no category)')       AS category,
    ch.name                                  AS channel,
    j.location                               AS location,
    a.status,
    a.applied_at,
    ct.name                                  AS contact_person
FROM application a
JOIN job j                   ON j.id = a.job_id
JOIN company c               ON c.id = j.company_id
LEFT JOIN channel ch         ON ch.id = j.channel_id
LEFT JOIN role_category rc   ON rc.id = j.role_category_id
LEFT JOIN contact ct         ON ct.id = a.contact_id
ORDER BY a.applied_at DESC NULLS FIRST, c.name;


-- 5. Stellen, zu denen es noch gar keine Bewerbung gibt (auch keine geplante)
--    Übt: LEFT JOIN ... IS NULL (Anti-Join)
SELECT
    c.name   AS company,
    j.title  AS job_title,
    ch.name  AS channel,
    j.reference_number
FROM job j
JOIN company c          ON c.id = j.company_id
LEFT JOIN channel ch    ON ch.id = j.channel_id
LEFT JOIN application a ON a.job_id = j.id
WHERE a.id IS NULL
ORDER BY c.name;


-- 6. Durchschnittliche Antwortzeit pro Kanal (in Tagen)
--    Nur Bewerbungen mit bekanntem Antwortdatum
--    Übt: AVG, Datumsdifferenz (date - date ergibt ganze Tage)
SELECT
    ch.name                                       AS channel,
    count(*)                                      AS responses,
    round(avg(a.response_at - a.applied_at), 1)   AS avg_days,
    min(a.response_at - a.applied_at)             AS fastest_days,
    max(a.response_at - a.applied_at)             AS slowest_days
FROM application a
JOIN job j      ON j.id = a.job_id
JOIN channel ch ON ch.id = j.channel_id
WHERE a.response_at IS NOT NULL
GROUP BY ch.name
ORDER BY avg_days;


-- 7. Firmen, bei denen ich mich mehr als einmal beworben habe
--    Übt: GROUP BY mit HAVING (Filter nach der Gruppierung)
SELECT
    c.name                   AS company,
    count(*)                 AS applications,
    count(DISTINCT j.id)     AS distinct_jobs
FROM application a
JOIN job j     ON j.id = a.job_id
JOIN company c ON c.id = j.company_id
WHERE a.status <> 'planned'
GROUP BY c.name
HAVING count(*) > 1
ORDER BY applications DESC;


-- 8. Kanäle mit überdurchschnittlicher Rücklaufquote
--    Vergleich jedes Kanals mit der Quote über alle Kanäle
--    Übt: Unterabfrage in FROM (abgeleitete Tabelle) und skalare Unterabfrage in WHERE
SELECT
    channel,
    sent,
    response_rate_pct
FROM (
    SELECT
        ch.name  AS channel,
        count(*) AS sent,
        round(100.0 * count(*) FILTER (WHERE a.status IN ('interview', 'rejected', 'offer'))
              / count(*), 1) AS response_rate_pct
    FROM application a
    JOIN job j      ON j.id = a.job_id
    JOIN channel ch ON ch.id = j.channel_id
    WHERE a.status <> 'planned'
    GROUP BY ch.name
) AS per_channel
WHERE response_rate_pct > (
    SELECT 100.0 * count(*) FILTER (WHERE status IN ('interview', 'rejected', 'offer'))
           / count(*)
    FROM application
    WHERE status <> 'planned'
)
ORDER BY response_rate_pct DESC;


-- 9. Anzahl Bewerbungen pro Status, auch Status mit 0 Treffern
--    Übt: alle ENUM-Werte als Tabelle (unnest + enum_range), LEFT JOIN, count auf Spalte statt *
SELECT
    s.status,
    count(a.id) AS total
FROM unnest(enum_range(NULL::application_status)) AS s(status)
LEFT JOIN application a ON a.status = s.status
GROUP BY s.status
ORDER BY s.status;   -- ENUM sortiert nach Definitionsreihenfolge (= Prozessablauf)


-- 10. Erfolgsquote pro Rollenkategorie
--     Bei wie viel Prozent der abgeschickten Bewerbungen kam es zu Gespräch oder Angebot?
--     Übt: LEFT JOIN, CASE, GROUP BY über eine optionale Spalte
SELECT
    coalesce(rc.name, '(no category)')      AS category,
    count(*)                                AS sent,
    sum(CASE WHEN a.status IN ('interview', 'offer') THEN 1 ELSE 0 END) AS successful,
    round(
        100.0 * sum(CASE WHEN a.status IN ('interview', 'offer') THEN 1 ELSE 0 END)
        / count(*),
        1
    )                                       AS success_rate_pct
FROM application a
JOIN job j                 ON j.id = a.job_id
LEFT JOIN role_category rc ON rc.id = j.role_category_id
WHERE a.status <> 'planned'
GROUP BY rc.name
ORDER BY success_rate_pct DESC, category;