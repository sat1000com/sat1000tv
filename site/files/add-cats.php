<?php
/* =========================================================
   إضافة الأقسام الفرعية الجاهزة — للمدير العام فقط
   يضيف الناقص فقط، ولا يعدّل ولا يحذف أي قسم موجود، ومعه زر تراجع
   ========================================================= */
require __DIR__ . '/app/bootstrap.php';
security_headers(); header('Cache-Control: no-store'); header('X-Robots-Tag: noindex');
if (!is_installed()) { http_response_code(503); exit; }
start_session();
$h = fn($s) => htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8');
/* الصيغة: مسار القسم الأب => «عربي|تركي» مفصولة بفاصلة منقوطة؛ الاسم اللاتيني وحده يصلح للغتين */
$M = '; موديل آخر|Diğer Model'; $O = '; أخرى|Diğer';
$PACK = [
 // ---------- مركبات ----------
 'مركبات' => 'سيارات إيرانية|İran Otomobilleri; تأجير سيارات|Araç Kiralama; قوارب ومراكب|Tekne ve Deniz Araçları; لوحات وأرقام مميزة|Özel Plakalar; سيارات للقطع|Hurda ve Parça Araçlar',
 'مركبات/سيارات كورية' => 'دايو|Daewoo',
 'مركبات/سيارات كورية/هيونداي' => 'أكسنت|Accent; إلنترا|Elantra; سوناتا|Sonata; توسان|Tucson; سنتافي|Santa Fe; كريتا|Creta; i10; i20; i30; أزيرا|Azera; باليسيد|Palisade; كونا|Kona; بايون|Bayon; فيرنا|Verna; أفانتي|Avante; أيونيك|Ioniq; ستاريا / H1|Staria / H-1' . $M,
 'مركبات/سيارات كورية/كيا' => 'ريو|Rio; سيراتو|Cerato; سبورتاج|Sportage; سورينتو|Sorento; بيكانتو|Picanto; أوبتيما / K5|Optima / K5; سيلتوس|Seltos; ستونيك|Stonic; سيد|Ceed; كرنفال|Carnival; نيرو|Niro; سول|Soul; EV6 / EV9' . $M,
 'مركبات/سيارات كورية/سانغ يونغ' => 'تيفولي|Tivoli; كوراندو|Korando; ريكستون|Rexton; أكتيون|Actyon; موسو|Musso' . $M,
 'مركبات/سيارات كورية/جينيسيس' => 'G70; G80; G90; GV70; GV80' . $M,
 'مركبات/سيارات يابانية' => 'سوبارو|Subaru; إنفينيتي|Infiniti; دايهاتسو|Daihatsu; إيسوزو|Isuzu',
 'مركبات/سيارات يابانية/تويوتا' => 'كورولا|Corolla; كامري|Camry; ياريس|Yaris; راف فور|RAV4; لاند كروزر|Land Cruiser; برادو|Prado; هايلوكس|Hilux; C-HR; أفالون|Avalon; هايلاندر|Highlander; فورتشنر|Fortuner; بريوس|Prius; هايس|Hiace; أوريس|Auris' . $M,
 'مركبات/سيارات يابانية/نيسان' => 'صني|Sunny; قشقاي|Qashqai; جوك|Juke; إكس تريل|X-Trail; ميكرا|Micra; باترول|Patrol; ألتيما|Altima; سنترا|Sentra; نافارا|Navara; كيكس|Kicks; تيدا|Tiida; ماكسيما|Maxima' . $M,
 'مركبات/سيارات يابانية/هوندا' => 'سيفيك|Civic; سيتي|City; أكورد|Accord; CR-V; HR-V; جاز|Jazz; بايلوت|Pilot' . $M,
 'مركبات/سيارات يابانية/ميتسوبيشي' => 'لانسر|Lancer; باجيرو|Pajero; أوتلاندر|Outlander; ASX; L200; أتراج|Attrage; إكليبس كروس|Eclipse Cross' . $M,
 'مركبات/سيارات يابانية/مازدا' => 'Mazda 2; Mazda 3; Mazda 6; CX-3; CX-5; CX-9; 323' . $M,
 'مركبات/سيارات يابانية/سوزوكي' => 'سويفت|Swift; فيتارا|Vitara; جيمني|Jimny; بالينو|Baleno; ألتو|Alto; فان|Carry / Van' . $M,
 'مركبات/سيارات يابانية/لكزس' => 'ES; LS; IS; RX; NX; LX; GX' . $M,
 'مركبات/سيارات أميركية' => 'تسلا|Tesla; كرايسلر|Chrysler; لينكولن|Lincoln; رام|Ram; هامر|Hummer; بويك|Buick',
 'مركبات/سيارات أميركية/فورد' => 'فوكس|Focus; فييستا|Fiesta; مونديو / فيوجن|Mondeo / Fusion; كوجا / إسكيب|Kuga / Escape; رينجر|Ranger; ترانزيت|Transit; كونكت|Connect; موستانج|Mustang; إكسبلورر|Explorer; F-150; بوما|Puma' . $M,
 'مركبات/سيارات أميركية/شيفروليه' => 'أفيو|Aveo; كروز|Cruze; أوبترا|Optra / Lacetti; لانوس|Lanos; سبارك|Spark; كابتيفا|Captiva; ماليبو|Malibu; تاهو|Tahoe; سيلفرادو|Silverado; كمارو|Camaro' . $M,
 'مركبات/سيارات أميركية/جيب' => 'جراند شيروكي|Grand Cherokee; رانجلر|Wrangler; كومباس|Compass; رينيجيد|Renegade; شيروكي|Cherokee' . $M,
 'مركبات/سيارات أميركية/دودج' => 'تشارجر|Charger; تشالنجر|Challenger; دورانجو|Durango; كاليبر|Caliber' . $M,
 'مركبات/سيارات أميركية/جي إم سي' => 'يوكون|Yukon; سييرا|Sierra; أكاديا|Acadia; تيرين|Terrain' . $M,
 'مركبات/سيارات أميركية/كاديلاك' => 'إسكاليد|Escalade; CTS; ATS; XT5' . $M,
 'مركبات/سيارات كهربائية صينية' => 'هافال|Haval; جيتور|Jetour; أومودا / جايكو|Omoda / Jaecoo; جاك|JAC; بايك|BAIC; دونغ فينغ|Dongfeng; زيكر|Zeekr; لي أوتو|Li Auto; شاومي|Xiaomi; نيو|NIO',
 'مركبات/سيارات كهربائية صينية/BYD' => 'F3; سونغ|Song; هان|Han; تانغ|Tang; دولفين|Dolphin; سيل|Seal; أتو 3|Atto 3; تشين|Qin' . $M,
 'مركبات/سيارات كهربائية صينية/شيري' => 'تيجو 7|Tiggo 7; تيجو 8|Tiggo 8; تيجو 4|Tiggo 4; أريزو|Arrizo; QQ' . $M,
 'مركبات/سيارات كهربائية صينية/جيلي' => 'إمجراند|Emgrand; كولراي|Coolray; أزكارا|Azkarra; توجيلا|Tugella; جيومتري|Geometry' . $M,
 'مركبات/سيارات كهربائية صينية/MG' => 'MG 3; MG 4; MG 5; MG 6; HS; ZS' . $M,
 'مركبات/سيارات كهربائية صينية/تشانجان' => 'CS35; CS55; CS75; UNI-T; UNI-K; إيدو|Eado' . $M,
 'مركبات/سيارات كهربائية صينية/توغ' => 'T10X; T10F',
 'مركبات/سيارات ألمانية' => 'ميني|Mini; سمارت|Smart; مايباخ|Maybach',
 'مركبات/سيارات ألمانية/مرسيدس' => 'الفئة A|A Serisi; الفئة C|C Serisi; الفئة E|E Serisi; الفئة S|S Serisi; CLA; CLS; GLA; GLC; GLE / ML; G Class|G Serisi; فيتو|Vito; سبرنتر|Sprinter' . $M,
 'مركبات/سيارات ألمانية/بي إم دبليو' => 'الفئة 1|1 Serisi; الفئة 3|3 Serisi; الفئة 4|4 Serisi; الفئة 5|5 Serisi; الفئة 7|7 Serisi; X1; X3; X5; X6; i3 / i4 / iX' . $M,
 'مركبات/سيارات ألمانية/أودي' => 'A3; A4; A5; A6; A8; Q3; Q5; Q7; e-tron' . $M,
 'مركبات/سيارات ألمانية/فولكس فاجن' => 'جولف|Golf; باسات|Passat; بولو|Polo; جيتا|Jetta; تيغوان|Tiguan; طوارق|Touareg; كادي|Caddy; ترانسبورتر|Transporter; تي روك|T-Roc; بورا|Bora; ID.4' . $M,
 'مركبات/سيارات ألمانية/أوبل' => 'كورسا|Corsa; أسترا|Astra; إنسيغنيا|Insignia; فيكترا|Vectra; موكا|Mokka; كروس لاند|Crossland; زافيرا|Zafira; كومبو|Combo' . $M,
 'مركبات/سيارات ألمانية/بورش' => 'كايين|Cayenne; باناميرا|Panamera; ماكان|Macan; 911; تايكان|Taycan' . $M,
 'مركبات/سيارات فرنسية وأوروبية' => 'فولفو|Volvo; سيات|Seat; كوبرا|Cupra; لاند روفر|Land Rover; جاكوار|Jaguar; ألفا روميو|Alfa Romeo; لادا|Lada; DS',
 'مركبات/سيارات فرنسية وأوروبية/رينو' => 'كليو|Clio; ميغان|Megane; سيمبول|Symbol; فلوانس|Fluence; كادجار|Kadjar; كابتشر|Captur; تاليسمان|Talisman; تاليانت|Taliant; كانغو|Kangoo; ترافيك|Trafic; لاغونا|Laguna; أوسترال|Austral' . $M,
 'مركبات/سيارات فرنسية وأوروبية/بيجو' => '206; 207; 208; 301; 307; 308; 407; 508; 2008; 3008; 5008; بارتنر|Partner' . $M,
 'مركبات/سيارات فرنسية وأوروبية/سيتروين' => 'C3; C4; C5; C-Elysee; برلينغو|Berlingo; نيمو|Nemo' . $M,
 'مركبات/سيارات فرنسية وأوروبية/فيات' => 'إيجيا|Egea; لينيا|Linea; ألبيا|Albea; بونتو|Punto; باندا|Panda; 500; دوبلو|Doblo; فيورينو|Fiorino; دوكاتو|Ducato' . $M,
 'مركبات/سيارات فرنسية وأوروبية/سكودا' => 'أوكتافيا|Octavia; سوبيرب|Superb; فابيا|Fabia; رابيد|Rapid; كودياك|Kodiaq; كاروك|Karoq; كاميك|Kamiq' . $M,
 'مركبات/سيارات فرنسية وأوروبية/داسيا' => 'داستر|Duster; سانديرو|Sandero; لوغان|Logan; لودجي|Lodgy; دوكر|Dokker; جوجر|Jogger' . $M,
 'مركبات/سيارات إيرانية' => 'سابا|Saipa; إيران خودرو (سمند)|Iran Khodro (Samand)' . $O,
 'مركبات/تأجير سيارات' => 'يومي|Günlük; شهري|Aylık; مع سائق|Şoförlü; سيارات أعراس|Düğün Arabası',
 'مركبات/دراجات نارية' => 'دراجات هوائية|Bisiklet; ATV ودراجات رباعية|ATV; قطع دراجات|Motosiklet Parçaları; خوذ وملابس حماية|Kask ve Ekipman',
 'مركبات/دراجات نارية/دراجات نارية' => 'هوندا|Honda; ياماها|Yamaha; سوزوكي|Suzuki; كاواساكي|Kawasaki; بجاج|Bajaj; TVS; مونديال|Mondial; كوبا|Kuba; BMW; هارلي|Harley-Davidson' . $O,
 'مركبات/شاحنات ومعدات ثقيلة' => 'رافعات|Vinç; بيك أب|Kamyonet; ميكروباص وفانات|Minibüs ve Panelvan; رافعات شوكية|Forklift; مقطورات|Römork ve Dorse; صهاريج|Tanker',
 'مركبات/قطع غيار وإكسسوارات' => 'قطع هيكل|Kaporta Parçaları; أضوية|Far ve Stop; زيوت وفلاتر|Yağ ve Filtre; فرامل|Fren; مسجلات وشاشات|Teyp ve Multimedya; كهرباء وحساسات|Elektrik ve Sensör; فرش وأغطية|Döşeme ve Kılıf; عدد وأدوات|Alet ve Ekipman',
 // ---------- عقارات ----------
 'عقارات' => 'عقارات قيد الإنشاء|Projeden Konut; مقايضة عقارات|Takaslık Emlak; مكاتب عقارية|Emlak Ofisleri',
 'عقارات/للبيع' => 'بيوت ومنازل|Müstakil Evler; بنايات كاملة|Komple Bina; مستودعات|Depolar; مصانع وورش|Fabrika ve Atölye; شاليهات|Yazlık; فنادق|Otel; شقق طابو أخضر|Yeşil Tapulu Daireler',
 'عقارات/للبيع/أراضي' => 'أراضي سكنية|Konut Arsası; أراضي زراعية|Tarla; أراضي تجارية|Ticari Arsa; أراضي صناعية|Sanayi Arsası; بساتين|Bahçe',
 'عقارات/للإيجار' => 'شقق مفروشة|Eşyalı Daire; بيوت ومنازل|Müstakil Evler; غرف وسكن مشترك|Oda ve Paylaşımlı Ev; سكن طلاب|Öğrenci Evi; أراضي ومزارع|Arazi ve Çiftlik; مصانع وورش|Fabrika ve Atölye; صالات ومناسبات|Düğün Salonu; مواقف سيارات|Otopark',
 'عقارات/إيجار يومي وشاليهات' => 'شقق يومية|Günlük Daire; شاليهات|Yazlık; فلل بمسبح|Havuzlu Villa; فنادق|Otel; مزارع واستراحات|Çiftlik Evi; أكواخ|Bungalov',
 // ---------- موبايلات ----------
 'موبايلات وتابلت' => 'سماعات|Kulaklık; قطع وصيانة موبايل|Telefon Yedek Parça',
 'موبايلات وتابلت/تابلت' => 'آيباد|iPad; سامسونج جالكسي تاب|Galaxy Tab; هواوي|Huawei; شاومي|Xiaomi; لينوفو|Lenovo; تابلت أطفال|Çocuk Tableti' . $O,
 'موبايلات وتابلت/ساعات ذكية' => 'Apple Watch; Galaxy Watch; هواوي|Huawei; شاومي|Xiaomi; أمازفيت|Amazfit; ساعات أطفال|Çocuk Saati' . $O,
 'موبايلات وتابلت/سماعات' => 'AirPods; Galaxy Buds; سماعات بلوتوث|Bluetooth Kulaklık; سماعات سلكية|Kablolu Kulaklık; سماعات رأس|Kafa Üstü Kulaklık',
 'موبايلات وتابلت/إكسسوارات موبايل' => 'شواحن|Şarj Aleti; كوابل|Kablo; كفرات|Kılıf; حماية شاشة|Ekran Koruyucu; باور بانك|Powerbank; حوامل|Tutucu; كروت ذاكرة|Hafıza Kartı' . $O,
 'موبايلات وتابلت/أرقام مميزة' => 'تركسل|Turkcell; فودافون|Vodafone; ترك تيليكوم|Türk Telekom; سيريتل|Syriatel; MTN' . $O,
 'موبايلات وتابلت/قطع وصيانة موبايل' => 'شاشات|Ekran; بطاريات|Batarya; لوحات أم|Anakart; أجهزة للقطع|Parça Cihaz; عدد صيانة|Tamir Aletleri',
 // ---------- إلكترونيات ----------
 'إلكترونيات' => 'راوتر وشبكات|Modem ve Ağ; كاميرات مراقبة|Güvenlik Kamerası; ستالايت ورسيفرات|Uydu Alıcıları; طاقة شمسية وبطاريات|Güneş Enerjisi ve Akü; قطع كمبيوتر|Bilgisayar Parçaları; درون|Drone',
 'إلكترونيات/لابتوب' => 'ماك بوك|MacBook; ديل|Dell; HP; لينوفو|Lenovo; أسوس|Asus; أيسر|Acer; MSI; توشيبا|Toshiba; هواوي|Huawei; لابتوب ألعاب|Oyuncu Laptopu' . $O,
 'إلكترونيات/كمبيوتر مكتبي' => 'كمبيوتر ألعاب|Oyuncu Bilgisayarı; كمبيوتر مكتب|Ofis Bilgisayarı; آي ماك|iMac; الكل في واحد|All in One; شاشات كمبيوتر|Monitör; كيبورد وماوس|Klavye ve Mouse',
 'إلكترونيات/قطع كمبيوتر' => 'كروت شاشة|Ekran Kartı; معالجات|İşlemci; رامات|RAM; هاردات وSSD|HDD ve SSD; لوحات أم|Anakart; باور وكيسات|PSU ve Kasa',
 'إلكترونيات/شاشات وتلفزيونات' => 'سامسونج|Samsung; LG; سوني|Sony; فيستل|Vestel; أرتشيليك / بيكو|Arçelik / Beko; TCL; فيليبس|Philips; بروجكتور|Projeksiyon; أندرويد بوكس|Android Box' . $O,
 'إلكترونيات/كاميرات' => 'كانون|Canon; نيكون|Nikon; سوني|Sony; GoPro; عدسات|Lens; حوامل وإضاءة|Tripod ve Işık' . $O,
 'إلكترونيات/ألعاب فيديو' => 'بلايستيشن 5|PlayStation 5; بلايستيشن 4|PlayStation 4; إكس بوكس|Xbox; نينتندو|Nintendo; أقراص ألعاب|Oyunlar; يد تحكم|Oyun Kolu; حسابات وشحن ألعاب|Oyun Hesapları' . $O,
 'إلكترونيات/صوتيات' => 'سماعات كبيرة|Hoparlör; مكبرات بلوتوث|Bluetooth Hoparlör; مسارح منزلية|Ev Sinema Sistemi; ميكروفونات|Mikrofon; آلات موسيقية|Müzik Aletleri; مكسر ومعدات DJ|Mikser ve DJ',
 'إلكترونيات/طابعات' => 'ليزر|Lazer; حبر|Mürekkepli; ماكينات تصوير|Fotokopi; حرارية وباركود|Termal ve Barkod; أحبار وتونر|Kartuş ve Toner',
 'إلكترونيات/طاقة شمسية وبطاريات' => 'ألواح شمسية|Güneş Paneli; إنفرتر|İnverter; بطاريات ليثيوم|Lityum Akü; بطاريات جل|Jel Akü; أنظمة كاملة|Komple Sistem',
 // ---------- أجهزة منزلية ----------
 'أجهزة منزلية' => 'جلايات صحون|Bulaşık Makinesi; نشافات ملابس|Kurutma Makinesi; برادات ماء|Su Sebili; فلاتر ماء|Su Arıtma; مدافئ وصوبات|Soba ve Isıtıcı; سخانات ماء|Şofben ve Termosifon; مراوح|Vantilatör; مكاوي|Ütü; ميكروويف|Mikrodalga; قطع غيار أجهزة|Beyaz Eşya Yedek Parça',
 'أجهزة منزلية/ثلاجات' => 'ثلاجات بابين|Çift Kapılı; فريزر عمودي|Dikey Derin Dondurucu; فريزر أفقي (صندوق)|Sandık Tipi Dondurucu; ثلاجات عرض|Vitrin Tipi; ثلاجات صغيرة|Mini Buzdolabı' . $O,
 'أجهزة منزلية/غسالات' => 'أوتوماتيك أمامية|Önden Yüklemeli; أوتوماتيك علوية|Üstten Yüklemeli; نصف أوتوماتيك (حوضين)|Çift Hazneli; غسالة مع نشافة|Kurutmalı' . $O,
 'أجهزة منزلية/مكيفات' => 'سبليت|Split Klima; شباك|Pencere Tipi; متنقل|Portatif; صحراوي|Evaporatif Soğutucu; مركزي|Merkezi Klima' . $O,
 'أجهزة منزلية/أفران وغاز' => 'غاز طبخ|Ocaklı Fırın; أفران كهربائية|Elektrikli Fırın; أفران مدمجة|Ankastre Fırın; شفاطات|Davlumbaz; جرات غاز|Tüp' . $O,
 'أجهزة منزلية/مكانس' => 'مكانس كهربائية|Elektrikli Süpürge; مكانس لاسلكية|Şarjlı Süpürge; روبوت|Robot Süpürge; غسالات سجاد|Halı Yıkama Makinesi',
 'أجهزة منزلية/أجهزة مطبخ صغيرة' => 'خلاطات|Blender; عجانات|Hamur Makinesi; ماكينات قهوة|Kahve Makinesi; قلايات هوائية|Airfryer; محضرة طعام|Mutfak Robotu; غلايات|Kettle ve Çaycı; توستر|Tost Makinesi; فرامة لحم|Kıyma Makinesi' . $O,
 // ---------- أثاث ----------
 'أثاث وديكور' => 'غرف أطفال|Çocuk Odası; غرف سفرة|Yemek Odası; مطابخ وخزائن|Mutfak ve Dolap; أثاث مكتبي|Ofis Mobilyası; فرشات ومفارش|Yatak ve Nevresim; ستائر|Perde; أدوات مطبخ|Mutfak Gereçleri; حدائق وبلكون|Bahçe ve Balkon; حمامات|Banyo; تحف وأنتيك|Antika; مستلزمات منزلية|Ev Gereçleri; أدوات ديكور|Dekorasyon Ürünleri; ساعات|Saatler; لوحات فنية|Tablolar; مرايا|Aynalar; أخرى|Diğer',
 'أثاث وديكور/مجالس عربية' => 'مجالس أرضية|Yer Minderi Takımı; مجالس مرتفعة|Yüksek Şark Köşesi; تفصيل|Özel Dikim; مساند ووسائد|Minder ve Yastık',
 'أثاث وديكور/غرف نوم' => 'غرف نوم كاملة|Komple Yatak Odası; أسرّة|Karyola ve Baza; خزائن ملابس|Gardırop; تسريحات وكومودينو|Şifonyer ve Komodin; فرشات|Yatak',
 'أثاث وديكور/صالونات وكنب' => 'أطقم كنب|Koltuk Takımı; كنب زاوية|Köşe Koltuk; كنب سرير|Çekyat; كراسي مفردة|Berjer; تنجيد وتجديد|Döşeme ve Yenileme',
 'أثاث وديكور/طاولات وكراسي' => 'طاولات طعام|Yemek Masası; طاولات وسط|Orta Sehpa; طاولات تلفزيون|TV Ünitesi; كراسي|Sandalye; طاولات بلاستيك|Plastik Masa',
 'أثاث وديكور/سجاد' => 'سجاد تركي|Türk Halısı; سجاد يدوي|El Dokuma; موكيت|Halıfleks; سجاد صلاة|Seccade; سجاد أطفال|Çocuk Halısı',
 'أثاث وديكور/إنارة وديكور' => 'ثريات|Avize; أباجورات|Abajur; إنارة LED|LED Aydınlatma; لوحات ومرايا|Tablo ve Ayna; ورق جدران|Duvar Kağıdı; نباتات صناعية|Yapay Çiçek; ساعات حائط|Duvar Saati',
 // ---------- أزياء ----------
 'أزياء وموضة' => 'مجوهرات وإكسسوارات|Takı ve Aksesuar; نظارات|Gözlük; حقائب سفر|Valiz; مكياج وعناية|Makyaj ve Bakım; فساتين أعراس|Gelinlik; أقمشة وخياطة|Kumaş ve Dikiş; ملابس بالجملة|Toptan Giyim',
 'أزياء وموضة/رجالي/ملابس' => 'قمصان|Gömlek; بناطيل وجينز|Pantolon ve Kot; تيشيرت|Tişört; بدلات|Takım Elbise; جاكيتات ومعاطف|Ceket ve Mont; رياضية|Spor Giyim; داخلية وبيجامات|İç Giyim ve Pijama' . $O,
 'أزياء وموضة/رجالي/أحذية' => 'رياضية|Spor Ayakkabı; رسمية|Klasik; صنادل وشحاطات|Sandalet ve Terlik; بوط|Bot; أحذية عمل|İş Ayakkabısı',
 'أزياء وموضة/نسائي/ملابس' => 'فساتين|Elbise; بلوزات|Bluz; بناطيل|Pantolon; تنانير|Etek; جاكيتات ومعاطف|Ceket ve Mont; ملابس محجبات|Tesettür Giyim; بيجامات|Pijama; رياضية|Spor Giyim' . $O,
 'أزياء وموضة/نسائي/أحذية' => 'كعب|Topuklu; رياضية|Spor Ayakkabı; مسطحة|Babet; بوط|Bot; صنادل|Sandalet',
 'أزياء وموضة/نسائي' => 'حجابات وشالات|Eşarp ve Şal',
 'أزياء وموضة/أطفال/ملابس' => 'مواليد|Yenidoğan; بنات|Kız Çocuk; أولاد|Erkek Çocuk; ملابس مدرسية|Okul Kıyafeti; ملابس عيد|Bayramlık',
 'أزياء وموضة/أطفال/ألعاب' => 'ألعاب تعليمية|Eğitici Oyuncak; سيارات ودراجات أطفال|Akülü Araba ve Bisiklet; دمى|Bebek ve Peluş; ألعاب خارجية|Bahçe Oyuncakları',
 'أزياء وموضة/أطفال/مستلزمات رضع' => 'عربات أطفال|Bebek Arabası; كراسي سيارة|Oto Koltuğu; أسرّة أطفال|Beşik; حفاضات|Bebek Bezi; رضاعات وحليب|Biberon ve Mama',
 'أزياء وموضة/أطفال' => 'أحذية أطفال|Çocuk Ayakkabısı',
 'أزياء وموضة/مجوهرات وإكسسوارات' => 'ذهب|Altın; فضة|Gümüş; خواتم|Yüzük; أساور|Bileklik; سلاسل|Kolye' . $O,
 // ---------- مواد غذائية ----------
 'مواد غذائية' => 'لحوم ودواجن|Et ve Tavuk; خضار وفواكه|Sebze ve Meyve; ألبان وأجبان|Süt Ürünleri; مخابز ومعجنات|Fırın ve Unlu Mamuller; مأكولات بيتية|Ev Yemekleri; قهوة وشاي|Kahve ve Çay; مكسرات|Kuruyemiş; مجمدات|Dondurulmuş Gıda; مطاعم وتوصيل|Restoran ve Paket Servis',
 'مواد غذائية/تمور وعسل' => 'تمور|Hurma; عسل طبيعي|Doğal Bal; دبس وطحينة|Pekmez ve Tahin; منتجات النحل|Arı Ürünleri',
 'مواد غذائية/منتجات بلدية' => 'زيت زيتون|Zeytinyağı; زيتون ومخللات|Zeytin ve Turşu; مكدوس ومونة|Kışlık Erzak; سمن بلدي|Tereyağı ve Sadeyağ; أجبان بلدية|Köy Peyniri; بيض بلدي|Köy Yumurtası; زعتر وأعشاب|Zahter ve Bitkiler',
 'مواد غذائية/جملة' => 'سكر ورز وطحين|Şeker, Pirinç, Un; زيوت|Yağlar; معلبات|Konserve; مشروبات|İçecek; بسكويت وشوكولا|Bisküvi ve Çikolata; منظفات|Temizlik Ürünleri',
 // ---------- وظائف ----------
 'وظائف/أبحث عن عمل' => $J = 'سائق|Şoför; مبيعات وتسويق|Satış ve Pazarlama; محاسبة وإدارة|Muhasebe ve Yönetim; سكرتارية واستقبال|Sekreter ve Resepsiyon; مطاعم وطبخ|Restoran ve Aşçı; خياطة ونسيج|Tekstil ve Dikiş; بناء ومقاولات|İnşaat; كهرباء وصحية|Elektrik ve Tesisat; حدادة ونجارة|Demir ve Marangoz; مصانع وعمال|Fabrika İşçisi; مستودعات وتحميل|Depo ve Yükleme; تنظيف|Temizlik; تعليم وتدريس|Öğretmen; طب وتمريض|Sağlık ve Hemşire; تصميم وتصوير|Tasarım ve Fotoğraf; برمجة وتقنية|Yazılım ve Teknoloji; ترجمة|Tercüman; حلاقة وتجميل|Kuaför ve Güzellik; حراسة وأمن|Güvenlik; رعاية أطفال ومسنين|Çocuk ve Yaşlı Bakımı; زراعة|Tarım; توصيل ودراجات|Kurye' . $O,
 'وظائف/أبحث عن موظف' => $J,
 'وظائف/عمل عن بعد' => 'كتابة وترجمة|Yazı ve Çeviri; تصميم ومونتاج|Tasarım ve Montaj; برمجة|Yazılım; تسويق إلكتروني|Dijital Pazarlama; إدخال بيانات|Veri Girişi; خدمة عملاء|Müşteri Hizmetleri; تدريس أونلاين|Online Eğitim' . $O,
 // ---------- خدمات ----------
 'خدمات' => 'بناء وديكور|İnşaat ve Dekorasyon; تعليم ودورات|Eğitim ve Kurslar; ترجمة ومعاملات|Tercüme ve Evrak; تصميم وبرمجة|Tasarım ve Yazılım; تصوير ومناسبات|Fotoğraf ve Organizasyon; تجميل وحلاقة|Güzellik ve Kuaför; صحة وعلاج|Sağlık; سفر وسياحة|Seyahat ve Turizm; قانون واستشارات|Hukuk ve Danışmanlık; طباعة وإعلان|Baskı ve Reklam; خياطة وتفصيل|Terzi; تأمين|Sigorta',
 'خدمات/صيانة' => 'صيانة موبايلات|Telefon Tamiri; صيانة كمبيوتر|Bilgisayar Tamiri; صيانة أجهزة منزلية|Beyaz Eşya Tamiri; صيانة مكيفات|Klima Servisi; كهربائي|Elektrikçi; صحية وتمديدات|Su Tesisatçısı; أبواب وأقفال|Çilingir ve Kapı; ستالايت وكاميرات|Uydu ve Kamera',
 'خدمات/نقل وشحن' => 'نقل عفش|Ev Taşıma; شحن داخلي|Yurt İçi Kargo; شحن دولي|Uluslararası Kargo; نقل ركاب|Yolcu Taşıma; توصيل طلبات|Kurye; رافعات ومصاعد نقل|Asansörlü Taşıma',
 'خدمات/تنظيف' => 'تنظيف منازل|Ev Temizliği; تنظيف مكاتب|Ofis Temizliği; غسيل سجاد وكنب|Halı ve Koltuk Yıkama; تنظيف بعد البناء|İnşaat Sonrası Temizlik; مكافحة حشرات|İlaçlama; تنظيف خزانات|Depo Temizliği',
 'خدمات/بناء وديكور' => 'دهان|Boya; جبس بورد|Alçıpan; بلاط وسيراميك|Fayans ve Seramik; ألمنيوم وزجاج|Alüminyum ve Cam; نجارة|Marangoz; حدادة|Demir Doğrama; عزل|İzolasyon; ترميم كامل|Komple Tadilat; تصميم داخلي|İç Mimarlık',
 'خدمات/تعليم ودورات' => 'لغة تركية|Türkçe; لغة إنجليزية|İngilizce; لغة ألمانية|Almanca; دروس خصوصية|Özel Ders; تحفيظ قرآن|Kuran Eğitimi; دورات مهنية|Mesleki Kurs; تعليم قيادة|Sürücü Kursu',
 // ---------- معدات ----------
 'معدات صناعية وزراعية' => 'عدد يدوية وكهربائية|El ve Elektrikli Aletler; مواد بناء|İnşaat Malzemeleri; معدات مطاعم|Restoran Ekipmanları; معدات محلات|Mağaza Ekipmanları; مضخات ماء|Su Pompası; كمبريسورات|Kompresör; معدات لحام|Kaynak Makinesi; حيوانات ومواشي|Hayvan ve Besi; أعلاف وأسمدة|Yem ve Gübre',
 'معدات صناعية وزراعية/آلات مصانع' => 'ماكينات خياطة|Dikiş Makinesi; ماكينات تغليف|Paketleme Makinesi; ماكينات بلاستيك|Plastik Makineleri; ماكينات خشب|Ahşap Makineleri; ماكينات معادن|Metal Makineleri; ماكينات غذائية|Gıda Makineleri; ماكينات طباعة|Baskı Makineleri; ماكينات زجاج|Cam Makineleri; خطوط إنتاج|Üretim Hattı' . $O,
 'معدات صناعية وزراعية/معدات زراعية' => 'جرارات|Traktör; محاريث|Pulluk; حصادات|Biçerdöver; مرشات|İlaçlama Makinesi; أنظمة ري|Sulama Sistemi; بيوت بلاستيكية|Sera; حلابات|Süt Sağım Makinesi' . $O,
 'معدات صناعية وزراعية/مولدات' => 'ديزل|Dizel; بنزين|Benzinli; غاز|Gazlı; مولدات صامتة|Sessiz Jeneratör; قطع مولدات|Jeneratör Parçası',
 'معدات صناعية وزراعية/عدد يدوية وكهربائية' => 'دريلات|Matkap; صواريخ جلخ|Taşlama; مناشير|Testere; عدد يدوية|El Aletleri; عدد قياس|Ölçüm Aletleri' . $O,
];
/* يحسب الناقص (أو يضيفه) — يعيد [عدد المضاف لكل قسم رئيسي, أرقام المضاف, مسارات غير موجودة] */
function pack_run(array $pack, bool $write): array {
    $kids = []; $byId = []; foreach (all('SELECT * FROM categories') as $r) { $byId[(int)$r['id']] = $r; $kids[(int)($r['parent_id'] ?? 0)][] = $r; }
    $norm = fn($s) => mb_strtolower(trim(preg_replace('/\s+/u', ' ', (string)$s)));
    $find = function (int $pid, string $ar, string $tr = '') use (&$kids, $norm) { foreach ($kids[$pid] ?? [] as $r) if ($norm($r['name_ar']) === $norm($ar) || ($tr !== '' && $norm($r['name_tr'] ?? '') === $norm($tr))) return $r; return null; };
    $fake = -1; $sum = []; $ids = []; $miss = []; $names = [];
    foreach ($pack as $path => $list) {
        $pid = 0; $ok = true; $top = explode('/', $path)[0];
        foreach (explode('/', $path) as $seg) { $r = $find($pid, $seg); if (!$r) { $ok = false; break; } $pid = (int)$r['id']; }
        if (!$ok) { $miss[] = $path; continue; }
        $fs = null; for ($x = $pid; $x && $fs === null; $x = (int)($byId[$x]['parent_id'] ?? 0)) $fs = ($byId[$x]['fieldset'] ?? null) ?: null;
        $sort = 0; foreach ($kids[$pid] ?? [] as $r) $sort = max($sort, (int)$r['sort'] + 1);
        foreach (explode(';', $list) as $item) {
            [$ar, $tr] = array_pad(array_map('trim', explode('|', $item)), 2, ''); if ($ar === '') continue; if ($tr === '') $tr = $ar;
            if ($find($pid, $ar, $tr)) continue;
            $row = ['parent_id' => $pid, 'name_ar' => $ar, 'name_tr' => $tr, 'icon' => null, 'fieldset' => $fs, 'sort' => $sort++];
            if ($write) { $id = (int)insert('categories', $row); $ids[] = $id; } else $id = $fake--;
            $row['id'] = $id; $kids[$pid][] = $row; $byId[$id] = $row; $sum[$top] = ($sum[$top] ?? 0) + 1; $names[$path][] = $ar;
        }
    }
    return [$sum, $ids, $miss, $names];
}
$msg = ''; $err = '';
if (!is_admin()) { http_response_code(403); $err = 'هذه الصفحة للمدير العام فقط. سجّل الدخول في هذا المتصفح بحساب المدير ثم افتحها من جديد.'; }
elseif (!empty($_SESSION['imp'])) $err = 'أنهِ وضع معاينة العضو أولاً.';
elseif ($_SERVER['REQUEST_METHOD'] === 'POST') {
    csrf_check(); $do = $_POST['do'] ?? '';
    db()->beginTransaction();
    try {
        if ($do === 'add') {
            [$s, $ids] = pack_run($PACK, true);
            if ($ids) { $old = array_filter(explode(',', (string)setting('cats_pack_ids', ''))); set_setting('cats_pack_ids', implode(',', array_merge($old, $ids))); audit('إضافة أقسام فرعية جاهزة', count($ids) . ' قسم'); }
            $msg = 'تمت إضافة ' . count($ids) . ' قسم فرعي ✅';
        } elseif ($do === 'undo') {
            $ids = array_reverse(array_filter(array_map('intval', explode(',', (string)setting('cats_pack_ids', ''))))); $n = 0; $left = [];
            foreach ($ids as $id) {   // الأحدث أولاً، ونترك أي قسم فيه إعلان أو تحته قسم
                if (val('SELECT COUNT(*) FROM ads WHERE category_id = ?', [$id]) || val('SELECT COUNT(*) FROM categories WHERE parent_id = ?', [$id])) { $left[] = $id; continue; }
                q('DELETE FROM categories WHERE id = ?', [$id]); $n++;
            }
            set_setting('cats_pack_ids', implode(',', array_reverse($left))); audit('تراجع عن الأقسام الجاهزة', $n . ' قسم');
            $msg = "حُذف $n قسم مضاف" . ($left ? '، وبقي ' . count($left) . ' لأن فيها إعلانات' : '');
        }
        db()->commit();
    } catch (Throwable $e) { if (db()->inTransaction()) db()->rollBack(); error_log('add-cats: ' . $e->getMessage()); $msg = ''; $err = 'حدث خطأ ولم يتغير شيء في الأقسام. أرسل صورة هذه الصفحة. (' . get_class($e) . ')'; }
}
$sum = $miss = $names = []; if (!$err) [$sum, , $miss, $names] = pack_run($PACK, false);
$total = array_sum($sum); $done = !$err && ($do ?? '') === 'add' ? count($ids) : count(array_filter(explode(',', is_admin() ? (string)(val("SELECT v FROM settings WHERE k = 'cats_pack_ids'") ?: '') : '')));
?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>أقسام فرعية جاهزة — بلدنا</title>
<style>*{box-sizing:border-box}body{margin:0;background:#f1f5f2;font:17px/1.7 system-ui,Tahoma,sans-serif;color:#14201a}header{background:linear-gradient(135deg,#0e5230,#04301b);color:#f9ebc4;padding:20px;border-bottom:3px solid #d9af4f}header h1{margin:0;font-size:23px}main{max-width:720px;margin:auto;padding:16px}
.k{background:#fefdf9;border:1px solid #dfe5dd;border-radius:18px;padding:18px;margin-bottom:14px}.ok{background:#e4f4ea;border-color:#9fd2b1}.er{background:#fbe6e4;border-color:#e5a9a3}h2{font-size:19px;margin:0 0 8px;color:#0b4a2b}
button{width:100%;padding:15px;border:0;border-radius:14px;background:#0b4a2b;color:#fff;font:700 18px system-ui,Tahoma,sans-serif;cursor:pointer}.u{background:none;color:#a3261d;border:1px solid #dcaaa5;font-size:15px;padding:10px}
.r{display:flex;justify-content:space-between;padding:8px 0;border-top:1px solid #e6ebe4}summary{cursor:pointer;font-weight:700;color:#0b4a2b;padding:6px 0}details p{margin:0 0 9px;font-size:15px;color:#4d5a52}a{color:#0b4a2b;font-weight:700}</style></head><body><header><h1>أقسام فرعية جاهزة</h1></header><main>
<?php if ($msg): ?><div class="k ok"><b><?= $h($msg) ?></b></div><?php endif; if ($err): ?><div class="k er"><b><?= $h($err) ?></b><br><a href="index.php?p=login">تسجيل الدخول</a></div><?php else: ?>
<?php if ($total): ?><div class="k"><h2>سيُضاف <?= $total ?> قسم فرعي</h2><p>يضيف الناقص فقط، ولا يغيّر أقسامك الحالية ولا إعلاناتك.</p>
<?php foreach ($sum as $t => $n): ?><div class="r"><span><?= $h($t) ?></span><b><?= $n ?></b></div><?php endforeach ?><br>
<form method="post"><?= csrf_field() ?><input type="hidden" name="do" value="add"><button>إضافة كل الأقسام الآن</button></form></div>
<div class="k"><details><summary>عرض الأسماء قبل الإضافة</summary><?php foreach ($names as $p => $l): ?><p><b><?= $h(str_replace('/', ' ‹ ', $p)) ?>:</b> <?= $h(implode('، ', $l)) ?></p><?php endforeach ?></details></div>
<?php else: ?><div class="k"><h2>كل الأقسام الجاهزة موجودة ✅</h2><a href="index.php?p=cats">فتح الأقسام في الموقع</a></div><?php endif ?>
<?php if ($miss): ?><div class="k"><b>أقسام لم نجدها فتخطيناها:</b> <?= $h(implode('، ', array_map(fn($x) => str_replace('/', ' ‹ ', $x), $miss))) ?></div><?php endif ?>
<?php if ($done): ?><div class="k"><details><summary>تراجع عن الإضافة</summary><p>يحذف الأقسام التي أضافتها هذه الصفحة فقط، ويُبقي ما فيه إعلانات.</p><form method="post"><?= csrf_field() ?><input type="hidden" name="do" value="undo"><button class="u">حذف الأقسام المضافة</button></form></details></div><?php endif; endif ?>
</main></body></html>
