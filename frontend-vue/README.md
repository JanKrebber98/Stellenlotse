# frontend-vue – dieselbe Oberfläche mit Vue.js

Nachbau von [frontend-vanilla](../frontend-vanilla/README.md) mit **Vue 3** (Composition API, `<script setup>`), **Vue Router**, **Pinia** und **Vite**. Gleiche Funktionen (zusätzlich: Bewerbungen von Hand anlegen), gleiche [REST-API](../api/README.md), aber mit Komponenten, Props/Events, reaktivem State und echten URLs.

## Starten

1. Datenbank und API laufen (siehe [api/README.md](../api/README.md)):
   ```powershell
   cd C:\Users\krebb\dev\Stellenlotse\api
   .\mvnw.cmd spring-boot:run
   ```
2. In einem zweiten Terminal (einmalig `npm install`):
   ```powershell
   cd C:\Users\krebb\dev\Stellenlotse\frontend-vue
   npm install
   npm run dev
   ```
3. Im Browser <http://localhost:5173> öffnen.

Das Frontend ruft die API über `/api/...` auf. Der **Vite-Proxy** (`vite.config.js`) reicht das an `http://localhost:8080` weiter, für den Browser ist alles ein Origin, CORS ist deshalb nicht nötig. Andere API-Adresse: Umgebungsvariable `API_URL` vor `npm run dev` setzen.

| Befehl | Was |
|---|---|
| `npm run dev` | Entwicklungsserver mit Hot Reload (Änderungen sofort im Browser) |
| `npm run test:unit -- --run` | 30 Tests mit Vitest einmal ausführen (ohne `--run`: Beobachtungsmodus) |
| `npm run build` | optimierter Build nach `dist/` |
| `npm run preview` | den Build lokal ansehen (Port 4173, ebenfalls mit Proxy) |

## Routen

| URL | Ansicht |
|---|---|
| `/jobs?query=java&location=köln&page=1` | Stellen; **Filter und Seite stehen in der URL** (Zurück-Taste, Lesezeichen, Link teilen) |
| `/applications?status=applied` | Bewerbungen, Statusfilter in der URL |
| `/applications/new` | Bewerbung von Hand anlegen, mit Firma und Stelle |
| `/applications/:id` | Bewerbung bearbeiten (Formular auf eigener Seite statt Dialog) |
| alles andere | „Seite nicht gefunden“ |

## Aufbau

```
src/
├── main.js                 App erstellen, Pinia + Router einhängen
├── App.vue                 Kopf mit Navigation, <RouterView>, Toast
├── router/index.js         Routen, Lazy Loading, Seitentitel
├── stores/lookups.js       Pinia-Store: Kanäle, Kategorien, Status (einmal geladen, überall genutzt)
├── composables/useToast.js geteilter State für Rückmeldungen
├── lib/                    api.js, validation.js, labels.js, links.js – übernommen aus frontend-vanilla
├── views/                  JobsView, ApplicationsView, ApplicationCreateView, ApplicationDetailView, NotFoundView
└── components/
    ├── JobFilters.vue      Suchformular (Props rein, Event "search" raus)
    ├── JobList.vue         Liste von JobCards
    ├── JobCard.vue         eine Stelle, Event "apply"
    ├── PaginationNav.vue   Seiten blättern, Event "change"
    ├── ApplicationList.vue Tabelle, Events "status-change" und "delete"
    ├── ApplicationForm.vue Formular mit Validierung, Event "submit"
    ├── StatusBadge.vue     farbiger Status
    ├── AsyncState.vue      Laden / Fehler / leer an einer Stelle (mit Slot für den Inhalt)
    └── ToastMessage.vue    Rückmeldung unten rechts
```

**Datenfluss:** Views laden Daten und halten den Zustand. Komponenten bekommen Daten per **Props** und melden Aktionen per **Events** (`emit`) nach oben. Keine Komponente ändert Daten ihrer Eltern direkt. Darum lassen sich `JobCard` oder `ApplicationForm` ohne API testen.

## Vergleich: Was ist mit Vue einfacher als ohne Framework?

| Thema | frontend-vanilla (Projekt 9) | frontend-vue (Projekt 10) |
|---|---|---|
| **Anzeige aktualisieren** | Nach jeder Änderung DOM von Hand neu bauen (`replaceChildren`, `el(...)`) | Daten ändern, Vue aktualisiert die Anzeige selbst (`ref`, `computed`) |
| **XSS-Schutz** | Eigener Helfer `el()`, man muss überall daran denken | `{{ }}` gibt immer Text aus; nur `v-html` wäre gefährlich |
| **Formulare** | Werte per `form.elements[...]` lesen und setzen | `v-model` hält Feld und Variable automatisch gleich |
| **Lade-/Fehler-/Leerzustand** | Drei Funktionen, die man an jeder Stelle aufrufen muss | Eine Komponente `AsyncState`, gesteuert über Props |
| **Wiederverwendung** | Funktionen, die DOM erzeugen; Zustand und Darstellung vermischt | Komponenten mit klarer Schnittstelle (Props rein, Events raus), einzeln testbar |
| **Navigation** | Tabs per `hidden`; Reload landet immer auf „Stellen“, Filter gehen verloren | Echte URLs mit Router: Zurück-Taste, Lesezeichen, Deep Links auf `/applications/3` |
| **Geteilter Zustand** | Modul-Variablen und Rückruf-Funktionen (`onCreated`) | Pinia-Store, den jede Komponente einbinden kann |
| **Tests** | Nur Logik ohne DOM testbar (`node --test`) | Auch Komponenten: mounten, klicken, Events prüfen (Vitest + Vue Test Utils) |
| **Ladezeit** | Alles wird sofort geladen | Router lädt Ansichten erst bei Bedarf (Lazy Loading, siehe `dist/assets`) |

**Wo vanilla einfacher ist:**
- **Kein Build-Schritt und keine Abhängigkeiten:** `python -m http.server` reicht, und es gibt nichts zu aktualisieren. Vue bringt `node_modules` mit Hunderten Paketen mit.
- **Weniger Konzepte:** kein Lebenszyklus, keine Reaktivitätsregeln. Typische Vue-Stolpersteine sind ein vergessenes `.value`, das Ändern von Props und ein HTML-Kommentar vor dem Wurzelelement.
- **Für eine einzelne kleine Seite reicht es völlig.**

**Fazit:** Bei dieser Größe hält sich der Unterschied noch in Grenzen. Je mehr Ansichten, Zustände und Wechselwirkungen dazukommen, desto mehr spart Vue: Man beschreibt, *wie* die Seite bei welchen Daten aussieht, statt jede Änderung am DOM selbst auszuführen.

## Designentscheidungen

- **Vite-Proxy statt CORS:** Im Browser gibt es nur einen Origin. Der Proxy entfernt dessen `Origin`-Header (`dev-proxy.js`), sonst hielte die API jedes Speichern für eine fremde Anfrage (403). In der Produktion würde man Frontend und API ebenso hinter einer gemeinsamen Adresse ausliefern (z. B. Reverse Proxy).
- **URL als Quelle für Filter:** `JobsView` leitet die Filter per `computed` aus `route.query` ab und lädt bei jeder Änderung neu. Suchen heißt also nur: URL ändern.
- **Pinia nur für wirklich geteilten Zustand** (Dropdown-Werte). Listen und Formulare bleiben lokal in ihren Ansichten.
- **Formular arbeitet auf einer Kopie** der Daten und meldet beim Speichern per Event; Fehler erscheinen erst nach dem ersten Speichern-Versuch, danach live.
- **Gemeinsame Logik übernommen:** `api.js`, `validation.js` und `labels.js` sind reines JavaScript aus Projekt 9 und laufen unverändert (nur die Basis-URL ist `/api`).

## Tests

```powershell
npm run test:unit -- --run
```

30 Tests in `src/__tests__/`: Logik (Validierung, API-Fehler, Proxy-Pfad), Vite-Proxy (Origin-Header), `StatusBadge`, `JobCard` (Event, gesperrter Button, kein XSS, Such-Link ohne URL), `AsyncState`, `PaginationNav` und `ApplicationForm` (Fehler erst nach Speichern, live verschwinden, `null` statt leerer Felder, Vorbelegung, Serverfehler, Felder für eine neue Stelle).

**Hinweis für Windows:** Vitest muss aus einem Pfad mit großem Laufwerksbuchstaben gestartet werden (`C:\…`, wie im normalen Terminal). Aus `c:\…` (klein) lädt Node Vitest doppelt, und jeder Test scheitert mit „Cannot read properties of undefined (reading 'config')“.

`npm audit` meldet 5 „moderate“ Funde in Abhängigkeiten von `@vue/test-utils`. Sie betreffen nur die Testumgebung, nicht das ausgelieferte Frontend; der vorgeschlagene `--force`-Fix würde `@vue/test-utils` auf eine ältere Hauptversion zurückstufen.
