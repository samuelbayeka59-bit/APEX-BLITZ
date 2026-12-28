package com.example.util

import android.content.Context
import java.util.Locale

data class AppLanguage(
    val code: String,
    val nativeName: String,
    val play: String,
    val career: String,
    val garage: String,
    val online: String,
    val settings: String,
    val language: String,
    val offlineRequired: String,
    val credits: String,
    val fans: String,
    val wins: String,
    val account: String,
    val friends: String,
    val generateCode: String,
    val regenerateCode: String,
    val codeExpired: String,
    val notifications: String,
    val music: String,
    val soundFx: String,
    val close: String,
    val save: String
)

object AppLocale {
    private const val PREFS_NAME = "apex_blitz_prefs"
    private const val KEY_LANG = "app_language_code"
    private const val KEY_LAST_SYSTEM_LANG = "last_system_language_code"

    val supportedLanguages: List<AppLanguage> = listOf(
        AppLanguage("fr", "Français", "Jouer", "Carrière", "Garage", "En ligne", "Paramètres", "Langue", "Connexion internet requise.", "Crédits", "Fans", "Vict.", "Compte", "Amis", "Générer un code", "Nouveau code", "Expiré", "Notifications", "Musique", "Effets sonores", "Fermer", "Enregistrer"),
        AppLanguage("en", "English", "Play", "Career", "Garage", "Online", "Settings", "Language", "Internet connection required.", "Credits", "Fans", "Wins", "Account", "Friends", "Generate code", "New code", "Expired", "Notifications", "Music", "Sound FX", "Close", "Save"),
        AppLanguage("es", "Español", "Jugar", "Carrera", "Garaje", "En línea", "Ajustes", "Idioma", "Se requiere conexión a internet.", "Créditos", "Fans", "Vict.", "Cuenta", "Amigos", "Generar código", "Nuevo código", "Expirado", "Notificaciones", "Música", "Efectos", "Cerrar", "Guardar"),
        AppLanguage("pt", "Português", "Jogar", "Carreira", "Garagem", "Online", "Definições", "Idioma", "Ligação à internet necessária.", "Créditos", "Fãs", "Vit.", "Conta", "Amigos", "Gerar código", "Novo código", "Expirado", "Notificações", "Música", "Efeitos", "Fechar", "Guardar"),
        AppLanguage("de", "Deutsch", "Spielen", "Karriere", "Garage", "Online", "Einstellungen", "Sprache", "Internetverbindung erforderlich.", "Kredite", "Fans", "Siege", "Konto", "Freunde", "Code erstellen", "Neuer Code", "Abgelaufen", "Benachrichtigungen", "Musik", "Soundeffekte", "Schließen", "Speichern"),
        AppLanguage("it", "Italiano", "Gioca", "Carriera", "Garage", "Online", "Impostazioni", "Lingua", "Connessione internet richiesta.", "Crediti", "Fan", "Vitt.", "Account", "Amici", "Genera codice", "Nuovo codice", "Scaduto", "Notifiche", "Musica", "Effetti", "Chiudi", "Salva"),
        AppLanguage("ar", "العربية", "العب", "المسيرة", "المرآب", "متصل", "الإعدادات", "اللغة", "الاتصال بالإنترنت مطلوب.", "الرصيد", "المعجبون", "الفوز", "الحساب", "الأصدقاء", "إنشاء رمز", "رمز جديد", "منتهي الصلاحية", "الإشعارات", "الموسيقى", "المؤثرات", "إغلاق", "حفظ"),
        AppLanguage("hi", "हिन्दी", "खेलें", "करियर", "गैराज", "ऑनलाइन", "सेटिंग्स", "भाषा", "इंटरनेट कनेक्शन आवश्यक है।", "क्रेडिट", "फैंस", "जीत", "खाता", "दोस्त", "कोड बनाएं", "नया कोड", "समाप्त", "सूचनाएं", "संगीत", "ध्वनि प्रभाव", "बंद करें", "सहेजें"),
        AppLanguage("zh", "中文", "开始", "生涯", "车库", "联机", "设置", "语言", "需要网络连接。", "积分", "粉丝", "胜场", "账号", "好友", "生成代码", "新代码", "已过期", "通知", "音乐", "音效", "关闭", "保存"),
        AppLanguage("ja", "日本語", "プレイ", "キャリア", "ガレージ", "オンライン", "設定", "言語", "インターネット接続が必要です。", "クレジット", "ファン", "勝利", "アカウント", "フレンド", "コード作成", "新しいコード", "期限切れ", "通知", "音楽", "効果音", "閉じる", "保存"),
        AppLanguage("ko", "한국어", "플레이", "커리어", "차고", "온라인", "설정", "언어", "인터넷 연결이 필요합니다.", "크레딧", "팬", "승리", "계정", "친구", "코드 생성", "새 코드", "만료됨", "알림", "음악", "효과음", "닫기", "저장"),
        AppLanguage("ru", "Русский", "Играть", "Карьера", "Гараж", "Онлайн", "Настройки", "Язык", "Требуется подключение к интернету.", "Кредиты", "Фанаты", "Победы", "Аккаунт", "Друзья", "Создать код", "Новый код", "Истёк", "Уведомления", "Музыка", "Эффекты", "Закрыть", "Сохранить"),
        AppLanguage("tr", "Türkçe", "Oyna", "Kariyer", "Garaj", "Çevrimiçi", "Ayarlar", "Dil", "İnternet bağlantısı gerekli.", "Kredi", "Hayran", "Galib.", "Hesap", "Arkadaşlar", "Kod oluştur", "Yeni kod", "Süresi doldu", "Bildirimler", "Müzik", "Efektler", "Kapat", "Kaydet"),
        AppLanguage("nl", "Nederlands", "Spelen", "Carrière", "Garage", "Online", "Instellingen", "Taal", "Internetverbinding vereist.", "Credits", "Fans", "Winst", "Account", "Vrienden", "Code maken", "Nieuwe code", "Verlopen", "Meldingen", "Muziek", "Geluidseffecten", "Sluiten", "Opslaan"),
        AppLanguage("pl", "Polski", "Graj", "Kariera", "Garaż", "Online", "Ustawienia", "Język", "Wymagane połączenie z internetem.", "Kredyty", "Fani", "Wygr.", "Konto", "Znajomi", "Generuj kod", "Nowy kod", "Wygasł", "Powiadomienia", "Muzyka", "Efekty", "Zamknij", "Zapisz"),
        AppLanguage("sv", "Svenska", "Spela", "Karriär", "Garage", "Online", "Inställningar", "Språk", "Internetanslutning krävs.", "Krediter", "Fans", "Vinst", "Konto", "Vänner", "Skapa kod", "Ny kod", "Utgången", "Aviseringar", "Musik", "Ljudeffekter", "Stäng", "Spara"),
        AppLanguage("id", "Bahasa Indonesia", "Main", "Karier", "Garasi", "Online", "Pengaturan", "Bahasa", "Koneksi internet diperlukan.", "Kredit", "Penggemar", "Menang", "Akun", "Teman", "Buat kode", "Kode baru", "Kedaluwarsa", "Notifikasi", "Musik", "Efek suara", "Tutup", "Simpan"),
        AppLanguage("vi", "Tiếng Việt", "Chơi", "Sự nghiệp", "Nhà xe", "Trực tuyến", "Cài đặt", "Ngôn ngữ", "Cần kết nối internet.", "Tín dụng", "Fan", "Thắng", "Tài khoản", "Bạn bè", "Tạo mã", "Mã mới", "Hết hạn", "Thông báo", "Nhạc", "Hiệu ứng", "Đóng", "Lưu"),
        AppLanguage("sw", "Kiswahili", "Cheza", "Kazi", "Gereji", "Mtandaoni", "Mipangilio", "Lugha", "Muunganisho wa intaneti unahitajika.", "Salio", "Mashabiki", "Ushindi", "Akaunti", "Marafiki", "Tengeneza msimbo", "Msimbo mpya", "Umeisha", "Arifa", "Muziki", "Sauti", "Funga", "Hifadhi"),
        AppLanguage("ro", "Română", "Joacă", "Carieră", "Garaj", "Online", "Setări", "Limbă", "Este necesară conexiunea la internet.", "Credite", "Fani", "Vict.", "Cont", "Prieteni", "Generează cod", "Cod nou", "Expirat", "Notificări", "Muzică", "Efecte", "Închide", "Salvează")
    )

    fun detectDeviceLanguageCode(): String {
        val sysLang = Locale.getDefault().language.lowercase(Locale.ROOT)
        return supportedLanguages.firstOrNull { it.code == sysLang }?.code ?: "en"
    }

    /**
     * Checks if the phone's system language changed since the last check.
     * If it changed, automatically updates the saved app language to match the phone!
     */
    fun syncWithSystemLanguage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val sysLang = detectDeviceLanguageCode()
        val lastSys = prefs.getString(KEY_LAST_SYSTEM_LANG, null)
        if (lastSys == null || lastSys != sysLang) {
            prefs.edit()
                .putString(KEY_LAST_SYSTEM_LANG, sysLang)
                .putString(KEY_LANG, sysLang)
                .apply()
            return sysLang
        }
        val saved = prefs.getString(KEY_LANG, null)
        return if (saved != null && supportedLanguages.any { it.code == saved }) saved else sysLang
    }

    fun getSavedLanguageCode(context: Context): String = syncWithSystemLanguage(context)

    fun saveLanguageCode(context: Context, code: String) {
        val valid = supportedLanguages.firstOrNull { it.code == code }?.code ?: detectDeviceLanguageCode()
        val sysLang = detectDeviceLanguageCode()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, valid)
            .putString(KEY_LAST_SYSTEM_LANG, sysLang)
            .apply()
    }

    fun byCode(code: String): AppLanguage =
        supportedLanguages.firstOrNull { it.code == code }
            ?: supportedLanguages.firstOrNull { it.code == detectDeviceLanguageCode() }
            ?: supportedLanguages.first()
}
