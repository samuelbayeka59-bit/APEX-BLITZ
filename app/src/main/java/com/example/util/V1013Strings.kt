package com.example.util

/**
 * Localized strings for 1.0.1.3 features across all 20 supported languages.
 */
data class V1013Text(
    val eliminationLabel: String,
    val eliminationNextIn: String,
    val eliminatedBanner: String,
    val lastSurvivor: String,
    val continueCountdownFmt: String,
    val waitingRacers: String,
    val texturesTab: String,
    val freeTextureBadge: String,
    val searchDriverHint: String,
    val driverNotFound: String,
    val settingsTitle: String,
    val settingsAudio: String,
    val settingsControls: String,
    val settingsGraphics: String,
    val settingsNotifications: String,
    val settingsLanguage: String,
    val settingsAccount: String,
    val settingsLegal: String,
    val privacyPolicy: String,
    val termsOfUse: String,
    val dataDeletion: String,
    val contactUs: String,
    val officialWebsite: String,
    val websiteNotConfigured: String,
    val siteLanguageNote: String,
    val versionLabel: String,
    val inviteReceivedTitle: String,
    val inviteJoin: String,
    val inviteDecline: String,
    val onlineStickerMsg: String
)

object V1013Strings {
    fun emailUsLabel(langCode: String): String = when (langCode.lowercase().take(2)) {
        "fr" -> "Nous contacter"
        "es" -> "Escríbenos"
        "pt" -> "Fale conosco"
        "de" -> "Kontakt per E-Mail"
        "it" -> "Scrivici"
        "nl" -> "Mail ons"
        "ru" -> "Написать нам"
        "ar" -> "راسلنا"
        "tr" -> "Bize ulaşın"
        "hi" -> "हमें ईमेल करें"
        "ja" -> "メールでのお問い合わせ"
        "ko" -> "이메일 문의"
        "zh" -> "联系我们"
        "id" -> "Hubungi kami"
        "vi" -> "Liên hệ email"
        "th" -> "ติดต่อเรา"
        "pl" -> "Napisz do nas"
        "sv" -> "Mejla oss"
        "uk" -> "Написати нам"
        else -> "Contact Us"
    }

    fun tattooHeaderLabel(langCode: String): String = when (langCode.lowercase().take(2)) {
        "fr" -> "Tatouages & Motifs"
        "es" -> "Tatuajes y Diseños"
        "pt" -> "Tatuagens e Adesivos"
        "de" -> "Tattoos & Dekore"
        "it" -> "Tatuaggi e Grafiche"
        "nl" -> "Tattoos & Stickers"
        "ru" -> "Тату и узоры"
        "ar" -> "الوشوم والرسوم"
        "tr" -> "Dövmeler ve Motifler"
        "hi" -> "टैटू और डिज़ाइन"
        "ja" -> "タトゥー＆デカール"
        "ko" -> "타투 & 데칼"
        "zh" -> "赛车纹身涂装"
        "id" -> "Tato & Grafis"
        "vi" -> "Hình xăm xe"
        "sw" -> "Tatoo na Nakshi"
        "pl" -> "Tatuaże i wzory"
        "sv" -> "Tatueringar & motiv"
        "ro" -> "Tatuaje și grafică"
        else -> "Tattoos & Decals"
    }

    data class LegalConsentText(
        val prefix: String,
        val privacy: String,
        val andWord: String,
        val terms: String,
        val suffix: String,
        val mustAcceptError: String
    )

    fun legalConsent(langCode: String): LegalConsentText = when (langCode.lowercase().take(2)) {
        "fr" -> LegalConsentText(
            prefix = "J'ai lu et j'accepte la ",
            privacy = "Politique de confidentialité",
            andWord = " et les ",
            terms = "Conditions d'utilisation",
            suffix = ".",
            mustAcceptError = "Veuillez accepter la politique de confidentialité et les conditions d'utilisation pour continuer."
        )
        "es" -> LegalConsentText(
            prefix = "He leído y acepto la ",
            privacy = "Política de privacidad",
            andWord = " y los ",
            terms = "Términos de uso",
            suffix = ".",
            mustAcceptError = "Debes aceptar la política de privacidad y los términos de uso para continuar."
        )
        "pt" -> LegalConsentText(
            prefix = "Li e aceito a ",
            privacy = "Política de Privacidade",
            andWord = " e os ",
            terms = "Termos de Uso",
            suffix = ".",
            mustAcceptError = "Aceite a política de privacidade e os termos de uso para continuar."
        )
        "de" -> LegalConsentText(
            prefix = "Ich akzeptiere die ",
            privacy = "Datenschutzerklärung",
            andWord = " und die ",
            terms = "Nutzungsbedingungen",
            suffix = ".",
            mustAcceptError = "Bitte akzeptiere die Datenschutzerklärung und Nutzungsbedingungen, um fortzufahren."
        )
        "it" -> LegalConsentText(
            prefix = "Ho letto e accetto la ",
            privacy = "Privacy Policy",
            andWord = " e i ",
            terms = "Termini di utilizzo",
            suffix = ".",
            mustAcceptError = "Accetta la privacy policy e i termini di utilizzo per continuare."
        )
        "ar" -> LegalConsentText(
            prefix = "لقد قرأت وأوافق على ",
            privacy = "سياسة الخصوصية",
            andWord = " و",
            terms = "شروط الاستخدام",
            suffix = ".",
            mustAcceptError = "يرجى الموافقة على سياسة الخصوصية وشروط الاستخدام للمتابعة."
        )
        "hi" -> LegalConsentText(
            prefix = "मैंने ",
            privacy = "गोपनीयता नीति",
            andWord = " और ",
            terms = "उपयोग की शर्तों",
            suffix = " को पढ़कर स्वीकार किया है।",
            mustAcceptError = "जारी रखने के लिए कृपया गोपनीयता नीति और उपयोग की शर्तों को स्वीकार करें।"
        )
        "zh" -> LegalConsentText(
            prefix = "我已阅读并同意",
            privacy = "隐私政策",
            andWord = "与",
            terms = "使用条款",
            suffix = "。",
            mustAcceptError = "请先同意隐私政策和使用条款后再继续。"
        )
        "ja" -> LegalConsentText(
            prefix = "",
            privacy = "プライバシーポリシー",
            andWord = "および",
            terms = "利用規約",
            suffix = "に同意します。",
            mustAcceptError = "続行するにはプライバシーポリシーと利用規約に同意してください。"
        )
        "ko" -> LegalConsentText(
            prefix = "",
            privacy = "개인정보 처리방침",
            andWord = " 및 ",
            terms = "이용약관",
            suffix = "에 동의합니다.",
            mustAcceptError = "계속하려면 개인정보 처리방침 및 이용약관에 동의해 주세요."
        )
        "ru" -> LegalConsentText(
            prefix = "Я принимаю ",
            privacy = "Политику конфиденциальности",
            andWord = " и ",
            terms = "Условия использования",
            suffix = ".",
            mustAcceptError = "Примите политику конфиденциальности и условия использования, чтобы продолжить."
        )
        "tr" -> LegalConsentText(
            prefix = "",
            privacy = "Gizlilik Politikası",
            andWord = " ve ",
            terms = "Kullanım Koşullarını",
            suffix = " kabul ediyorum.",
            mustAcceptError = "Devam etmek için gizlilik politikasını ve kullanım koşullarını kabul edin."
        )
        "nl" -> LegalConsentText(
            prefix = "Ik ga akkoord met het ",
            privacy = "Privacybeleid",
            andWord = " en de ",
            terms = "Gebruiksvoorwaarden",
            suffix = ".",
            mustAcceptError = "Accepteer het privacybeleid en de gebruiksvoorwaarden om door te gaan."
        )
        "pl" -> LegalConsentText(
            prefix = "Akceptuję ",
            privacy = "Politykę prywatności",
            andWord = " oraz ",
            terms = "Regulamin",
            suffix = ".",
            mustAcceptError = "Zaakceptuj politykę prywatności i regulamin, aby kontynuować."
        )
        "sv" -> LegalConsentText(
            prefix = "Jag godkänner ",
            privacy = "Integritetspolicyn",
            andWord = " och ",
            terms = "Användarvillkoren",
            suffix = ".",
            mustAcceptError = "Godkänn integritetspolicyn och användarvillkoren för att fortsätta."
        )
        "id" -> LegalConsentText(
            prefix = "Saya menyetujui ",
            privacy = "Kebijakan Privasi",
            andWord = " dan ",
            terms = "Syarat Penggunaan",
            suffix = ".",
            mustAcceptError = "Harap setujui kebijakan privasi dan syarat penggunaan untuk melanjutkan."
        )
        "vi" -> LegalConsentText(
            prefix = "Tôi đồng ý với ",
            privacy = "Chính sách bảo mật",
            andWord = " và ",
            terms = "Điều khoản sử dụng",
            suffix = ".",
            mustAcceptError = "Vui lòng đồng ý chính sách bảo mật và điều khoản sử dụng để tiếp tục."
        )
        "sw" -> LegalConsentText(
            prefix = "Ninakubali ",
            privacy = "Sera ya Faragha",
            andWord = " na ",
            terms = "Masharti ya Matumizi",
            suffix = ".",
            mustAcceptError = "Tafadhali kubali sera ya faragha na masharti ya matumizi ili kuendelea."
        )
        "ro" -> LegalConsentText(
            prefix = "Am citit și accept ",
            privacy = "Politica de confidențialitate",
            andWord = " și ",
            terms = "Termenii de utilizare",
            suffix = ".",
            mustAcceptError = "Acceptă politica de confidențialitate și termenii de utilizare pentru a continua."
        )
        else -> LegalConsentText(
            prefix = "I have read and agree to the ",
            privacy = "Privacy Policy",
            andWord = " and ",
            terms = "Terms of Use",
            suffix = ".",
            mustAcceptError = "Please accept the Privacy Policy and Terms of Use to continue."
        )
    }

    fun forLang(langCode: String): V1013Text = when (langCode.lowercase().take(2)) {
        "fr" -> V1013Text(
            eliminationLabel = "ÉLIMINATION",
            eliminationNextIn = "Prochain K.O.",
            eliminatedBanner = "ÉLIMINÉ !",
            lastSurvivor = "DERNIER SURVIVANT",
            continueCountdownFmt = "Continuer (%ds)",
            waitingRacers = "En attente des pilotes en course…",
            texturesTab = "Textures",
            freeTextureBadge = "GRATUIT • 50",
            searchDriverHint = "Rechercher un pseudo…",
            driverNotFound = "Aucun pilote trouvé",
            settingsTitle = "PARAMÈTRES",
            settingsAudio = "Audio & Musique",
            settingsControls = "Commandes de conduite",
            settingsGraphics = "Qualité graphique",
            settingsNotifications = "Notifications",
            settingsLanguage = "Langue du jeu (auto téléphone)",
            settingsAccount = "Compte & Sauvegarde cloud",
            settingsLegal = "Informations légales & Site",
            privacyPolicy = "Politique de confidentialité",
            termsOfUse = "Conditions générales d'utilisation",
            dataDeletion = "Suppression de données",
            contactUs = "Contacts & Support",
            officialWebsite = "Site officiel du jeu",
            websiteNotConfigured = "Hébergez le dossier /site sur Cloudflare Pages via GitHub puis renseignez votre URL officielle.",
            siteLanguageNote = "Pages web disponibles en anglais et français.",
            versionLabel = "Version",
            inviteReceivedTitle = "INVITATION D'AMI",
            inviteJoin = "Rejoindre",
            inviteDecline = "Refuser",
            onlineStickerMsg = "Sticker envoyé !"
        )
        "es" -> V1013Text(
            "ELIMINACIÓN", "Próximo K.O.", "¡ELIMINADO!", "ÚLTIMO SUPERVIVIENTE",
            "Continuar (%ds)", "Esperando a los pilotos…", "Texturas", "GRATIS • 50",
            "Buscar piloto…", "Ningún piloto encontrado", "AJUSTES", "Audio y Música",
            "Controles", "Gráficos", "Notificaciones", "Idioma (auto del móvil)",
            "Cuenta y Nube", "Legal y Web", "Política de privacidad", "Términos de uso",
            "Eliminación de datos", "Contacto y Soporte", "Sitio web oficial",
            "Publica /site en Cloudflare Pages desde GitHub y añade tu URL oficial.",
            "Páginas legales en inglés y francés.", "Versión", "INVITACIÓN DE AMIGO",
            "Unirse", "Rechazar", "¡Sticker enviado!"
        )
        "pt" -> V1013Text(
            "ELIMINAÇÃO", "Próximo K.O.", "ELIMINADO!", "ÚLTIMO SOBREVIVENTE",
            "Continuar (%ds)", "Aguardando pilotos…", "Texturas", "GRÁTIS • 50",
            "Buscar piloto…", "Piloto não encontrado", "CONFIGURAÇÕES", "Áudio e Música",
            "Controles", "Gráficos", "Notificações", "Idioma (auto do celular)",
            "Conta e Nuvem", "Legal e Site", "Política de Privacidade", "Termos de Uso",
            "Exclusão de dados", "Contato e Suporte", "Site oficial",
            "Publique /site no Cloudflare Pages via GitHub e defina sua URL oficial.",
            "Páginas legais em inglês e francês.", "Versão", "CONVITE DE AMIGO",
            "Entrar", "Recusar", "Sticker enviado!"
        )
        "de" -> V1013Text(
            "ELIMINIERUNG", "Nächstes K.O.", "ELIMINIERT!", "LETZTER ÜBERLEBENDER",
            "Weiter (%ds)", "Warte auf Fahrer…", "Texturen", "GRATIS • 50",
            "Fahrer suchen…", "Kein Fahrer gefunden", "EINSTELLUNGEN", "Audio & Musik",
            "Steuerung", "Grafik", "Benachrichtigungen", "Sprache (System-Auto)",
            "Konto & Cloud", "Rechtliches & Website", "Datenschutz", "Nutzungsbedingungen",
            "Datenlöschung", "Kontakt & Support", "Offizielle Website",
            "Veröffentliche /site über GitHub auf Cloudflare Pages und trage deine URL ein.",
            "Rechtsseiten auf Englisch & Französisch.", "Version", "FREUNDES-EINLADUNG",
            "Beitreten", "Ablehnen", "Sticker gesendet!"
        )
        "it" -> V1013Text(
            "ELIMINAZIONE", "Prossimo K.O.", "ELIMINATO!", "ULTIMO SOPRAVVISSUTO",
            "Continua (%ds)", "In attesa dei piloti…", "Texture", "GRATIS • 50",
            "Cerca pilota…", "Pilota non trovato", "IMPOSTAZIONI", "Audio e Musica",
            "Comandi", "Grafica", "Notifiche", "Lingua (auto telefono)",
            "Account e Cloud", "Note legali e Sito", "Privacy Policy", "Termini di utilizzo",
            "Eliminazione dati", "Contatti e Supporto", "Sito ufficiale",
            "Pubblica /site su Cloudflare Pages via GitHub e inserisci l'URL ufficiale.",
            "Pagine legali in inglese e francese.", "Versione", "INVITO AMICO",
            "Entra", "Rifiuta", "Sticker inviato!"
        )
        "ar" -> V1013Text(
            "إقصاء", "الإقصاء التالي", "تم الإقصاء!", "آخر ناجٍ",
            "متابعة (%ds)", "بانتظار السائقين…", "التصاميم", "مجاني • 50",
            "ابحث عن اسم…", "لم يُعثر على لاعب", "الإعدادات", "الصوت والموسيقى",
            "أدوات التحكم", "الرسوميات", "الإشعارات", "اللغة (تلقائي)",
            "الحساب والسحابة", "القانوني والموقع", "سياسة الخصوصية", "شروط الاستخدام",
            "حذف البيانات", "التواصل والدعم", "الموقع الرسمي",
            "ارفع مجلد /site إلى Cloudflare Pages عبر GitHub وأضف الرابط الرسمي.",
            "الصفحات القانونية بالإنجليزية والفرنسية.", "الإصدار", "دعوة صديق",
            "انضمام", "رفض", "تم إرسال ملصق!"
        )
        "hi" -> V1013Text(
            "एलिमिनेशन", "अगला नॉकआउट", "बाहर!", "अंतिम विजेता",
            "जारी रखें (%ds)", "बाकी ड्राइवरों का इंतज़ार…", "टेक्सचर", "मुफ़्त • 50",
            "ड्राइवर खोजें…", "कोई ड्राइवर नहीं मिला", "सेटिंग्स", "ऑडियो और संगीत",
            "कंट्रोल्स", "ग्राफ़िक्स", "सूचनाएं", "भाषा (ऑटो फ़ोन)",
            "खाता और क्लाउड", "कानूनी और वेबसाइट", "गोपनीयता नीति", "उपयोग की शर्तें",
            "डेटा हटाना", "संपर्क और सहायता", "आधिकारिक वेबसाइट",
            "GitHub से Cloudflare Pages पर /site होस्ट करें और आधिकारिक URL जोड़ें।",
            "कानूनी पेज अंग्रेज़ी और फ़्रेंच में हैं।", "संस्करण", "दोस्त का निमंत्रण",
            "शामिल हों", "अस्वीकार", "स्टिकर भेजा गया!"
        )
        "zh" -> V1013Text(
            "淘汰赛", "下次淘汰", "已被淘汰！", "最后幸存者",
            "继续 (%ds)", "等待其他车手完赛…", "涂装纹理", "免费 • 50",
            "搜索车手昵称…", "未找到车手", "设置", "音效与音乐",
            "驾驶操控", "画质", "通知", "语言（跟随系统）",
            "账号与云存档", "法律信息与官网", "隐私政策", "使用条款",
            "数据删除", "联系与支持", "官方网站",
            "请通过 GitHub 将 /site 部署至 Cloudflare Pages 并填入正式网址。",
            "法律页面提供英文与法文版本。", "版本", "好友邀请",
            "加入", "拒绝", "已发送贴纸！"
        )
        "ja" -> V1013Text(
            "エリミネーション", "次の脱落", "脱落！", "最後の生存者",
            "続ける (%ds)", "他ドライバーの完走待ち…", "テクスチャ", "無料 • 50",
            "ドライバーを検索…", "該当なし", "設定", "オーディオ",
            "操作方法", "グラフィック", "通知", "言語（端末自動）",
            "アカウント＆クラウド", "法的情報・サイト", "プライバシーポリシー", "利用規約",
            "データ削除", "お問い合わせ", "公式サイト",
            "GitHub経由で/siteをCloudflare Pagesに公開しURLを設定してください。",
            "法的ページは英語・フランス語対応。", "バージョン", "フレンド招待",
            "参加", "辞退", "ステッカー送信！"
        )
        "ko" -> V1013Text(
            "엘리미네이션", "다음 탈락", "탈락!", "최후의 생존자",
            "계속 (%ds)", "다른 드라이버 완주 대기…", "텍스처", "무료 • 50",
            "닉네임 검색…", "검색 결과 없음", "설정", "오디오 및 음악",
            "조작 설정", "그래픽", "알림", "언어 (기기 자동)",
            "계정 및 클라우드", "법적 정보 및 웹사이트", "개인정보 처리방침", "이용약관",
            "데이터 삭제", "문의 및 지원", "공식 웹사이트",
            "GitHub를 통해 /site를 Cloudflare Pages에 배포한 뒤 공식 URL을 입력하세요.",
            "법적 페이지는 영어·프랑스어로 제공됩니다.", "버전", "친구 초대",
            "참가", "거절", "스티커 전송!"
        )
        "ru" -> V1013Text(
            "ВЫБЫВАНИЕ", "След. K.O.", "ВЫБЫЛ!", "ПОСЛЕДНИЙ ВЫЖИВШИЙ",
            "Далее (%ds)", "Ожидаем других гонщиков…", "Текстуры", "БЕСПЛАТНО • 50",
            "Поиск пилота…", "Пилот не найден", "НАСТРОЙКИ", "Звук и музыка",
            "Управление", "Графика", "Уведомления", "Язык (авто система)",
            "Аккаунт и облако", "Правовая инфо и сайт", "Политика конфиденциальности", "Условия использования",
            "Удаление данных", "Контакты и поддержка", "Официальный сайт",
            "Опубликуйте /site на Cloudflare Pages через GitHub и укажите URL.",
            "Юридические страницы на английском и французском.", "Версия", "ПРИГЛАШЕНИЕ ОТ ДРУГА",
            "Войти", "Отклонить", "Стикер отправлен!"
        )
        "tr" -> V1013Text(
            "ELEME", "Sonraki K.O.", "ELENDİN!", "SON HAYATTA KALAN",
            "Devam (%ds)", "Diğer sürücüler bekleniyor…", "Dokular", "ÜCRETSİZ • 50",
            "Sürücü ara…", "Sürücü bulunamadı", "AYARLAR", "Ses ve Müzik",
            "Kontroller", "Grafikler", "Bildirimler", "Dil (otomatik)",
            "Hesap ve Bulut", "Yasal ve Site", "Gizlilik Politikası", "Kullanım Koşulları",
            "Veri Silme", "İletişim ve Destek", "Resmi Web Sitesi",
            "/site klasörünü GitHub ile Cloudflare Pages üzerinde yayınlayın ve URL ekleyin.",
            "Yasal sayfalar İngilizce ve Fransızcadır.", "Sürüm", "ARKADAŞ DAVETİ",
            "Katıl", "Reddet", "Çıkartma gönderildi!"
        )
        "nl" -> V1013Text(
            "ELIMINATIE", "Volgende K.O.", "GEËLIMINEERD!", "LAATSTE OVERLEVENDE",
            "Doorgaan (%ds)", "Wachten op coureurs…", "Texturen", "GRATIS • 50",
            "Zoek coureur…", "Geen coureur gevonden", "INSTELLINGEN", "Audio & Muziek",
            "Besturing", "Graphics", "Meldingen", "Taal (systeem-auto)",
            "Account & Cloud", "Juridisch & Site", "Privacybeleid", "Gebruiksvoorwaarden",
            "Gegevens verwijderen", "Contact & Support", "Officiële website",
            "Host /site via GitHub op Cloudflare Pages en voeg je URL toe.",
            "Juridische pagina's in Engels en Frans.", "Versie", "VRIENDUITNODIGING",
            "Meedoen", "Weigeren", "Sticker verstuurd!"
        )
        "pl" -> V1013Text(
            "ELIMINACJA", "Kolejne K.O.", "WYELIMINOWANY!", "OSTATNI OCALAŁY",
            "Dalej (%ds)", "Oczekiwanie na kierowców…", "Tekstury", "GRATIS • 50",
            "Szukaj kierowcy…", "Nie znaleziono", "USTAWIENIA", "Audio i muzyka",
            "Sterowanie", "Grafika", "Powiadomienia", "Język (auto system)",
            "Konto i chmura", "Prawo i strona", "Polityka prywatności", "Regulamin",
            "Usunięcie danych", "Kontakt i pomoc", "Oficjalna strona",
            "Opublikuj /site przez GitHub na Cloudflare Pages i dodaj adres URL.",
            "Strony prawne po angielsku i francusku.", "Wersja", "ZAPROSZENIE",
            "Dołącz", "Odrzuć", "Wysłano naklejkę!"
        )
        "sv" -> V1013Text(
            "UTSLAGNING", "Nästa K.O.", "UTSLAGEN!", "SISTA ÖVERLEVANDE",
            "Fortsätt (%ds)", "Väntar på förare…", "Texturer", "GRATIS • 50",
            "Sök förare…", "Ingen förare hittades", "INSTÄLLNINGAR", "Ljud & musik",
            "Kontroller", "Grafik", "Aviseringar", "Språk (auto)",
            "Konto & moln", "Juridik & webb", "Integritetspolicy", "Användarvillkor",
            "Radering av data", "Kontakt & support", "Officiell webbplats",
            "Publicera /site via GitHub på Cloudflare Pages och ange din URL.",
            "Juridiska sidor på engelska och franska.", "Version", "VÄNINBJUDAN",
            "Gå med", "Avböj", "Dekal skickad!"
        )
        "id" -> V1013Text(
            "ELIMINASI", "K.O. Berikutnya", "TERELIMINASI!", "PENYINTAS TERAKHIR",
            "Lanjut (%ds)", "Menunggu pembalap lain…", "Tekstur", "GRATIS • 50",
            "Cari nama…", "Pembalap tidak ditemukan", "PENGATURAN", "Audio & Musik",
            "Kontrol", "Grafis", "Notifikasi", "Bahasa (otomatis)",
            "Akun & Cloud", "Legal & Situs", "Kebijakan Privasi", "Syarat Penggunaan",
            "Hapus Data", "Kontak & Dukungan", "Situs Resmi",
            "Deploy /site melalui GitHub ke Cloudflare Pages lalu isi URL resmi.",
            "Halaman legal tersedia dalam Inggris & Prancis.", "Versi", "UNDANGAN TEMAN",
            "Gabung", "Tolak", "Stiker terkirim!"
        )
        "vi" -> V1013Text(
            "LOẠI TRỰC TIẾP", "K.O. tiếp", "BỊ LOẠI!", "NGƯỜI CUỐI CÙNG",
            "Tiếp tục (%ds)", "Đang chờ các tay đua…", "Hoa văn", "MIỄN PHÍ • 50",
            "Tìm tay đua…", "Không tìm thấy", "CÀI ĐẶT", "Âm thanh & Nhạc",
            "Điều khiển", "Đồ họa", "Thông báo", "Ngôn ngữ (tự động)",
            "Tài khoản & Đám mây", "Pháp lý & Trang web", "Chính sách bảo mật", "Điều khoản sử dụng",
            "Xóa dữ liệu", "Liên hệ & Hỗ trợ", "Trang web chính thức",
            "Triển khai /site từ GitHub lên Cloudflare Pages rồi thêm URL chính thức.",
            "Trang pháp lý bằng tiếng Anh và tiếng Pháp.", "Phiên bản", "LỜI MỜI BẠN BÈ",
            "Tham gia", "Từ chối", "Đã gửi nhãn dán!"
        )
        "sw" -> V1013Text(
            "MTOANO", "K.O. Ijayo", "UMETOLEWA!", "MSHINDI WA MWISHO",
            "Endelea (%ds)", "Inasubiri madereva…", "Nakshi", "BURE • 50",
            "Tafuta jina…", "Hakuna dereva", "MIPANGILIO", "Sauti & Muziki",
            "Udhibiti", "Michoro", "Arifa", "Lugha (otomatiki)",
            "Akaunti & Wingu", "Sheria & Tovuti", "Sera ya Faragha", "Masharti ya Matumizi",
            "Futa Data", "Wasiliana Nasi", "Tovuti Rasmi",
            "Weka /site kwenye Cloudflare Pages kupitia GitHub kisha ongeza URL rasmi.",
            "Kurasa za kisheria ni kwa Kiingereza na Kifaransa.", "Toleo", "MWALIKO WA RAFIKI",
            "Jiunge", "Kataa", "Stika imetumwa!"
        )
        "ro" -> V1013Text(
            "ELIMINARE", "Următorul K.O.", "ELIMINAT!", "ULTIMUL SUPRAVIEȚUITOR",
            "Continuă (%ds)", "Se așteaptă ceilalți piloți…", "Texturi", "GRATUIT • 50",
            "Caută pilot…", "Niciun pilot găsit", "SETĂRI", "Audio și muzică",
            "Controale", "Grafică", "Notificări", "Limbă (auto telefon)",
            "Cont și cloud", "Legal și site", "Politica de confidențialitate", "Termeni de utilizare",
            "Ștergerea datelor", "Contact și suport", "Site oficial",
            "Publică /site prin GitHub pe Cloudflare Pages și adaugă URL-ul oficial.",
            "Paginile legale sunt în engleză și franceză.", "Versiune", "INVITAȚIE PRIETEN",
            "Alătură-te", "Refuză", "Sticker trimis!"
        )
        else -> V1013Text(
            eliminationLabel = "ELIMINATION",
            eliminationNextIn = "Next K.O.",
            eliminatedBanner = "ELIMINATED!",
            lastSurvivor = "LAST SURVIVOR",
            continueCountdownFmt = "Continue (%ds)",
            waitingRacers = "Waiting for racers to finish…",
            texturesTab = "Textures",
            freeTextureBadge = "FREE • 50",
            searchDriverHint = "Search username…",
            driverNotFound = "No driver found",
            settingsTitle = "SETTINGS",
            settingsAudio = "Audio & Music",
            settingsControls = "Driving Controls",
            settingsGraphics = "Graphics Quality",
            settingsNotifications = "Notifications",
            settingsLanguage = "Language (auto phone)",
            settingsAccount = "Account & Cloud Save",
            settingsLegal = "Legal & Website",
            privacyPolicy = "Privacy Policy",
            termsOfUse = "Terms of Use",
            dataDeletion = "Data Deletion",
            contactUs = "Contact & Support",
            officialWebsite = "Official Game Website",
            websiteNotConfigured = "Host the /site folder on Cloudflare Pages via GitHub, then paste your official URL.",
            siteLanguageNote = "Legal web pages are provided in English & French.",
            versionLabel = "Version",
            inviteReceivedTitle = "FRIEND INVITE",
            inviteJoin = "Join",
            inviteDecline = "Decline",
            onlineStickerMsg = "Sticker sent!"
        )
    }
}
