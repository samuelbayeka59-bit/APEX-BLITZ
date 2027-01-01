package com.example.util

/**
 * Additional localized UI copy for Auth, Splash, Home ticker, and Friend code notices
 * covering all 20 supported languages in [AppLocale.supportedLanguages].
 */
object ExtraUiStrings {

    fun authBadgePowers(lang: String): String = when (lang.lowercase()) {
        "en" -> "15 Powers"; "es" -> "15 Poderes"; "pt" -> "15 Poderes"; "de" -> "15 Kräfte"
        "it" -> "15 Poteri"; "ar" -> "15 قدرة"; "hi" -> "15 शक्तियाँ"; "zh" -> "15 种道具"
        "ja" -> "15種パワー"; "ko" -> "15종 파워"; "ru" -> "15 сил"; "tr" -> "15 Güç"
        "nl" -> "15 Krachten"; "pl" -> "15 Mocy"; "sv" -> "15 Krafter"; "id" -> "15 Kekuatan"
        "vi" -> "15 Kỹ năng"; "sw" -> "Nguvu 15"; "ro" -> "15 Puteri"
        else -> "15 Pouvoirs"
    }

    fun authBadgeGarage(lang: String): String = when (lang.lowercase()) {
        "en" -> "3D Garage"; "es" -> "Garaje 3D"; "pt" -> "Garagem 3D"; "de" -> "3D-Garage"
        "it" -> "Garage 3D"; "ar" -> "مرآب 3D"; "hi" -> "3D गैराज"; "zh" -> "3D 车库"
        "ja" -> "3Dガレージ"; "ko" -> "3D 차고"; "ru" -> "3D Гараж"; "tr" -> "3B Garaj"
        "nl" -> "3D Garage"; "pl" -> "Garaż 3D"; "sv" -> "3D Garage"; "id" -> "Garasi 3D"
        "vi" -> "Nhà xe 3D"; "sw" -> "Gereji 3D"; "ro" -> "Garaj 3D"
        else -> "Garage 3D"
    }

    fun authCreateHeading(lang: String): String = when (lang.lowercase()) {
        "en" -> "New Nexus Driver"; "es" -> "Nuevo Piloto Nexus"; "pt" -> "Novo Piloto Nexus"; "de" -> "Neuer Nexus-Fahrer"
        "it" -> "Nuovo Pilota Nexus"; "ar" -> "سائق Nexus جديد"; "hi" -> "नया Nexus ड्राइवर"; "zh" -> "新 Nexus 车手"
        "ja" -> "新規Nexusドライバー"; "ko" -> "신규 Nexus 드라이버"; "ru" -> "Новый пилот Nexus"; "tr" -> "Yeni Nexus Pilotu"
        "nl" -> "Nieuwe Nexus-coureur"; "pl" -> "Nowy kierowca Nexus"; "sv" -> "Ny Nexus-förare"; "id" -> "Pembalap Nexus Baru"
        "vi" -> "Tay đua Nexus mới"; "sw" -> "Dereva Mpya wa Nexus"; "ro" -> "Pilot Nexus Nou"
        else -> "Nouveau Pilote Nexus"
    }

    fun authCreateBody(lang: String): String = when (lang.lowercase()) {
        "en" -> "Choose your driver name then select your verified email to join Nexus."
        "es" -> "Elige tu apodo y selecciona tu correo verificado para unirte a Nexus."
        "pt" -> "Escolhe o teu nome e seleciona o teu e-mail verificado para entrares no Nexus."
        "de" -> "Wähle deinen Fahrernamen und dann deine verifizierte E-Mail, um Nexus beizutreten."
        "it" -> "Scegli il tuo nome e seleziona la tua email verificata per unirti a Nexus."
        "ar" -> "اختر اسمك ثم اختر بريدك الإلكتروني الموثّق للانضمام إلى Nexus."
        "hi" -> "अपना नाम चुनें और Nexus से जुड़ने के लिए अपना सत्यापित ईमेल चुनें।"
        "zh" -> "输入车手昵称，然后选择已验证的邮箱加入 Nexus。"
        "ja" -> "ドライバー名を入力し、認証済みメールを選択してNexusに参加してください。"
        "ko" -> "드라이버 이름을 입력한 뒤 인증된 이메일을 선택해 Nexus에 가입하세요."
        "ru" -> "Введите имя пилота и выберите подтверждённую почту, чтобы присоединиться к Nexus."
        "tr" -> "Sürücü adını seç, ardından Nexus'a katılmak için doğrulanmış e-postanı seç."
        "nl" -> "Kies je naam en selecteer je geverifieerde e-mail om lid te worden van Nexus."
        "pl" -> "Wybierz nick i zweryfikowany e-mail, aby dołączyć do Nexus."
        "sv" -> "Välj ditt namn och sedan din verifierade e-post för att gå med i Nexus."
        "id" -> "Pilih nama pembalap lalu pilih email terverifikasi untuk bergabung ke Nexus."
        "vi" -> "Chọn tên tay đua rồi chọn email đã xác minh để tham gia Nexus."
        "sw" -> "Chagua jina lako kisha chagua barua pepe iliyothibitishwa kujiunga na Nexus."
        "ro" -> "Alege numele și apoi selectează adresa de email verificată pentru a intra în Nexus."
        else -> "Choisissez votre pseudo puis sélectionnez votre adresse e-mail vérifiée pour rejoindre Nexus."
    }

    fun authLoginHeading(lang: String): String = when (lang.lowercase()) {
        "en" -> "Nexus Member Sign In"; "es" -> "Acceso Miembro Nexus"; "pt" -> "Acesso Membro Nexus"; "de" -> "Nexus-Mitgliedsanmeldung"
        "it" -> "Accesso Membro Nexus"; "ar" -> "دخول أعضاء Nexus"; "hi" -> "Nexus सदस्य साइन इन"; "zh" -> "Nexus 会员登录"
        "ja" -> "Nexusメンバーログイン"; "ko" -> "Nexus 회원 로그인"; "ru" -> "Вход участника Nexus"; "tr" -> "Nexus Üye Girişi"
        "nl" -> "Nexus-lid Inloggen"; "pl" -> "Logowanie Nexus"; "sv" -> "Nexus-medlem Inloggning"; "id" -> "Masuk Anggota Nexus"
        "vi" -> "Đăng nhập thành viên Nexus"; "sw" -> "Ingia Mwanachama Nexus"; "ro" -> "Autentificare Membru Nexus"
        else -> "Connexion Membre Nexus"
    }

    fun authLoginBody(lang: String): String = when (lang.lowercase()) {
        "en" -> "Tap below and choose your Nexus email. Your Apex Blitz saves are synced securely in the cloud."
        "es" -> "Pulsa abajo y elige tu correo Nexus. Tus datos de Apex Blitz se guardan de forma segura en la nube."
        "pt" -> "Toca abaixo e escolhe o teu e-mail Nexus. O teu progresso é sincronizado na cloud."
        "de" -> "Tippe unten und wähle deine Nexus-E-Mail. Deine Spielstände werden sicher in der Cloud synchronisiert."
        "it" -> "Tocca sotto e scegli la tua email Nexus. I salvataggi sono sincronizzati in sicurezza nel cloud."
        "ar" -> "اضغط أدناه واختر بريد Nexus الخاص بك لمزامنة حفظ Apex Blitz بأمان."
        "hi" -> "नीचे टैप करें और अपना Nexus ईमेल चुनें। आपकी प्रगति क्लाउड में सुरक्षित सिंक होगी।"
        "zh" -> "点击下方并选择你的 Nexus 邮箱，Apex Blitz 存档将在云端安全同步。"
        "ja" -> "下をタップしてNexusメールを選択してください。セーブデータは安全に同期されます。"
        "ko" -> "아래를 눌러 Nexus 이메일을 선택하세요. 저장 데이터가 클라우드에 안전하게 동기화됩니다."
        "ru" -> "Нажмите ниже и выберите почту Nexus. Ваши сохранения надёжно синхронизируются в облаке."
        "tr" -> "Aşağıya dokun ve Nexus e-postanı seç. Kayıtların bulutta güvenle eşitlenir."
        "nl" -> "Tik hieronder en kies je Nexus-e-mail. Je opslag wordt veilig in de cloud gesynchroniseerd."
        "pl" -> "Dotknij poniżej i wybierz e-mail Nexus. Zapisy są bezpiecznie synchronizowane w chmurze."
        "sv" -> "Tryck nedan och välj din Nexus-e-post. Dina sparningar synkas säkert i molnet."
        "id" -> "Ketuk di bawah dan pilih email Nexus. Simpananmu disinkronkan aman di cloud."
        "vi" -> "Nhấn bên dưới và chọn email Nexus. Dữ liệu Apex Blitz được đồng bộ an toàn trên đám mây."
        "sw" -> "Gusa hapa chini uchague barua pepe yako ya Nexus. Hifadhi zako zinasawazishwa salama."
        "ro" -> "Apasă mai jos și alege emailul Nexus. Salvările tale sunt sincronizate în siguranță în cloud."
        else -> "Appuyez ci-dessous et choisissez votre e-mail Nexus. Vos sauvegardes sont synchronisées dans le cloud."
    }

    fun authErrEnterName(lang: String): String = when (lang.lowercase()) {
        "en" -> "Please enter your Nexus name before continuing."
        "es" -> "Por favor introduce tu apodo Nexus antes de continuar."
        "pt" -> "Por favor insere o teu nome Nexus antes de continuar."
        "de" -> "Bitte gib zuerst deinen Nexus-Namen ein."
        "it" -> "Inserisci il tuo nome Nexus prima di continuare."
        "ar" -> "يرجى إدخال اسم Nexus قبل المتابعة."
        "hi" -> "आगे बढ़ने से पहले अपना Nexus नाम दर्ज करें।"
        "zh" -> "请先输入你的 Nexus 昵称。"
        "ja" -> "続行する前にNexus名を入力してください。"
        "ko" -> "계속하기 전에 Nexus 이름을 입력하세요."
        "ru" -> "Пожалуйста, введите имя Nexus перед продолжением."
        "tr" -> "Devam etmeden önce Nexus adını gir."
        "nl" -> "Vul eerst je Nexus-naam in."
        "pl" -> "Wpisz swój nick Nexus przed kontynuacją."
        "sv" -> "Ange ditt Nexus-namn innan du fortsätter."
        "id" -> "Masukkan nama Nexus sebelum melanjutkan."
        "vi" -> "Vui lòng nhập tên Nexus trước khi tiếp tục."
        "sw" -> "Tafadhali weka jina lako la Nexus kabla ya kuendelea."
        "ro" -> "Introdu numele Nexus înainte de a continua."
        else -> "Veuillez saisir votre pseudo Nexus avant de continuer."
    }

    fun authErrAlreadyExists(lang: String): String = when (lang.lowercase()) {
        "en" -> "This account already belongs to Nexus! Use the Sign in tab."
        "es" -> "¡Esta cuenta ya pertenece a Nexus! Usa la pestaña Iniciar sesión."
        "pt" -> "Esta conta já pertence ao Nexus! Usa o separador Entrar."
        "de" -> "Dieses Konto gehört bereits zu Nexus! Nutze den Tab Anmelden."
        "it" -> "Questo account appartiene già a Nexus! Usa la scheda Accedi."
        "ar" -> "هذا الحساب مسجّل بالفعل في Nexus! استخدم تبويب تسجيل الدخول."
        "hi" -> "यह खाता पहले से Nexus में है! साइन इन टैब का उपयोग करें।"
        "zh" -> "该账号已属于 Nexus！请切换到登录页。"
        "ja" -> "このアカウントは既にNexusに登録済みです。ログインをご利用ください。"
        "ko" -> "이미 Nexus에 등록된 계정입니다! 로그인 탭을 사용하세요."
        "ru" -> "Этот аккаунт уже в Nexus! Перейдите во вкладку Войти."
        "tr" -> "Bu hesap zaten Nexus'a ait! Giriş yap sekmesini kullan."
        "nl" -> "Dit account bestaat al in Nexus! Gebruik het tabblad Inloggen."
        "pl" -> "To konto już istnieje w Nexus! Użyj zakładki Zaloguj."
        "sv" -> "Detta konto finns redan i Nexus! Använd fliken Logga in."
        "id" -> "Akun ini sudah terdaftar di Nexus! Gunakan tab Masuk."
        "vi" -> "Tài khoản này đã có trong Nexus! Hãy dùng tab Đăng nhập."
        "sw" -> "Akaunti hii tayari ipo Nexus! Tumia kichupo cha Ingia."
        "ro" -> "Acest cont aparține deja Nexus! Folosește fila Autentificare."
        else -> "Ce compte appartient déjà à la famille Nexus ! Utilisez l'onglet Se connecter."
    }

    fun authErrUnexpected(lang: String): String = when (lang.lowercase()) {
        "en" -> "Unexpected error. Please try again."
        "es" -> "Error inesperado. Inténtalo de nuevo."
        "pt" -> "Erro inesperado. Tenta novamente."
        "de" -> "Unerwarteter Fehler. Bitte erneut versuchen."
        "it" -> "Errore imprevisto. Riprova."
        "ar" -> "خطأ غير متوقع. حاول مرة أخرى."
        "hi" -> "अप्रत्याशित त्रुटि। कृपया पुनः प्रयास करें।"
        "zh" -> "发生意外错误，请重试。"
        "ja" -> "予期しないエラーです。再試行してください。"
        "ko" -> "예기치 않은 오류가 발생했습니다. 다시 시도하세요."
        "ru" -> "Непредвиденная ошибка. Попробуйте снова."
        "tr" -> "Beklenmeyen hata. Lütfen tekrar dene."
        "nl" -> "Onverwachte fout. Probeer opnieuw."
        "pl" -> "Nieoczekiwany błąd. Spróbuj ponownie."
        "sv" -> "Oväntat fel. Försök igen."
        "id" -> "Terjadi kesalahan tak terduga. Coba lagi."
        "vi" -> "Lỗi không mong muốn. Vui lòng thử lại."
        "sw" -> "Hitilafu isiyotarajiwa. Jaribu tena."
        "ro" -> "Eroare neașteptată. Încearcă din nou."
        else -> "Erreur inattendue. Réessayez."
    }

    fun authErrNotFound(lang: String): String = when (lang.lowercase()) {
        "en" -> "No Nexus Account found for this email. Create one in the Create account tab."
        "es" -> "No se encontró ninguna Cuenta Nexus para este correo. Créala en la pestaña Crear cuenta."
        "pt" -> "Nenhuma Conta Nexus encontrada para este e-mail. Cria uma no separador Criar conta."
        "de" -> "Kein Nexus-Konto für diese E-Mail gefunden. Erstelle eines im Tab Konto erstellen."
        "it" -> "Nessun Account Nexus trovato per questa email. Creane uno nella scheda Crea account."
        "ar" -> "لم يتم العثور على حساب Nexus لهذا البريد. أنشئ حساباً جديداً."
        "hi" -> "इस ईमेल के लिए कोई Nexus खाता नहीं मिला। नया खाता बनाएं।"
        "zh" -> "未找到该邮箱对应的 Nexus 账号，请前往创建账号。"
        "ja" -> "このメールのNexusアカウントが見つかりません。新規作成してください。"
        "ko" -> "이 이메일의 Nexus 계정을 찾을 수 없습니다. 새 계정을 만드세요."
        "ru" -> "Аккаунт Nexus для этой почты не найден. Создайте новый."
        "tr" -> "Bu e-posta için Nexus hesabı bulunamadı. Hesap oluştur sekmesini kullan."
        "nl" -> "Geen Nexus-account gevonden voor dit e-mailadres. Maak er een aan."
        "pl" -> "Nie znaleziono konta Nexus dla tego e-maila. Utwórz nowe konto."
        "sv" -> "Inget Nexus-konto hittades för denna e-post. Skapa ett nytt konto."
        "id" -> "Akun Nexus tidak ditemukan untuk email ini. Buat akun baru."
        "vi" -> "Không tìm thấy tài khoản Nexus cho email này. Hãy tạo tài khoản mới."
        "sw" -> "Hakuna akaunti ya Nexus kwa barua pepe hii. Fungua akaunti mpya."
        "ro" -> "Nu s-a găsit niciun cont Nexus pentru acest email. Creează unul nou."
        else -> "Aucun Compte Nexus trouvé pour cette adresse. Créez votre compte dans l'onglet Créer un compte."
    }

    fun friendCodeExpiryNote(lang: String): String = when (lang.lowercase()) {
        "en" -> "Each code is unique and expires after 5 minutes."
        "es" -> "Cada código es único y expira en 5 minutos."
        "pt" -> "Cada código é único e expira após 5 minutos."
        "de" -> "Jeder Code ist einzigartig und läuft nach 5 Minuten ab."
        "it" -> "Ogni codice è unico e scade dopo 5 minuti."
        "ar" -> "كل رمز فريد وتنتهي صلاحيته بعد 5 دقائق."
        "hi" -> "प्रत्येक कोड अद्वितीय है और 5 मिनट बाद समाप्त होता है।"
        "zh" -> "每个代码唯一，5分钟后自动过期。"
        "ja" -> "各コードは固有で、5分後に期限切れになります。"
        "ko" -> "각 코드는 고유하며 5분 후 만료됩니다."
        "ru" -> "Каждый код уникален и действует 5 минут."
        "tr" -> "Her kod benzersizdir ve 5 dakika sonra sona erer."
        "nl" -> "Elke code is uniek en verloopt na 5 minuten."
        "pl" -> "Każdy kod jest unikalny i wygasa po 5 minutach."
        "sv" -> "Varje kod är unik och löper ut efter 5 minuter."
        "id" -> "Setiap kode unik dan kedaluwarsa dalam 5 menit."
        "vi" -> "Mỗi mã là duy nhất và hết hạn sau 5 phút."
        "sw" -> "Kila msimbo ni wa kipekee na unaisha baada ya dakika 5."
        "ro" -> "Fiecare cod este unic și expiră după 5 minute."
        else -> "Chaque code est unique et expire automatiquement après 5 minutes."
    }

    fun trackBadgeWord(lang: String): String = when (lang.lowercase()) {
        "en" -> "TRACK"; "es" -> "PISTA"; "pt" -> "PISTA"; "de" -> "STRECKE"
        "it" -> "PISTA"; "ar" -> "حلبة"; "hi" -> "ट्रैक"; "zh" -> "赛道"
        "ja" -> "コース"; "ko" -> "트랙"; "ru" -> "ТРАССА"; "tr" -> "PİST"
        "nl" -> "CIRCUIT"; "pl" -> "TOR"; "sv" -> "BANA"; "id" -> "TREK"
        "vi" -> "ĐƯỜNG"; "sw" -> "NJIA"; "ro" -> "TRASEU"
        else -> "CIRCUIT"
    }

    fun homeTicker(lang: String): List<String> {
        val s = AppStrings.forCode(lang)
        return when (lang.lowercase()) {
            "fr", "en", "es" -> when (lang.lowercase()) {
                "en" -> listOf(
                    "16 tracks with elevation, banking & 6 shortcut types",
                    "New: 5 Base & 10 Legendary powers — Cryo Lock (3s), Power Cut (5s), Volt Storm",
                    "Power-Up Shop in Garage: upgrade all 15 powers up to level 5",
                    "Online Mode: race 9 live drivers or invite your friends"
                )
                "es" -> listOf(
                    "15 circuitos con desnivel, peralte y 6 tipos de atajos",
                    "Nuevo: 5 poderes Base y 10 Legendarios — Congelación (3 s), Corte (5 s), Tormenta",
                    "Tienda en el Garaje: mejora los 15 poderes hasta nivel 5",
                    "Modo En línea: compite contra 9 rivales reales o invita amigos"
                )
                else -> listOf(
                    "16 circuits pros avec dénivelé, banking et 6 types de raccourcis",
                    "Nouveau : 5 pouvoirs Base & 10 Légendaires — Gel (3 s), Panne (5 s), Tempête Volt",
                    "Boutique Pouvoirs au Garage : améliorez vos 15 pouvoirs jusqu'au niv. 5",
                    "Mode En Ligne : affrontez 9 pilotes en direct ou invitez vos amis"
                )
            }
            else -> listOf(
                "${s.homeTracksLabel} • ${s.homeHeroBadge}",
                "${s.shopSubtitle} — ${s.raceFrozenBadge} / ${s.racePowerCutBadge}",
                "${s.shopTitle}: ${s.garageTitle}",
                "${s.mpTitle} • ${s.mpSearch10}"
            )
        }
    }

    fun splashStages(lang: String, trackCount: Int): List<String> {
        val s = AppStrings.forCode(lang)
        return when (lang.lowercase()) {
            "en" -> listOf(
                "Initializing 3D engine...",
                "Loading high-detail vehicles...",
                "Preparing $trackCount tracks & 6 shortcut types...",
                "Syncing 50 career sectors...",
                "Calibrating physics, terrain & lighting...",
                s.splashCheckingNet
            )
            "es" -> listOf(
                "Inicializando motor 3D...",
                "Cargando vehículos en alta definición...",
                "Preparando $trackCount circuitos y 6 tipos de atajos...",
                "Sincronizando 50 sectores de carrera...",
                "Calibrando física, relieve e iluminación...",
                s.splashCheckingNet
            )
            "fr" -> listOf(
                "Initialisation du moteur 3D...",
                "Chargement des véhicules haute définition...",
                "Préparation des $trackCount circuits & 6 types de raccourcis...",
                "Synchronisation des 50 secteurs carrière...",
                "Calibration physique, relief & éclairage...",
                s.splashCheckingNet
            )
            else -> listOf(
                "${s.splashSubtitle}…",
                "${s.garageTitle} • ${s.loading}",
                "${s.homeTracksLabel} ($trackCount)…",
                "${s.careerHeader} • 50…",
                s.splashSyncing,
                s.splashCheckingNet
            )
        }
    }

    fun splashTicker(lang: String): List<String> {
        val s = AppStrings.forCode(lang)
        return when (lang.lowercase()) {
            "en" -> listOf(
                "Tip: 6 shortcut types — tunnel, viaduct, off-road, jump, split lane & cut",
                "Combat: 5 Base & 10 Legendary powers, upgradeable up to level 5",
                "New: Cryo Lock (3s freeze), Power Cut (5s blackout) & Volt Storm",
                "Warning: check your rear-view mirror for incoming rival attacks",
                "© 2026 Nexus Forge Games • All rights reserved"
            )
            "es" -> listOf(
                "Consejo: 6 tipos de atajos — túnel, viaducto, off-road, salto, doble vía y corte",
                "Combate: 5 poderes Base y 10 Legendarios mejorables hasta nivel 5",
                "Nuevo: Congelación (3 s), Corte Eléctrico (5 s) y Tormenta Eléctrica",
                "Aviso: vigila el espejo retrovisor ante los ataques rivales",
                "© 2026 Nexus Forge Games • Todos los derechos reservados"
            )
            "fr" -> listOf(
                "Astuce : 6 types de raccourcis : tunnel, viaduc, off-road, saut, double voie & coupé",
                "Combat : 5 pouvoirs Base & 10 Légendaires améliorables jusqu'au niveau 5",
                "Nouveau : Gel Total (3 s), Panne Électrique (5 s) & Tempête Volt",
                "Avertissement : surveillez votre rétroviseur contre les attaques rivales",
                "© 2026 Nexus Forge Games • Tous droits réservés"
            )
            else -> listOf(
                "${s.homeTracksLabel} • ${s.homeHeroBadge}",
                "${s.shopTitle} • ${s.shopSubtitle}",
                "${s.raceFrozenBadge} • ${s.racePowerCutBadge} • ${s.racePhaseBadge}",
                "${s.raceMirror} • ${s.raceIncomingThreat}",
                "© 2026 Nexus Forge Games"
            )
        }
    }
}
