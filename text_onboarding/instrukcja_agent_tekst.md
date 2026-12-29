# Instrukcja: dodawanie nowego tekstu do Latin Learner

## Przegląd

Proces dodawania nowego tekstu jest zautomatyzowany przez skrypt `tools/add_text.py`.
Tłumaczenia są najpierw wyszukiwane w słownikach referencyjnych, a dopiero brakujące
formy są delegowane do podagentów.

## Słowniki referencyjne (priorytet)

1. **Słownik projektowy** (`text_onboarding/dictionaries/slownik_lacina.json`) — już zatwierdzone tłumaczenia
2. **Wietrzykowski NT** (`text_onboarding/dictionaries/voc_nt_simple_v2.json`) — słownik grecko-łacińsko-polski
   do Nowego Testamentu, 5313 haseł, wiarygodny dla tekstów biblijnych
3. **Tłumaczenie maszynowe (podagenci)** — dla form nie znalezionych powyżej
4. **Kazojc2010** (`text_onboarding/dictionaries/kazojc2010_lat_pol.json`) — NAJNIŻSZY priorytet, słaba jakość.
   Używany TYLKO jako ostatnia deska ratunku lub referencja dla podagentów.
   NIE używać jako zamiennika tłumaczenia maszynowego.

Moduł wyszukiwania: `tools/lib/dictionaries.py` (klasa `DictionaryLookup`)
Parametr `skip_kazojc=True` (domyślnie w pipeline) pomija Kazojc — braki idą do podagentów.

## Szybki start

```bash
# 1. Utwórz katalog roboczy i plik konfiguracyjny
mkdir text_onboarding/nazwa_tekstu

# 2. Utwórz config.json (patrz wzór poniżej)

# 3. Uruchom pipeline
python tools/add_text.py --config text_onboarding/nazwa_tekstu/config.json

# Lub pojedyncze kroki:
python tools/add_text.py --config text_onboarding/nazwa_tekstu/config.json --step extract
python tools/add_text.py --config text_onboarding/nazwa_tekstu/config.json --step translate
```

## Plik konfiguracyjny (config.json)

### Opcja A — Extractory web (automatyczne pobieranie)

```json
{
    "id": 3,
    "title": "List do Rzymian",
    "sort_order": 3,
    "csv_name": "romans",
    "work_dir": "text_onboarding/romans",
    "sources": {
        "latin":    {"extractor": "vatican", "book": "rzymian"},
        "literary": {"extractor": "wujek", "book": "rzymian"},
        "modern":   {"extractor": "deon", "book": "rzymian"}
    }
}
```

Dostępne extractory: `vatican` (Nova Vulgata), `wujek` (Biblia Wujka z Wikisource), `deon` (Biblia Tysiąclecia z deon.pl).

Obsługiwane księgi (slug): `mateusz`, `marek`, `lukasz`, `jan`, `dzieje`, `rzymian`, `1-koryntian`, `2-koryntian`, `galatow`, `efezjan`, `filipian`, `kolosan`, `1-tesaloniczan`, `2-tesaloniczan`, `1-tymoteusza`, `2-tymoteusza`, `tytusa`, `filemona`, `hebrajczykow`, `jakuba`, `1-piotra`, `2-piotra`, `1-jana`, `2-jana`, `3-jana`, `judy`, `apokalipsa`.

**Uwaga:** Extractor `deon` ma obecnie zmapowane tylko 6 ksiąg: `mateusz`, `marek`, `lukasz`, `jan`, `dzieje`, `rzymian`.

### Opcja B — Pliki lokalne

```json
{
    "id": 3,
    "title": "List do Rzymian",
    "sort_order": 3,
    "csv_name": "romans",
    "work_dir": "text_onboarding/romans",
    "sources": {
        "latin": "text_onboarding/romans/latin.html",
        "literary": "text_onboarding/romans/wujek.html",
        "modern": "text_onboarding/romans/tysiaclecia.html"
    },
    "segment_rule": "verse"
}
```

| Pole | Opis |
|------|------|
| `id` | Unikalny numer tekstu (1=Łukasz, 2=Dzieje, 3=...) |
| `title` | Tytuł wyświetlany w aplikacji |
| `sort_order` | Kolejność na liście tekstów |
| `csv_name` | Nazwa pliku CSV (bez rozszerzenia) |
| `work_dir` | Katalog roboczy tekstu |
| `sources` | Mapowanie: nazwa kolumny → ścieżka do pliku LUB `{"extractor": "...", "book": "..."}` |
| `segment_rule` | Reguła segmentacji: `verse` (domyślnie, tylko dla plików lokalnych) |

**Ważne:** Pierwszy klucz w `sources` to kolumna łacińska (źródłowa).
Kolejne to tłumaczenia równoległe.

## Kroki pipeline

### 1. extract — Ekstrakcja tekstu
Obsługuje HTML, PDF (przez `pdftotext`), TXT.
Wynik: `{nazwa}_raw.txt` w katalogu roboczym.

### 2. segment — Segmentacja na wersety
Wykrywa numery rozdziałów (samotna liczba) i wersetów (liczba + tekst).
Wynik: `{nazwa}_segments.json` — `{rozdział: {werset: tekst}}`.

### 3. align — Wyrównanie tekstów równoległych
Łączy wszystkie źródła po numerach rozdział/werset.
Wynik: `aligned.json` — lista wierszy z polami dla każdego źródła.

### 4. csv — Budowa pliku CSV
Format: `łacina|tłumaczenie1|tłumaczenie2` (separator `|`).
Wynik: `{csv_name}.csv` + `idx.json` (dla `build_db.py`).

### 5. forms — Ekstrakcja unikalnych form
Tokenizacja tekstu łacińskiego, zliczanie wystąpień.
Wynik: `unique_forms.txt` — `forma<TAB>liczba`.

### 6. translate — Wyszukiwanie tłumaczeń

**To jest kluczowy krok.** Dla każdej formy:
1. Sprawdź słownik projektowy (lemma + formy)
2. Sprawdź Wietrzykowski NT
3. ~~Sprawdź Kazojc2010~~ — POMINIĘTE (słaba jakość)
4. Jeśli nie znaleziono w 1-2 → lista dla tłumaczenia maszynowego (podagenci)

Kazojc2010 NIE jest używany w tym kroku — ma słabą jakość (brakujące popularne słowa,
błędne formy, mieszanie części mowy). Formy nie znalezione w słowniku projektowym
ani Wietrzykowskim idą DO PODAGENTÓW, nie do Kazojca.

Wynik:
- `translations_found.json` — znalezione tłumaczenia ze źródłem
- `translations_missing.txt` — formy wymagające podagentów

### 7. dict — Budowa słownika JSON
Grupuje tłumaczenia po lematach, formatuje do formatu `slownik_lacina.json`.
Wynik: `slownik.json`.

### 8. db — Przebudowa bazy SQLite
Uruchamia `tools/build_db.py`. Wymaga aktualizacji `text_onboarding/texts.json`.

## Praca z podagentami (dla brakujących form)

Gdy krok `translate` zwróci listę brakujących form:

### Przygotowanie paczek

```python
# tools/prepare_batches.py (do utworzenia w razie potrzeby)
# Dzieli translations_missing.txt na paczki po ~150 form
# Do każdej formy dołącza kontekst (wersety z CSV)
```

### Brief podagenta

```
Jesteś ekspertem od łaciny. Twoim zadaniem jest lematyzacja form łacińskich
i podanie polskich tłumaczeń.

WEJŚCIE:
- Paczka: batches/batch_XX.json (formy + kontekst wersetów)
- Referencja: batches/luke_lemmas_ref.json (istniejące lematy — NIE duplikuj!)
- Słownik Wietrzykowski: text_onboarding/dictionaries/voc_nt_simple_v2.json (sprawdź najpierw tutaj!)
- Słownik Kazojc (POMOCNICZY, słaba jakość): text_onboarding/dictionaries/kazojc2010_lat_pol.json

ZADANIE:
Dla każdej formy:
1. NAJPIERW sprawdź w słowniku Wietrzykowski (voc_nt_simple_v2.json)
2. Jeśli jest — użyj tego tłumaczenia
3. Możesz sprawdzić Kazojc jako dodatkową referencję, ale NIE ufaj mu bezkrytycznie
   (ma błędy: brak popularnych słów, gerundia zamiast bezokoliczników)
4. Jeśli nie ma nigdzie — podaj własne tłumaczenie
5. Ustal lemat (bezokolicznik dla czasowników, mianownik dla rzeczowników)
6. Jeśli lemat istnieje w referencji — UŻYJ GO (nie duplikuj!)

WYJŚCIE: batches/out_XX.json
Format: [{"forma": "...", "lemat": "...", "tlumaczenie": "... (opis gram.)",
          "czesc_mowy": "...", "proprium": false, "pewnosc": "wysoka"}]

ZASADY:
- Pisz TYLKO do własnego pliku out_XX.json
- proper nouns (imiona, miejscowości): proprium=true
- pewnosc="niska" tylko gdy naprawdę niepewny
- Sprawdź https://elexicon.scriptores.pl/ dla trudnych przypadków
```

### Scalanie wyników podagentów

```bash
python tools/merge_subagent_results.py  # (do utworzenia — patrz text_onboarding/acts/ dla wzorca)
```

## Aktualizacja texts.json

Po zbudowaniu CSV i idx.json, dodaj wpis do `text_onboarding/texts.json`:

```json
{
    "id": 3,
    "title": "List do Rzymian",
    "sort_order": 3,
    "expected_verses": 433,
    "csv": "romans/romans.csv",
    "verses": "romans/idx.json"
}
```

Następnie:
```bash
python tools/build_db.py
```

## Struktura katalogów

```
tools/
├── add_text.py              # Główny pipeline
├── build_db.py              # Budowa bazy SQLite
└── lib/
    ├── dictionaries.py      # Wyszukiwanie w słownikach
    └── extractors.py        # Extractory web (vatican, wujek, deon)

text_onboarding/
├── texts.json               # Manifest tekstów
├── dictionaries/
│   ├── slownik_lacina.json      # Główny słownik projektowy
│   ├── voc_nt_simple_v2.json    # Słownik Wietrzykowski NT
│   ├── kazojc2010_lat_pol.json  # Słownik Kazojc2010
│   └── luke_orig.json           # Backup słownika Łukasza
├── acts/                    # Tekst: Dzieje Apostolskie
│   └── batches/               # Paczki dla podagentów
├── luke_lacina_wujek_pl.csv # Tekst: Łukasz
└── nazwa_tekstu/            # Nowy tekst
    ├── config.json
    ├── *_raw.txt
    ├── *_segments.json
    ├── aligned.json
    ├── *.csv
    ├── idx.json
    ├── unique_forms.txt
    ├── translations_found.json
    ├── translations_missing.txt
    └── slownik.json
```

## Zasady

- UTF-8 wszędzie, JSON z `ensure_ascii=False`
- CSV: separator `|`, bez cudzysłowów
- Nie usuwaj wierszy z CSV — poprawki przez nadpisanie pól
- Nie duplikuj lemantów — zawsze sprawdź istniejące przed utworzeniem nowego
- Proper nouns (imiona własne): flaga `proprium: true`
- Niepewne tłumaczenia: flaga `pewnosc: "niska"`
- Po każdej zmianie: `python tools/build_db.py` + `./gradlew assembleDebug testDebugUnitTest`
