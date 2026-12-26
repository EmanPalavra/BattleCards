# BattleCards kolekcija i paketi

[Vizuelni pregled svih sedam rijetkosti i pet vrsta stvorenja](PREGLED_RIJETKOSTI.webp)

[Animacije otvaranja, zvučni efekti i dnevni novčići](BOOSTER_EXPERIENCE.md)

Katalog ima 70 aktivnih kartica. Šest arhivskih Origins kartica ostaje vidljivo vlasnicima. [Kartični manifest](../src/main/resources/card-designs.txt) povezuje postojeći indeks ilustracije s imenom, vrstom stvorenja, rijetkošću, temama i eventualnom ekskluzivnošću. Vrsta stvorenja određuje okvir i služi prikazu. Rijetkost određuje završnu obradu i mjesto u izvlačenju.

Katalog, album, pregled kartice, profil i rezultat otvaranja koriste isti [Thymeleaf prikaz](../src/main/resources/templates/cards.html). U [stilovima kartica](../src/main/resources/static/css/cards.css) boja papira i okvira dolazi iz porodice stvorenja, a amblem iz elementa. Rijetkost dodaje mat otisak, srebrni žig, hologram ilustracije, zlatni žig s hologramom, prizmatične linije, metalni reljef ili spektralni sloj. Odbljesak prati ugao pokazivača u detaljnom pregledu, a pri smanjenom kretanju ostaje statičan.

Na uporednom prikazu ista kartica **Moonwell Sovereign** koristi svih sedam obrada pod istim osvjetljenjem. Donji red prikazuje pet boja okvira prema porodici stvorenja. Za referencu o materijalima korišten je [Konamijev vodič o završnim obradama](https://www.yugioh-card.com/en/about/new-to-ygo/) i [arhiva izdanja](https://www.db.yugioh-card.com/yugiohdb/card_list.action?request_locale=en).

| Rijetkost | Aktivne kartice | Šansa u premium mjestu |
|---|---:|---:|
| Common | 25 | Obična mjesta |
| Rare | 15 | 70% |
| Super Rare | 12 | 17% |
| Ultra Rare | 8 | 8% |
| Secret Rare | 5 | 3% |
| Ultimate Rare | 2 | 1,65% |
| Astral Rare | 3 | 0,35% |

Svaki standardni paket ima četiri obična mjesta i jedno premium mjesto. Server prvo izvuče rijetkost premium mjesta, a zatim odabere karticu iz fonda te rijetkosti. Relativne težine imaju mali cijeli zajednički razmjer za precizno izvlačenje. Istaknuta kartica ima 3×, tematska 2×, opća 1×, a pojedine kartice izvan teme imaju 0,25×. Ekskluzivne kartice imaju težinu nula izvan svojih dodijeljenih paketa. Ako paketu nedostaje obavezna rijetkost, kupovina je blokirana prije potrošnje novčića.

| Paket | Cijena | Dostupne kartice | Istaknuta kartica | Astral Rare u 100.000 izvlačenja |
|---|---:|---:|---|---:|
| Ember Court | 90 | 39 | Sunvault Wyrm | 331 |
| Tide Archive | 120 | 39 | Moonwell Sovereign | 390 |
| Hollow Vault | 150 | 38 | Bellcrypt Regent | 355 |
| Ironwood March | 180 | 37 | Mistral Hart | 326 |
| Wrath of the Ancients | 150 | 42 | Furnace Seraph | 342 |
| Beyond the Astral Veil | 150 | 43 | Starfall Nautilus | 352 |
| Throne of the Fallen | 150 | 41 | Nightglass Weaver | 338 |

Simulacija koristi fiksirano početno stanje generatora za svaki paket, radi ponovljivosti. Provjerava 700.000 otvaranja, broj kartica, svako premium mjesto, ekskluzivnost, odstupanje od očekivanih stopa po rijetkosti i po kartici te dostupnost svih 70 aktivnih kartica. Očekivanje za Astral Rare je 350 na 100.000 otvaranja.

Promjena `PREMIUM_SLOT_WEIGHTS` zahtijeva šest vrijednosti u baznim poenima, redom od Rare do Astral Rare. Podrazumijevane vrijednosti su `7000,1700,800,300,165,35`. Zbir mora biti 10.000.

Pri otkrivanju samo prva osvojena kopija kartice dobija oznaku **New to collection**. Za duplikate se prikazuje broj kopija nakon tog mjesta u paketu. Sažetak prikazuje broj novih i duplikata. **My collection** prati jednokratne nagrade za 10 različitih aktivnih kartica (+100), 35 kartica (+250), prvu Astral Rare (+350) i dovršetak svih aktivnih kartica First Editiona i njegovog proširenja (+500). Nagrade se isplaćuju pri uspješnom otvaranju paketa, uključujući napredak prethodno ostvaren na postojećim računima.

Provjera obuhvata šest prolaznih Maven testova, uključujući PostgreSQL. U Edgeu su provjereni katalog, svih sedam ponuda, prikazane šanse, preskakanje animacije, pojedinačno otkrivanje premium kartice, ponovno otvaranje, kolekcija i mobilni prikaz na 390 px. Ponovljeni zahtjev za istu kupovinu provjeren je integracijskim testom. Probna migracija potvrdila je očuvanje ID-eva, statistika, računa, salda, inventara, cijena postojećih paketa i historije. Svih 83 ilustracija su zasebni WebP fajlovi s važećim referencama u aplikaciji.
