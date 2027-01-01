-- Append the new designs without touching pre-existing cards or ownership records.
ALTER TABLE cards DROP CONSTRAINT cards_art_index_range;
ALTER TABLE cards ADD CONSTRAINT cards_art_index_range CHECK (art_index BETWEEN 0 AND 139);
ALTER TABLE cards DROP CONSTRAINT cards_design_index_range;
ALTER TABLE cards ADD CONSTRAINT cards_design_index_range CHECK (design_index IS NULL OR design_index BETWEEN 0 AND 75 OR design_index BETWEEN 100 AND 139);

INSERT INTO cards(name,element,rarity,attack,defense,description,art_index,design_index,retired) VALUES
('Cinderclack','Ember','COMMON',350,950,'A small living furnace mechanism with articulated metallic legs, a glowing chamber and expressive metal shutters resembling a face.',100,100,false),
('Sootscale Gecko','Ember','COMMON',1000,900,'A heat-adapted gecko with charcoal scales, enlarged gripping feet and an ember-shaped tail.',101,101,false),
('Coalcap Goblin','Ember','COMMON',1150,650,'A mischievous coal-mining fiend wearing an oversized cracked mineral helmet and wielding a peculiar heated pickaxe.',102,102,false),
('Flaretail Swift','Ember','COMMON',1350,700,'A small supernatural bird with a forked flame-shaped tail, swept-back crest and distinctive dark-red feathers.',103,103,false),
('Furnace Lancer','Ember','RARE',1700,1050,'An armored forge warrior wielding an original compressed-heat spear.',104,104,false),
('Glasshorn Drake','Ember','RARE',1650,1150,'A young volcanic dragon with translucent obsidian horns, compact wings and unusual glass-like armor formations.',105,105,false),
('Pyrecoil Viper','Ember','SUPER_RARE',1750,1000,'A supernatural serpent with heat-resistant metallic scales and a striking spiral-shaped body.',106,106,false),
('Crucible Chimera','Ember','SUPER_RARE',2150,1300,'A dangerous alchemical hybrid combining leonine anatomy, mineral horns and a segmented furnace-like tail.',107,107,false),
('Solar Crucible Knight','Ember','ULTRA_RARE',2300,1500,'A legendary order knight wearing white-hot ceremonial armor and wielding a distinctive solar-forged blade.',108,108,false),
('Daybreak Roc','Ember','SECRET_RARE',2500,1800,'A colossal primordial solar bird with an unusual crown-like feather structure, enormous wings and a distinctive sunrise-shaped tail.',109,109,false),
('Acorn Bulwark','Ironwood','COMMON',300,1200,'A small anthropomorphic acorn guardian carrying a broad leaf-shaped defensive plate.',110,110,false),
('Pebbleback Mole','Ironwood','COMMON',750,1300,'An underground supernatural mole with enormous digging claws and a compact mineral-covered back.',111,111,false),
('Mossmaul Cub','Ironwood','COMMON',1250,750,'A young, aggressive bear-like monster with oversized forepaws, a bark-like forehead and distinctive moss-green markings.',112,112,false),
('Seedwheel','Ironwood','COMMON',1000,1450,'An unusual rolling botanical mechanism constructed from wooden segments, giant seed chambers and a circular articulated body.',113,113,false),
('Amberthorn Lancer','Ironwood','RARE',1600,1450,'A woodland warrior carrying a long amber-tipped spear and protective armor formed from layered bark-like plates.',114,114,false),
('Thornroot Mandrake','Ironwood','RARE',1050,1550,'A living monstrous root with elongated arms, a grotesquely expressive face and a crown of sharp botanical growths.',115,115,false),
('Jade Carapace Centipede','Ironwood','SUPER_RARE',1950,2000,'A massive subterranean centipede with segmented jade-like armor and distinctive crushing mandibles.',116,116,false),
('Stonebloom Dryad','Ironwood','SUPER_RARE',1300,1850,'A supernatural botanical guardian whose arms, armor and torso form a hybrid of flowering mineral structures and living vegetation.',117,117,false),
('Brambleback Mammoth','Ironwood','ULTRA_RARE',2150,2350,'A monumental armored mammoth with oversized tusks, thorn-like mineral plates and a heavy ancient silhouette.',118,118,false),
('Cairnroot Hydra','Ironwood','SECRET_RARE',2350,2500,'A legendary multi-headed botanical creature emerging from a concentrated mass of ancient roots and mineral formations.',119,119,false),
('Grinwick Doll','Hollow','COMMON',400,900,'A small possessed wooden doll with an unusual smiling mask, articulated limbs and one oversized ceremonial button.',120,120,false),
('Rattlebone Pup','Hollow','COMMON',1000,800,'A playful skeletal canine with oversized bone paws, an original skull shape and a mischievous supernatural personality.',121,121,false),
('Shroud Snail','Hollow','COMMON',450,1450,'An unusual spectral snail carrying a dark shell resembling a miniature ancient tomb.',122,122,false),
('Inkfang Bat','Hollow','COMMON',1300,700,'A supernatural bat whose wings appear partially formed from living black ink.',123,123,false),
('Graveseam Tailor','Hollow','RARE',1050,1500,'An undead ceremonial tailor carrying oversized enchanted needles and supernatural threads.',124,124,false),
('Blindfold Medium','Hollow','RARE',1450,1400,'A mysterious supernatural interpreter wearing an ornamental blindfold and controlling a small number of levitating spirit fragments.',125,125,false),
('Graveglass Mantis','Hollow','SUPER_RARE',1650,1050,'A supernatural praying mantis with translucent black-glass forelimbs and a distinctive skeletal thorax.',126,126,false),
('Rustveil Executioner','Hollow','SUPER_RARE',2050,1500,'A cursed ceremonial warrior wearing ancient rusted armor and wielding a distinctive heavy execution blade.',127,127,false),
('Sepulcher Chimera','Hollow','ULTRA_RARE',2300,1600,'A powerful supernatural hybrid with a horned skull-like face, elongated limbs and an unusual shadow-formed secondary tail.',128,128,false),
('Hourless Magistrate','Hollow','SECRET_RARE',2250,2100,'An ancient supernatural judge who controls fragments of lost time through an unusual broken timekeeping artifact.',129,129,false),
('Bubblehorn Fry','Tide','COMMON',350,950,'A tiny supernatural fish creature with a translucent bubble-shaped horn, expressive eyes and oversized fins.',130,130,false),
('Saltpan Hermit','Tide','COMMON',550,1350,'A magical hermit crab carrying an unusual crystalline salt shell.',131,131,false),
('Brinejaw Newt','Tide','COMMON',1150,750,'A strange amphibious predator with an oversized angular jaw, colorful fin-like gills and a distinctive curled tail.',132,132,false),
('Tidelock Cadet','Tide','COMMON',1200,1150,'A young coastal warrior carrying a recognizable shell-shaped shield and compact trident-like tool.',133,133,false),
('Jellyglass Familiar','Tide','RARE',1000,1550,'A supernatural jellyfish-like spirit with a transparent glass membrane, expressive central face and flowing spectral appendages.',134,134,false),
('Undertow Eel','Tide','RARE',1650,950,'A powerful supernatural eel with a distinctive angular head, elongated fins and a spiral-shaped body.',135,135,false),
('Bluefin Corsair','Tide','SUPER_RARE',1750,1200,'A distinctive oceanic duelist wearing lightweight sea-themed armor and wielding an original curved marine blade.',136,136,false),
('Abyssal Angler','Tide','SUPER_RARE',2050,1350,'A terrifying deep-ocean predator with oversized jaws, unconventional fin anatomy and a distinctive supernatural lure.',137,137,false),
('Reefjaw Titan','Tide','ULTRA_RARE',2150,2300,'An enormous ancient marine reptile with coral-like armor formations, powerful jaws and heavily armored limbs.',138,138,false),
('Trenchwake Kraken','Tide','ULTIMATE_RARE',2400,2200,'An ancient abyssal monster with massive articulated tentacles, an intimidating central face and distinctive deep-sea armor structures.',139,139,false)
ON CONFLICT (design_index) DO NOTHING;
