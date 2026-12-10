package com.example.engine

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object P21Dictionary {

  private val onlineCache = ConcurrentHashMap<String, Boolean>()

  private val BASE_WORDS: Set<String> =
    hashSetOf(
      // 2-letter core words
      "AM","AN","AS","AT","AX","BE","BY","DO","GO","HE","HI","IF","IN","IS","IT",
      "ME","MY","NO","OF","OH","OK","ON","OR","OX","SO","TO","UP","US","WE",
      // 3-letter common words
      "ACE","ACT","ADD","AGE","AGO","AID","AIM","AIR","ALE","ALL","AND","ANT","ANY",
      "APE","APT","ARC","ARE","ARK","ARM","ART","ASH","ASK","ATE","AWE","AXE","BAD",
      "BAG","BAN","BAR","BAT","BAY","BED","BEE","BEG","BET","BID","BIG","BIN","BIT",
      "BOA","BOB","BOG","BOW","BOX","BOY","BUD","BUG","BUN","BUS","BUT","BUY","BYE",
      "CAB","CAD","CAM","CAN","CAP","CAR","CAT","CAW","COB","COD","COG","CON","COP",
      "COT","COW","COX","COY","CRY","CUB","CUD","CUE","CUP","CUR","CUT","DAB","DAD",
      "DAM","DAN","DAY","DEN","DEW","DID","DIE","DIG","DIM","DIN","DIP","DOC","DOE",
      "DOG","DON","DOT","DRY","DUB","DUD","DUE","DUG","DUH","DUN","DUO","DYE","EAR",
      "EAT","EBB","ECO","EEL","EGG","EGO","ELK","ELM","EMU","END","ERA","ERE","ERR",
      "EVE","EWE","EYE","FAB","FAD","FAN","FAR","FAT","FAX","FED","FEE","FEN","FEW",
      "FIB","FIG","FIN","FIR","FIT","FIX","FLU","FLY","FOB","FOE","FOG","FOR","FOX",
      "FRY","FUN","FUR","GAB","GAD","GAG","GAL","GAM","GAP","GAS","GAY","GEL","GEM",
      "GET","GIG","GIN","GNU","GOB","GOD","GOT","GUM","GUN","GUT","GUY","GYM","HAD",
      "HAG","HAM","HAS","HAT","HAY","HEM","HEN","HER","HEW","HEX","HEY","HID","HIM",
      "HIP","HIS","HIT","HOB","HOD","HOE","HOG","HOP","HOT","HOW","HUB","HUE","HUG",
      "HUM","HUT","ICE","ICY","ILL","IMP","INK","INN","ION","IRE","IRK","ITS","IVY",
      "JAB","JAG","JAM","JAR","JAW","JAY","JET","JIG","JOB","JOG","JOT","JOY","JUG",
      "JUT","KEG","KEN","KEY","KID","KIN","KIT","LAB","LAC","LAD","LAG","LAP","LAW",
      "LAX","LAY","LEA","LED","LEG","LET","LID","LIE","LIP","LIT","LOB","LOG","LOP",
      "LOT","LOW","LUG","LYE","MAD","MAG","MAN","MAP","MAR","MAT","MAW","MAX","MAY",
      "MEN","MET","MEW","MID","MIX","MOB","MOD","MOM","MOP","MOW","MUD","MUG","MUM",
      "NAB","NAG","NAP","NAY","NET","NEW","NIB","NIL","NIP","NIT","NOD","NOR","NOT",
      "NOW","NUB","NUN","NUT","OAF","OAK","OAR","OAT","ODD","ODE","OFF","OFT","OHM",
      "OIL","OLD","OLE","ONE","OPT","ORB","ORE","OUR","OUT","OVA","OWE","OWL","OWN",
      "PAD","PAL","PAN","PAP","PAR","PAT","PAW","PAY","PEA","PEG","PEN","PEP","PER",
      "PET","PEW","PIE","PIG","PIN","PIT","PLY","POD","POI","POL","POP","POT","POW",
      "PRO","PRY","PUB","PUG","PUN","PUP","PUS","PUT","QUO","RAD","RAG","RAM","RAN",
      "RAP","RAT","RAW","RAY","RED","REF","REP","RIB","RID","RIG","RIM","RIP","ROB",
      "ROD","ROE","ROT","ROW","RUB","RUG","RUM","RUN","RUT","RYE","SAC","SAD","SAG",
      "SAP","SAT","SAW","SAX","SAY","SEA","SEC","SEE","SET","SEW","SHE","SHY","SIN",
      "SIP","SIR","SIS","SIT","SIX","SKI","SKY","SLY","SOB","SOD","SON","SOP","SOT",
      "SOW","SOX","SOY","SPA","SPY","STY","SUB","SUE","SUM","SUN","SUP","TAB","TAD",
      "TAG","TAN","TAP","TAR","TAT","TAX","TEA","TED","TEE","TEN","THE","THY","TIC",
      "TIE","TIN","TIP","TOE","TON","TOO","TOP","TOR","TOT","TOW","TOY","TRY","TUB",
      "TUG","TUN","TWO","URN","USE","VAN","VAT","VET","VEX","VIA","VIE","VOW","WAD",
      "WAG","WAN","WAR","WAS","WAX","WAY","WEB","WED","WEE","WET","WHO","WHY","WIG",
      "WIN","WIT","WOE","WOK","WON","WOO","WOW","WRY","YAK","YAM","YAP","YAW","YEA",
      "YES","YET","YEW","YIN","YIP","YOU","YOW","ZAP","ZED","ZEE","ZEN","ZIG","ZIP",
      "ZIT","ZOO",
      // 4+ letter core vocabulary
      "ABLE","ACHE","ACID","ACME","ACRE","ACTS","AGED","AGES","AIDE","AIDS","AIMS",
      "AIRS","AIRY","AJAR","AKIN","ALAS","ALLY","ALMS","ALOE","ALSO","ALTO","AMID",
      "AMMO","ANEW","ANKH","ANTE","ANTI","APEX","ARCH","AREA","ARIA","ARMY","ARTS",
      "ARTY","ASHY","ASKS","ATOM","ATOP","AUNT","AURA","AUTO","AVID","AWAY","AWED",
      "AWRY","AXES","AXIS","AXLE","BABY","BACK","BADE","BAGS","BAIL","BAIT","BAKE",
      "BALD","BALE","BALL","BALM","BAND","BANE","BANG","BANK","BARE","BARK","BARN",
      "BARS","BASE","BASH","BASK","BASS","BATH","BATS","BAYS","BEAD","BEAK","BEAM",
      "BEAN","BEAR","BEAT","BEAU","BECK","BEDS","BEEF","BEEN","BEEP","BEER","BEES",
      "BEET","BELL","BELT","BEND","BENT","BERG","BERM","BEST","BETA","BETS","BIAS",
      "BIDE","BIDS","BIKE","BILE","BILL","BIND","BINS","BIRD","BITE","BITS","BLAB",
      "BLAH","BLAM","BLAT","BLED","BLEW","BLIP","BLOB","BLOC","BLOG","BLOT","BLOW",
      "BLUE","BLUR","BOAR","BOAT","BOBS","BODE","BODY","BOGS","BOIL","BOLD","BOLE",
      "BOLL","BOLT","BOMB","BOND","BONE","BONG","BONY","BOOK","BOOM","BOON","BOOR",
      "BOOT","BORE","BORN","BOSS","BOTH","BOUT","BOWL","BOWS","BOXES","BOYS","BRAD",
      "BRAG","BRAN","BRAS","BRAT","BRAY","BRED","BREW","BRIE","BRIG","BRIM","BRIN",
      "BRIO","BROW","BUCK","BUDS","BUFF","BUGS","BULB","BULK","BULL","BUMP","BUMS",
      "BUNG","BUNK","BUNN","BUNS","BUNT","BUOY","BURN","BURP","BURR","BURY","BUSH",
      "BUSK","BUSS","BUST","BUSY","BUTS","BUTT","BUYS","BUZZ","BYTE","CABS","CAFE",
      "CAGE","CAGY","CAKE","CALF","CALL","CALM","CAME","CAMP","CAMS","CANE","CANS",
      "CANT","CAPE","CAPS","CARD","CARE","CARP","CARS","CART","CASE","CASH","CASK",
      "CAST","CATS","CAVE","CAWS","CEIL","CELL","CENT","CHAD","CHAI","CHAM","CHAP",
      "CHAR","CHAT","CHEF","CHEM","CHEW","CHIC","CHIN","CHIP","CHIT","CHOP","CHOW",
      "CHUG","CHUM","CITE","CITY","CLAD","CLAM","CLAN","CLAP","CLAW","CLAY","CLEF",
      "CLEW","CLIP","CLOD","CLOG","CLOP","CLOT","CLUB","CLUE","COAL","COAT","COAX",
      "COBS","COCK","CODE","COED","COGS","COIF","COIL","COIN","COKE","COLD","COLE",
      "COLT","COMA","COMB","COME","CONE","CONK","CONN","CONS","COOK","COOL","COOP",
      "COOT","COPE","COPS","COPY","CORD","CORE","CORK","CORM","CORN","CORP","COST",
      "COSY","COTE","COTS","COUP","COVE","COWL","COWS","COZY","CRAB","CRAG","CRAM",
      "CRAN","CRAP","CRAW","CREW","CRIB","CRIM","CRIS","CROP","CROW","CRUD","CRUX",
      "CUBE","CUBS","CUDS","CUED","CUES","CUFF","CULL","CULT","CUPS","CURB","CURD",
      "CURE","CURL","CURS","CURT","CUSP","CUSS","CUTE","CUTS","CYAN","CYST","DABS",
      "DACE","DADA","DADS","DAFT","DAIS","DALE","DAME","DAMP","DAMS","DANE","DANG",
      "DANK","DARE","DARK","DARN","DART","DASH","DATA","DATE","DAUB","DAWN","DAYS",
      "DAZE","DEAD","DEAF","DEAL","DEAN","DEAR","DEBT","DECK","DEED","DEEM","DEEP",
      "DEER","DEFT","DEFY","DELI","DELL","DEMO","DENS","DENT","DENY","DESK","DEWY",
      "DIAL","DICE","DIED","DIES","DIET","DIGS","DIKE","DILL","DIME","DIMS","DINE",
      "DING","DINK","DINO","DINT","DIPS","DIRE","DIRK","DIRT","DISC","DISH","DISK",
      "DIVE","DOCK","DOCS","DODO","DOER","DOES","DOFF","DOGS","DOLE","DOLL","DOLT",
      "DOME","DONE","DONG","DOOM","DOOR","DOPE","DOPY","DORK","DORM","DOSE","DOTE",
      "DOTH","DOTS","DOUR","DOVE","DOWN","DOZE","DRAB","DRAG","DRAM","DRAW","DRAY",
      "DREW","DRIP","DROP","DRUG","DRUM","DUAL","DUBS","DUCK","DUCT","DUDE","DUDS",
      "DUEL","DUES","DUET","DUFF","DUKE","DULL","DULY","DUMB","DUMP","DUNE","DUNG",
      "DUNK","DUNS","DUOS","DUPE","DUSK","DUST","DUTY","DYED","DYER","DYES","EACH",
      "EARL","EARN","EARS","EASE","EAST","EASY","EATS","EAVE","EBBS","ECHO","ECRU",
      "EDDY","EDGE","EDGY","EDIT","EELS","EGGS","EGOS","EKED","EKES","ELAN","ELKS",
      "ELMS","ELSE","EMIR","EMIT","EMUS","ENDS","ENVY","EPIC","ERAS","ERGO","ERGS",
      "ERRS","ERST","ETCH","EURO","EVEN","EVER","EVES","EVIL","EWER","EWES","EXAM",
      "EXEC","EXES","EXIT","EXPO","EYED","EYES","FACE","FACT","FADE","FADS","FAIL",
      "FAIN","FAIR","FAKE","FALL","FAME","FANG","FANS","FARE","FARM","FARO","FAST",
      "FATE","FATS","FAUN","FAUX","FAVE","FAWN","FAZE","FEAR","FEAT","FEED","FEEL",
      "FEES","FEET","FELL","FELT","FEND","FERN","FEST","FETE","FEUD","FIAT","FIBS",
      "FIEF","FIFE","FIGS","FILE","FILL","FILM","FILO","FILT","FIND","FINE","FINK",
      "FINS","FIRE","FIRM","FIRS","FISH","FIST","FITS","FIVE","FIXE","FIZZ","FLAB",
      "FLAG","FLAK","FLAM","FLAN","FLAP","FLAT","FLAW","FLAX","FLAY","FLEA","FLED",
      "FLEE","FLEW","FLEX","FLIP","FLIT","FLOE","FLOG","FLOP","FLOW","FLUB","FLUE",
      "FLUX","FOAL","FOAM","FOBS","FOES","FOGS","FOGY","FOIL","FOLD","FOLK","FOND",
      "FONT","FOOD","FOOL","FOOT","FORD","FORE","FORK","FORM","FORT","FOUL","FOUR",
      "FOWL","FOXY","FRAT","FRAY","FREE","FRET","FRIG","FRIT","FROG","FROM","FROW",
      "FRUG","FUEL","FULL","FUME","FUMY","FUND","FUNK","FURL","FURS","FURY","FUSE",
      "FUSS","FUZE","FUZZ","GAFF","GAGE","GAGS","GAIN","GAIT","GALA","GALE","GALL",
      "GAME","GAMS","GAMY","GANG","GAPE","GAPS","GARB","GASH","GASP","GATE","GAVE",
      "GAWK","GAWP","GAZE","GEAR","GECK","GEEK","GEES","GELD","GELS","GELT","GEMS",
      "GENE","GENT","GERM","GEST","GETS","GHEE","GIBE","GIFT","GIGS","GILD","GILL",
      "GILT","GIMP","GINS","GIRD","GIRL","GIRT","GIST","GIVE","GLAD","GLAM","GLEE",
      "GLEN","GLIB","GLIM","GLOB","GLOM","GLOP","GLOW","GLUE","GLUG","GLUM","GLUT",
      "GNAR","GNAT","GNAW","GNUS","GOAD","GOAL","GOAT","GOBS","GODS","GOER","GOES",
      "GOLD","GOLF","GONE","GONG","GOOD","GOOF","GOOK","GOON","GOOP","GORE","GORY",
      "GOSH","GOTH","GOUT","GOWN","GRAB","GRAD","GRAM","GRAN","GRAY","GREW","GREY",
      "GRID","GRIG","GRIM","GRIN","GRIP","GRIT","GROG","GROK","GROT","GROW","GRUB",
      "GRUE","GRUM","GUAN","GUAR","GUCK","GUFF","GULF","GULL","GULP","GUMS","GUNK",
      "GUNS","GURU","GUSH","GUST","GUTS","GUYS","GYMS","GYPS","GYRE","GYRO","HACK",
      "HADE","HAGS","HAIL","HAIR","HAKE","HALE","HALF","HALL","HALM","HALO","HALT",
      "HAMS","HAND","HANG","HANK","HAPS","HARD","HARE","HARK","HARM","HARP","HART",
      "HASH","HASP","HAST","HATE","HATH","HATS","HAUL","HAVE","HAWK","HAWS","HAYS",
      "HAZE","HAZY","HEAD","HEAL","HEAP","HEAR","HEAT","HEED","HEEL","HEFT","HEIR",
      "HELD","HELL","HELM","HELP","HEME","HEMP","HEMS","HENS","HERB","HERD","HERE",
      "HERO","HERS","HEWN","HEWS","HICK","HIDE","HIED","HIES","HIGH","HIKE","HILL",
      "HILT","HIMS","HIND","HINT","HIPS","HIRE","HISN","HISS","HIST","HITS","HIVE",
      "HOAR","HOAX","HOBO","HOBS","HOCK","HODS","HOED","HOER","HOES","HOGS","HOLD",
      "HOLE","HOLM","HOLP","HOLT","HOLY","HOME","HOMO","HOMY","HONE","HONK","HOOD",
      "HOOF","HOOK","HOOP","HOOT","HOPE","HOPS","HORA","HORN","HOSE","HOST","HOTS",
      "HOUR","HOVE","HOWE","HOWF","HOWK","HOWL","HOWS","HOYA","HUBS","HUCK","HUED",
      "HUES","HUFF","HUGE","HUGS","HULA","HULK","HULL","HUMF","HUMP","HUMS","HUNG",
      "HUNK","HUNS","HUNT","HURL","HURT","HUSH","HUSK","HUTS","HYMN","HYPE","HYPO",
      "IBEX","IBIS","ICED","ICES","ICKY","ICON","IDEA","IDEM","IDES","IDLE","IDLY",
      "IDOL","IDYL","IFFY","IGLU","IKAT","IKON","ILIA","ILLS","IMAM","IMPI","IMPS",
      "INCA","INCH","INFO","INKS","INKY","INNS","INTO","IONS","IOTA","IRED","IRES",
      "IRKS","IRON","ISLE","ISMS","ITCH","ITEM","IWIS","IXIA","JABS","JACK","JADE",
      "JAGS","JAIL","JAKE","JAMB","JAMS","JANE","JAPE","JARS","JATO","JAWS","JAYS",
      "JAZZ","JEAN","JEEP","JEER","JEES","JEEZ","JEFE","JELL","JERK","JEST","JETS",
      "JEUX","JIBE","JIBS","JIGS","JILT","JINK","JINN","JINX","JIVE","JOBS","JOCK",
      "JOES","JOEY","JOGS","JOHN","JOIN","JOKE","JOKY","JOLT","JOSH","JOSS","JOTA",
      "JOTS","JOUK","JOWL","JOYS","JUDO","JUGA","JUGS","JUJU","JUKE","JUMP","JUNE",
      "JUNK","JUPE","JURA","JURY","JUST","JUTE","JUTS","KALE","KAME","KAMI","KANA",
      "KANE","KAON","KAPA","KAPH","KART","KATA","KAWA","KEEF","KEEK","KEEL","KEEN",
      "KEEP","KEGS","KELP","KELT","KEMP","KENO","KENS","KENT","KEPI","KEPT","KERB",
      "KERF","KERN","KETO","KEYS","KHAF","KHAN","KHAT","KHET","KHIS","KIBE","KICK",
      "KIDS","KIEF","KIER","KIFS","KILL","KILN","KILO","KILT","KINA","KIND","KINE",
      "KING","KINK","KINO","KINS","KIPS","KIRK","KIRN","KIRS","KISS","KIST","KITE",
      "KITH","KITS","KIWI","KNAP","KNAR","KNEE","KNEW","KNIT","KNOB","KNOP","KNOT",
      "KNOW","KNUR","KOAN","KOAS","KOBO","KOBS","KOEL","KOHL","KOIS","KOJI","KOLA",
      "KOLO","KOND","KONK","KOOK","KOPH","KOPS","KORA","KORE","KORS","KOTO","KRIS",
      "KUDO","KUDU","KUES","KUFI","KUNA","KUNE","KURU","KVAS","KYAK","KYAR","KYAT",
      "KYES","KYTE","LABS","LACE","LACK","LACS","LACY","LADE","LADS","LADY","LAGS",
      "LAIC","LAID","LAIN","LAIR","LAKE","LAKH","LAKS","LAMA","LAMB","LAME","LAMP",
      "LAMS","LAND","LANE","LANG","LANK","LAPS","LARD","LARI","LARK","LARS","LASE",
      "LASH","LASS","LAST","LATE","LATH","LATS","LAUD","LAVA","LAVE","LAWS","LAYS",
      "LAZE","LAZY","LEAD","LEAF","LEAK","LEAL","LEAN","LEAP","LEAR","LEAS","LECH",
      "LEEK","LEER","LEES","LEET","LEFT","LEGS","LEHR","LEIS","LEKE","LEKS","LEKU",
      "LEND","LENO","LENS","LENT","LEPT","LESS","LEST","LETS","LEUD","LEVA","LEVO",
      "LEVY","LEWD","LEYS","LIAR","LIAS","LIBS","LICE","LICH","LICK","LIDO","LIDS",
      "LIED","LIEN","LIER","LIES","LIEU","LIFE","LIFT","LIKE","LILT","LILY","LIMA",
      "LIMB","LIME","LIMN","LIMO","LIMP","LIMY","LINE","LING","LINK","LINN","LINO",
      "LINS","LINT","LINY","LION","LIPA","LIPE","LIPS","LIRA","LIRE","LIRI","LISP",
      "LIST","LITE","LITS","LITU","LIVE","LOAD","LOAF","LOAM","LOAN","LOBE","LOBI",
      "LOBO","LOBS","LOCA","LOCH","LOCI","LOCK","LOCO","LODE","LOFT","LOGE","LOGO",
      "LOGS","LOGY","LOID","LOIN","LOLL","LONE","LONG","LOOK","LOOM","LOON","LOOP",
      "LOOR","LOOS","LOOT","LOPE","LOPS","LORD","LORE","LORN","LORY","LOSE","LOSS",
      "LOST","LOTA","LOTH","LOTI","LOTS","LOUD","LOUP","LOUR","LOUT","LOVE","LOWE",
      "LOWS","LUAU","LUBE","LUCE","LUCK","LUDE","LUDO","LUDS","LUES","LUFF","LUGE",
      "LUGS","LULL","LULU","LUMP","LUMS","LUNA","LUNE","LUNG","LUNK","LUNT","LUNY",
      "LURE","LURK","LUSH","LUST","LUTE","LUTZ","LUXE","LWEI","LYCH","LYES","LYNX",
      "LYRE","LYSE","MACE","MACH","MACK","MACS","MADE","MADS","MAGE","MAGI","MAGS",
      "MAID","MAIL","MAIM","MAIN","MAIR","MAKE","MAKO","MALE","MALL","MALM","MALT",
      "MAMA","MANA","MAND","MANE","MANO","MANS","MANY","MAPS","MARA","MARC","MARE",
      "MARK","MARL","MARS","MART","MASH","MASK","MASS","MAST","MATE","MATH","MATS",
      "MATT","MAUD","MAUL","MAUN","MAUT","MAWN","MAWS","MAXI","MAYA","MAYO","MAYS",
      "MAZE","MAZY","MEAD","MEAL","MEAN","MEAT","MEDS","MEED","MEEK","MEET","MEGA",
      "MEGS","MELD","MELL","MELO","MELT","MEME","MEMO","MEMS","MEND","MENO","MENU",
      "MEOU","MEOW","MERC","MERE","MERK","MERL","MESA","MESH","MESS","META","METE",
      "METH","MEWL","MEWS","MEZE","MHOS","MIBS","MICA","MICE","MICK","MICS","MIDI",
      "MIDS","MIEN","MIFF","MIGG","MIGS","MIKE","MILD","MILE","MILK","MILL","MILO",
      "MILS","MILT","MIME","MINA","MIND","MINE","MING","MINI","MINK","MINO","MINT",
      "MINX","MIPS","MIRE","MIRI","MIRK","MIRS","MIRY","MISE","MISO","MISS","MIST",
      "MITE","MITT","MITY","MIXT","MOAN","MOAS","MOAT","MOBS","MOCK","MOCS","MODE",
      "MODI","MODS","MOGS","MOIL","MOJO","MOKE","MOLA","MOLD","MOLE","MOLL","MOLT",
      "MOLY","MOME","MOMI","MOMS","MONK","MONO","MONS","MONY","MOOD","MOOL","MOON",
      "MOOR","MOOS","MOOT","MOPE","MOPS","MOPY","MORA","MORE","MORN","MORS","MORT",
      "MOSH","MOSK","MOSS","MOST","MOTE","MOTH","MOTS","MOTT","MOUE","MOVE","MOWN",
      "MOWS","MOXA","MOZO","MUCH","MUCK","MUDS","MUFF","MUGG","MUGS","MULE","MULL",
      "MUMM","MUMP","MUMS","MUMU","MUNG","MUNI","MUNS","MUON","MURA","MURE","MURK",
      "MURR","MUSE","MUSH","MUSK","MUSS","MUST","MUTE","MUTS","MUTT","MYCS","MYNA",
      "MYTH","NAAN","NABE","NABS","NADA","NAFF","NAGS","NAIF","NAIL","NAIR","NAME",
      "NANA","NANS","NAOI","NAOS","NAPA","NAPE","NAPS","NARC","NARD","NARK","NARY",
      "NAVE","NAVY","NAYS","NEAP","NEAR","NEAT","NEBS","NECK","NEED","NEEM","NEEP",
      "NEGS","NEIF","NEMA","NENE","NEON","NERD","NESS","NEST","NETS","NETT","NEUK",
      "NEUM","NEVE","NEVI","NEWS","NEWT","NEXT","NIBS","NICE","NICK","NIDE","NIDI",
      "NIGH","NILL","NILS","NIMS","NINE","NIPA","NIPS","NISI","NITE","NITS","NIXE",
      "NIXY","NOAH","NOBS","NOCK","NODE","NODI","NODS","NOEL","NOES","NOGG","NOGS",
      "NOIL","NOIR","NOLE","NOLL","NOLO","NOMA","NOME","NOMS","NONA","NONE","NOOK",
      "NOON","NOPE","NORI","NORM","NOSE","NOSH","NOSY","NOTA","NOTE","NOUN","NOUP",
      "NOUS","NOVA","NOWS","NOWT","NUBS","NUDE","NUKE","NULL","NUMB","NUNS","NURD",
      "NURL","NURS","NUTS","NYAS","NYED","NYES","OAFS","OAKS","OAKY","OARS","OAST",
      "OATH","OATS","OBAS","OBES","OBEY","OBIA","OBIS","OBIT","OBOE","OBOL","OCAS",
      "ODAS","ODDS","ODEA","ODES","ODIC","ODOR","ODYL","OFAY","OFFS","OGAM","OGEE",
      "OGLE","OGRE","OHED","OHIA","OHMS","OILS","OILY","OINK","OKAS","OKAY","OKEH",
      "OKES","OKRA","OLDS","OLDY","OLEA","OLEO","OLES","OLIO","OLLA","OMEN","OMER",
      "OMIT","ONCE","ONES","ONLY","ONOS","ONTO","ONUS","ONYX","OOHS","OOMS","OONS",
      "OONT","OOPS","OOSE","OOSY","OOTS","OOZE","OOZY","OPAH","OPAL","OPED","OPEN",
      "OPES","OPTS","OPUS","ORAD","ORAL","ORBS","ORBY","ORCA","ORCS","ORDO","ORES",
      "ORGY","ORLE","ORRA","ORTS","ORYX","ORZO","OSAR","OSES","OSSA","OTIC","OTTO",
      "OUCH","OUDS","OUPH","OURS","OUST","OUTS","OUZO","OVAL","OVEN","OVER","OVUM",
      "OWED","OWES","OWLS","OWLY","OWNS","OWSE","OXEN","OXES","OXID","OXIM","OYER",
      "OYES","OYEZ","PACE","PACK","PACS","PACT","PACY","PADI","PADS","PAGE","PAID",
      "PAIK","PAIL","PAIN","PAIR","PALE","PALL","PALM","PALP","PALS","PALY","PAMS",
      "PANE","PANG","PANS","PANT","PAPA","PAPS","PARA","PARD","PARE","PARK","PARR",
      "PARS","PART","PASE","PASH","PASS","PAST","PATE","PATH","PATS","PATY","PAVE",
      "PAWL","PAWN","PAWS","PAYS","PEAG","PEAK","PEAL","PEAN","PEAR","PEAS","PEAT",
      "PECH","PECK","PECS","PEDS","PEED","PEEK","PEEL","PEEN","PEEP","PEER","PEES",
      "PEGS","PEHS","PEIN","PEKE","PELA","PELE","PELF","PELL","PELT","PEND","PENE",
      "PENI","PENK","PENS","PENT","PEON","PEPO","PEPS","PERE","PERI","PERK","PERM",
      "PERP","PERT","PERV","PESO","PEST","PETS","PEWS","PFFT","PFUI","PHAT","PHEW",
      "PHIS","PHIZ","PHOH","PHON","PHOT","PHUT","PIAL","PIAN","PIAS","PICA","PICE",
      "PICK","PICS","PIED","PIER","PIES","PIGS","PIKA","PIKE","PIKI","PILE","PILI",
      "PILL","PILY","PIMA","PIMP","PINA","PINE","PING","PINK","PINS","PINT","PINY",
      "PION","PIPE","PIPI","PIPS","PIPY","PIRN","PISH","PISO","PISS","PITA","PITH",
      "PITS","PITY","PIXY","PLAN","PLAT","PLAY","PLEA","PLEB","PLED","PLEW","PLEX",
      "PLIE","PLOD","PLOP","PLOT","PLOW","PLOY","PLUG","PLUM","PLUS","POCK","POCO",
      "PODS","POEM","POET","POGY","POIS","POKE","POKY","POLE","POLL","POLO","POLS",
      "POLY","POME","POMO","POMP","POMS","POND","PONE","PONG","PONS","PONY","POOD",
      "POOF","POOH","POOK","POOL","POON","POOP","POOR","POOS","POOT","POPE","POPS",
      "PORE","PORK","PORN","PORT","POSE","POSH","POST","POSY","POTS","POUF","POUR",
      "POUT","POWS","POXY","PRAM","PRAO","PRAT","PRAU","PRAY","PREE","PREM","PREP",
      "PREX","PREY","PRIG","PRIM","PROA","PROB","PROD","PROF","PROG","PROM","PROP",
      "PROS","PROW","PSIS","PSST","PTUI","PUBS","PUCE","PUCK","PUDS","PUFF","PUGH",
      "PUGS","PUJA","PUKE","PULA","PULE","PULI","PULK","PULL","PULP","PULS","PULU",
      "PULY","PUMA","PUMP","PUNA","PUNG","PUNK","PUNS","PUNT","PUNY","PUPA","PUPS",
      "PUPU","PURE","PURI","PURL","PURR","PURS","PUSH","PUSS","PUTS","PUTT","PUTZ",
      "PYAS","PYIC","PYIN","PYRE","PYRO","QADI","QAID","QATS","QOPH","QUAD","QUAG",
      "QUAI","QUAY","QUEY","QUID","QUIN","QUIP","QUIT","QUIZ","QUOD","RACE","RACK",
      "RACY","RADS","RAFF","RAGA","RAGE","RAGG","RAGS","RAIA","RAID","RAIL","RAIN",
      "RAIS","RAJA","RAKE","RAKI","RAKU","RALE","RAMI","RAMP","RAMS","RAND","RANG",
      "RANI","RANK","RANT","RAPE","RAPS","RAPT","RARE","RASE","RASH","RASP","RATE",
      "RATH","RATO","RATS","RAVE","RAWS","RAYA","RAYS","RAZE","RAZZ","READ","REAL",
      "REAM","REAP","REAR","REBS","RECK","RECS","REDD","REDE","REDO","REDS","REED",
      "REEF","REEK","REEL","REES","REFS","REFT","REGS","REIF","REIN","REIS","REMS",
      "REND","RENT","REPO","REPP","REPS","RESH","REST","RETE","RETS","REVS","RHEA",
      "RHOS","RHUS","RIAL","RIAS","RIBS","RICE","RICH","RICK","RIDE","RIDS","RIFE",
      "RIFF","RIFS","RIFT","RIGS","RILE","RILL","RIME","RIMS","RIMY","RIND","RING",
      "RINK","RINS","RIOT","RIPE","RIPS","RISE","RISK","RITE","RITZ","ROAD","ROAM",
      "ROAN","ROAR","ROBE","ROBS","ROCK","RODE","RODS","ROES","ROIL","ROLE","ROLF",
      "ROLL","ROMP","ROMS","ROOD","ROOF","ROOK","ROOM","ROOT","ROPE","ROPY","ROSE",
      "ROSY","ROTA","ROTE","ROTI","ROTL","ROTO","ROTS","ROUE","ROUT","ROUX","ROVE",
      "ROWS","RUBE","RUBS","RUBY","RUCK","RUDD","RUDE","RUED","RUER","RUES","RUFF",
      "RUGA","RUGS","RUIN","RULE","RULY","RUMP","RUMS","RUNE","RUNG","RUNS","RUNT",
      "RUSE","RUSH","RUSK","RUST","RUTH","RUTS","RYAS","RYES","RYKE","RYND","RYOT",
      "SABE","SABS","SACK","SACS","SADE","SADI","SAFE","SAGA","SAGE","SAGO","SAGS",
      "SAGY","SAID","SAIL","SAIN","SAKE","SAKI","SALE","SALL","SALP","SALS","SALT",
      "SAME","SAMP","SAND","SANE","SANG","SANK","SANS","SAPS","SARD","SARI","SARK",
      "SASH","SASS","SATE","SATI","SAUL","SAVE","SAWN","SAWS","SAYS","SCAB","SCAD",
      "SCAG","SCAM","SCAN","SCAR","SCAT","SCOP","SCOT","SCOW","SCRY","SCUD","SCUM",
      "SCUP","SCUT","SEAL","SEAM","SEAR","SEAS","SEAT","SECS","SECT","SEED","SEEK",
      "SEEL","SEEM","SEEN","SEEP","SEER","SEES","SEGO","SEGS","SEIF","SEIS","SELF",
      "SELL","SELS","SEME","SEMI","SEND","SENE","SENT","SEPT","SERA","SERE","SERF",
      "SERS","SETA","SETS","SETT","SEWN","SEWS","SEXT","SEXY","SHAD","SHAG","SHAH",
      "SHAM","SHAT","SHAW","SHAY","SHEA","SHED","SHES","SHEW","SHIM","SHIN","SHIP",
      "SHIV","SHMO","SHOD","SHOE","SHOG","SHOO","SHOP","SHOT","SHOW","SHRI","SHUL",
      "SHUN","SHUT","SHWA","SIAL","SIBB","SIBS","SICE","SICK","SICS","SIDE","SIDH",
      "SIFT","SIGH","SIGN","SIKA","SIKE","SILD","SILK","SILL","SILO","SILT","SIMA",
      "SIMP","SIMS","SINE","SING","SINH","SINK","SINS","SIPE","SIPS","SIRE","SIRS",
      "SITE","SITH","SITS","SIZE","SIZY","SKAG","SKAS","SKAT","SKEG","SKEE","SKEP",
      "SKEW","SKID","SKIM","SKIN","SKIP","SKIS","SKIT","SKUA","SLAB","SLAG","SLAM",
      "SLAP","SLAT","SLAW","SLAY","SLED","SLEW","SLID","SLIM","SLIP","SLIT","SLOB",
      "SLOE","SLOG","SLOP","SLOT","SLOW","SLUB","SLUE","SLUG","SLUM","SLUR","SLUT",
      "SMEW","SMIT","SMOG","SMUG","SMUT","SNAG","SNAP","SNAW","SNED","SNIB","SNIP",
      "SNIT","SNOB","SNOG","SNOT","SNOW","SNUB","SNUG","SNYE","SOAK","SOAP","SOAR",
      "SOBS","SOCA","SOCK","SODA","SODS","SOFA","SOFT","SOIL","SOJA","SOKE","SOLA",
      "SOLD","SOLE","SOLI","SOLO","SOLS","SOMA","SOME","SOMS","SONE","SONG","SONS",
      "SOOK","SOON","SOOT","SOPH","SOPS","SORA","SORB","SORD","SORE","SORI","SORN",
      "SORT","SOTH","SOTS","SOUK","SOUL","SOUP","SOUR","SOUS","SOUT","SOWN","SOWS",
      "SOYA","SOYS","SPAE","SPAM","SPAN","SPAR","SPAS","SPAT","SPAY","SPAZ","SPEC",
      "SPED","SPEW","SPIC","SPIN","SPIT","SPIV","SPOT","SPRY","SPUD","SPUE","SPUN",
      "SPUR","SRIS","STAB","STAG","STAR","STAT","STAW","STAY","STEM","STEP","STEW",
      "STEY","STIR","STOA","STOB","STOP","STOT","STOW","STUB","STUD","STUM","STUN",
      "STYE","SUBA","SUBS","SUCH","SUCK","SUDS","SUED","SUER","SUES","SUET","SUGH",
      "SUIT","SUKS","SULK","SULU","SUMO","SUMP","SUMS","SUNG","SUNK","SUNN","SUNS",
      "SUPE","SUPS","SUQS","SURA","SURD","SURE","SURF","SUSS","SWAB","SWAG","SWAM",
      "SWAN","SWAP","SWAT","SWAY","SWIG","SWIM","SWOB","SWOP","SWOT","SWUM","SYBO",
      "SYCE","SYKE","SYLI","SYNC","SYNE","SYPH","TABS","TABU","TACE","TACH","TACK",
      "TACO","TACT","TADS","TAEL","TAGS","TAHA","TAIL","TAIN","TAKA","TAKE","TALA",
      "TALC","TALE","TALI","TALK","TALL","TAME","TAMP","TAMS","TANG","TANK","TANS",
      "TAOS","TAPA","TAPE","TAPS","TARE","TARN","TARO","TARP","TARS","TART","TASK",
      "TASS","TATE","TATS","TAUS","TAUT","TAVS","TAWS","TAXA","TAXI","TEAK","TEAL",
      "TEAM","TEAR","TEAS","TEAT","TECH","TEDS","TEDY","TEED","TEEL","TEEM","TEEN",
      "TEES","TEFF","TEGG","TEGS","TEGU","TEIL","TELA","TELD","TELE","TELL","TELS",
      "TEMP","TEND","TENS","TENT","TEPA","TERM","TERN","TEST","TETH","TETS","TEWS",
      "TEXT","THAE","THAN","THAT","THAW","THEE","THEM","THEN","THEW","THEY","THIN",
      "THIO","THIR","THIS","THOU","THRO","THRU","THUD","THUG","THUS","TICK","TICS",
      "TIDE","TIDY","TIED","TIER","TIES","TIFF","TIKE","TIKI","TILE","TILL","TILS",
      "TILT","TIME","TINE","TING","TINS","TINT","TINY","TIPI","TIPS","TIRE","TIRL",
      "TIRO","TITI","TITS","TIVY","TOAD","TOBY","TODS","TODY","TOEA","TOED","TOES",
      "TOFF","TOFT","TOFU","TOGA","TOGS","TOIL","TOIT","TOKE","TOLA","TOLD","TOLE",
      "TOLL","TOLT","TOLU","TOMB","TOME","TOMS","TONE","TONG","TONS","TONY","TOOK",
      "TOOL","TOOM","TOON","TOOT","TOPE","TOPH","TOPI","TOPO","TOPS","TORA","TORC",
      "TORE","TORI","TORN","TORO","TORR","TORS","TORT","TORY","TOSH","TOSS","TOST",
      "TOTE","TOTS","TOUR","TOUT","TOWN","TOWS","TOWY","TOYO","TOYS","TRAD","TRAM",
      "TRAP","TRAY","TREE","TREF","TREK","TRES","TRET","TREW","TRIG","TRIM","TRIO",
      "TRIP","TROD","TROG","TROP","TROT","TROW","TROY","TRUE","TRUG","TSAR","TSKS",
      "TUBA","TUBE","TUBS","TUCK","TUFA","TUFF","TUFT","TUGS","TUIS","TULE","TUMP",
      "TUNA","TUNE","TUNG","TUNS","TUPS","TURD","TURF","TURK","TURN","TUSH","TUSK",
      "TUTS","TUTU","TWAE","TWAS","TWAT","TWEE","TWIG","TWIN","TWIT","TWOS","TYEE",
      "TYER","TYES","TYIN","TYKE","TYNE","TYPE","TYPO","TYPP","TYPY","TYRE","TYRO",
      "TZAR","UDON","UDOS","UGHS","UKES","ULAN","ULNA","ULUS","ULVA","UMBO","UMPS",
      "UNAI","UNAU","UNBE","UNCI","UNCO","UNDE","UNDO","UNDY","UNIT","UNTO","UPAS",
      "UPBY","UPDO","UPON","URBS","URDS","UREA","URGE","URIC","URNS","URPS","URSA",
      "URUS","USED","USER","USES","UTAS","UTES","UTIS","UVEA","VACS","VAGI","VAIL",
      "VAIN","VAIR","VALE","VAMP","VANE","VANG","VANS","VARA","VARS","VARY","VASA",
      "VASE","VAST","VATS","VATU","VAUS","VAVS","VAWS","VEAL","VEEP","VEER","VEES",
      "VEGA","VEIL","VEIN","VELA","VELD","VENA","VEND","VENT","VERA","VERB","VERT",
      "VERY","VEST","VETO","VETS","VEXT","VIAE","VIAL","VIAS","VIBE","VICE","VIDE",
      "VIDS","VIED","VIER","VIES","VIEW","VIGA","VIGS","VILE","VILL","VIMS","VINA",
      "VINE","VINO","VINS","VINY","VIOL","VIRE","VIRL","VISA","VISE","VITA","VIVA",
      "VIVE","VIVO","VIZY","VOES","VOID","VOLE","VOLT","VOTE","VOWS","VROW","VUGG",
      "VUGH","VUGS","VULN","WAAC","WABS","WACK","WADE","WADI","WADS","WADY","WAES",
      "WAFF","WAFT","WAGE","WAGS","WAIF","WAIL","WAIN","WAIR","WAIT","WAKE","WALE",
      "WALK","WALL","WALY","WAME","WAND","WANE","WANK","WANS","WANT","WANY","WAPS",
      "WARD","WARE","WARK","WARM","WARN","WARP","WARS","WART","WARY","WASH","WASP",
      "WAST","WATS","WATT","WAUK","WAUL","WAUR","WAVE","WAVY","WAWL","WAWS","WAXY",
      "WAYS","WEAK","WEAL","WEAN","WEAR","WEBS","WEDS","WEED","WEEK","WEEL","WEEN",
      "WEEP","WEER","WEES","WEET","WEFT","WEIR","WEKA","WELD","WELL","WELT","WEND",
      "WENS","WENT","WEPT","WERE","WERT","WEST","WETS","WHAM","WHAP","WHAT","WHEE",
      "WHEN","WHET","WHEW","WHEY","WHID","WHIG","WHIM","WHIN","WHIP","WHIR","WHIT",
      "WHIZ","WHOA","WHOM","WHOP","WHOT","WHOW","WHUP","WHYS","WICH","WICK","WIDE",
      "WIFE","WIGS","WILD","WILE","WILL","WILT","WILY","WIMP","WIND","WINE","WING",
      "WINK","WINO","WINS","WINY","WIPE","WIRE","WIRY","WISE","WISH","WISP","WISS",
      "WIST","WITE","WITH","WITS","WIVE","WOAD","WOCK","WOES","WOGS","WOKE","WOKS",
      "WOLD","WOLF","WOMB","WONK","WONS","WONT","WOOD","WOOF","WOOL","WOOS","WOPS",
      "WORD","WORE","WORK","WORM","WORN","WORT","WOST","WOTS","WOVE","WOWS","WRAN",
      "WRAP","WREN","WRIT","WUSS","WYCH","WYES","WYLE","WYND","WYNN","WYNS","WYTE",
      "XYST","YACK","YAGI","YAGS","YAHS","YAKS","YALD","YAMS","YANG","YANK","YAPS",
      "YARD","YARE","YARN","YAUD","YAUP","YAWL","YAWN","YAWP","YAWS","YAWY","YAYS",
      "YEAH","YEAN","YEAR","YEAS","YECH","YELD","YELK","YELL","YELP","YENS","YEPS",
      "YERK","YETI","YETT","YEUK","YEWS","YIDS","YILL","YINS","YIPE","YIPS","YIRD",
      "YIRK","YIRR","YITE","YLEM","YOBS","YOCK","YODE","YODH","YODS","YOGA","YOGH",
      "YOGI","YOKE","YOKS","YOLK","YOND","YONI","YONT","YOOF","YOOP","YORE","YORK",
      "YOUK","YOUR","YOUS","YOWE","YOWL","YOWS","YUAN","YUCA","YUCH","YUCK","YUGA",
      "YUKO","YUKS","YULE","YUPS","YURT","YUTZ","YUZU","YWIS","ZACK","ZAGS","ZANY",
      "ZAPS","ZARF","ZEAL","ZEBU","ZEDS","ZEES","ZEIN","ZEKS","ZELS","ZEPS","ZERK",
      "ZERO","ZEST","ZETA","ZIGS","ZILL","ZINC","ZINE","ZING","ZINS","ZIPS","ZITI",
      "ZITS","ZIZZ","ZOBO","ZOBU","ZOEA","ZOIC","ZOLS","ZONA","ZONE","ZONK","ZOOM",
      "ZOON","ZOOS","ZORI","ZOUK","ZYME",
      // Common 5-8+ letter words
      "ABOUT","ABOVE","ACTOR","ACUTE","ADAPT","ADMIT","ADOPT","ADULT","AFTER","AGAIN",
      "AGENT","AGREE","AHEAD","ALARM","ALBUM","ALERT","ALIEN","ALIGN","ALIKE","ALIVE",
      "ALLOW","ALONE","ALONG","ALTER","AMONG","ANGEL","ANGER","ANGLE","ANGRY","APART",
      "APPLE","APPLY","ARENA","ARGUE","ARISE","ARRAY","ASIDE","ASSET","AUDIO","AUDIT",
      "AVOID","AWARD","AWARE","BADLY","BAKER","BASES","BASIC","BASIS","BEACH","BEGAN",
      "BEGIN","BEGUN","BEING","BELOW","BENCH","BILLY","BIRTH","BLACK","BLADE","BLAME",
      "BLIND","BLOCK","BLOOD","BOARD","BOOST","BOOTH","BOUND","BRAIN","BRAND","BREAD",
      "BREAK","BREED","BRIEF","BRING","BROAD","BROKE","BROWN","BUILD","BUILT","BUYER",
      "CABLE","CALIF","CARRY","CATCH","CAUSE","CHAIN","CHAIR","CHART","CHASE","CHEAP",
      "CHECK","CHEST","CHIEF","CHILD","CHINA","CHOSE","CIVIL","CLAIM","CLASS","CLEAN",
      "CLEAR","CLICK","CLOCK","CLOSE","COACH","COAST","COULD","COUNT","COURT","COVER",
      "CRAFT","CRASH","CREAM","CRIME","CROSS","CROWD","CROWN","CURVE","CYCLE","DAILY",
      "DANCE","DATED","DEALT","DEATH","DEBUT","DELAY","DEPTH","DOING","DOUBT","DOZEN",
      "DRAFT","DRAMA","DRAWN","DREAM","DRESS","DRINK","DRIVE","DROVE","DYING","EAGER",
      "EARLY","EARTH","EIGHT","ELITE","EMPTY","ENEMY","ENJOY","ENTER","ENTRY","EQUAL",
      "ERROR","EVENT","EVERY","EXACT","EXIST","EXTRA","FAITH","FALSE","FAULT","FIBER",
      "FIELD","FIFTH","FIFTY","FIGHT","FINAL","FIRST","FIXED","FLASH","FLEET","FLOOR",
      "FLUID","FOCUS","FORCE","FORTH","FORTY","FORUM","FOUND","FRAME","FRANK","FRAUD",
      "FRESH","FRONT","FRUIT","FULLY","FUNNY","GIANT","GIVEN","GLASS","GLOBE","GOING",
      "GRACE","GRADE","GRAND","GRANT","GRASS","GREAT","GREEN","GROSS","GROUP","GROWN",
      "GUARD","GUESS","GUEST","GUIDE","HAPPY","HARRY","HEART","HEAVY","HENCE","HENRY",
      "HORSE","HOTEL","HOUSE","HUMAN","IDEAL","IMAGE","INDEX","INNER","INPUT","ISSUE",
      "JAPAN","JIMMY","JOINT","JONES","JUDGE","KNOWN","LABEL","LARGE","LASER","LATER",
      "LAUGH","LAYER","LEARN","LEASE","LEAST","LEAVE","LEGAL","LEVEL","LEWIS","LIGHT",
      "LIMIT","LINKS","LIVES","LOCAL","LOGIC","LOOSE","LOWER","LUCKY","LUNCH","LYING",
      "MAGIC","MAJOR","MAKER","MARCH","MARIA","MATCH","MAYBE","MAYOR","MEANT","MEDIA",
      "METAL","MIGHT","MINOR","MINUS","MIXED","MODEL","MONEY","MONTH","MORAL","MOTOR",
      "MOUNT","MOUSE","MOUTH","MOVIE","MUSIC","NEEDS","NEVER","NEWLY","NIGHT","NOISE",
      "NORTH","NOTED","NOVEL","NURSE","OCCUR","OCEAN","OFFER","OFTEN","ORDER","OTHER",
      "OUGHT","PAINT","PANEL","PAPER","PARTY","PEACE","PETER","PHASE","PHONE","PHOTO",
      "PIECE","PILOT","PITCH","PLACE","PLAIN","PLANE","PLANT","PLATE","POINT","POUND",
      "POWER","PRESS","PRICE","PRIDE","PRIME","PRINT","PRIOR","PRIZE","PROOF","PROUD",
      "PROVE","QUEEN","QUICK","QUIET","QUITE","RADIO","RAISE","RANGE","RAPID","RATIO",
      "REACH","REACT","READY","REFER","RIGHT","RIVAL","RIVER","ROBIN","ROGER","ROMAN",
      "ROUGH","ROUND","ROUTE","ROYAL","RURAL","SCALE","SCENE","SCOPE","SCORE","SENSE",
      "SERVE","SEVEN","SHALL","SHAPE","SHARE","SHARP","SHEET","SHELF","SHELL","SHIFT",
      "SHIRT","SHOCK","SHOOT","SHORT","SHOWN","SIGHT","SINCE","SIXTH","SIXTY","SIZED",
      "SKILL","SLEEP","SLIDE","SMALL","SMART","SMILE","SMITH","SMOKE","SOLID","SOLVE",
      "SORRY","SOUND","SOUTH","SPACE","SPARE","SPEAK","SPEED","SPEND","SPENT","SPLIT",
      "SPOKE","SPORT","STAFF","STAGE","STAKE","STAND","START","STATE","STEAM","STEEL",
      "STICK","STILL","STOCK","STONE","STOOD","STORE","STORM","STORY","STRIP","STUCK",
      "STUDY","STUFF","STYLE","SUGAR","SUITE","SUPER","SWEET","TABLE","TAKEN","TASTE",
      "TAXES","TEACH","TEETH","TERRY","TEXAS","THANK","THEFT","THEIR","THEME","THERE",
      "THESE","THICK","THING","THINK","THIRD","THOSE","THREE","THREW","THROW","TIGHT",
      "TIMES","TIRED","TITLE","TODAY","TOPIC","TOTAL","TOUCH","TOUGH","TOWER","TRACK",
      "TRADE","TRAIN","TREAT","TREND","TRIAL","TRIED","TRIES","TRUCK","TRULY","TRUST",
      "TRUTH","TWICE","UNDER","UNDUE","UNION","UNITY","UNTIL","UPPER","UPSET","URBAN",
      "USAGE","USUAL","VALID","VALUE","VIDEO","VIRUS","VISIT","VITAL","VOICE","WASTE",
      "WATCH","WATER","WHEEL","WHERE","WHICH","WHILE","WHITE","WHOLE","WHOSE","WOMAN",
      "WOMEN","WORLD","WORRY","WORSE","WORST","WORTH","WOULD","WOUND","WRITE","WRONG",
      "WROTE","YIELD","YOUNG","YOUTH","BRAVE","QUEST","CRISP","SPARK","FLAME","GLORY",
      "HONOR","SWIFT","BLAZE","CLOUD","FROST","DRIFT","SHINE","GLEAM","PRISM","PULSE",
      "ORBIT","SOLAR","LUNAR","COMET","ASTRO","NOVA","NEXUS","VERTEX","MATRIX","CIPHER",
      "VECTOR","SIGNAL","BINARY","STREAM","PACKET","SERVER","CLIENT","PLAYER","GAMER",
      "VICTORY","DEFEAT","PUZZLE","LETTER","POINTS","BONUS","SQUARE","ACROSS","CORNER",
      "CENTER","BORDER","TARGET","STRIKE","SHIELD","WEAPON","CASTLE","KNIGHT","BISHOP",
      "PAWNS","MASTER","CHAMPION","LEAGUE","TROPHY","MEDAL","RANKED","FRIEND","SOCIAL",
      "INVITE","PUBLIC","NOTIFY","REPORT","SYSTEM","CREATE","DELETE","UPDATE","SELECT",
      "SEARCH","FILTER","SORTED","ACTIVE","PAUSED","CLOSED","FINISH","WINNER","LOSERS",
      "DRAWING","TIMERS","CLOCKS","SECOND","MINUTE","REPLAY","REVIEW","RECORD","HISTORY",
      "PROFILE","AVATAR","RATING","STREAK","SEASON","WEEKLY","MONTHLY","RANDOM","CUSTOM",
      "PRESET","SIMPLE","STRONG","CLEVER","BRIGHT","SILENT","GOLDEN","SILVER","BRONZE",
      "IVORY","NAVY","CRIMSON","EMERALD","COBALT","AMBER","VIOLET","INDIGO","SCARLET",
      "MAROON","ORANGE","YELLOW","PURPLE","PLANTS","FOREST","JUNGLE","DESERT","ISLAND",
      "VALLEY","CANYON","SUMMIT","GLACIER","HARBOR","BRIDGE","TUNNEL","STREET","AVENUE",
      "MARKET","SCHOOL","COLLEGE","OFFICE","STUDIO","TEMPLE","PALACE","GARDEN","MUSEUM",
      "THEATER","CINEMA","LIBRARY","SCIENCE","ENGLISH","GRAMMAR","SPELLING","PHRASE",
      "SYNTAX","LEXICON","DICTIONARY","STRATEGY","TACTICS","BALANCE","CONTROL","FREEDOM",
      "JUSTICE","WISDOM","COURAGE","PATIENCE","KINDNESS","HARMONY","ENERGY","SPIRIT",
      "DREAMS","FUTURE","MEMORY","WONDER","BEAUTY","NATURE","PLANET","GALAXY","COSMOS",
      "NEBULA","QUASAR","PHOTON","PROTON","NEUTRON","CARBON","OXYGEN","HYDROGEN","COPPER",
      "IRON","NICKEL","TITANIUM","CRYSTAL","DIAMOND","GRANITE","MARBLE"
    )

  private fun isLettersOnly(word: String): Boolean {
    if (word.isEmpty()) return false
    for (ch in word) {
      if (ch !in 'A'..'Z' && ch !in 'a'..'z') return false
    }
    return true
  }

  private fun checkInflection(upper: String): Boolean {
    if (BASE_WORDS.contains(upper)) return true
    val len = upper.length
    if (len < 3) return false

    // Plural / 3rd person singular: -S, -ES, -IES
    if (upper.endsWith("S")) {
      val stemS = upper.dropLast(1)
      if (BASE_WORDS.contains(stemS)) return true
      if (upper.endsWith("ES")) {
        val stemES = upper.dropLast(2)
        if (BASE_WORDS.contains(stemES)) return true
      }
      if (upper.endsWith("IES") && len > 4) {
        val stemY = upper.dropLast(3) + "Y"
        if (BASE_WORDS.contains(stemY)) return true
      }
    }

    // Past tense / past participle: -ED, -D, -IED, doubled consonant + ED
    if (upper.endsWith("ED") && len > 3) {
      val stemED = upper.dropLast(2)
      if (BASE_WORDS.contains(stemED)) return true
      val stemD = upper.dropLast(1)
      if (BASE_WORDS.contains(stemD)) return true
      if (upper.endsWith("IED") && len > 4) {
        val stemY = upper.dropLast(3) + "Y"
        if (BASE_WORDS.contains(stemY)) return true
      }
      if (stemED.length >= 3 && stemED[stemED.length - 1] == stemED[stemED.length - 2]) {
        val undoubled = stemED.dropLast(1)
        if (BASE_WORDS.contains(undoubled)) return true
      }
    }

    // Present participle: -ING, silent E + ING, doubled consonant + ING
    if (upper.endsWith("ING") && len > 4) {
      val stemING = upper.dropLast(3)
      if (BASE_WORDS.contains(stemING)) return true
      if (BASE_WORDS.contains(stemING + "E")) return true
      if (stemING.length >= 3 && stemING[stemING.length - 1] == stemING[stemING.length - 2]) {
        val undoubled = stemING.dropLast(1)
        if (BASE_WORDS.contains(undoubled)) return true
      }
    }

    // Agent / comparative / superlative / adverb: -ER, -EST, -LY, -NESS, -MENT
    if (upper.endsWith("ER") && len > 3) {
      val s1 = upper.dropLast(2)
      val s2 = upper.dropLast(1)
      if (BASE_WORDS.contains(s1) || BASE_WORDS.contains(s2)) return true
      if (upper.endsWith("IER") && len > 4 && BASE_WORDS.contains(upper.dropLast(3) + "Y")) {
        return true
      }
    }

    if (upper.endsWith("EST") && len > 4) {
      val s1 = upper.dropLast(3)
      val s2 = upper.dropLast(2)
      if (BASE_WORDS.contains(s1) || BASE_WORDS.contains(s2)) return true
    }

    if (upper.endsWith("LY") && len > 4) {
      val s1 = upper.dropLast(2)
      if (BASE_WORDS.contains(s1)) return true
      if (upper.endsWith("ILY") && BASE_WORDS.contains(upper.dropLast(3) + "Y")) return true
    }

    if (upper.endsWith("NESS") && len > 6) {
      if (BASE_WORDS.contains(upper.dropLast(4))) return true
    }

    if (upper.endsWith("MENT") && len > 6) {
      if (BASE_WORDS.contains(upper.dropLast(4))) return true
    }

    return false
  }

  fun peekCachedValidation(word: String): Boolean? {
    val trimmed = word.trim()
    if (!isLettersOnly(trimmed)) return false
    val upper = trimmed.uppercase()
    if (upper.length < 2) return false
    if (checkInflection(upper)) return true
    return onlineCache[upper]
  }

  fun validateEnglishWord(word: String): Boolean {
    val trimmed = word.trim()
    if (!isLettersOnly(trimmed)) return false
    val upper = trimmed.uppercase()
    if (upper.length < 2) return false
    if (onlineCache[upper] == true) return true
    return checkInflection(upper)
  }

  suspend fun validateEnglishWordAsync(word: String, allowOnlineFallback: Boolean = true): Boolean {
    val trimmed = word.trim()
    if (!isLettersOnly(trimmed)) return false
    val upper = trimmed.uppercase()
    if (upper.length < 2) return false
    if (checkInflection(upper)) return true
    onlineCache[upper]?.let { return it }
    if (!allowOnlineFallback) return false

    return withContext(Dispatchers.IO) {
      try {
        val encoded = URLEncoder.encode(upper.lowercase(), "UTF-8")
        val url = URL("https://api.dictionaryapi.dev/api/v2/entries/en/$encoded")
        val conn = (url.openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 2000
          readTimeout = 2000
        }
        val valid = conn.responseCode in 200..299
        conn.disconnect()
        onlineCache[upper] = valid
        valid
      } catch (_: Exception) {
        false
      }
    }
  }

  fun getAllBaseWords(): List<String> = BASE_WORDS.toList()

  fun getLexiconSample(limit: Int = 500): List<String> = BASE_WORDS.take(limit)
}
