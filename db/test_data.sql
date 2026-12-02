-- Testdaten für den Bewerbungs-Tracker
-- Nur ausgedachte Daten (Firmen, Personen und Adressen sind erfunden).
-- Echte Bewerbungen liegen in own_data.sql (nicht im Repo).
-- Kann beliebig oft ausgeführt werden: leert vorher alle Tabellen.
-- Reihenfolge: schema.sql -> test_data.sql -> (optional) own_data.sql

TRUNCATE webhook_event, application, contact, job, channel, role_category, company RESTART IDENTITY CASCADE;

-- Kanäle (Dropdown-Werte)
INSERT INTO channel (name) VALUES
  ('Stepstone'),
  ('Indeed'),
  ('LinkedIn'),
  ('Arbeitsagentur'),
  ('Firmenwebsite'),
  ('Initiativbewerbung'),
  ('Empfehlung');

-- Rollenkategorien
INSERT INTO role_category (name) VALUES
  ('Backend/Full-Stack'),
  ('Frontendentwickler'),
  ('Data Engineer'),
  ('IT-Consultant');

-- Firmen
INSERT INTO company (name, address, website) VALUES
  ('Nordlicht Software GmbH',   'Köln',       'https://nordlicht-software.example'),
  ('Rheinwerk Digital AG',      'Düsseldorf', 'https://rheinwerk-digital.example'),
  ('Kranich Consulting GmbH',   'Krefeld',    'https://kranich-consulting.example'),
  ('Blauberg Data GmbH',        'Essen',      NULL),
  ('Elbtal IT Services GmbH',   'Duisburg',   NULL),
  ('Hafenkran Systems GmbH',    'Köln',       'https://hafenkran-systems.example'),
  ('Lindenhof Software KG',     'Düsseldorf', NULL),
  ('Kiesel & Partner IT GmbH',  'Köln',       NULL),
  ('Feldmark Tech GmbH',        'Krefeld',    'https://feldmark-tech.example'),
  ('Moorbach Media GmbH',       'Köln',       NULL),
  ('Sternwarte Solutions GmbH', 'Düsseldorf', NULL),
  ('Brückenbau Digital GmbH',   'Essen',      NULL),
  ('Wolkenwerk GmbH',           'Köln',       'https://wolkenwerk.example'),
  ('Altstadt Labs GmbH',        'Krefeld',    NULL);   -- Firma ohne Stellen

-- Stellen (Kanal = wo die Stelle ausgeschrieben ist)
INSERT INTO job (company_id, channel_id, role_category_id, title, location, reference_number)
SELECT c.id, ch.id, rc.id, v.title, v.location, v.ref
FROM (VALUES
  ('Nordlicht Software GmbH',   'LinkedIn',           'Backend/Full-Stack', 'Java Backend Developer',                 'Köln',       NULL),
  ('Nordlicht Software GmbH',   'LinkedIn',           'Frontendentwickler', 'Vue.js Frontend Developer',              'Köln',       NULL),
  ('Rheinwerk Digital AG',      'Empfehlung',         'Backend/Full-Stack', 'Junior Full Stack Developer (Java/Vue)', 'Düsseldorf', NULL),
  ('Kranich Consulting GmbH',   'Firmenwebsite',      'IT-Consultant',      'Junior IT-Consultant CRM',               'Krefeld',    NULL),
  ('Blauberg Data GmbH',        'Arbeitsagentur',     'Data Engineer',      'Junior Data Engineer',                   'Essen',      '10000-1200000001-S'),
  ('Elbtal IT Services GmbH',   'Initiativbewerbung', 'Backend/Full-Stack', 'Initiativbewerbung Softwareentwicklung', 'Duisburg',   NULL),
  ('Elbtal IT Services GmbH',   'Arbeitsagentur',     'Backend/Full-Stack', 'Anwendungsentwickler Java',              'Duisburg',   '10000-1200000002-S'),  -- Stelle ohne Bewerbung
  ('Hafenkran Systems GmbH',    'Stepstone',          'Backend/Full-Stack', 'Full Stack Developer',                   'Köln',       NULL),
  ('Lindenhof Software KG',     'Stepstone',          'Backend/Full-Stack', 'Junior Java Developer',                  'Düsseldorf', NULL),
  ('Kiesel & Partner IT GmbH',  'Stepstone',          'Frontendentwickler', 'Frontend Developer (React/Vue)',         'Köln',       NULL),
  ('Feldmark Tech GmbH',        'Stepstone',          'Backend/Full-Stack', 'Softwareentwickler Java/Spring',         'Krefeld',    NULL),
  ('Moorbach Media GmbH',       'Indeed',             'Frontendentwickler', 'Webentwickler',                          'Köln',       NULL),
  ('Moorbach Media GmbH',       'Indeed',             'Frontendentwickler', 'Vue.js Developer',                       'Köln',       NULL),
  ('Sternwarte Solutions GmbH', 'Indeed',             'Backend/Full-Stack', 'Junior Software Developer',              'Düsseldorf', NULL),
  ('Brückenbau Digital GmbH',   'Indeed',             'Backend/Full-Stack', 'Full Stack Developer',                   'Essen',      NULL),
  ('Wolkenwerk GmbH',           'LinkedIn',           'Data Engineer',      'Data Engineer (Python)',                 'Köln',       NULL)
) AS v(company, channel, category, title, location, ref)
JOIN company c ON c.name = v.company
JOIN channel ch ON ch.name = v.channel
JOIN role_category rc ON rc.name = v.category;

-- Kontakte
INSERT INTO contact (company_id, name, email, phone)
SELECT c.id, v.name, v.email, v.phone
FROM (VALUES
  ('Nordlicht Software GmbH', 'Anna Beispiel',     'anna.beispiel@nordlicht-software.example', '0221 000000'),
  ('Rheinwerk Digital AG',    'Tom Muster',        'tom.muster@rheinwerk-digital.example',     NULL),
  ('Kranich Consulting GmbH', 'Lea Probe',         'lea.probe@kranich-consulting.example',     '02151 000000'),
  ('Feldmark Tech GmbH',      'Jonas Platzhalter', 'jonas.platzhalter@feldmark-tech.example',  NULL)
) AS v(company, name, email, phone)
JOIN company c ON c.name = v.company;

-- Bewerbungen (relative Datumsangaben, damit "älter als 14 Tage" dauerhaft funktioniert)
INSERT INTO application (job_id, contact_id, applied_at, status, response_at, notes)
SELECT j.id, ct.id, v.applied_at, v.status::application_status, v.response_at, 'Testdatensatz'
FROM (VALUES
  ('Hafenkran Systems GmbH',    'Full Stack Developer',                   NULL,                current_date - 50, 'rejected',  current_date - 41),
  ('Nordlicht Software GmbH',   'Java Backend Developer',                 NULL,                current_date - 45, 'rejected',  current_date - 38),
  ('Lindenhof Software KG',     'Junior Java Developer',                  NULL,                current_date - 42, 'rejected',  current_date - 36),
  ('Rheinwerk Digital AG',      'Junior Full Stack Developer (Java/Vue)', 'Tom Muster',        current_date - 40, 'offer',     current_date - 33),
  ('Elbtal IT Services GmbH',   'Initiativbewerbung Softwareentwicklung', NULL,                current_date - 35, 'rejected',  current_date - 20),
  ('Moorbach Media GmbH',       'Webentwickler',                          NULL,                current_date - 33, 'rejected',  current_date - 26),
  ('Nordlicht Software GmbH',   'Vue.js Frontend Developer',              'Anna Beispiel',     current_date - 30, 'interview', current_date - 24),
  ('Kiesel & Partner IT GmbH',  'Frontend Developer (React/Vue)',         NULL,                current_date - 28, 'applied',   NULL),   -- offen, älter als 14 Tage
  ('Kranich Consulting GmbH',   'Junior IT-Consultant CRM',               'Lea Probe',         current_date - 25, 'interview', current_date - 15),
  ('Feldmark Tech GmbH',        'Softwareentwickler Java/Spring',         'Jonas Platzhalter', current_date - 22, 'interview', current_date - 12),
  ('Blauberg Data GmbH',        'Junior Data Engineer',                   NULL,                current_date - 18, 'applied',   NULL),   -- offen, älter als 14 Tage
  ('Sternwarte Solutions GmbH', 'Junior Software Developer',              NULL,                current_date - 16, 'applied',   NULL),   -- offen, älter als 14 Tage
  ('Nordlicht Software GmbH',   'Java Backend Developer',                 NULL,                current_date - 10, 'applied',   NULL),   -- zweite Bewerbung auf dieselbe Stelle
  ('Wolkenwerk GmbH',           'Data Engineer (Python)',                 NULL,                current_date - 6,  'applied',   NULL),   -- offen, jünger als 14 Tage
  ('Moorbach Media GmbH',       'Vue.js Developer',                       NULL,                NULL,              'planned',   NULL),
  ('Brückenbau Digital GmbH',   'Full Stack Developer',                   NULL,                NULL,              'planned',   NULL)
) AS v(company, title, contact, applied_at, status, response_at)
JOIN company c ON c.name = v.company
JOIN job j ON j.company_id = c.id AND j.title = v.title
LEFT JOIN contact ct ON ct.name = v.contact AND ct.company_id = c.id;