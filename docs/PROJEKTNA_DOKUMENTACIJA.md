# Projektna dokumentacija — BattleCards (radna verzija)

Predmet: Web programiranje, Univerzitet u Zenici / Politehnički fakultet, akademska 2026/2027.

## Članovi tima i doprinosi
- Eman Palavra (predstavnik), 20% — Spring MVC kontroleri, registracija i prijava te logika otvaranja paketa, potrošnje virtualnih novčića, kolekcije i historije.
- Damir Lihtner, 20% — Thymeleaf prikazi i CSS za Overview, katalog i Pack Shop te JavaScript za otvaranje omota i prikaz jedne po jedne kartice.
- Enis Selimović, 20% — PostgreSQL konfiguracija, JPA modeli i repozitoriji, administratorski CRUD, integracijsko testiranje i upute za pokretanje.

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
U raspodjeli rada, 40% je evidentirano kao udio AI pomoći. Ovaj udio obuhvata:

- ChatGPT — razradu koncepta, naziva i opisa kartica te početne prijedloge za raspodjelu rijetkosti i vrijednosti ATK i DEF u setu od 60 kartica.
- Alat za generisanje slika — izradu originalnih ilustracija kartica, ilustracija za četiri omota i široke ilustracije za Overview.
- Codex — pregled usklađenosti sa zahtjevima predmeta, vizuelnu provjeru kataloga i otvaranja paketa u pregledniku te uređivanje radne dokumentacije.

## GitHub
[Unijeti stvarni URL GitHub repozitorija nakon što tim kreira repozitorij.]

## Predaja
Dopuniti GitHub URL i evidentirati eventualnu dalju upotrebu AI-a. Predstavnik predaje izvorni kod i završni PDF kroz Google Classroom u arhivi `brIndeksa1_brIndeksa2_brIndeksa3_WP.ZIP` do 11.01.2027. u 23:59. U komentaru navodi imena preostala dva člana. Prezentacija je 13.01.2027. u terminu vježbi i učestvuju svi članovi.
