-- Abfragen für den Bewerbungs-Tracker
-- Voraussetzung: schema.sql und testdaten.sql (optional eigene_daten.sql) wurden ausgeführt.
--
-- Begriffe:
--   "abgeschickt" = Status ist nicht 'planned'
--   "Antwort"     = Status ist 'interview', 'rejected' oder 'offer'
--                   (über den Status, nicht über response_at, weil das Antwortdatum
--                    bei echten Bewerbungen oft fehlt)


-- 1. Rücklaufquote pro Kanal
--    Wie viel Prozent der abgeschickten Bewerbungen haben eine Antwort bekommen?
--    Übt: JOIN über zwei Tabellen, GROUP BY, FILTER, Division mit Nachkommastellen
SELECT
    ch.name                                                        AS kanal,
    count(*)                                                       AS abgeschickt,
    count(*) FILTER (WHERE a.status IN ('interview', 'rejected', 'offer')) AS mit_antwort,
    round(
        100.0 * count(*) FILTER (WHERE a.status IN ('interview', 'rejected', 'offer'))
        / count(*),
        1
    )                                                              AS ruecklauf_prozent
FROM application a
JOIN job j      ON j.id = a.job_id
JOIN channel ch ON ch.id = j.channel_id
WHERE a.status <> 'planned'
GROUP BY ch.name
ORDER BY ruecklauf_prozent DESC, kanal;


-- 2. Offene Bewerbungen, die älter als 14 Tage sind
--    Bei welchen Bewerbungen sollte ich nachfassen?
--    Übt: WHERE mit Datumsrechnung, JOIN
SELECT
    c.name                       AS firma,
    j.title                      AS stelle,
    a.applied_at                 AS beworben_am,
    current_date - a.applied_at  AS tage_ohne_antwort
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
    date_trunc('week', a.applied_at)::date        AS woche_ab,
    to_char(a.applied_at, 'IYYY "KW" IW')         AS kalenderwoche,
    count(*)                                      AS anzahl
FROM application a
WHERE a.applied_at IS NOT NULL
GROUP BY woche_ab, kalenderwoche
ORDER BY woche_ab;


-- 4. Alle Bewerbungen mit Firma, Stelle, Kanal und Ansprechpartner
--    Gesamtübersicht wie in der Notion-Liste
--    Übt: JOIN über mehrere Tabellen, LEFT JOIN für optionale Werte
SELECT
    c.name                                   AS firma,
    j.title                                  AS stelle,
    coalesce(rc.name, '(ohne Kategorie)')    AS kategorie,
    ch.name                                  AS kanal,
    j.location                               AS ort,
    a.status,
    a.applied_at                             AS beworben_am,
    ct.name                                  AS ansprechpartner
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
    c.name   AS firma,
    j.title  AS stelle,
    ch.name  AS kanal,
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
    ch.name                                       AS kanal,
    count(*)                                      AS antworten,
    round(avg(a.response_at - a.applied_at), 1)   AS durchschnitt_tage,
    min(a.response_at - a.applied_at)             AS schnellste,
    max(a.response_at - a.applied_at)             AS langsamste
FROM application a
JOIN job j      ON j.id = a.job_id
JOIN channel ch ON ch.id = j.channel_id
WHERE a.response_at IS NOT NULL
GROUP BY ch.name
ORDER BY durchschnitt_tage;


-- 7. Firmen, bei denen ich mich mehr als einmal beworben habe
--    Übt: GROUP BY mit HAVING (Filter nach der Gruppierung)
SELECT
    c.name                   AS firma,
    count(*)                 AS bewerbungen,
    count(DISTINCT j.id)     AS verschiedene_stellen
FROM application a
JOIN job j     ON j.id = a.job_id
JOIN company c ON c.id = j.company_id
WHERE a.status <> 'planned'
GROUP BY c.name
HAVING count(*) > 1
ORDER BY bewerbungen DESC;


-- 8. Kanäle mit überdurchschnittlicher Rücklaufquote
--    Vergleich jedes Kanals mit der Quote über alle Kanäle
--    Übt: Unterabfrage in FROM (abgeleitete Tabelle) und skalare Unterabfrage in WHERE
SELECT
    kanal,
    abgeschickt,
    ruecklauf_prozent
FROM (
    SELECT
        ch.name  AS kanal,
        count(*) AS abgeschickt,
        round(100.0 * count(*) FILTER (WHERE a.status IN ('interview', 'rejected', 'offer'))
              / count(*), 1) AS ruecklauf_prozent
    FROM application a
    JOIN job j      ON j.id = a.job_id
    JOIN channel ch ON ch.id = j.channel_id
    WHERE a.status <> 'planned'
    GROUP BY ch.name
) AS pro_kanal
WHERE ruecklauf_prozent > (
    SELECT 100.0 * count(*) FILTER (WHERE status IN ('interview', 'rejected', 'offer'))
           / count(*)
    FROM application
    WHERE status <> 'planned'
)
ORDER BY ruecklauf_prozent DESC;


-- 9. Anzahl Bewerbungen pro Status, auch Status mit 0 Treffern
--    Übt: alle ENUM-Werte als Tabelle (unnest + enum_range), LEFT JOIN, count auf Spalte statt *
SELECT
    s.status,
    count(a.id) AS anzahl
FROM unnest(enum_range(NULL::application_status)) AS s(status)
LEFT JOIN application a ON a.status = s.status
GROUP BY s.status
ORDER BY s.status;   -- ENUM sortiert nach Definitionsreihenfolge (= Prozessablauf)


-- 10. Erfolgsquote pro Rollenkategorie
--     Bei wie viel Prozent der abgeschickten Bewerbungen kam es zu Gespräch oder Angebot?
--     Übt: LEFT JOIN, CASE, GROUP BY über eine optionale Spalte
SELECT
    coalesce(rc.name, '(ohne Kategorie)')   AS kategorie,
    count(*)                                AS abgeschickt,
    sum(CASE WHEN a.status IN ('interview', 'offer') THEN 1 ELSE 0 END) AS erfolgreich,
    round(
        100.0 * sum(CASE WHEN a.status IN ('interview', 'offer') THEN 1 ELSE 0 END)
        / count(*),
        1
    )                                       AS erfolgsquote_prozent
FROM application a
JOIN job j                 ON j.id = a.job_id
LEFT JOIN role_category rc ON rc.id = j.role_category_id
WHERE a.status <> 'planned'
GROUP BY rc.name
ORDER BY erfolgsquote_prozent DESC, kategorie;