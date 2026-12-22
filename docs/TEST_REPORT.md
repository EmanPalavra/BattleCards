# Verification — version 0.1.0 (21 December 2026)
Environment: Java 21, Maven 3.9.9, PostgreSQL 16.16, Chromium headless. All testing used isolated local test databases, not user data.

- Maven build: SUCCESS.
- JUnit: 3 tests, 0 failures, 0 errors, 0 skipped (including the PostgreSQL integration test).
- Real browser end-to-end verification: sign-in, catalogue, opening a pack (balance changed from 500 to 400), collection, history, card creation/edit/deletion and pack creation/edit/deletion using HTML forms with PUT and DELETE method conversion; registration and authorization; mobile viewport (390 px) without horizontal page overflow.
- Visual review: login, overview, catalogue, pack shop, reveal state, administration and mobile overview checked.

The ZIP includes source code, original artwork, a Maven project, PostgreSQL configuration, and draft submission PDF. Test data and local dependency files are excluded. Remaining work: final team names/actual contribution description, GitHub URL, refinements, and verification on the team's Windows machines.

## Provjera nakon pregleda projekta (21.12.2026.)

- Windows, Java 21, Spring Boot 3.4.5 i zasebna lokalna PostgreSQL 19 baza. Maven je završio uspješno. Prošla su sva 3 testa, uključujući PostgreSQL integracijski test.
- Dodatna HTTP provjera nad pokrenutom aplikacijom obuhvatila je registraciju i duplikat korisničkog imena, prijavu, početnih 500 novčića i zabranu administratorskog pristupa običnom korisniku.
- Provjerene su stvarne HTML forme za dodavanje, prikaz, izmjenu i brisanje kartica i paketa, uključujući `_method` za `PUT` i `DELETE`. Provjerene su i pretraga po nazivu i kombinacija s filterom rijetkosti.
- Nakon otvaranja paketa provjereni su saldo, odvojene kolekcije, odbijanje otvaranja pri nedovoljnom saldu i prikaz historije poslije brisanja paketa.

## First Edition

- Prošla su sva tri Maven testa sa Spring Bootom 3.4.5, Javom 21 i zasebnom PostgreSQL 19 bazom.
- U Chromiumu su provjereni katalog od 60 kartica, četiri različita omota, poređenje ATK i DEF, okretanje i otvaranje omota, jedna vidljiva karta po koraku, pregled izvlačenja i historija. Administrativne forme su prikazale sve ilustracije i omote. Pack Shop je provjeren i na širini od 390 px.
- Pokretanje nad probnom bazom sa starim sadržajem instaliralo je 60 aktivnih kartica i povuklo stari demo sadržaj iz ponude. Ranije osvojene kartice i saldo korisnika ostali su pohranjeni.

### Redizajn ilustracija i folije

- Prošla su sva tri Maven testa, uključujući PostgreSQL integraciju.
- Chromium provjera obuhvatila je novi Overview, 60 prikazanih kartica, četiri različita omota, otvaranje stražnjeg šava i ručno okretanje jedne po jedne karte. Oba efekta rijetkosti provjerena su na testnim prikazima. Overview je provjeren i na širini od 390 px s uključenom opcijom smanjenog kretanja.

### Mat ilustracije i proširenje na 70 kartica

- Sva tri Maven testa su prošla, uključujući PostgreSQL integraciju i odabir posljednje nove ilustracije u administratorskoj formi.
- Dva uzastopna pokretanja nad probnom bazom s postojećih 60 kartica završila su sa 70 kartica. Podaci prvih 60, vlasništvo nad karticama i saldo provjereni su poslije oba pokretanja.
- U Chromiumu su provjereni katalog, učitavanje svih pet atlasa aktivnih kartica, statistika nove kartice, otvaranje paketa i prikaz kataloga na 390 px.
