# Projektna dokumentacija — BattleCards (radna verzija)

Predmet: Web programiranje, Univerzitet u Zenici / Politehnički fakultet, akademska 2026/2027.

## Članovi tima i doprinosi
- **Eman Palavra (predstavnik tima)** vodio je razvoj korisničkog toka i povezivanje funkcionalnosti. Implementirao je Spring MVC tokove za katalog, kupovinu i otvaranje paketa, kolekciju i historiju. Povezao je kupovinu s virtualnim novčićima, izvlačenjem prema rijetkosti i upisom osvojenih kartica. Za dorade je definisao zahtjeve za profil, prikaz do pet omiljenih kartica iz vlastite kolekcije i raspored četiri istaknuta paketa pa četiri kartice na Overviewu.
- **Damir Lihtner** izradio je osnovne Thymeleaf prikaze i CSS za pregled, katalog i prodavnicu. Uredio je prikaz cijena, rijetkosti i statistika kartica te početnu interakciju otvaranja omota i pojedinačnog okretanja kartica. Ti su prikazi poslužili kao osnova za kasniju vizualnu doradu.
- **Enis Selimović** postavio je PostgreSQL i izradio JPA modele i repozitorije za katalog, pakete, kolekciju i historiju. Implementirao je administratorsko upravljanje karticama i paketima te pripremio upute za pokretanje i integracijsku provjeru prijave, kupovine i upisa u kolekciju.

## Tema i funkcionalnosti
BattleCards je MVC aplikacija za skupljanje originalnih fantasy kartica. Nakon registracije/prijave korisnik može pregledati i filtrirati katalog, otvarati pakete za virtualne novčiće, pregledati kolekciju i historiju otvaranja. Administrator upravlja karticama i paketima. Aplikacija nema pravog novca.

## Upute za instalaciju i pokretanje
1. Instalirati Java JDK 21, IntelliJ IDEA/Maven 3.9+ i PostgreSQL 16+ (alternativno Docker Desktop).
2. Otvoriti folder BattleCards u IntelliJ IDEA, uvesti pom.xml i postaviti JDK 21.
3. U PostgreSQL kreirati bazu battlecards (CREATE DATABASE battlecards;). Alternativa: docker compose up -d.
4. Podrazumijevana konekcija je `jdbc:postgresql://localhost:5432/battlecards`, korisnik `postgres`, lozinka `postgres`, kao u Docker Compose konfiguraciji. Za lokalnu instalaciju s drugim podacima postaviti `DB_URL`, `DB_USER` i `DB_PASSWORD` u IntelliJ Run Configuration ili terminalu. Hibernate kreira tabele u postojećoj bazi.
5. Pokrenuti BattleCardsApplication.java u IntelliJ ili mvnw.cmd spring-boot:run. Preglednik: http://localhost:8080.
6. Prijaviti se na demo admin/BattleCards2027! ili registrovati vlastiti račun. Demo lozinke koristiti samo lokalno. Na prvom pokretanju admin se može inicijalizovati vlastitom lozinkom kroz ADMIN_PASSWORD.
7. Admin CRUD: Manage content > Add card/Edit/Delete; analogno za pakete. PUT/DELETE se mapiraju skrivenim _method poljem. Korisnički tok: Pack shop > Open pack > My collection > Opening history.
8. Pokrenuti mvnw.cmd test; za integraciju vidjeti README.md i koristiti namjensku testnu bazu.

## Struktura i baza
Modeli: UserAccount, Card, Pack, UserCard, PackOpening, PackOpeningItem, Deck, DeckCard. UserCard je veza korisnika i kartice sa quantity, PackOpening bilježi historiju. Kontroleri su odvojeni od Thymeleaf pogleda; repozitoriji koriste Spring Data JPA. Otvaranje paketa radi se transakcijski. Lozinke su BCrypt hashirane, CSRF je uključen.

## Korištenje AI alata
- **Kartice i paketi.** ChatGPT je pomogao pri oblikovanju naziva, opisa i početnih prijedloga za rijetkost, ATK i DEF. AI alati korišteni su za originalne ilustracije, omote, proširenje kataloga i tematske pakete te za doradu efekata otvaranja omota, 3D okretanja kartica i zvukova po rijetkosti.
- **Prijava i navigacija.** Codex je implementirao TCG prikaz prijave s karticom Moonwell Sovereign, nova polja i dugmad, prikaz lozinke i opciju „Remember me“. Doradio je bočnu navigaciju, efekte vatre na baneru i redoslijed istaknutih paketa i kartica na Overviewu.
- **Profil i verifikacija.** Codex je dodao spremanje i uklanjanje profilne slike te pregled prije spremanja. Implementirao je prikaz do pet omiljenih kartica koje igrač posjeduje, odabir uz pretragu i sličice, spremanje redoslijeda i automatsko uklanjanje potvrde nakon pet sekundi. Korišten je za integracijske provjere, provjeru u pregledniku i doradu dokumentacije.

## GitHub
[https://github.com/EmanPalavra/BattleCards.git](https://github.com/EmanPalavra/BattleCards.git)

## Predaja
Evidentirati eventualnu dalju upotrebu AI-a. Predstavnik predaje izvorni kod i završni PDF kroz Google Classroom u arhivi `brIndeksa1_brIndeksa2_brIndeksa3_WP.ZIP` do 11.01.2027. u 23:59. U komentaru navodi imena preostala dva člana. Prezentacija je 13.01.2027. u terminu vježbi i učestvuju svi članovi.

### Deck Builder i Skirmish Arena

Korisnik upravlja vlastitim spilovima preko GET, POST, PUT i DELETE kontrolera. Modeli Deck i DeckCard povezani su sa korisnickim racunom i karticama u PostgreSQL-u. Servis provjerava vlasnistvo, dostupnost, broj primjeraka i kapacitet, a Flyway V5 kreira tabele i indekse. Arena izvrsava originalni potezni borbeni sistem protiv racunara: tri linije, ruka, energija, Strike i Guard, efekti, vitalnost cudovista i jezgre. Trenutni duel je stanje sesije, a spremljeni spilovi ostaju u bazi.
