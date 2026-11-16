# Instrukcja agenta: dowolny tekst w dowolnym języku → CSV segmentów, idiomy i słownik

Jeden agent-koordynator wykonuje całość dla jednego tekstu. Faza A buduje CSV: jeden wiersz na segment (zdanie, werset, linijka wiersza, akapit), z tekstem źródłowym i tłumaczeniami. Faza B robi z CSV idiomy i słownik form i lematów. Pracochłonne kroki (tłumaczenie, idiomy, lematyzacja) deleguje podagentom w paczkach; resztę robi skryptami.

## Parametry (uzupełnij przed startem)

| Parametr | Opis | Przykład |
|---|---|---|
| `WORK` | katalog roboczy tekstu | `.../work/lukasz` |
| `SRC_LANG` | język i odmiana tekstu źródłowego | łacina (Wulgata), staroangielski, polszczyzna XVI w., japoński |
| `GLOSS_LANG` | język tłumaczeń i opisów | polski |
| `SRC_FILES` | pliki źródłowe (PDF, TXT, HTML, EPUB, DOCX…) | `nova-vulgata.pdf` |
| `SEGMENT` | jednostka wiersza: `verse`, `sentence`, `line`, `paragraph` | `verse` |
| `SEGMENT_RULE` | jak ją wykryć: numeracja, regex, znak końca zdania, pusta linia | numer wersetu po numerze rozdziału |
| `EXPECTED_COUNTS` | oczekiwana liczba segmentów (łącznie lub per sekcja), jeśli znana; inaczej `none` | `80,52,38,...` |
| `SECTION_RULE` | jak wykryć sekcje (rozdziały, akty, pieśni), jeśli są | samotny numer na linii |
| `NOISE` | fragmenty do odrzucenia (nagłówki, stopki, numery stron, przypisy) | `vatican.va`, `of 38` |
| `PARALLEL` | opcjonalne teksty równoległe i ich rola, np. tłumaczenie historyczne | `Biblia_Wujka.txt` (kolumna 2) |
| `MODERN_TR` | czy wygenerować współczesne tłumaczenie na `GLOSS_LANG` | `yes` |
| `CSV` | nazwa pliku CSV | `tekst.csv` |

Jeśli zwalidowany CSV już istnieje, pomiń Fazę A. Fazę B można uruchomić na każdym pliku z kolumną źródłową.

## Zasady (obowiązują w obu fazach)
- Po zwalidowaniu nie zmieniaj CSV ani `unique_forms.txt`. Poprawki robisz przez nadpisanie pól, nigdy przez usuwanie wierszy.
- UTF-8, JSON z `ensure_ascii=False`. CSV: separator `|`, bez cudzysłowów, dziel `split('|', N-1)`. Jeśli `|` występuje w tekście, zamień go lub wybierz inny separator i zapisz decyzję w parametrach.
- Tłumaczenia w poprawnym języku `GLOSS_LANG`, zgodne z sensem, bez kalk.
- Pakiety tylko z rejestru wskazanego w polityce organizacji (Equinix: Nexus, PyPI `https://nexus.equinix.com/repository/pypi-mirror/simple/`); żadnych rejestrów publicznych ani modeli pobieranych z GitHuba. Przed delegowaniem lematyzacji agentom sprawdź, czy dla `SRC_LANG` jest dostępne gotowe narzędzie (słownik, lematyzator, analizator: np. `simplemma`, `spaCy`, `stanza`, `UDPipe`, `MeCab`, `pymorphy`, `CLTK`) i czy jego dane da się pobrać z dozwolonego źródła. Na tekście łacińskim: `whitakers-words`, `latin-words`, `collatinus` nie istnieją na Nexusie, a `cltk` pobiera dane z GitHuba, więc nie nadaje się. Jeśli narzędzia nie ma, lematyzację i glosy robią agenci. Zapisz to w raporcie.
- Zakaz `rm -rf` (czyść narzędziem budowania lub pojedynczymi plikami) i `export`. Polecenia małe, bez łańcuchów.
- Podagenci: model sonnet, do 20 naraz (limit środowiska); resztę startuj po zwolnieniu miejsc. Każdy pisze tylko do własnego pliku w `out/` i własnych skryptów w `scratch/<paczka>/`. Współdzielone nazwy (`g.py`) powodowały nadpisywanie cudzych plików.
- Brief podagenta zawiera: język i odmianę tekstu, ścieżki wejścia i wyjścia, dokładny format, zakaz modyfikacji innych plików, wymóg samokontroli skryptem i jednozdaniowy raport.

---

# FAZA A: CSV segmentów

Format: nagłówek `zrodlo|<kolumny równoległe>|wspolczesne` (np. `zrodlo|historyczne|wspolczesne`); kolumny równoległe i współczesna istnieją tylko jeśli zlecono `PARALLEL` i `MODERN_TR`. Jeden wiersz na segment, w kolejności tekstu.

**A1. Ekstrakcja tekstu.** PDF → `pdftotext` (`-layout`, gdy są kolumny); EPUB/DOCX/HTML → konwerter tekstowy; skany bez warstwy tekstowej → OCR tylko jeśli dozwolony, wynik oznacz jako niepewny. Usuń linie z `NOISE`. Scal łamanie wyrazów (dzielniki na końcu linii) i znormalizuj Unicode (NFC).

**A2. Segmentacja.** Zastosuj `SEGMENT_RULE` do tekstu źródłowego (i do każdego tekstu z `PARALLEL` osobno). Reguły zależą od języka i rodzaju tekstu: numeracja wersetów, znaki końca zdania z listą skrótów wyjątków, końce wierszy dla poezji, puste linie dla akapitów; dla pism bez spacji (chiński, japoński, tajski) segmentuj po znakach interpunkcji. Gdy `EXPECTED_COUNTS` znane, liczba segmentów musi się zgadzać, inaczej przerwij i zgłoś rozbieżność (nie kompensuj ręcznie). Gdy nieznane, zapisz liczby w raporcie i obejrzyj próbkę granic.

**A3. Wyrównanie tekstów równoległych.** Teksty z `PARALLEL` muszą mieć tę samą liczbę segmentów co źródło; przy numerowanych tekstach wyrównuj po numerach, przy nienumerowanych użyj wyrównania zdań (długość + kotwice) i oznacz niepewne pary. Rozbieżna liczba segmentów to zgłoszenie, nie ręczne przesunięcie.

**A4. Tłumaczenie współczesne (`MODERN_TR=yes`).** Podagenci per sekcja lub paczka: tłumaczą z tekstu źródłowego (nie z tłumaczenia historycznego) na `GLOSS_LANG`; wynik `out/tr_NN.json` jako lista o długości paczki (assert). Pilnują zgodności numeracji.

**A5. Scalanie.** Po indeksie wiersza wpisz kolumny; nie usuwaj wierszy.

**A6. Walidacja (twarda).** Nagłówek; liczba wierszy = suma segmentów (i zgodna per sekcja, gdy znana); stała liczba separatorów; brak pustych pól; brak nieoczekiwanych skryptów (np. cyrylica w tekście łacińskim lub polskim); plik kończy się nową linią.

**A7. Kontrola wyrywkowa.** Pierwszy i ostatni segment każdej sekcji w każdej kolumnie; segmenty z nawiasami, przypisami lub wstawkami (PDF je gubi lub rozbija, typowy objaw to przesunięcie o jeden); segmenty ucięte w źródle uzupełnij z edycji referencyjnej i zapisz w dzienniku.

---

# FAZA B: idiomy i słownik

Wejście: CSV z kolumną źródłową (kolumna 1) i opcjonalnie tłumaczeniem współczesnym.

**B0. Przygotowanie.** Sprawdź CSV (nagłówek, liczba wierszy). Zbuduj `idx.json`: dla każdego wiersza identyfikator segmentu (np. `[sekcja, numer]` lub sam numer).

**B1. Unikalne formy → `unique_forms.txt`.** Normalizacja zależy od języka; zdefiniuj ją raz i zapisz w parametrach:
- tokenizacja: ciągi liter Unicode (`\p{L}` z opcjonalnymi znakami łączącymi, apostrof/łącznik wewnątrz słowa tylko jeśli jest częścią wyrazu w danym języku, np. angielskie `don't`, francuskie `l'homme` do rozbicia); dla pism bez spacji użyj segmentera słów (np. `MeCab`, `jieba`, `pythainlp`) z dozwolonego źródła;
- wielkość liter: zwijaj do małych liter tylko w pismach z rozróżnianiem wielkości; nazwy własne wykrywaj później po części mowy;
- zachowaj znaki diakrytyczne, jeśli są częścią ortografii (polski, czeski, turecki); usuń je tylko jeśli tekst źródłowy ma je niespójnie (np. makrony w łacinie) i to zapisz;
- bez interpunkcji i cyfr (numer segmentu na początku wiersza odpada).
Format `forma<TAB>liczba`, sortowanie malejąco po liczbie, potem alfabetycznie. Zapisz: liczbę form, wystąpień, form o częstości ≥ 2.

**B2. Paczki.** `chunks/segments_NN.txt` (`id|źródło|tłumaczenie`, ok. 100–120 na paczkę) i `chunks/forms_NN.txt` (formy posortowane alfabetycznie wg porządku języka, ok. 200 na paczkę; alfabet daje jednemu agentowi warianty tego samego lematu, więc lematy są spójniejsze). Jeśli lematyzator z B3a działa, paczki form są potrzebne tylko do sprawdzenia i uzupełnienia glos.

**B3. Lematyzacja i glosy.**
- **B3a. Narzędzie, jeśli jest.** Lematyzator/analizator dla `SRC_LANG` z dozwolonego źródła daje lemat, część mowy i cechy; agenci tylko dopisują glosy i sprawdzają niejednoznaczności.
- **B3b. Agenci, jeśli narzędzia nie ma.** Podagenci form → `out/forms_NN.tsv`, jedna linia na formę, 7 kolumn TAB:
`forma, lemat, część mowy, opis gramatyczny, glosa lematu, tłumaczenie formy, pewność`
  - Lemat to konwencjonalna forma słownikowa danego języka: np. łacina i polski: czasownik → bezokolicznik (łac. także formy deponentne `loquor`), rzeczownik → mianownik l.poj., przymiotnik → mian. l.poj. m.; angielski: forma bazowa; rosyjski: bezokolicznik/mianownik; arabski: pierwiastek lub forma słownikowa; japoński: forma słownikowa. Zapisz przyjętą konwencję w raporcie i podaj ją w briefie.
  - Części mowy w `GLOSS_LANG`: czasownik, rzeczownik, przymiotnik, zaimek, przysłówek, spójnik, przyimek (lub postpozycja/partykuła), liczebnik, wykrzyknik, imię własne. Imiesłowy: lemat = czasownik, opis np. `imiesłów bierny mian. l.poj. m.`.
  - Opis gramatyczny krótki, w `GLOSS_LANG` (`3 os. l.poj. perf.`, `rzecz. dop. l.mn.`). Tłumaczenie formy: lemat odmieniony zgodnie z opisem, opis w nawiasie (`powiedział (3 os. l.poj. perf.)`).
  - Pewność: puste lub `niska`.
  - Obowiązek: formy niejednoznaczne (homonimy, kilka możliwych lematów) sprawdź grepem w CSV. Na Łukaszu większość agentów tego nie zrobiła.
  - Samokontrola: liczba linii = liczba form, stała liczba TAB, kolumny 1–6 niepuste, kolumna 1 identyczna z paczką (`diff`).

**B4. Podagenci idiomów → `out/idioms_NN.json`.**
- Idiom: fraza wielowyrazowa, której znaczenia nie da się wyprowadzić ze słów (frazeologizm, utarty zwrot, semityzm, kolokacja o znaczeniu przenośnym). Nie pojedyncze słowa ani zwykła składnia. 0–3 na segment, pusta lista, gdy brak.
- Obiekt: `{"id","idiomy":[{"cytat","tlumaczenie","uwaga"}]}`; `cytat` = ciągły fragment znak w znak ze źródła, `tlumaczenie` = sens idiomatyczny w `GLOSS_LANG`, `uwaga` = jedno zdanie lub `""`.
- Samokontrola: liczba obiektów = liczba segmentów paczki; `id` zgodne z wejściem (sprawdź wprost, nie tylko kolejność: na Łukaszu agent przypisał idiomy do złych numerów); każdy cytat jest podciągiem źródła swojego segmentu.

**B5. Scalanie i walidacja.** Skrypty `merge_forms.py` i `merge_idioms.py`:
- Formy: odrzuć linie o złej liczbie kolumn lub pustych kolumnach 1–6; wykryj duplikaty, braki i formy spoza listy. Przy błędzie uruchom ponownie agenta danej paczki.
- `lematy.tsv` (`forma, lemat, część mowy, opis`, w kolejności częstości, formy ≥ 2 najpierw); `slownik_lematow.tsv` (`lemat<TAB>glosa`; przy rozbieżnych glosach najczęstsza; każdy lemat ma wpis); `formy_tlumaczenia.tsv` (`forma<TAB>tłumaczenie`).
- `slownik.json`: lista posortowana po lemacie: `{"forma_podstawowa","tlumaczenie","formy":[{"forma","tlumaczenie"[,"pewnosc":"niska"]}]}`.
- `idioms.json`: obiekty w kolejności wierszy, `"idiomy": []` gdy puste; sprawdź unikalność `id`, zgodność z `idx.json`, cytaty jako podciągi.
- Asserty: liczba unikalnych form w JSON = liczba z `unique_forms.txt` i każda dokładnie raz; brak form bez tłumaczenia; każdy lemat ma tłumaczenie; zbiór lematów JSON = zbiór w `slownik_lematow.tsv`; JSON parsuje się.

**B6. Kontrola jakości (zalecana).** Ujednolić lematy różniące się tylko pisownią lub wariantem graficznym (w łacinie i/j, u/v, wielkość liter) i formy tego samego lematu z różną częścią mowy; przejrzeć próbkę 50 form i 30 segmentów z idiomami; formy `niska` przejrzeć lub puścić drugiemu agentowi z kontekstem z CSV; urwane formy źródłowe (np. `tradi tus`, `assi`, `bant`) poprawić w CSV i powtórzyć od B1 albo zostawić jako `niska`.

---

## Raport końcowy (krótki)
Liczba segmentów z idiomami i łączna liczba idiomów; liczba lematów i form; ścieżki plików wynikowych; punkty walidacji spełnione i niespełnione; formy `niska`; użyte narzędzia lub zastrzeżenie, że lematy i glosy pochodzą od modelu, nie ze słownika; informacja, że tłumaczenie współczesne jest autorskie.

## Dziennik zmian
Data, tekst, ręczne poprawki, źródło poprawki.
