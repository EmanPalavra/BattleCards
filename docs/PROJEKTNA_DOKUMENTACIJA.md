# Projektna dokumentacija — BattleCards (radna verzija)

Predmet: Web programiranje, Univerzitet u Zenici / Politehnički fakultet, akademska 2026/2027.

## Članovi tima i doprinosi
- **Eman Palavra (predstavnik tima)** razradio je korisnički tok od registracije i prijave do pregleda kolekcije. Implementirao je Spring MVC kontrolere za katalog i filtriranje kartica, otvaranje paketa, kolekciju i historiju. Povezao je kupovinu paketa s provjerom i trošenjem virtualnih novčića, izvlačenjem kartica prema rijetkosti i evidentiranjem osvojenih kartica u korisničkoj kolekciji i historiji.
- **Damir Lihtner** izradio je Thymeleaf prikaze i CSS za početni pregled, katalog i prodavnicu paketa. Uredio je raspored kartica i prikaz cijena, rijetkosti te vrijednosti ATK i DEF. Razradio je početnu interakciju otvaranja omota i okretanje kartica jednu po jednu.
- **Enis Selimović** postavio je PostgreSQL bazu i izradio JPA modele i repozitorije za kartice, pakete, kolekcije i historiju. Implementirao je administratorsko dodavanje, uređivanje i brisanje kartica i paketa. Pripremio je upute za lokalno pokretanje i integracijsku provjeru prijave, kupovine i upisa u kolekciju.

## Tema i funkcionalnosti
BattleCards je MVC aplikacija za skupljanje originalnih fantasy kartica. Nakon registracije/prijave korisnik može pregledati i filtrirati katalog, otvarati pakete za virtualne novčiće, pregledati kolekciju i historiju otvaranja. Administrator upravlja karticama i paketima. Aplikacija nema pravog novca.

## Upute za instalaciju i pokretanje
1. Instalirati Java JDK 21, IntelliJ IDEA/Maven 3.9+ i PostgreSQL 16+ (alternativno Docker Desktop).
2. Otvoriti folder BattleCards u IntelliJ IDEA, uvesti pom.xml i postaviti JDK 21.
3. U PostgreSQL kreirati bazu battlecards (CREATE DATABASE battlecards;). Alternativa: docker compose up -d.
4. Podrazumijevana konekcija je `jdbc:postgresql://localhost:5432/battlecards`, korisnik `postgres`, lozinka `postgres`, kao u Docker Compose konfiguraciji. Za lokalnu instalaciju s drugim podacima postaviti `DB_URL`, `DB_USER` i `DB_PASSWORD` u IntelliJ Run Configuration ili terminalu. Hibernate kreira tabele u postojećoj bazi.
5. Pokrenuti BattleCardsApplication.java u IntelliJ ili mvn spring-boot:run. Preglednik: http://localhost:8080.
6. Prijaviti se na demo admin/BattleCards2027! ili registrovati vlastiti račun. Demo lozinke koristiti samo lokalno. Na prvom pokretanju admin se može inicijalizovati vlastitom lozinkom kroz ADMIN_PASSWORD.
7. Admin CRUD: Manage content > Add card/Edit/Delete; analogno za pakete. PUT/DELETE se mapiraju skrivenim _method poljem. Korisnički tok: Pack shop > Open pack > My collection > Opening history.
8. Pokrenuti mvn test; za integraciju vidjeti README.md i koristiti namjensku testnu bazu.

## Struktura i baza
Modeli: UserAccount, Card, Pack, UserCard, PackOpening. UserCard je veza korisnika i kartice sa quantity, PackOpening bilježi historiju. Kontroleri su odvojeni od Thymeleaf pogleda; repozitoriji koriste Spring Data JPA. Otvaranje paketa radi se transakcijski. Lozinke su BCrypt hashirane, CSRF je uključen.

## Korištenje AI alata
Udio AI pomoći procijenjen je na najviše 40% ukupnog rada tima.

- **Sadržaj i ilustracije.** ChatGPT je pomogao u oblikovanju koncepta kartica, naziva, opisa i početnih prijedloga za rijetkost, ATK i DEF. Alat za generisanje slika korišten je za originalne ilustracije kartica, omote paketa te ilustracije za prijavu i početni pregled.
- **Animacije i zvukovi.** Uz Codex su implementirani kidanje omota, 3D okretanje i pregled kartica, otkrivanje svih kartica odjednom i efekti po rijetkosti. Codex je izradio sintetizovane zvukove za otvaranje paketa, okretanje kartica, svaku rijetkost i potvrdu preuzimanja novčića.
- **Profil, prijava i provjera.** Codex je dodao spremanje i uklanjanje profilne slike, opciju „Remember me“ i integracijsku provjeru zapamćene prijave i profilne slike. Korišten je i za provjeru korisničkih tokova u pregledniku te uređivanje dokumentacije.

## GitHub
[Unijeti stvarni URL GitHub repozitorija nakon što tim kreira repozitorij.]

## Predaja
Dopuniti GitHub URL i evidentirati eventualnu dalju upotrebu AI-a. Predstavnik predaje izvorni kod i završni PDF kroz Google Classroom u arhivi `brIndeksa1_brIndeksa2_brIndeksa3_WP.ZIP` do 11.01.2027. u 23:59. U komentaru navodi imena preostala dva člana. Prezentacija je 13.01.2027. u terminu vježbi i učestvuju svi članovi.
