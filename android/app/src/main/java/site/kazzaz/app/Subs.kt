package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** أيقونة كل قسم فرعي: صورة من رسم المدير، أو رمز، أو صورة القسم الرئيسي */
object Subs {
    class Mark(val pic: Int?, val emoji: String)
    private const val CAR = "@car"; private const val TOOL = "@tool"
    private val pics = mapOf("@phone" to R.drawable.sub_phones, "@tab" to R.drawable.sub_tablet, "@watch" to R.drawable.sub_watch, "@buds" to R.drawable.sub_buds, "@sim" to R.drawable.sub_sim, "@head" to R.drawable.sub_headset, TOOL to R.drawable.sub_tools,
        CAR to R.drawable.cat_cars, "@estate" to R.drawable.cat_estate, "@elec" to R.drawable.cat_electronics, "@home" to R.drawable.cat_appliances, "@sofa" to R.drawable.cat_furniture, "@wear" to R.drawable.cat_fashion, "@serv" to R.drawable.cat_services)
    /** لكل قسم رئيسي (برقم ترتيبه): كلمات عربية وتركية ثم الأيقونة، والأدق أولاً، وآخر سطر للباقي */
    private val rules: Map<Int, List<Pair<List<String>, String>>> = mapOf(
        0 to "airpods,buds=@buds;شواحن,sarj,كوابل,kablo=🔌;باور,powerbank,بطاري,batarya=🔋;ساعات,saat,watch=@watch;سماع,kulaklik=@head;قطع,صيان,parca,tamir,شاشات,ekran,لوحات,anakart=@tool;اكسسوار,aksesuar=@buds;ارقام,numara=@sim;موبايل,telefon=@phone;تابلت,تاب,tab,ايباد=@tab;=@phone",
        1 to "كوري,kore=@car 🇰🇷;ياباني,japon=@car 🇯🇵;امير,امريك,amerik=@car 🇺🇸;صيني,cin =@car 🇨🇳;الماني,alman=@car 🇩🇪;فرنسي,fransiz=@car 🇫🇷;ايراني,iran oto=@car 🇮🇷;هواييه,bisiklet=🚲;سكوتر,scooter=🛵;دراجات,motosiklet=🏍️;باصات,ميكروباص,otobus,minibus=🚌;لودر,حفار,رافعات,vinc,forklift,kepce=🏗️;بيك اب,شاحن,kamyon,مقطور,romork,صهاريج,tanker,سطحه,cekici=🚛;قوارب,tekne=🚤;لوحات,plaka=🔢;تاجير,kiralama=🔑;بطاري,aku =🔋;زيوت=🛢️;غسيل,yikama=🚿;قطع,للقطع,parca,اطارات,lastik,جنط=⚙️;صيان,خدم,ميكانيك,servis,bakim,حداد,فحص=@tool;=@car",
        2 to "قيد الانشا,projeden=🏗️;مقايض,takas=🔄;مكاتب,ofis=💼;اراضي,arsa,بساتين,tarla=🏞️;مزارع,استراحات,ciftlik=🚜;اكواخ,bungalov=🏕️;فلل,villa=🏡;شقق,daire=🏢;محلات,dukkan=🏪;مستودع,depo,مصانع,fabrika=🏭;شاليه,yazlik,يومي,gunluk=🏖️;فنادق,otel=🏨;بنايات,bina=🏬;بيوت,mustakil=🏠;طلاب,ogrenci=🎓;غرف,oda=🛏️;صالات,dugun=🎉;مواقف,otopark=🅿️;للايجار,kiralik=🔑;=@estate",
        3 to "لابتوب,laptop,dizustu=💻;قطع كمبيوتر,bilgisayar parca=@tool;كمبيوتر,مكتبي,bilgisayar,masaustu=🖥️;مراقبه,guvenlik=📹;كاميرات,kamera=📷;تلفزيون,televizyon=📺;العاب,بلاي,oyun=🎮;صوتيات,سماعات,مكبرات,ses sis,hoparlor=🔊;طابعات,yazici=🖨️;راوتر,modem,ستالايت,uydu=📡;شمسي,gunes=🔋;درون,drone=🚁;=@elec",
        5 to "مكيف,klima=❄️;افران,غاز,firin,ocak,مداف,soba=🔥;مكانس,supurge=🧹;مطبخ,mutfak=🍳;جلايات,bulasik=🍽️;برادات ما,sebil,فلاتر,aritma=💧;سخانات,sofben,termosifon=🚿;مراوح,vantilator=🌀;مكاوي,utu=👔;ميكرو,mikro=🍲;قطع,parca=@tool;=@home",
        4 to "اطفال,cocuk=🧸;نوم,فرشات,yatak,اسره=🛏️;طاولات,كراسي,سفره,masa,sandalye,yemek=🍽️;اناره,aydinlat=💡;مطابخ,مطبخ,mutfak=🍳;مكتبي,ofis=🗄️;حدايق,bahce=🌿;حمامات,banyo=🛁;تحف,antika=🏺;=@sofa",
        6 to "ساعات,saat=@watch;عطور,بخور,parfum=💐;مجوهر,taki ,خواتم,yuzuk,ذهب,altin=💍;نظارات,gozluk=👓;حقايب,canta,valiz=👜;كعب,topuklu=👠;احذيه,ayakkabi=👟;مكياج,makyaj=💄;اعراس,gelin=👰;العاب,oyuncak=🧸;رضع,مواليد,bebek=🍼;اقمشه,kumas=🧵;اطفال,cocuk=🧒;عباي,نسايي,فساتين,kadin,elbise=👗;رجالي,erkek=👔;=@wear",
        8 to "تمور,عسل,hurma=🍯;زيت زيتون,بلدي,zeytin,koy,yore=🌿;لحوم,et ve=🍗;خضار,sebze=🥕;البان,اجبان,sut,peynir=🧀;مخابز,firin,unlu=🥖;بيتيه,ev yemek=🍲;قهوه,kahve=☕;مكسرات,kuruyemis=🥜;مجمدات,dondur=❄️;مطاعم,restoran=🍔;شوكولا,حلويات,cikolata,tatli=🍫;مشروبات,icecek=🥤;تنظيف,منظفات,temizlik=🧼;معلبات,konserve=🥫;بهارات,baharat=🌶️;بيض,yumurta=🥚;معمل,مصنع,جمله,fabrika,toptan=📦;=🛒",
        9 to "سايق,sofor=🚗;مبيعات,satis,تسويق,pazarlama=📈;محاسب,muhasebe=📊;مطاعم,restoran=🍳;خياطه,tekstil=👕;بناء,insaat=👷;كهربا,elektrik=🔧;حداده,demir=🔨;معلم,تدريس,ogretmen,egitim=🎓;تمريض,صحه,saglik=💊;برمجه,yazilim=💻;تصميم,tasarim=🎨;تنظيف,temizlik=🧹;توصيل,kurye=🛵;حراسه,guvenlik=🛡️;تجميل,kuafor=💇;زراعه,tarim=🌾;عن بعد,uzaktan=💻;موظف,eleman,isci ar=🤝;ابحث عن عمل,is ari=🙋;=💼",
        7 to "بناء,insaat,دهان,ترميم=🏗️;تصوير,foto=📷;صيان,tamir,servis,bakim=@tool;نقل,شحن,nakliy,tasima,kargo=🚚;تنظيف,temizlik=🧹;تعليم,دورات,لغه,egitim,kurs=🎓;ترجم,tercum=📄;تصميم,tasarim=🎨;تجميل,guzellik=💇;صحه,saglik=💊;سفر,seyahat=✈️;قانون,hukuk=⚖️;=@serv",
        10 to "زراعي,جرار,tarim,traktor,محاريث,حصاد=🚜;مولدات,jenerator=⚡;عدد,aletler=@tool;بناء,insaat=🏗️;مطاعم,restoran=🍳;محلات,magaza=🏪;مضخات,pompa=💧;لحام,kaynak=🔥;حيوانات,hayvan=🐑;اعلاف,yem=🌾;مصانع,ماكين,fabrika,makine=🏭;=⚙️",
        20 to "=📁").mapValues { (_, v) -> v.split(';').map { r -> r.substringBefore('=').split(',').filter { it.isNotEmpty() } to r.substringAfter('=') } }
    fun keyOf(root: Int, path: List<String>): String { val r = rules[root] ?: rules[20]!!
        // اسم القسم نفسه، ثم اسم القسم الذي فوقه: «كيا» داخل «سيارات كورية» تأخذ صورة السيارة
        path.forEachIndexed { i, s -> val n = Smart.norm(s) + " "; val words = n.split(' '); r.firstOrNull { (k, _) -> k.any { w -> if (w.endsWith(' ') || w.length <= 3) w.trim() in words else n.contains(w) } }?.let { return if (i > 0) it.second.substringBefore(' ') else it.second } }
        return r.last().second }
    private val seen = HashMap<String, Boolean>(); private val brush by lazy { android.graphics.Paint() }
    private fun drawn(e: String) = seen.getOrPut(e) { brush.hasGlyph(e) || brush.hasGlyph(e.replace("\uFE0F", "")) }
    fun of(root: Int, path: List<String>): Mark { val k = keyOf(root, path); pics[k.substringBefore(' ')]?.let { return Mark(it, k.substringAfter(' ', "")) }
        return if (drawn(k)) Mark(null, k) else rules[root]?.last()?.second.orEmpty().let { Mark(pics[it], it) } }
}

/** صف القسم الفرعي: كبسولة بإطار ذهبي وأيقونة كبيرة وسهم دائري، كرسم المدير */
@Composable fun SubRow(c: Tile, mark: Subs.Mark, nav: Nav, m: Modifier = Modifier) { val dark = pal === Gold; val n = adCount(c.sub); val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale; val slim = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / fs < 340   // هاتف صغير أو خط كبير: العداد والشارة تحت الاسم
    @Composable fun Count() { if (n > 0) T("$n", Modifier.clip(CircleShape).background(pal.soft).padding(horizontal = 10.dp, vertical = 1.dp), if (slim) 12 else 14, FontWeight.Bold, pal.accent, 1) }
    Box(m.fillMaxWidth().heightIn(min = 76.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Brush.verticalGradient(if (dark) listOf(Color(0xFF2B2521), Color(0xFF1B1714)) else listOf(Color(0xFFFFFFFF), Color(0xFFF9EFE6)))).border(2.5.dp, Brush.verticalGradient(listOf(Color(0xFFF2B950), Color(0xFFD18F26))), CircleShape).clickable { nav.open(c.url) }, Alignment.Center) {
        Row(Modifier.fillMaxWidth().padding(start = if (slim) 15.dp else 20.dp, end = if (slim) 11.dp else 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(if (slim) Modifier.size(70.dp, 62.dp) else Modifier.size(92.dp, 72.dp), Alignment.Center) { if (mark.pic != null) Image(painterResource(mark.pic), null, Modifier.fillMaxSize().padding(vertical = 3.dp), contentScale = ContentScale.Fit) else if (mark.emoji.isNotBlank()) T(mark.emoji, size = ((if (slim) 36 else 42) / fs).toInt())
                if (mark.pic != null && mark.emoji.isNotBlank()) Box(Modifier.align(Alignment.BottomEnd).padding(bottom = 5.dp)) { T(mark.emoji, size = (19 / fs).toInt()) } }
            Spacer(Modifier.width(if (slim) 10.dp else 14.dp)); val ink = if (dark) pal.ink else if (pal === Green) pal.brandDark else Color(0xFF5E0A17)
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) { T(c.name, size = if (slim) 16 else if (c.name.length > 22) 17 else 20, w = FontWeight.ExtraBold, c = ink, max = 2)
                if (slim && (n > 0 || Hot.isNew(c.url))) Row(Modifier.padding(top = 2.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) { Count(); NewTag(c.url) } }
            if (!slim) { NewTag(c.url, Modifier.padding(start = 6.dp)); Spacer(Modifier.width(8.dp)); Count() }; Spacer(Modifier.width(8.dp))
            Box(Modifier.size(if (slim) 38.dp else 46.dp).clip(CircleShape).background(if (dark) Brush.verticalGradient(listOf(Color(0xFFE2BD63), Color(0xFFC0923A))) else if (pal === Green) Brush.verticalGradient(listOf(pal.brand, pal.brandDark)) else Brush.verticalGradient(listOf(Color(0xFFC80A26), Color(0xFF98061B)))), Alignment.Center) { Icon(Fwd, null, Modifier.size(30.dp), tint = if (dark) Color.Black else Color.White) } } } }
