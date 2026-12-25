# BattleCards — First Edition
Početna verzija (0.1.0) fakultetskog projekta iz Web programiranja, UNZE PTF.

BattleCards je kolekcionarska web aplikacija: korisnik se registruje, prijavljuje, dobija 500 besplatnih virtualnih novčića, otvara pakete, pregleda katalog, svoju kolekciju i historiju. Administrator ima CRUD za kartice i pakete. Nema pravog novca ili borbi između igrača.

## Tehnologije i preduslovi
- Java JDK 21, Maven 3.9+ (ili ugrađeni Maven u IntelliJ IDEA)
- PostgreSQL 16+ (lokalna instalacija ili Docker Compose)
- Spring Boot 3.4.5, Spring MVC, Thymeleaf, Spring Data JPA, Spring Security
- HTML, CSS, malo JavaScripta. Bez vanjskog API-ja.

## Pokretanje (Windows / IntelliJ IDEA)

1. Raspakuj ZIP na Desktop. Otvori folder **BattleCards** u IntelliJ IDEA putem File > Open i odaberi pom.xml kao Maven projekat. Odaberi JDK 21. Pričekaj preuzimanje Maven zavisnosti.
2. Pokreni PostgreSQL. U pgAdmin-u (Query Tool na bazi postgres) izvrši:
   ```sql
   CREATE DATABASE battlecards;
   ```
   Alternativno, ako imaš Docker Desktop, u folderu projekta pokreni `docker compose up -d` (baza se automatski kreira; ne koristi oba načina istovremeno).
3. Podrazumijevana konekcija je `jdbc:postgresql://localhost:5432/battlecards`, korisnik `postgres`, lozinka `postgres`, kao u Docker Compose konfiguraciji. Ako lokalni PostgreSQL koristi druge podatke, postavi `DB_URL`, `DB_USER` i `DB_PASSWORD` u IntelliJ Run Configuration ili u terminalu prije pokretanja. Za većinu lokalnih instalacija dovoljna je varijabla `DB_PASSWORD`. Hibernate pravi tabele u postojećoj bazi.
4. U IntelliJ-u otvori BattleCardsApplication.java i klikni Run. Alternativno, s instaliranim Mavenom, u terminalu iz foldera projekta: `mvn spring-boot:run`.
5. Otvori http://localhost:8080 u pregledniku.

### Demonstracijski pristup
- Admin: **admin** / **BattleCards2027!** (lokalni demo; prije javne upotrebe postavi ADMIN_PASSWORD pri prvom pokretanju i promijeni inicijalne postavke).
- Novi obični korisnik: klikni Create an account i registruj se.
- DEMO_ENABLED=false isključuje automatsko dodavanje demo podataka. Postojeći admin ne mijenja lozinku promjenom varijable, jer se lozinka hashira pri kreiranju računa.
- Ne objavljuj aplikaciju na internet sa demo kredencijalima. Nije namijenjena produkciji.

## Funkcionalnosti i MVC
- **Models:** UserAccount, Card, Pack, UserCard, PackOpening (5 JPA modela); Rarity enum.
- **Views:** src/main/resources/templates (Thymeleaf HTML); static/css i static/js.
- **Controllers:** AuthController, PlayerController, AdminController; GlobalModel pruža stanje prijavljenog korisnika.
- **Repositories:** Spring Data JPA pristup PostgreSQL-u.
- **Service:** transakcijsko otvaranje paketa, ponderisano izvlačenje rijetkosti, evidentiranje vlasništva i historije.
- Prijava i registracija koriste BCrypt, session autentifikaciju, CSRF zaštitu i osnovnu administratorsku ulogu.

| HTTP metoda | Ruta | Funkcionalnost |
|---|---|---|
| GET | /cards, /collection, /packs, /history | Prikaz podataka |
| GET | /admin/cards/new, /admin/cards/{id}/edit, analogno packs | Punjenje formi |
| POST | /register, /login, /admin/cards, /admin/packs | Registracija, prijava i kreiranje |
| POST | /packs/{id}/open | Otvaranje paketa |
| PUT | /admin/cards/{id}, /admin/packs/{id} | Izmjena |
| DELETE | /admin/cards/{id}, /admin/packs/{id} | Brisanje |

HTML forme šalju POST sa skrivenim poljem _method=PUT ili DELETE; Spring HiddenHttpMethodFilter pretvara ih u traženu HTTP metodu prije kontrolera. CSRF nije isključen. Brisanje kartice već u nečijoj kolekciji je spriječeno radi integriteta baze.

## Podaci
Katalog ima 70 aktivnih kartica i sedam standardnih paketa s po pet kartica. Četiri mjesta daju Common, a posljednje garantuje Rare ili višu rijetkost. Podrazumijevane šanse premium mjesta su Rare 70%, Super Rare 17%, Ultra Rare 8%, Secret Rare 3%, Ultimate Rare 1,65% i Astral Rare 0,35%. Postavi `PREMIUM_SLOT_WEIGHTS` na šest cijelih težina u baznim poenima, redom od Rare do Astral Rare, ako želiš promijeniti zadane šanse. Zbir mora biti 10.000.

Paket ima tematski fond i odabire karticu ponderisano unutar već izvučene rijetkosti. Detalji paketa prikazuju dostupne, istaknute i ekskluzivne kartice. Ako nedostaje obavezna rijetkost, kupovina tog paketa je privremeno zaustavljena. Duplikati povećavaju količinu u kolekciji. PostgreSQL čuva saldo, kartice i nazive iz trenutka otvaranja u historiji, a ponovljeni zahtjev za istu kupovinu se odbija.

Nakon kupovine povuci preko gornjeg šava ili pritisni **Rip Open**. **Skip animation** odmah prikazuje poleđine kartica. Okreni ih pojedinačno ili ih prikaži odjednom pomoću **Reveal All**. Na mobilnom je folija vidljiva statično, a na desktopu reaguje na pokazivač. **Open Another Pack** kupuje novi primjerak istog paketa. Katalog ima poređenje ATK i DEF, a rang 1–6 zavisi od njihovog zbira.

**Sound effects** u prodavnici uključuje ili utišava zvukove otvaranja, karata i nagrade za novčiće. Svaka rijetkost ima svoj zvuk. U profilu možeš dodati JPG ili PNG sliku do 5 MB i izložiti do pet omiljenih karata iz svoje kolekcije. **Remember me** pamti prijavu do 30 dana na istom pregledniku. Odjava poništava zapamćenu prijavu.

Pokretanje s uključenim `DEMO_ENABLED` instalira First Edition, proširenje od deset kartica i tri tematska paketa. Jednokratna migracija u postojećoj bazi mijenja klasifikaciju po rijetkosti na istim zapisima. Standardni paketi koji imaju stare originalne postavke prelaze na pet kartica po postojećim cijenama. Origins karte ostaju vidljive u kolekcijama u kojima su ranije osvojene.

## Testiranje
`mvn test` pokreće osnovne JUnit testove bez baze. Za integracijski test koristi **zasebnu testnu PostgreSQL bazu**, npr. `battlecards_test`. Postavi `DB_URL` na tu bazu, `DB_USER`, `DB_PASSWORD` i `BATTLECARDS_RUN_IT=true`, pa pokreni `mvn test`. Test upisuje podatke i provjerava registraciju, prijavu, otvaranje paketa, kolekciju, historiju, pristup administraciji i CRUD kartica.

## Dalji razvoj
- Dodati više originalnih ilustracija, kartica, elemenata i tematskih paketa.
- Unaprijediti profile, sortiranje i statistiku kolekcije.
- Razmotriti dodatne besplatne načine dobijanja virtualnih novčića i proširiti testove.
- Dopuniti dokumentaciju stvarnim imenima članova, zadacima i GitHub linkom.
- Završni ZIP nazvati brIndeksa1_brIndeksa2_brIndeksa3_WP.ZIP.

Detaljnije: docs/PROJEKTNA_DOKUMENTACIJA.md i docs/Projektna-dokumentacija.pdf.

[Fondovi paketa, raspodjela rijetkosti i rezultati simulacije](docs/BOOSTERS.md)

**Skirmish** je borba u tri runde protiv elementarnog suparnika. Odaberi tri različite karte iz kolekcije i njihov stav, uz ukupan trošak do 11 nivoa. [Pravila i potpuni pregled balansa](docs/MONSTER_BALANCE.md) · [Ember ilustracije prije i poslije](docs/EMBER_PRIJE_POSLIJE.webp)
