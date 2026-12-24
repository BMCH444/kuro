package eu.kanade.domain.kuro

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

data class KuroCanonicalGenre(
    val id: String,
    val labelRes: StringResource,
    val aliases: List<String>,
) {
    val normalizedAliases: List<String> by lazy { aliases.map(KuroCrossSourceGenreMatcher::normalizeToken) }

    internal val aliasKeys: Set<String> by lazy {
        aliases.mapTo(mutableSetOf(id.genreKey()), String::genreKey)
    }
}

/** The genres offered by name, each with the ways sources of different languages spell it. */
val KURO_GENRES: List<KuroCanonicalGenre> = listOf(
    genre(
        "action",
        MR.strings.kuro_genre_tag_action,
        "action", "actions", "اكشن", "قوة", "قتال", "baston", "accion", "acao", "azione", "aksi", "laga",
        "aksiyon", "боевик", "экшен", "экшн", "hanh dong",
    ),
    genre(
        "fantasy",
        MR.strings.kuro_genre_tag_fantasy,
        "fantasy", "فانتازيا", "فنتازيا", "فانتازي", "خيال", "fantaisie", "fantasia", "fantastique", "fantasi",
        "fantastik", "фэнтези", "фентези",
    ),
    genre(
        "adventure",
        MR.strings.kuro_genre_tag_adventure,
        "adventure", "مغامرة", "مغامرات", "aventure", "aventura", "avventura", "petualangan", "macera",
        "приключения", "abenteuer", "phieu luu",
    ),
    genre(
        "romance",
        MR.strings.kuro_genre_tag_romance,
        "romance", "رومانسي", "رومانسية", "رومنسي", "رومنسية", "رومانس", "رومانسيات", "حب", "romantic",
        "romantique", "romantico", "romantis", "romantik", "romantizm", "love story", "романтика", "liebe",
    ),
    genre(
        "comedy",
        MR.strings.kuro_genre_tag_comedy,
        "comedy", "كوميديا", "كوميدي", "كوميدية", "comedie", "comedia", "commedia", "komedi", "komodie",
        "humour", "humor", "gag", "مضحك", "комедия", "hai huoc",
    ),
    genre(
        "drama",
        MR.strings.kuro_genre_tag_drama,
        "drama", "دراما", "درامي", "درامية", "drame", "dram", "драма",
    ),
    genre(
        "isekai",
        MR.strings.kuro_genre_tag_isekai,
        "isekai", "إيسيكاي", "ايسكاي", "ايسيكاى", "عالم اخر", "عالم موازي", "عوالم اخرى", "another world",
        "other world", "transported to another world", "исекай",
    ),
    genre(
        "martial_arts",
        MR.strings.kuro_genre_tag_martial_arts,
        "martial arts", "martial art", "فنون قتالية", "فنون القتال", "قتالية", "موريم", "murim",
        "arts martiaux", "artes marciales", "artes marciais", "arti marziali", "seni bela diri", "beladiri",
        "dovus sanatlari", "боевые искусства", "kampfsport",
    ),
    genre(
        "sci_fi",
        MR.strings.kuro_genre_tag_sci_fi,
        "sci fi", "science fiction", "خيال علمي", "ciencia ficcion", "ficcao cientifica", "fantascienza",
        "fiksi ilmiah", "bilim kurgu", "фантастика", "научная фантастика", "sf",
    ),
    genre(
        "mystery",
        MR.strings.kuro_genre_tag_mystery,
        "mystery", "غموض", "غامض", "الغاز", "لغز", "mystere", "misterio", "mistero", "misteri", "gizem",
        "тайна", "mysterie",
    ),
    genre(
        "horror",
        MR.strings.kuro_genre_tag_horror,
        "horror", "رعب", "مرعب", "horreur", "epouvante", "terror", "horor", "korku", "ужасы", "kinh di",
    ),
    genre(
        "supernatural",
        MR.strings.kuro_genre_tag_supernatural,
        "supernatural", "super natural", "خارق للطبيعة", "خوارق", "خارق", "ما وراء الطبيعة", "قوى خارقة",
        "surnaturel", "sobrenatural", "sovrannaturale", "supranatural", "dogaustu", "сверхъестественное",
        "ubernaturlich",
    ),
    genre(
        "psychological",
        MR.strings.kuro_genre_tag_psychological,
        "psychological", "psychology", "نفسي", "نفسية", "علم نفس", "psychologique", "psicologico",
        "psikologis", "psikolojik", "психология", "психологическое", "psychologisch",
    ),
    genre(
        "slice_of_life",
        MR.strings.kuro_genre_tag_slice_of_life,
        "slice of life", "شريحة من الحياة", "شريحة حياة", "حياة يومية", "الحياة اليومية", "حياتي", "يوميات",
        "daily life", "tranche de vie", "recuentos de la vida", "vida cotidiana", "cotidiano",
        "fatias da vida", "slice of live", "kehidupan sehari hari", "gunluk yasam", "hayattan kesitler",
        "повседневность", "alltag",
    ),
    genre(
        "school_life",
        MR.strings.kuro_genre_tag_school_life,
        "school life", "school", "high school", "حياة مدرسية", "مدرسي", "مدرسية", "مدرسة", "ثانوية", "ecole",
        "vie scolaire", "school club", "vida escolar", "escolar", "sekolah", "kehidupan sekolah", "okul",
        "okul hayati", "школа", "школьная жизнь", "schule",
    ),
    genre(
        "historical",
        MR.strings.kuro_genre_tag_historical,
        "historical", "history", "تاريخي", "تاريخية", "تاريخ", "historique", "histoire", "historico",
        "historia", "storico", "sejarah", "tarihi", "история", "исторический", "historisch",
    ),
    genre(
        "sports",
        MR.strings.kuro_genre_tag_sports,
        "sports", "sport", "رياضة", "رياضي", "رياضية", "deportes", "deporte", "esportes", "esporte",
        "olahraga", "spor", "спорт",
    ),
    genre(
        "seinen",
        MR.strings.kuro_genre_tag_seinen,
        "seinen",
        "سينين",
        "سينن",
        "سيينين",
        "сэйнэн",
        "сейнен",
    ),
    genre(
        "shounen",
        MR.strings.kuro_genre_tag_shounen,
        "shounen", "shonen", "شونين", "شونن", "شاونين", "сёнэн", "сенен",
    ),
    genre(
        "shoujo",
        MR.strings.kuro_genre_tag_shoujo,
        "shoujo",
        "shojo",
        "شوجو",
        "شوجوا",
        "сёдзё",
    ),
    genre(
        "josei",
        MR.strings.kuro_genre_tag_josei,
        "josei",
        "جوسي",
        "جوسيه",
        "جوسيي",
        "дзёсэй",
    ),
    genre(
        "magic",
        MR.strings.kuro_genre_tag_magic,
        "magic", "سحر", "سحري", "سحرية", "magie", "magia", "sihir", "buyu", "магия", "witch", "witches",
        "ساحرات",
    ),
    genre(
        "mecha",
        MR.strings.kuro_genre_tag_mecha,
        "mecha", "ميكا", "الات", "روبوت", "robot", "robots", "меха",
    ),
    genre(
        "tragedy",
        MR.strings.kuro_genre_tag_tragedy,
        "tragedy", "تراجيدي", "تراجيديا", "مأساة", "مأساوي", "مأساوية", "tragedie", "tragedia", "tragique",
        "tragedi", "trajedi", "трагедия",
    ),
    genre(
        "manhwa",
        MR.strings.kuro_genre_tag_manhwa,
        "manhwa",
        "مانهوا",
        "مانهوا كورية",
        "korean",
        "корейская манхва",
        "манхва",
    ),
    genre(
        "manhua",
        MR.strings.kuro_genre_tag_manhua,
        "manhua",
        "مانها",
        "مانوا",
        "مانهوا صينية",
        "маньхуа",
    ),
    genre(
        "reincarnation",
        MR.strings.kuro_genre_tag_reincarnation,
        "reincarnation", "reincarnated", "rebirth", "تناسخ", "اعادة احياء", "اعادة تجسد", "اعادة تجسيد",
        "ولادة جديدة", "إعادة الولادة", "reencarnacion", "reencarnacao", "reinkarnasi", "перерождение",
        "реинкарнация",
    ),
    genre(
        "time_travel",
        MR.strings.kuro_genre_tag_time_travel,
        "time travel", "time loop", "regression", "regressor", "returner", "time leap", "سفر عبر الزمن",
        "السفر بالزمن", "العودة بالزمن", "عودة بالزمن", "رجوع بالزمن", "زمكاني", "voyage dans le temps",
        "viajes en el tiempo", "viaje en el tiempo", "viagem no tempo", "perjalanan waktu", "zaman yolculugu",
        "путешествия во времени",
    ),
    genre(
        "system",
        MR.strings.kuro_genre_tag_system,
        "system", "level system", "levelling", "leveling", "game", "games", "video game", "video games",
        "virtual reality", "vrmmo", "litrpg", "نظام", "نظام مستويات", "العاب", "لعبة", "العاب فيديو",
        "العاب الفيديو", "عالم افتراضي", "واقع افتراضي", "realidad virtual", "jeux video", "jeu video",
        "juegos", "videojuegos", "jogo", "oyun", "система", "игры", "видеоигры",
    ),
    genre(
        "survival",
        MR.strings.kuro_genre_tag_survival,
        "survival", "death game", "survival game", "نجاة", "بقاء", "البقاء على قيد الحياة", "صراع البقاء",
        "لعبة الموت", "العاب الموت", "survie", "supervivencia", "sobrevivencia", "bertahan hidup",
        "hayatta kalma", "выживание",
    ),
    genre(
        "monsters",
        MR.strings.kuro_genre_tag_monsters,
        "monster", "monsters", "وحوش", "وحش", "monstres", "monstruos", "monstros", "monstro", "canavar",
        "монстры", "tower", "dungeon", "dungeons", "ابراج", "زنزانات",
    ),
    genre(
        "demons",
        MR.strings.kuro_genre_tag_demons,
        "demon", "demons", "شياطين", "شيطان", "devil", "demonios", "demonio", "iblis", "seytan", "демоны",
    ),
    genre(
        "vampires",
        MR.strings.kuro_genre_tag_vampires,
        "vampire", "vampires", "مصاصي الدماء", "مصاص دماء", "مصاصو دماء", "فامباير", "vampiros", "vampiro",
        "vampir", "вампиры",
    ),
    genre(
        "zombies",
        MR.strings.kuro_genre_tag_zombies,
        "zombie",
        "zombies",
        "زومبي",
        "زومبيز",
        "موتى احياء",
        "зомби",
    ),
    genre(
        "post_apocalyptic",
        MR.strings.kuro_genre_tag_post_apocalyptic,
        "post apocalyptic", "post apocalypse", "apocalypse", "apocalyptic", "post apocaliptico",
        "نهاية العالم", "ما بعد الكارثة", "ما بعد نهاية العالم", "دمار", "apocalipsis", "apocalipse",
        "post apocalyptique", "постапокалиптика", "kiyamet",
    ),
    genre(
        "thriller",
        MR.strings.kuro_genre_tag_thriller,
        "thriller", "suspense", "suspenso", "اثارة", "إثارة وتشويق", "تشويق", "gerilim", "триллер",
    ),
    genre(
        "crime",
        MR.strings.kuro_genre_tag_crime,
        "crime", "detective", "police", "criminal", "جريمة", "جرائم", "بوليسي", "تحقيق", "محقق", "تحري",
        "policier", "crimen", "policiaco", "policial", "polisi", "kriminal", "suc", "polisiye", "криминал",
        "детектив", "krimi",
    ),
    genre(
        "military",
        MR.strings.kuro_genre_tag_military,
        "military", "war", "army", "عسكري", "عسكرية", "حرب", "حروب", "حربي", "militaire", "guerre", "militar",
        "guerra", "militer", "perang", "askeri", "savas", "военный", "война",
    ),
    genre(
        "cultivation",
        MR.strings.kuro_genre_tag_cultivation,
        "cultivation", "wuxia", "xianxia", "xuanhuan", "زراعة", "زراعة روحية", "وشيا", "شيانشيا", "cultivo",
        "культивация", "уся", "сянься",
    ),
    genre(
        "villainess",
        MR.strings.kuro_genre_tag_villainess,
        "villainess", "otome isekai", "otome game", "otome", "شريرة", "شخصية شريرة", "villana", "vila",
        "злодейка",
    ),
    genre(
        "royalty",
        MR.strings.kuro_genre_tag_royalty,
        "royalty", "royal", "royal family", "nobility", "noble", "nobles", "kingdom", "ملكي", "ملوك", "ملكية",
        "نبلاء", "عائلة ملكية", "royaute", "realeza", "nobleza", "kerajaan", "kraliyet", "знать",
    ),
    genre(
        "revenge",
        MR.strings.kuro_genre_tag_revenge,
        "revenge", "vengeance", "انتقام", "ثأر", "venganza", "vinganca", "balas dendam", "intikam", "месть",
    ),
    genre(
        "superhero",
        MR.strings.kuro_genre_tag_superhero,
        "superhero", "superheroes", "super hero", "super heroes", "super power", "super powers", "superpower",
        "ابطال خارقون", "ابطال خارقين", "بطل خارق", "قوة خارقة", "superheroe", "super heroi", "super pouvoirs",
        "superpoderes", "супергерои", "супер сила",
    ),
    genre(
        "delinquents",
        MR.strings.kuro_genre_tag_delinquents,
        "delinquent", "delinquents", "gang", "gangs", "gangster", "mafia", "yakuza", "جانحين", "جانحون",
        "منحرفين", "عصابات", "عصابة", "مافيا", "ياكوزا", "delinquants", "delincuentes", "delinquentes",
        "хулиганы", "мафия", "якудза",
    ),
    genre(
        "samurai",
        MR.strings.kuro_genre_tag_samurai,
        "samurai", "ninja", "ساموراي", "نينجا", "самурай", "самураи", "ниндзя",
    ),
    genre(
        "mythology",
        MR.strings.kuro_genre_tag_mythology,
        "mythology", "mythological", "myth", "myths", "gods", "folklore", "اساطير", "ميثولوجيا", "الهة",
        "mythologie", "mitologia", "mitoloji", "мифология",
    ),
    genre(
        "workplace",
        MR.strings.kuro_genre_tag_workplace,
        "office", "office worker", "office workers", "workplace", "office romance", "work life", "adult cast",
        "مكتب", "موظفين", "حياة العمل", "عمل", "vie de bureau", "oficina", "escritorio", "работа",
    ),
    genre(
        "cooking",
        MR.strings.kuro_genre_tag_cooking,
        "cooking", "food", "gourmet", "cuisine", "طبخ", "طهي", "طعام", "cocina", "culinaria", "gastronomia",
        "comida", "memasak", "yemek", "кулинария", "еда", "kochen",
    ),
    genre(
        "music",
        MR.strings.kuro_genre_tag_music,
        "music", "musical", "musique", "idol", "idols", "showbiz", "موسيقى", "موسيقي", "غناء", "musica",
        "musik", "muzik", "музыка", "айдолы",
    ),
    genre(
        "medical",
        MR.strings.kuro_genre_tag_medical,
        "medical", "medicine", "doctor", "doctors", "طبي", "طبية", "طب", "اطباء", "medecine", "medico",
        "medicina", "medis", "tip", "медицина", "врачи",
    ),
    genre(
        "animals",
        MR.strings.kuro_genre_tag_animals,
        "animals", "animal", "pets", "cats", "حيوانات", "حيوان", "قطط", "animaux", "animales", "animais",
        "hewan", "hayvanlar", "животные", "tiere",
    ),
    genre(
        "family",
        MR.strings.kuro_genre_tag_family,
        "family", "family life", "kids", "childcare", "عائلي", "عائلية", "عائلة", "عائلات", "اطفال", "famille",
        "familia", "familiar", "infantil", "keluarga", "aile", "семья", "kinder",
    ),
    genre(
        "friendship",
        MR.strings.kuro_genre_tag_friendship,
        "friendship", "صداقة", "اصدقاء", "amitie", "amistad", "amizade", "persahabatan", "dostluk", "дружба",
    ),
)

private fun genre(id: String, labelRes: StringResource, vararg aliases: String) =
    KuroCanonicalGenre(id = id, labelRes = labelRes, aliases = aliases.toList())
