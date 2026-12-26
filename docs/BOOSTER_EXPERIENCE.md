# Otvaranje boostera i dnevni novčići

Svih sedam omota koriste postojeće ilustracije i zasebno ambijentalno osvjetljenje. Omot reaguje na pritisak i povlačenje pečata. Pri otvaranju se folija razdvaja, iz otvora zasvijetli rub špila, a karte klize na scenu licem prema dolje. Igrač može pojedinačno okrenuti karte, odabrati **Reveal All** ili preskočiti animaciju. Sažetak označava najrjeđu izvučenu kartu, zadržava oznake vlasništva i omogućuje detaljan pregled svake karte.

| Rijetkost | Zvučni znak | Trajanje | Efekat otkrivanja |
|---|---|---:|---|
| Common | Karton i tih završni udar | 0,22 s | Kratko okretanje bez svjetlosnih efekata |
| Rare | Kratko srebrno zvonjenje | 0,40 s | Srebrni odsjaj preko naslova |
| Super Rare | Kristalni tonovi i visoki odsjaj | 0,62 s | Plavi holografski odraz ilustracije |
| Ultra Rare | Duboki udar i zlatna rezonanca | 0,93 s | Zlatni odsjaj i tanki prsten |
| Secret Rare | Uzlazni niz kristalnih tonova | 1,23 s | Dijagonalna prizma i nekoliko iskrica |
| Ultimate Rare | Niski udar, akord i metalni završetak | 1,49 s | Usmjereni odsjaj reljefa i dvostruki prsten |
| Astral Rare | Atmosferski uvod, duboka rezonanca i kratka fanfara | 2,24 s | Zatamnjenje scene, sporije okretanje, nebeske iskre i opalescentni odsjaj |

Potvrđena nagrada za dnevne novčiće šalje pet animiranih kovanica s ugraviranim slovom B prema novčaniku. Metalni kontakti prate dolazak kovanica, a saldo broji do vrijednosti koju vrati server. Sa smanjenim kretanjem saldo se prikaže odmah.

## Zvuk i postavke

Svih 28 datoteka (oko 81 KiB) je originalno sintetizirano iz slojeva šuma i rezonanci u [generatoru](../tools/generate-booster-audio.py). Datoteke su mono Ogg Opus. Zvukovi folije, kartona i udara novčića imaju više varijanti. Svaki zvučni znak rijetkosti zadržava fiksnu brzinu reprodukcije.

- [Packs](../src/main/resources/static/audio/packs) sadrži šuškanje, kidanje, razdvajanje i metalni odsjaj.
- [Cards](../src/main/resources/static/audio/cards) sadrži klizanje, okretanje, pomicanje špila i polaganje.
- [Rarity](../src/main/resources/static/audio/rarity) sadrži sedam znakova iz tabele.
- [Coins](../src/main/resources/static/audio/coins) sadrži pomicanje, četiri kontakta kovanica i završni udar.
- [Interface](../src/main/resources/static/audio/interface) sadrži potvrdu rezultata otvaranja.

Za ponovno generiranje potreban je Python s NumPyjem i FFmpeg s enkoderom `libopus`.

```sh
python tools/generate-booster-audio.py --ffmpeg ffmpeg
```

Izbornik **Sound & motion** pamti glavnu glasnoću, glasnoću efekata, utišavanje i smanjenje efekata u pregledniku. Podržava i sistemsku postavku smanjenog kretanja. Preglednik unaprijed preuzima kratke datoteke, zvuk aktivira nakon korisničke interakcije i kratko prigušuje aktivne zvukove kada ih igrač preskoči ili napusti stranicu.

Server potvrđuje svaku kupovinu i nagradu. Klijent prikazuje potvrđeni rezultat, zadržava ključ kupovine i blokira preklapanje zahtjeva dok traje kupovina ili preuzimanje novčića.
