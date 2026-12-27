package com.example.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Multi-language pack system for ZindaPakWatch.
 * English ("en") is always the MAIN / PRIMARY default language and fallback dictionary.
 */
data class ZpwLocalizedStrings(
    val navHome: String = "Home",
    val navExplore: String = "Explore",
    val navMovies: String = "Movies",
    val navShorts: String = "Shorts",
    val navDocs: String = "Docs",
    val navMyList: String = "My List",
    val navSearch: String = "Search",
    val navProfile: String = "Profile",
    val actionPlay: String = "Play",
    val actionMoreInfo: String = "More Info",
    val actionMyList: String = "My List",
    val actionShare: String = "Share",
    val actionClose: String = "Close",
    val actionSave: String = "Save",
    val settingLanguageTitle: String = "Display Language",
    val settingMaxHdTitle: String = "Max HD Quality",
    val settingServersTitle: String = "Streaming Servers",
    val playerEqualizer: String = "Equalizer",
    val playerQuality: String = "Quality",
    val playerAudioSubtitles: String = "Audio & Subtitles",
    val searchPlaceholder: String = "Search movies, shorts, documentaries…",
    val profileTitle: String = "Profile",
    val mainLanguageBadge: String = "Main · Default"
)

data class ZpwLanguagePack(
    val code: String,
    val englishName: String,
    val nativeName: String,
    val flagEmoji: String,
    val regionGroup: String,
    val isRtl: Boolean = false,
    val isPrimaryDefault: Boolean = false,
    val strings: ZpwLocalizedStrings = ZpwLocalizedStrings()
) {
    val displayLabel: String
        get() = if (nativeName == englishName) englishName else "$englishName · $nativeName"

    fun labelForRoute(route: String, fallback: String): String = when (route.lowercase()) {
        "home" -> strings.navHome
        "explore" -> strings.navExplore
        "movies" -> strings.navMovies
        "shorts" -> strings.navShorts
        "documentaries", "docs" -> strings.navDocs
        "my_list", "mylist" -> strings.navMyList
        "search" -> strings.navSearch
        "profile" -> strings.navProfile
        else -> fallback
    }
}

val LocalZpwLanguagePack = staticCompositionLocalOf { ZpwLanguageCatalog.defaultPack }

object ZpwLanguageCatalog {
    val defaultPack = ZpwLanguagePack(
        code = "en",
        englishName = "English",
        nativeName = "English",
        flagEmoji = "🇬🇧",
        regionGroup = "Global",
        isRtl = false,
        isPrimaryDefault = true,
        strings = ZpwLocalizedStrings()
    )

    val allPacks: List<ZpwLanguagePack> = listOf(
        // PRIMARY MAIN LANGUAGE (always first)
        defaultPack,

        // Pakistan & South Asia
        ZpwLanguagePack(
            code = "ur",
            englishName = "Urdu",
            nativeName = "اردو",
            flagEmoji = "🇵🇰",
            regionGroup = "Pakistan",
            isRtl = true,
            strings = ZpwLocalizedStrings(
                navHome = "ہوم", navExplore = "دریافت", navMovies = "فلمیں", navShorts = "شارٹس",
                navDocs = "دستاویزی", navMyList = "میری فہرست", navSearch = "تلاش", navProfile = "پروفائل",
                actionPlay = "چلائیں", actionMoreInfo = "مزید معلومات", actionMyList = "میری فہرست",
                actionShare = "شیئر", actionClose = "بند کریں", actionSave = "محفوظ کریں",
                settingLanguageTitle = "زبان", settingMaxHdTitle = "میکس ایچ ڈی کوالٹی",
                settingServersTitle = "سٹریمنگ سرورز", playerEqualizer = "ایکولائزر",
                playerQuality = "کوالٹی", playerAudioSubtitles = "آڈیو اور سب ٹائٹلز",
                searchPlaceholder = "فلمیں، شارٹس، دستاویزی تلاش کریں…", profileTitle = "پروفائل",
                mainLanguageBadge = "بنیادی · انگریزی"
            )
        ),
        ZpwLanguagePack(
            code = "pa",
            englishName = "Punjabi",
            nativeName = "پنجابی / ਪੰਜਾਬੀ",
            flagEmoji = "🇵🇰",
            regionGroup = "Pakistan",
            strings = ZpwLocalizedStrings(
                navHome = "ਘਰ", navExplore = "ਖੋਜੋ", navMovies = "ਫ਼ਿਲਮਾਂ", navShorts = "ਸ਼ਾਰਟਸ",
                navDocs = "ਦਸਤਾਵੇਜ਼ੀ", navMyList = "ਮੇਰੀ ਸੂਚੀ", navSearch = "ਖੋਜ", navProfile = "ਪ੍ਰੋਫ਼ਾਈਲ",
                actionPlay = "ਚਲਾਓ", actionMoreInfo = "ਹੋਰ ਜਾਣਕਾਰੀ", actionMyList = "ਮੇਰੀ ਸੂਚੀ",
                actionShare = "ਸਾਂਝਾ ਕਰੋ", actionClose = "ਬੰਦ ਕਰੋ", actionSave = "ਸੰਭਾਲੋ",
                settingLanguageTitle = "ਭਾਸ਼ਾ", settingMaxHdTitle = "ਮੈਕਸ HD ਗੁਣਵੱਤਾ",
                settingServersTitle = "ਸਟ੍ਰੀਮਿੰਗ ਸਰਵਰ", playerEqualizer = "ਇਕੁਲਾਈਜ਼ਰ",
                playerQuality = "ਗੁਣਵੱਤਾ", playerAudioSubtitles = "ਆਡੀਓ ਅਤੇ ਸਬਟਾਈਟਲ",
                searchPlaceholder = "ਫ਼ਿਲਮਾਂ, ਸ਼ਾਰਟਸ ਖੋਜੋ…", profileTitle = "ਪ੍ਰੋਫ਼ਾਈਲ"
            )
        ),
        ZpwLanguagePack(
            code = "sd",
            englishName = "Sindhi",
            nativeName = "سنڌي",
            flagEmoji = "🇵🇰",
            regionGroup = "Pakistan",
            isRtl = true,
            strings = ZpwLocalizedStrings(
                navHome = "گھر", navMovies = "فلمون", navShorts = "شارٽس", navMyList = "منهنجي فهرست",
                navSearch = "ڳولا", navProfile = "پروفائيل", actionPlay = "هلايو", actionClose = "بند ڪريو",
                settingLanguageTitle = "ٻولي", playerQuality = "ڪوالٽي"
            )
        ),
        ZpwLanguagePack(
            code = "ps",
            englishName = "Pashto",
            nativeName = "پښتو",
            flagEmoji = "🇵🇰",
            regionGroup = "Pakistan",
            isRtl = true,
            strings = ZpwLocalizedStrings(
                navHome = "کور", navMovies = "فلمونه", navShorts = "شارټس", navMyList = "زما لیست",
                navSearch = "لټون", navProfile = "پروفایل", actionPlay = "چلول", actionClose = "بندول",
                settingLanguageTitle = "ژبه", playerQuality = "کیفیت"
            )
        ),
        ZpwLanguagePack(
            code = "bal",
            englishName = "Balochi",
            nativeName = "بلوچی",
            flagEmoji = "🇵🇰",
            regionGroup = "Pakistan",
            isRtl = true
        ),
        ZpwLanguagePack(
            code = "skr",
            englishName = "Saraiki",
            nativeName = "سرائیکی",
            flagEmoji = "🇵🇰",
            regionGroup = "Pakistan",
            isRtl = true
        ),
        ZpwLanguagePack(
            code = "hi",
            englishName = "Hindi",
            nativeName = "हिन्दी",
            flagEmoji = "🇮🇳",
            regionGroup = "South Asia",
            strings = ZpwLocalizedStrings(
                navHome = "होम", navExplore = "एक्सप्लोर", navMovies = "फ़िल्में", navShorts = "शॉर्ट्स",
                navDocs = "डॉक्यूमेंट्री", navMyList = "मेरी सूची", navSearch = "खोजें", navProfile = "प्रोफ़ाइल",
                actionPlay = "चलाएं", actionMoreInfo = "अधिक जानकारी", actionMyList = "मेरी सूची",
                actionShare = "शेयर", actionClose = "बंद करें", actionSave = "सहेजें",
                settingLanguageTitle = "भाषा", settingMaxHdTitle = "मैक्स HD क्वालिटी",
                settingServersTitle = "स्ट्रीमिंग सर्वर", playerEqualizer = "इक्वलाइज़र",
                playerQuality = "क्वालिटी", playerAudioSubtitles = "ऑडियो और सबटाइटल",
                searchPlaceholder = "फ़िल्में, शॉर्ट्स, डॉक्यूमेंट्री खोजें…", profileTitle = "प्रोफ़ाइल"
            )
        ),
        ZpwLanguagePack(
            code = "bn",
            englishName = "Bengali",
            nativeName = "বাংলা",
            flagEmoji = "🇧🇩",
            regionGroup = "South Asia",
            strings = ZpwLocalizedStrings(
                navHome = "হোম", navExplore = "এক্সপ্লোর", navMovies = "সিনেমা", navShorts = "শর্টস",
                navDocs = "ডকুমেন্টারি", navMyList = "আমার তালিকা", navSearch = "অনুসন্ধান", navProfile = "প্রোফাইল",
                actionPlay = "চালান", actionClose = "বন্ধ করুন", actionSave = "সংরক্ষণ করুন",
                settingLanguageTitle = "ভাষা", playerQuality = "মান"
            )
        ),
        ZpwLanguagePack("ta", "Tamil", "தமிழ்", "🇮🇳", "South Asia"),
        ZpwLanguagePack("te", "Telugu", "తెలుగు", "🇮🇳", "South Asia"),
        ZpwLanguagePack("ml", "Malayalam", "മലയാളം", "🇮🇳", "South Asia"),
        ZpwLanguagePack("ne", "Nepali", "नेपाली", "🇳🇵", "South Asia"),
        ZpwLanguagePack("si", "Sinhala", "සිංහල", "🇱🇰", "South Asia"),

        // Middle East
        ZpwLanguagePack(
            code = "ar",
            englishName = "Arabic",
            nativeName = "العربية",
            flagEmoji = "🇸🇦",
            regionGroup = "Middle East",
            isRtl = true,
            strings = ZpwLocalizedStrings(
                navHome = "الرئيسية", navExplore = "استكشاف", navMovies = "أفلام", navShorts = "قصير",
                navDocs = "وثائقي", navMyList = "قائمتي", navSearch = "بحث", navProfile = "الملف",
                actionPlay = "تشغيل", actionMoreInfo = "المزيد", actionMyList = "قائمتي",
                actionShare = "مشاركة", actionClose = "إغلاق", actionSave = "حفظ",
                settingLanguageTitle = "اللغة", settingMaxHdTitle = "أقصى جودة HD",
                settingServersTitle = "خوادم البث", playerEqualizer = "معادل الصوت",
                playerQuality = "الجودة", playerAudioSubtitles = "الصوت والترجمة",
                searchPlaceholder = "ابحث عن الأفلام والوثائقيات…", profileTitle = "الملف الشخصي"
            )
        ),
        ZpwLanguagePack(
            code = "fa",
            englishName = "Persian",
            nativeName = "فارسی",
            flagEmoji = "🇮🇷",
            regionGroup = "Middle East",
            isRtl = true,
            strings = ZpwLocalizedStrings(
                navHome = "خانه", navExplore = "کاوش", navMovies = "فیلم‌ها", navShorts = "کوتاه",
                navDocs = "مستند", navMyList = "فهرست من", navSearch = "جستجو", navProfile = "پروفایل",
                actionPlay = "پخش", actionClose = "بستن", actionSave = "ذخیره",
                settingLanguageTitle = "زبان", playerQuality = "کیفیت"
            )
        ),
        ZpwLanguagePack(
            code = "tr",
            englishName = "Turkish",
            nativeName = "Türkçe",
            flagEmoji = "🇹🇷",
            regionGroup = "Middle East",
            strings = ZpwLocalizedStrings(
                navHome = "Ana Sayfa", navExplore = "Keşfet", navMovies = "Filmler", navShorts = "Kısalar",
                navDocs = "Belgesel", navMyList = "Listem", navSearch = "Ara", navProfile = "Profil",
                actionPlay = "Oynat", actionMoreInfo = "Daha Fazla", actionMyList = "Listem",
                actionShare = "Paylaş", actionClose = "Kapat", actionSave = "Kaydet",
                settingLanguageTitle = "Dil", settingMaxHdTitle = "Maks HD Kalite",
                settingServersTitle = "Yayın Sunucuları", playerEqualizer = "Ekolayzer",
                playerQuality = "Kalite", playerAudioSubtitles = "Ses ve Altyazı",
                searchPlaceholder = "Film, kısa film veya belgesel ara…", profileTitle = "Profil"
            )
        ),
        ZpwLanguagePack("he", "Hebrew", "עברית", "🇮🇱", "Middle East", isRtl = true),

        // Europe & Americas
        ZpwLanguagePack(
            code = "es",
            englishName = "Spanish",
            nativeName = "Español",
            flagEmoji = "🇪🇸",
            regionGroup = "Global",
            strings = ZpwLocalizedStrings(
                navHome = "Inicio", navExplore = "Explorar", navMovies = "Películas", navShorts = "Cortos",
                navDocs = "Docs", navMyList = "Mi lista", navSearch = "Buscar", navProfile = "Perfil",
                actionPlay = "Reproducir", actionMoreInfo = "Más info", actionMyList = "Mi lista",
                actionShare = "Compartir", actionClose = "Cerrar", actionSave = "Guardar",
                settingLanguageTitle = "Idioma", settingMaxHdTitle = "Calidad Máx HD",
                settingServersTitle = "Servidores", playerEqualizer = "Ecualizador",
                playerQuality = "Calidad", playerAudioSubtitles = "Audio y subtítulos",
                searchPlaceholder = "Buscar películas, cortos, documentales…", profileTitle = "Perfil"
            )
        ),
        ZpwLanguagePack(
            code = "fr",
            englishName = "French",
            nativeName = "Français",
            flagEmoji = "🇫🇷",
            regionGroup = "Global",
            strings = ZpwLocalizedStrings(
                navHome = "Accueil", navExplore = "Explorer", navMovies = "Films", navShorts = "Shorts",
                navDocs = "Docs", navMyList = "Ma liste", navSearch = "Rechercher", navProfile = "Profil",
                actionPlay = "Lecture", actionMoreInfo = "Plus d’infos", actionMyList = "Ma liste",
                actionShare = "Partager", actionClose = "Fermer", actionSave = "Enregistrer",
                settingLanguageTitle = "Langue", settingMaxHdTitle = "Qualité Max HD",
                settingServersTitle = "Serveurs", playerEqualizer = "Égaliseur",
                playerQuality = "Qualité", playerAudioSubtitles = "Audio et sous-titres",
                searchPlaceholder = "Rechercher des films, documentaires…", profileTitle = "Profil"
            )
        ),
        ZpwLanguagePack(
            code = "de",
            englishName = "German",
            nativeName = "Deutsch",
            flagEmoji = "🇩🇪",
            regionGroup = "Europe",
            strings = ZpwLocalizedStrings(
                navHome = "Start", navExplore = "Entdecken", navMovies = "Filme", navShorts = "Shorts",
                navDocs = "Dokus", navMyList = "Meine Liste", navSearch = "Suche", navProfile = "Profil",
                actionPlay = "Abspielen", actionMoreInfo = "Mehr Infos", actionMyList = "Liste",
                actionShare = "Teilen", actionClose = "Schließen", actionSave = "Speichern",
                settingLanguageTitle = "Sprache", settingMaxHdTitle = "Max HD-Qualität",
                settingServersTitle = "Streaming-Server", playerEqualizer = "Equalizer",
                playerQuality = "Qualität", playerAudioSubtitles = "Audio & Untertitel",
                searchPlaceholder = "Filme, Shorts, Dokus suchen…", profileTitle = "Profil"
            )
        ),
        ZpwLanguagePack(
            code = "pt",
            englishName = "Portuguese",
            nativeName = "Português",
            flagEmoji = "🇧🇷",
            regionGroup = "Global",
            strings = ZpwLocalizedStrings(
                navHome = "Início", navExplore = "Explorar", navMovies = "Filmes", navShorts = "Curtas",
                navDocs = "Docs", navMyList = "Minha lista", navSearch = "Buscar", navProfile = "Perfil",
                actionPlay = "Reproduzir", actionClose = "Fechar", actionSave = "Salvar",
                settingLanguageTitle = "Idioma", playerQuality = "Qualidade"
            )
        ),
        ZpwLanguagePack(
            code = "ru",
            englishName = "Russian",
            nativeName = "Русский",
            flagEmoji = "🇷🇺",
            regionGroup = "Europe",
            strings = ZpwLocalizedStrings(
                navHome = "Главная", navExplore = "Обзор", navMovies = "Фильмы", navShorts = "Шортсы",
                navDocs = "Док.", navMyList = "Мой список", navSearch = "Поиск", navProfile = "Профиль",
                actionPlay = "Смотреть", actionClose = "Закрыть", actionSave = "Сохранить",
                settingLanguageTitle = "Язык", playerQuality = "Качество"
            )
        ),
        ZpwLanguagePack("it", "Italian", "Italiano", "🇮🇹", "Europe"),
        ZpwLanguagePack("nl", "Dutch", "Nederlands", "🇳🇱", "Europe"),
        ZpwLanguagePack("pl", "Polish", "Polski", "🇵🇱", "Europe"),
        ZpwLanguagePack("uk", "Ukrainian", "Українська", "🇺🇦", "Europe"),
        ZpwLanguagePack("el", "Greek", "Ελληνικά", "🇬🇷", "Europe"),
        ZpwLanguagePack("sv", "Swedish", "Svenska", "🇸🇪", "Europe"),
        ZpwLanguagePack("no", "Norwegian", "Norsk", "🇳🇴", "Europe"),
        ZpwLanguagePack("da", "Danish", "Dansk", "🇩🇰", "Europe"),
        ZpwLanguagePack("fi", "Finnish", "Suomi", "🇫🇮", "Europe"),
        ZpwLanguagePack("cs", "Czech", "Čeština", "🇨🇿", "Europe"),
        ZpwLanguagePack("ro", "Romanian", "Română", "🇷🇴", "Europe"),
        ZpwLanguagePack("hu", "Hungarian", "Magyar", "🇭🇺", "Europe"),

        // East & Southeast Asia + Africa
        ZpwLanguagePack(
            code = "zh-CN",
            englishName = "Chinese",
            nativeName = "中文",
            flagEmoji = "🇨🇳",
            regionGroup = "Asia",
            strings = ZpwLocalizedStrings(
                navHome = "首页", navExplore = "发现", navMovies = "电影", navShorts = "短视频",
                navDocs = "纪录片", navMyList = "片单", navSearch = "搜索", navProfile = "我的",
                actionPlay = "播放", actionMoreInfo = "详情", actionMyList = "片单",
                actionShare = "分享", actionClose = "关闭", actionSave = "保存",
                settingLanguageTitle = "语言", settingMaxHdTitle = "最高高清画质",
                settingServersTitle = "流媒体服务器", playerEqualizer = "均衡器",
                playerQuality = "画质", playerAudioSubtitles = "音轨与字幕",
                searchPlaceholder = "搜索电影、短视频、纪录片…", profileTitle = "我的"
            )
        ),
        ZpwLanguagePack(
            code = "ja",
            englishName = "Japanese",
            nativeName = "日本語",
            flagEmoji = "🇯🇵",
            regionGroup = "Asia",
            strings = ZpwLocalizedStrings(
                navHome = "ホーム", navExplore = "探索", navMovies = "映画", navShorts = "ショート",
                navDocs = "ドキュメンタリー", navMyList = "マイリスト", navSearch = "検索", navProfile = "プロフィール",
                actionPlay = "再生", actionClose = "閉じる", actionSave = "保存",
                settingLanguageTitle = "言語", playerQuality = "画質"
            )
        ),
        ZpwLanguagePack(
            code = "ko",
            englishName = "Korean",
            nativeName = "한국어",
            flagEmoji = "🇰🇷",
            regionGroup = "Asia",
            strings = ZpwLocalizedStrings(
                navHome = "홈", navExplore = "탐색", navMovies = "영화", navShorts = "쇼츠",
                navDocs = "다큐멘터리", navMyList = "내 목록", navSearch = "검색", navProfile = "프로필",
                actionPlay = "재생", actionClose = "닫기", actionSave = "저장",
                settingLanguageTitle = "언어", playerQuality = "화질"
            )
        ),
        ZpwLanguagePack(
            code = "id",
            englishName = "Indonesian",
            nativeName = "Bahasa Indonesia",
            flagEmoji = "🇮🇩",
            regionGroup = "Asia",
            strings = ZpwLocalizedStrings(
                navHome = "Beranda", navExplore = "Jelajah", navMovies = "Film", navShorts = "Shorts",
                navDocs = "Dokumenter", navMyList = "Daftarku", navSearch = "Cari", navProfile = "Profil",
                actionPlay = "Putar", actionClose = "Tutup", actionSave = "Simpan",
                settingLanguageTitle = "Bahasa", playerQuality = "Kualitas"
            )
        ),
        ZpwLanguagePack(
            code = "ms",
            englishName = "Malay",
            nativeName = "Bahasa Melayu",
            flagEmoji = "🇲🇾",
            regionGroup = "Asia",
            strings = ZpwLocalizedStrings(
                navHome = "Utama", navExplore = "Teroka", navMovies = "Filem", navShorts = "Shorts",
                navDocs = "Dokumentari", navMyList = "Senarai", navSearch = "Cari", navProfile = "Profil",
                actionPlay = "Main", actionClose = "Tutup", actionSave = "Simpan",
                settingLanguageTitle = "Bahasa", playerQuality = "Kualiti"
            )
        ),
        ZpwLanguagePack("th", "Thai", "ไทย", "🇹🇭", "Asia"),
        ZpwLanguagePack("vi", "Vietnamese", "Tiếng Việt", "🇻🇳", "Asia"),
        ZpwLanguagePack("tl", "Filipino", "Tagalog", "🇵🇭", "Asia"),
        ZpwLanguagePack("sw", "Swahili", "Kiswahili", "🇰🇪", "Africa")
    )

    val regions: List<String> = listOf("All", "Global", "Pakistan", "South Asia", "Middle East", "Europe", "Asia", "Africa")

    fun findByCode(code: String?): ZpwLanguagePack {
        if (code.isNullOrBlank()) return defaultPack
        val normalized = code.trim()
        return allPacks.firstOrNull { it.code.equals(normalized, ignoreCase = true) } ?: defaultPack
    }

    fun filterPacks(query: String, region: String): List<ZpwLanguagePack> {
        val q = query.trim()
        return allPacks.filter { pack ->
            val matchesRegion = region == "All" || pack.regionGroup.equals(region, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                pack.englishName.contains(q, ignoreCase = true) ||
                pack.nativeName.contains(q, ignoreCase = true) ||
                pack.code.contains(q, ignoreCase = true)
            matchesRegion && matchesQuery
        }
    }
}
