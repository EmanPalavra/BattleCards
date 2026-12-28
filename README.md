# BattleCards — First Edition
Verzija (0.1.0) fakultetskog projekta iz Web programiranja, UNZE PTF.

BattleCards je kolekcionarska web aplikacija: korisnik se registruje, prijavljuje, dobija 500 besplatnih virtualnih novčića, otvara pakete, pregleda katalog, svoju kolekciju i historiju. Administrator ima CRUD za kartice i pakete. Nema pravog novca ili borbi između igrača.

## Tehnologije i preduslovi
- Java JDK 21; Maven Wrapper je uključen (nije potrebna globalna instalacija Mavena)
- PostgreSQL 16+ (lokalna instalacija ili Docker Compose)
- Spring Boot 3.4.5, Spring MVC, Thymeleaf, Spring Data JPA, Spring Security
- HTML, CSS, malo JavaScripta. Bez vanjskog API-ja.

## Pokretanje (Windows / IntelliJ IDEA)

1. Kloniraj repozitorij ili raspakuj ZIP. Otvori folder **BattleCards** u IntelliJ IDEA putem File > Open i odaberi pom.xml kao Maven projekat. Odaberi JDK 21. Pričekaj preuzimanje Maven zavisnosti.
2. Pokreni PostgreSQL. U pgAdmin-u (Query Tool na bazi postgres) izvrši:
   ```sql
   CREATE DATABASE battlecards;
   ```
   Alternativno, ako imaš Docker Desktop, u folderu projekta pokreni `docker compose up -d` (baza se automatski kreira; ne koristi oba načina istovremeno).
3. Podrazumijevana konekcija je `jdbc:postgresql://localhost:5432/battlecards`, korisnik `postgres`, lozinka `postgres`, kao u Docker Compose konfiguraciji. Ako lokalni PostgreSQL koristi druge podatke, postavi `DB_URL`, `DB_USER` i `DB_PASSWORD` u IntelliJ Run Configuration ili u terminalu prije pokretanja. Za većinu lokalnih instalacija dovoljna je varijabla `DB_PASSWORD`. Flyway kreira i verzionira tabele u postojećoj bazi; Hibernate validira šemu. Prije prve nadogradnje postojeće baze napravi PostgreSQL backup.
4. U IntelliJ-u otvori BattleCardsApplication.java i klikni Run. Alternativno, u PowerShell terminalu iz foldera projekta: `.\mvnw.cmd spring-boot:run` (Linux/macOS: `sh mvnw spring-boot:run`). Možeš koristiti i Start-BattleCards.bat.
5. Otvori http://localhost:8080 u pregledniku.

### Demonstracijski pristup
- Admin: **admin** / **BattleCards2027!** (lokalni demo; prije javne upotrebe postavi ADMIN_PASSWORD pri prvom pokretanju i promijeni inicijalne postavke).
- Novi obični korisnik: klikni Create an account i registruj se.
- DEMO_ENABLED=false isključuje automatsko dodavanje demo podataka. Postojeći admin ne mijenja lozinku promjenom varijable, jer se lozinka hashira pri kreiranju računa.
- Ne objavljuj aplikaciju na internet sa demo kredencijalima. Nije namijenjena produkciji.

## Funkcionalnosti i MVC
- **Models:** UserAccount, Card, Pack, UserCard, PackOpening, PackOpeningItem, Deck, DeckCard (8 JPA modela); Rarity enum.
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
`.\mvnw.cmd test` pokreće osnovne JUnit testove bez baze. Za integracijski test koristi **zasebnu testnu PostgreSQL bazu**, npr. `battlecards_test`. Integracijski testovi automatski koriste Spring profil test. Postavi `TEST_DB_URL`, `TEST_DB_USER`, `TEST_DB_PASSWORD` i `BATTLECARDS_RUN_IT=true`, pa pokreni `.\mvnw.cmd test`. Naziv testne baze mora završavati na _test; pokretanje s razvojnom bazom je blokirano. Test upisuje podatke i provjerava registraciju, prijavu, otvaranje paketa, kolekciju, historiju, pristup administraciji i CRUD kartica.

## Dalji razvoj
- Dodati više originalnih ilustracija, kartica, elemenata i tematskih paketa.
- Prosiriti sezonske rang-liste i kolekcionarske ciljeve.
- Razmotriti dodatne besplatne načine dobijanja virtualnih novčića i proširiti testove.
- Dopuniti dokumentaciju stvarnim imenima članova, zadacima i GitHub linkom.
- Završni ZIP nazvati brIndeksa1_brIndeksa2_brIndeksa3_WP.ZIP.

Detaljnije: docs/PROJEKTNA_DOKUMENTACIJA.md i docs/Projektna-dokumentacija.pdf.

[Fondovi paketa, raspodjela rijetkosti i rezultati simulacije](docs/BOOSTERS.md)

**Skirmish** je borba u tri runde protiv elementarnog suparnika. Odaberi tri različite karte iz kolekcije i njihov stav, uz ukupan trošak do 11 nivoa. [Pravila i potpuni pregled balansa](docs/MONSTER_BALANCE.md) · [Ember ilustracije prije i poslije](docs/EMBER_PRIJE_POSLIJE.webp)

## Konfiguracije baze

| Profil | Varijabla URL-a | Korisnik | Lozinka | Zadana baza |
|---|---|---|---|---|
| dev (podrazumijevano) | DB_URL | DB_USER | DB_PASSWORD | battlecards |
| test | TEST_DB_URL | TEST_DB_USER | TEST_DB_PASSWORD | battlecards_test |

Primjer PowerShell pokretanja integracijskih testova (nakon kreiranja zasebne baze):

```powershell
$env:TEST_DB_URL = "jdbc:postgresql://localhost:5432/battlecards_test"
$env:TEST_DB_USER = "postgres"
$env:TEST_DB_PASSWORD = "postgres"
$env:BATTLECARDS_RUN_IT = "true"
.\mvnw.cmd test
```

SQL migracije se nalaze u src/main/resources/db/migration i Flyway ih provodi prije Hibernate validacije.
V1 kreira početnu šemu kompatibilnu s postojećim projektom, V2 dodjeljuje stabilni identitet originalnim karticama, V3 uvodi pojedinačne zapise izvučenih kartica, indekse i ograničenja, a V4 usklađuje enumeracije.
Stara historija ostaje sačuvana u izvornom tekstualnom formatu; novo otvaranje zapisuje svaku kartu i njenu rijetkost u pack_opening_items, uz očuvanje redoslijeda i naziva u trenutku otvaranja.
Originalni identitet kartice nije vezan za izmjenu imena ili trenutne ilustracije; nove administratorske kartice su zasebni dizajni.
## Deck Builder i Skirmish Arena

- **Deck Builder** (/decks): svaki korisnik moze kreirati, imenovati, urediti i obrisati do 20 vlastitih spilova. Spilovi se cuvaju u PostgreSQL tabelama decks i deck_cards, a brisanje spila ne brise kartice iz kolekcije.
- Spil je spreman za borbu sa 6–16 aktivnih kartica. Najvise tri primjerka iste kartice, i nikad vise nego sto korisnik posjeduje. Moguce je sacuvati nedovrseni spil.
- **Skirmish Arena 4.0** (/skirmish/arena): odaberi spremljeni spil, elementarnog rivala i tezinu (Easy, Normal, Hard, Expert). Svaki igrac pocinje sa 6000 HP, 4 kartice iz mijesanog spila, 3 zone za stvorenja, 3 zajednicke Magic/Trap zone i 3 energije; ruka je ogranicena na 6 kartica, a kapacitet energije raste do 6. Naslovnica svakog spila prikazuje ilustracije njegovih najjacih kartica.
- Cetiri faze: Draw, Deployment, Battle i End. Postavi vise kartica dok imas energije i mjesta. Trosak energije po nivou: 1-2 = 1, 3-4 = 2, 5 = 3, 6 = 4, 7 = 5, 8+ = 6. Nova kartica postaje spremna tek sljedeci vlastiti potez; na prvom potezu igraca nema napada.
- Strike daje +100 ATK i -100 DEF; Guard daje +250 DEF i -150 ATK. Napadac bira bilo koje protivnicko cudoviste. Strike protiv Strike poredi ATK: slabije cudoviste pada, a razlika se oduzima od jezgre; kod izjednacenja oba padaju. Strike protiv Guard poredi ATK i DEF, bez prenosa stete na jezgru. Direktni napad punim efektivnim ATK moguc je samo kada je suparnicko polje prazno.
- Magic i Trap (Arcane Arsenal): Flyway V7 dodaje osam originalnih kolekcionarskih kartica u cards. Izvlace se kroz postojece boostere i njihove rijetkosti, a u Deck Builderu se biraju iz kolekcije. Taktike ne trose mjesta za stvorenja. War Chant (+350 ATK), Mending Sigil (do 700 HP), Tidal Insight (do dvije kartice), Ember Pulse (450 HP stete), Aegis Seal (do 600 apsorbirane stete), Snare Rune (-400 ATK napadaca), Mirror Ward (do 950 stete direktnog napada) i Thorn Rebuke (350 HP uzvratne stete). Zamke se postavljaju skrivene i aktiviraju automatski, po redoslijedu zona, jedna po napadu. Potrosene kartice odlaze u discard.
- Povuci karticu iz ruke u odgovarajuci red ili je odaberi klikom pa klikni zonu. Undo placement vraca prethodno postavljanje, promjenu stava ili pripremu zamke/magije i potrosenu energiju prije razrijesene borbe. Izvlacenje, iscjeljivanje, steta i zavrseni napadi se ne ponistavaju. Protivnikov potez se animira dogadjaj po dogadjaj; Skip ubrzava prikaz, bez utjecaja na serverski rezultat.
- Originalni efekti se automatski primjenjuju. Isti serverski kalkulator koristi se za pregled i izvrsenje svakog napada, osim skrivenih zamki koje se ne otkrivaju u pregledu. Iscrpljen spil uzrokuje rastucu stetu; nakon 24. runde preostali HP odlucuje ishod. AI ne vidi skrivenu ruku i redoslijed spilova.
- History (/skirmish/arena/history) prikazuje rezultate, statistiku, filtriranje, paginaciju i detalje. Flyway V6 kreira arena_battles s ogranicenjima i indeksima. Pobjede donose 35/55/80/110 coins prema tezini, najvise 5 nagradjenih pobjeda po UTC danu; ostale borbe su neogranicene. Nagrade i rezultat se upisuju atomski i samo jednom po ID-u duela. Dnevni besplatni coins nisu promijenjeni.
- Parametri se mogu promijeniti putem Spring konfiguracije battlecards.arena.*: starting-hp, starting-hand, hand-limit, lanes, starting-energy, max-energy, round-limit, daily-reward-limit, easy-reward, normal-reward, hard-reward i expert-reward. Aktivni duel je u sesiji; zavrseni dueli ostaju u PostgreSQL-u i nakon preimenovanja/brisanja spila.
- Arena koristi originalni tamni borbeni stol s kompaktnim HP panelima, avatarom igraca, vidljivim spilovima i discard zonama. Izvlacenje karata je automatski animirano sa spila do ruke; preklopljena ruka podize odabranu kartu radi pregleda. Povuci stvorenje na praznu zonu ili klikni karticu i zonu. Vizuelni dijalog nudi Attack (uspravna karta) ili Defense (horizontalna karta) i trosak energije. Pozicija se moze promijeniti tokom deployment faze kada je stvorenje spremno. Undo vraca zadnju reverzibilnu akciju.
- Karte u ruci prikazuju osnovne podatke, a prelazak misem ili odabir otvara kontekstualni pregled s punim nazivom, efektom, rijetkoscu, energijom i statistikama. Komandni panel objedinjuje faze, pregled napada i historiju trenutnog duela.
- Osam novih originalnih stereo borbenih zvukova u static/audio/arena/cinematic-*.wav prati izvlacenje, summon, napad, udarac, odbranu, magiju, zamku i faze. U Audio & animation mozes odabrati Cinematic, Standard ili Fast, utisati efekte ili iskljuciti animacije. Dugme Skip tokom reprodukcije protivnickog poteza odmah prikazuje zavrsno stanje. Bez JavaScripta osnovne borbene forme ostaju funkcionalne.
- Sedam dodatnih originalnih zvucnih efekata (summon-*.wav i attack-*.wav) daje cetiri nivoa intenziteta postavljanja i razlicite napade. ArenaCueTier odredjuje intenzitet prema rijetkosti, nivou, ATK/DEF i snazi napada. Ne utice na pravila borbe niti otkriva protivnicke skrivene zamke.
- Postojeci brzi sistem od tri runde ostao je dostupan na /skirmish.
- HTTP operacije: GET /decks, GET /decks/new, GET /decks/{id}/edit, POST /decks, PUT /decks/{id}, DELETE /decks/{id}; POST /skirmish/arena/start i POST /skirmish/arena/action.

## Player Profile 2.0

- GET /profile prikazuje nivo, ukupni XP, napredak do sljedeceg nivoa, statistiku kolekcije po rijetkosti, sve otvorene pakete, sacuvane spilove i rezultate posljednjih Arena duela.
- GET /leaderboard?q=&p=0 prikazuje globalni plasman, pretragu po korisnickom imenu i 15 igraca po stranici. Rangovi se racunaju prema XP-u, pa broju pobjeda; isti rezultati dijele rang.
- Flyway V8 dodaje dva PostgreSQL pogleda (player_progress_stats i player_rankings). XP se izracunava iz stvarnih zapisa pack_openings i arena_battles, ukljucujuci historiju prije nadogradnje. Nema dodatnog klijentskog upisa XP-a niti dupliranja nagrade.
- XP: 25 po kupljenom i evidentiranom paketu, 60/100/150/220 po pobjedi prema tezini, 20 za nerijesen duel, 0 za poraz ili predaju. Brzi skirmish bez trajne historije ne ulazi u statistiku. Nivo 1 pocinje na 0 XP, nivo 2 na 150 XP; svaki naredni nivo trazi 50 XP vise. Maksimalni nivo je 100, a XP se i dalje racuna za rang-listu.
- POST /profile/password zahtijeva prijavu, CSRF, trenutnu lozinku i potvrdu nove (najmanje 8 znakova i najvise 72 UTF-8 bajta). Nova lozinka se cuva kao BCrypt hash, tokeni zapamcenih prijava se opozivaju, registrovane sesije isticu, a korisnik se mora ponovo prijaviti. Koristi HTTPS ako aplikacija nije pokrenuta lokalno.
- GET /profile/settings je zasebna stranica za postavke racuna, dostupna preko dugmeta Settings ili klikom na profilnu sliku. POST /profile/avatar prima odabrani kvadrat slike iz editora (pomjeranje misem ili dodirom, zumiranje, live pregled i reset), a server ponovo provjerava sliku i sprema JPEG od 192 x 192 piksela. Izvorna slika se ne pohranjuje, pa za novi izrez izaberi izvornu datoteku ponovo. POST /profile/avatar/remove uklanja trenutnu sliku.
- Profil zadrzava izbor do pet omiljenih karata. Vizuelne animacije postuju prefers-reduced-motion.
