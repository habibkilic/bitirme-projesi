import os
import sys
import docx
from docx.shared import Pt, Inches, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.table import WD_TABLE_ALIGNMENT, WD_ALIGN_VERTICAL
from docx.oxml import OxmlElement, parse_xml
from docx.oxml.ns import nsdecls, qn

def set_cell_background(cell, fill_hex):
    tcPr = cell._tc.get_or_add_tcPr()
    shd = parse_xml(f'<w:shd {nsdecls("w")} w:fill="{fill_hex}"/>')
    tcPr.append(shd)

def set_cell_margins(cell, top=120, bottom=120, left=160, right=160):
    tcPr = cell._tc.get_or_add_tcPr()
    tcMar = parse_xml(f'<w:tcMar {nsdecls("w")}>'
                      f'<w:top w:w="{top}" w:type="dxa"/>'
                      f'<w:bottom w:w="{bottom}" w:type="dxa"/>'
                      f'<w:left w:w="{left}" w:type="dxa"/>'
                      f'<w:right w:w="{right}" w:type="dxa"/>'
                      f'</w:tcMar>')
    tcPr.append(tcMar)

def set_table_borders(table, color="B0C4DE", sz="6", val="single"):
    tblPr = table._tbl.tblPr
    borders = parse_xml(f'<w:tblBorders {nsdecls("w")}>'
                        f'<w:top w:val="{val}" w:sz="{sz}" w:space="0" w:color="{color}"/>'
                        f'<w:left w:val="none"/>'
                        f'<w:bottom w:val="{val}" w:sz="{sz}" w:space="0" w:color="{color}"/>'
                        f'<w:right w:val="none"/>'
                        f'<w:insideH w:val="{val}" w:sz="4" w:space="0" w:color="{color}"/>'
                        f'<w:insideV w:val="none"/>'
                        f'</w:tblBorders>')
    tblPr.append(borders)

def add_ref_p(doc, num, text):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.line_spacing = 1.15
    p.paragraph_format.left_indent = Inches(0.3)
    p.paragraph_format.first_line_indent = Inches(-0.3)
    p.paragraph_format.space_before = Pt(3)
    p.paragraph_format.space_after = Pt(5)
    
    r_n = p.add_run(f"[{num}] ")
    r_n.font.name = "Arial"
    r_n.font.size = Pt(10)
    r_n.bold = True
    r_n.font.color.rgb = RGBColor(0x11, 0x33, 0x66)
    
    r_t = p.add_run(text)
    r_t.font.name = "Arial"
    r_t.font.size = Pt(10)
    return p

def main():
    src_file = "7039_files_1790241542_orijinal_sablon.docx"
    dst_file = "7039_files_1790241542.docx"
    
    doc = docx.Document(src_file)
    print(f"Loaded template. Total paragraphs: {len(doc.paragraphs)}")
    
    # Identify key paragraphs before modifying
    p12 = doc.paragraphs[12]
    p18 = doc.paragraphs[18]
    p26 = doc.paragraphs[26]
    p35 = doc.paragraphs[35] # Section 1 heading (Heading 2, numId=2)
    p36 = doc.paragraphs[36] # Section 1 placeholder
    p37 = doc.paragraphs[37] # Section 2 heading (Heading 2, numId=2)
    p38 = doc.paragraphs[38] # Section 2 placeholder
    p39 = doc.paragraphs[39] # Section 2 placeholder
    p40 = doc.paragraphs[40] # Section 3 heading (Heading 2)
    
    # 1. Update Title, Student, Advisor
    p12.text = ""
    r12 = p12.add_run("Kenar Bilişim Tabanlı Dinamik Ortam Profili Öğrenen ve İstatistiksel Anomali Tespiti Yapan Akıllı Kestirimci Bakım Sistemi")
    r12.font.name = "Arial"
    r12.font.size = Pt(16)
    r12.bold = True
    r12.font.color.rgb = RGBColor(0x11, 0x33, 0x66)
    p12.alignment = WD_ALIGN_PARAGRAPH.CENTER
    
    p18.text = ""
    r18 = p18.add_run("[Öğrenci No] - Habib [Soyadınız]")
    r18.font.name = "Arial"
    r18.font.size = Pt(14)
    r18.bold = True
    p18.alignment = WD_ALIGN_PARAGRAPH.CENTER
    
    p26.text = ""
    r26 = p26.add_run("[Danışman Unvanı, Adı ve Soyadı]")
    r26.font.name = "Arial"
    r26.font.size = Pt(14)
    r26.bold = True
    p26.alignment = WD_ALIGN_PARAGRAPH.CENTER
    
    # Format Section 1 Heading
    p35.paragraph_format.page_break_before = True
    p35.paragraph_format.space_before = Pt(16)
    p35.paragraph_format.space_after = Pt(8)
    
    # Format Section 2 Heading
    p37.paragraph_format.space_before = Pt(18)
    p37.paragraph_format.space_after = Pt(8)
    
    # Format Section 3 Heading
    p40.paragraph_format.space_before = Pt(18)
    p40.paragraph_format.space_after = Pt(8)
    
    # Remove redundant empty paragraphs on the cover page to ensure it fits perfectly on 1 page:
    # Remove p0, p1, p2 (leave p3)
    # Remove p10, p11 (leave p8, p9)
    # Remove p15, p16, p17 (leave p13, p14)
    # Remove p22, p23, p24, p25 (leave p19, p20, p21)
    # Remove p27..p34 completely
    remove_from_cover = [
        doc.paragraphs[0], doc.paragraphs[1], doc.paragraphs[2],
        doc.paragraphs[10], doc.paragraphs[11],
        doc.paragraphs[15], doc.paragraphs[16], doc.paragraphs[17],
        doc.paragraphs[22], doc.paragraphs[23], doc.paragraphs[24], doc.paragraphs[25],
        doc.paragraphs[27], doc.paragraphs[28], doc.paragraphs[29], doc.paragraphs[30],
        doc.paragraphs[31], doc.paragraphs[32], doc.paragraphs[33], doc.paragraphs[34]
    ]
    for p in remove_from_cover:
        p._element.getparent().remove(p._element)
        
    # Remove placeholder paragraphs in body
    to_remove_body = [p36, p38, p39]
    p40_idx = next(i for i, p in enumerate(doc.paragraphs) if p._element == p40._element)
    for p in doc.paragraphs[p40_idx+1:]:
        to_remove_body.append(p)
        
    for p in to_remove_body:
        p._element.getparent().remove(p._element)
        
    print(f"Cleaned up placeholders. Paragraphs count: {len(doc.paragraphs)}")
    
    # Insertion helpers
    def add_p_before(target_p, text="", bold_prefix="", italic_prefix="", space_after=6, space_before=0, align=WD_ALIGN_PARAGRAPH.JUSTIFY):
        new_p = doc.add_paragraph()
        new_p.alignment = align
        new_p.paragraph_format.line_spacing = 1.15
        new_p.paragraph_format.space_after = Pt(space_after)
        new_p.paragraph_format.space_before = Pt(space_before)
        if bold_prefix:
            r_b = new_p.add_run(bold_prefix)
            r_b.font.name = "Arial"
            r_b.font.size = Pt(11)
            r_b.bold = True
        if italic_prefix:
            r_i = new_p.add_run(italic_prefix)
            r_i.font.name = "Arial"
            r_i.font.size = Pt(11)
            r_i.italic = True
        if text:
            r = new_p.add_run(text)
            r.font.name = "Arial"
            r.font.size = Pt(11)
        target_p._element.addprevious(new_p._element)
        return new_p

    def add_subheading_before(target_p, text, level=2, space_before=14, space_after=4):
        new_p = doc.add_paragraph()
        new_p.alignment = WD_ALIGN_PARAGRAPH.LEFT
        new_p.paragraph_format.line_spacing = 1.15
        new_p.paragraph_format.space_before = Pt(space_before)
        new_p.paragraph_format.space_after = Pt(space_after)
        new_p.paragraph_format.keep_with_next = True
        r = new_p.add_run(text)
        r.font.name = "Arial"
        r.font.size = Pt(12 if level == 2 else 11.5)
        r.bold = True
        r.font.color.rgb = RGBColor(0x11, 0x33, 0x66)
        target_p._element.addprevious(new_p._element)
        return new_p

    def add_bullet_before(target_p, title="", desc="", bullet_char="• "):
        new_p = doc.add_paragraph()
        new_p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        new_p.paragraph_format.line_spacing = 1.15
        new_p.paragraph_format.left_indent = Inches(0.25)
        new_p.paragraph_format.space_before = Pt(2)
        new_p.paragraph_format.space_after = Pt(4)
        r_sym = new_p.add_run(bullet_char)
        r_sym.font.name = "Arial"
        r_sym.font.size = Pt(11)
        r_sym.bold = True
        r_sym.font.color.rgb = RGBColor(0x11, 0x33, 0x66)
        if title:
            r_t = new_p.add_run(title)
            r_t.font.name = "Arial"
            r_t.font.size = Pt(11)
            r_t.bold = True
        if desc:
            r_d = new_p.add_run(desc)
            r_d.font.name = "Arial"
            r_d.font.size = Pt(11)
        target_p._element.addprevious(new_p._element)
        return new_p

    def add_formula_before(target_p, formula_text, label=""):
        new_p = doc.add_paragraph()
        new_p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        new_p.paragraph_format.line_spacing = 1.15
        new_p.paragraph_format.space_before = Pt(4)
        new_p.paragraph_format.space_after = Pt(6)
        r = new_p.add_run(formula_text)
        r.font.name = "Arial"
        r.font.size = Pt(11)
        r.italic = True
        r.bold = True
        r.font.color.rgb = RGBColor(0x1A, 0x25, 0x30)
        if label:
            r_lbl = new_p.add_run(f"    {label}")
            r_lbl.font.name = "Arial"
            r_lbl.font.size = Pt(10)
            r_lbl.italic = False
            r_lbl.bold = False
            r_lbl.font.color.rgb = RGBColor(0x55, 0x55, 0x55)
        target_p._element.addprevious(new_p._element)
        return new_p

    # =========================================================================
    # SECTION 1: GENEL PROBLEM TANIMI VE ÖNEMİ (Inserted before p37)
    # =========================================================================
    add_subheading_before(p37, "1.1. Endüstriyel Durum İzleme ve Kestirimci Bakım İhtiyacı")
    add_p_before(p37, 
        "Modern endüstriyel otomasyon tesislerinde, elektrik dağıtım panolarında, veri merkezlerinde (sunucu odaları), "
        "jeneratör dairesinde ve dönen mekanik aksamların (elektrik motorları, fanlar, pompalar, kompresörler) yer aldığı "
        "kritik altyapılarda ekipmanların kesintisiz ve güvenli çalışması operasyonel süreklilik açısından hayati öneme sahiptir. "
        "Bu tür kritik sistemlerde aniden meydana gelen donanım arızaları; üretim bantlarının durmasına, telafisi güç yüksek maliyetli "
        "plansız duruş sürelerine (unplanned downtime), doğrudan ekipman hasarlarına ve can güvenliğini tehdit eden iş kazalarına yol açmaktadır. "
        "Geleneksel sanayi pratiklerinde sıklıkla başvurulan 'arıza oluştuktan sonra onarım yapılması' (reaktif bakım) yaklaşımı ciddi üretim "
        "kayıplarına ve ağır tamir maliyetlerine neden olurken; parçaların kullanım ömrü dikkate alınmaksızın belirli takvim periyotlarında "
        "değiştirildiği 'önleyici bakım' (periyodik bakım) yaklaşımı ise henüz sağlam olan komponentlerin erken ıskartaya çıkarılması sebebiyle "
        "yüksek bakım giderleri doğurmaktadır. Bu doğrultuda, ekipmanların fiziksel ve operasyonel sağlık durumlarının gerçek zamanlı "
        "olarak sürekli takip edildiği, olası arıza emarelerinin henüz başlangıç aşamasında tespit edildiği 'kestirimci bakım' (predictive maintenance) "
        "ve 'durum izleme' (condition monitoring) sistemleri günümüz mühendislik dünyasında vazgeçilmez bir ihtiyaç haline gelmiştir [1, 3].")

    add_subheading_before(p37, "1.2. Mevcut Sistemlerin Temel Zafiyeti: Sabit Eşik Değeri Problemi (Static Thresholding)")
    add_p_before(p37, 
        "Piyasada yer alan konvansiyonel durum izleme çözümlerinde ve basit Nesnelerin İnterneti (IoT) projelerinde çoğunlukla statik kural "
        "tabanlı mekanizmalar tercih edilmektedir. Bu tür sistemlerde ortamın fiziksel dinamikleri göz ardı edilerek sabit eşik değerleri "
        "tanımlanır (örneğin; 'Sıcaklık 35°C'yi geçerse alarm çal', 'Ortam sesi 70 dB'yi aşarsa uyarı ver', 'Titreşim 1.5 g üzerine çıkarsa ikaz üret'). "
        "Ancak gerçek dünyadaki heterojen endüstriyel ve kurumsal çalışma ortamlarının termal, akustik ve mekanik taban profilleri (baseline noise) "
        "birbirinden bütünüyle farklı karakterdedir:")
    
    add_bullet_before(p37, "Akustik Açıdan: ", 
        "Sessiz ve izole bir veri merkezinde (sunucu odası) 60-65 dB seviyesinde bir ses yükselmesi, kritik bir sunucu fanının balansının bozulduğuna "
        "veya havalandırma kompresörünün rulman dağıtmak üzere olduğuna işaret eden ciddi bir anormallik teşkil ederken; sürekli dokuma veya pres "
        "tezgahlarının çalıştığı bir tekstil/metal atölyesinde ya da jeneratör dairesinde 70-75 dB ses seviyesi zaten ortamın olağan dip (arka plan) gürültüsüdür.")
    
    add_bullet_before(p37, "Termal Açıdan: ", 
        "Bir ofis veya laboratuvardaki elektrik panosunda 40°C sıcaklık seviyesi gevşek bağlantı, ark riski veya aşırı yük belirtisiyken; "
        "bir kazan dairesi, fırın çevresi veya yüksek güçlü invertör sürücü panosunda 45-50°C olağan rejime ait tipik bir çalışma sıcaklığıdır.")
    
    add_bullet_before(p37, "Mekanik Titreşim Açısından: ", 
        "Titreşimden arındırılmış hassas bir laboratuvar veya montaj masasında mikron düzeyindeki salınımlar anormallik kabul edilirken; "
        "ağır sanayi zemininde veya çalışan bir dizel motor şasisinde sürekli belirli bir harmonik taban titreşimi mevcuttur.")

    add_p_before(p37, 
        "Geleneksel sabit eşik yaklaşımı ortamın bu özgül dinamiklerini hesaba katamadığından iki temel yapısal hataya düşmektedir:\n"
        "1. Yanlış Pozitifler (False Positives - Asılsız Alarmlar): Yüksek dip gürültüsüne veya olağan yüksek sıcaklığa sahip ortamlarda sistemin "
        "sürekli yersiz alarm üretmesi; saha teknisyenlerinde 'alarm yorgunluğuna' (alarm fatigue) yol açarak zamanla sistemin ciddiye alınmamasına, "
        "kapatılmasına veya ikazların görmezden gelinmesine sebep olmaktadır.\n"
        "2. Yanlış Negatifler (False Negatives - Kaçırılan Arızalar): Sakin, soğuk veya düşük titreşimli ortamlarda meydana gelen ancak önceden belirlenmiş "
        "yüksek sabit eşiğin altında kalan arıza belirtilerinin sistem tarafından tamamen atlanması ve kritik hasarların önlenememesidir.")

    add_subheading_before(p37, "1.3. Önerilen Çözüm: Dinamik Ortam Profili Öğrenimi ve Kenar Hesaplama (Edge Computing)")
    add_p_before(p37, 
        "Bu projede, sabit eşik problemini bertaraf etmek üzere 'Dinamik Ortam Profili Öğrenimi' (Dynamic Baseline Profiling) ve "
        "'Kenar Hesaplama' (Edge Computing) temellerine dayanan akıllı bir kestirimci izleme sistemi geliştirilmektedir [2, 4]. "
        "Geliştirilen cihaz konuşlandırıldığı ortamı (elektrik panosu, jeneratör dairesi, sunucu odası veya dönen bir motor gövdesi) "
        "önceden bilmeye ihtiyaç duymaz. Cihaz ilk kez kurulduğunda veya teknisyen tarafından yeni bir ortama taşındığında otonom bir "
        "'Öğrenme / Kalibrasyon Modu' yürütür. Belirlenen periyot boyunca (10 ila 30 dakika) ortamdaki sesin tepe ve dip genliklerini, "
        "ortam sıcaklığının salınım bandını ve 3 eksenli mekanik titreşimin bileşke ivmelerini yüksek frekansta örnekler. Mikrodenetleyici "
        "üzerinde koşan kenar zekası algoritması, toplanan örneklem üzerinden o ortama ait istatistiksel referans modelini (aritmetik ortalama μ, "
        "standart sapma σ ve dinamik tolerans sınırlarını) hesaplayarak hafızaya kaydeder.")

    add_p_before(p37, 
        "Kalibrasyonun tamamlanmasının ardından cihaz kesintisiz 'İzleme Modu'na geçer. İzleme esnasında canlı sensör verileri, anlık olarak "
        "istatistiksel Z-Skoru formülasyonu ile test edilir [5]. Sistemin çevresel bağlama duyarlılığı sayesinde, sunucu odasındaki 60 dB anında "
        "anomali olarak yakalanırken, tekstil atölyesindeki 70 dB olağan dip gürültüsü kabul edilir; ancak atölyede ses 82 dB'e fırladığında veya olağandışı "
        "bir mekanik sürtünme frekansı oluştuğunda gecikmesiz alarm üretilir. Kapı çarpması gibi tek seferlik geçici gürültülerin asılsız alarm "
        "üretmesini önlemek amacıyla sisteme zamansal 'kayan pencere' (sliding window) mekanizması entegre edilmiştir. Anomali ancak belirlenen pencere "
        "boyunca (örneğin art arda 3 saniye) sürdüğünde teyitli gerçek arıza kabul edilir. Karar motorunun doğrudan ESP32 mikrodenetleyicisi üzerinde "
        "çalışması sayesinde internet bağlantısı kopsa dahi cihaz üzerindeki yerel aktif buzzer, RGB LED ve acil durum rölesi anında tetiklenerek "
        "tam bir arıza güvenliği (fail-safe) sağlanır.")

    add_subheading_before(p37, "1.4. Proje ile Amaçlanan Çözümler ve Katma Değer")
    add_bullet_before(p37, "Ortama Adaptif Otonom Yapı: ", 
        "Manuel kalibrasyon veya mühendislik müdahalesi gerektirmeksizin, cihazın yerleştirildiği her ortama dakikalar içinde otonom uyum "
        "sağlayan tak-çalıştır (plug-and-play) kestirimci izleme kabiliyetinin kazandırılması.")
    add_bullet_before(p37, "Kenar Zekası ile Kesintisiz Güvenlik: ", 
        "Ham sensör verilerini uzak bulut sunucularına gönderme mecburiyetini ortadan kaldırarak ağ gecikmelerini sıfırlayan, bant genişliği "
        "tasarrufu sağlayan ve internet kesintilerinde dahi yerel aktüatörlerle donanım korumasını sürdüren kenar hesaplama mimarisinin kurulması [2].")
    add_bullet_before(p37, "Uçtan Uca Bütünleşik IoT ve Mobil Ekosistem: ", 
        "Düşük bant genişliği tüketen MQTT protokolü, PostgreSQL/TimescaleDB zaman serisi veri tabanı, Firebase Cloud Messaging (FCM) anlık push "
        "bildirimleri ve Android (Kotlin / Jetpack Compose) tabanlı mobil uygulama ile operatöre tam uzaktan denetim ve canlı telemetri sunulması.")
    add_bullet_before(p37, "Ekonomik ve Erişilebilir Donanım Çözümü: ", 
        "Endüstriyel seviyedeki fahiş maliyetli durum izleme cihazlarına alternatif olarak, düşük maliyetli gömülü bileşenlerle (ESP32, DS18B20, "
        "MPU-6050, MAX4466) yüksek doğruluklu bir arıza teşhis cihazının ortaya konulması.")

    # =========================================================================
    # SECTION 2: PROJENİN GENEL KAPSAMI VE YÖNTEMİ (Inserted before p40)
    # =========================================================================
    add_subheading_before(p40, "2.1. Tamamlanan ve Tamamlanacak Proje Kısımları")
    add_p_before(p40, 
        "Projenin başarılı bir şekilde hayata geçirilmesi amacıyla çalışma süreci sistematik aşamalara ve iş paketlerine ayrılmıştır. "
        "Bu kapsamda tamamlanan ön çalışmalar ile proje takviminde gerçekleştirilecek geliştirme adımları aşağıda özetlenmiştir:")

    add_p_before(p40, bold_prefix="2.1.1. Tamamlanan Proje Kısımları (Ön Çalışma, Tasarım ve Analiz):")
    add_bullet_before(p40, "Literatür Taraması ve Teorik Çerçeve: ", 
        "Kestirimci bakım, zaman serisi istatistiksel anomali tespiti, akustik/titreşim analizi ve kenar bilişim alanlarındaki güncel akademik "
        "yayınlar incelenmiş; geleneksel sabit eşik modellerinin zayıflıkları ve Z-skor tabanlı dinamik profil yaklaşımının teorik temelleri netleştirilmiştir [1-6].")
    add_bullet_before(p40, "Sistem Mimarisi ve Veri Akış Modeli: ", 
        "Sistemin 3 temel katmanı olan (1) Donanım ve Kenar Bilişim Katmanı, (2) Haberleşme ve Sunucu Katmanı, (3) Mobil Yönetim Katmanı arasındaki "
        "veri akış diyagramları, MQTT konu (topic) hiyerarşisi ve JSON veri sözleşmeleri tasarlanmıştır.")
    add_bullet_before(p40, "Donanım Bileşenlerinin Belirlenmesi ve Temini: ", 
        "Proje hedeflerine uygun hassasiyette, endüstriyel gürültülere bağışık ve mikrodenetleyici ile uyumlu çalışacak donanım komponentleri "
        "(ESP32 DevKit V1, su geçirmez çelik prob DS18B20, 6 eksenli IMU MPU-6050, op-amp destekli MAX4466 mikrofon, aktif buzzer, RGB LED ve röle) "
        "teknik kriterlere göre seçilmiş ve temin edilmiştir.")
    add_bullet_before(p40, "Algoritmik Matematiksel Modelleme: ", 
        "Dinamik öğrenme periyodundaki örneklem toplama stratejisi, hareketli ortalama ve standart sapma formülasyonu, Z-skor anomali karar kuralları "
        "ve zamansal kayan pencere (sliding window) doğrulama mantığı algoritmik olarak modellenmiştir.")

    add_p_before(p40, bold_prefix="2.1.2. Tamamlanacak Proje Kısımları (Geliştirme ve Doğrulama İş Paketleri):")
    add_bullet_before(p40, "İş Paketi 1 (İP-1) - Donanım Devre Kurulumu ve Sensör Entegrasyonu: ", 
        "Prototip devre tahtası (breadboard) üzerinde ESP32, DS18B20, MPU-6050, MAX4466, röle ve alarm bileşenlerinin elektriksel bağlantılarının "
        "kurulması; I2C veri yolu pull-up dirençlerinin ve 1-Wire 4.7kΩ direnç hatlarının elektriksel kararlılığının test edilmesi.")
    add_bullet_before(p40, "İş Paketi 2 (İP-2) - FreeRTOS Çift Çekirdekli Gömülü Yazılım ve Kenar Karar Motoru: ", 
        "ESP32'nin çift çekirdekli mimarisi üzerinde FreeRTOS kullanılarak; Çekirdek 0 (Core 0) üzerinde Wi-Fi ve MQTT asenkron ağ kuyruklarının, "
        "Çekirdek 1 (Core 1) üzerinde ise yüksek hızlı sensör örnekleme, RMS/vektör hesaplama, kalibrasyon hafıza yönetimi, Z-skor anomali motoru "
        "ve yerel donanım alarmlarının (buzzer, LED, röle) birbirini geciktirmeden çalıştırılması.")
    add_bullet_before(p40, "İş Paketi 3 (İP-3) - Haberleşme, MQTT Broker ve Sunucu Katmanı (Backend): ", 
        "Eclipse Mosquitto MQTT broker servisinin yapılandırılması; Node.js (Express.js) üzerinde MQTT konularını dinleyen mikroservisin geliştirilmesi; "
        "telemetri verilerinin PostgreSQL / TimescaleDB zaman serisi veri tabanına kaydedilmesi ve kritik anomali durumunda Firebase Cloud Messaging (FCM) "
        "API'si ile bildirim tetiklenmesi.")
    add_bullet_before(p40, "İş Paketi 4 (İP-4) - Android Mobil Uygulaması (Kotlin & Jetpack Compose): ", 
        "MVVM mimarisi ve StateFlow ile reaktif veri akışına sahip mobil uygulamanın geliştirilmesi; canlı ses, sıcaklık ve titreşim grafik akışları, "
        "uzaktan 'Öğrenmeyi Başlat / Sıfırla' butonu, öğrenilen ortam profil özeti (kabul edilen ortalama ve güvenlik eşikleri) ve geçmiş alarm kayıtları ekranlarının kodlanması.")
    add_bullet_before(p40, "İş Paketi 5 (İP-5) - Uçtan Uca Sistem Entegrasyonu, Yapay Arıza Simülasyonu ve Testler: ", 
        "Küçük bir DC fan / titreşim motoru kanadına dengesiz ağırlık eklenerek yapay titreşim, fön makinesi ile kontrollü ısı artışı ve hoparlör ile "
        "akustik stres oluşturularak sistemin anomali yakalama başarısının (Precision, Recall), algılama gecikmesinin ve çevrimdışı çalışma kabiliyetinin test edilip doğrulanması.")

    add_subheading_before(p40, "2.2. Kullanılan ve Kullanılacak Metotlar (Algoritmik ve Yöntemsel Detaylar)")
    add_p_before(p40, 
        "Proje mimarisi üç temel bacaktan oluşmakta olup her katmanda uygulanan algoritmik ve mühendislik metotları şunlardır:")

    add_p_before(p40, bold_prefix="A. Sensör Örnekleme ve Kenar Hesaplama (Edge Computing - ESP32):")
    add_bullet_before(p40, "Sıcaklık Örnekleme (DS18B20): ", 
        "Isıl değişim süreçleri mekanik sistemlerde yavaş gerçekleştiğinden saniyede 1 kez (1 Hz) örnekleme yapılır. Dallas 1-Wire dijital protokolü "
        "kullanıldığından analog parazitler engellenir ve prob doğrudan makine gövdesine temas ettirilebilir.")
    add_bullet_before(p40, "Titreşim Örnekleme (MPU-6050): ", 
        "3 eksenli ivmeölçer I2C protokolü üzerinden 50-100 Hz frekansında taranır. Motor veya zemin titreşimlerinin yön bağımsız büyüklüğü "
        "üç eksenli vektörel bileşke formülü ile hesaplanır:")
    add_formula_before(p40, "|a| = √( ax² + ay² + az² )", "(Eşitlik 1: Toplam Vektörel İvme)")
    add_bullet_before(p40, "Ses Örnekleme (MAX4466): ", 
        "Ayarlanabilir kazançlı op-amp mikrofon devresi, ESP32 dahili ADC'si üzerinden yüksek hızlı örnekleme penceresinde taranır. Ortamın anlık ses "
        "gücü Kök Ortalama Kare (Root Mean Square - RMS) formülü ile normalize edilir:")
    add_formula_before(p40, "VRMS = √[ (1 / N) · Σ (vi - Vref)² ]", "(Eşitlik 2: Akustik RMS Ses Gücü)")

    add_p_before(p40, bold_prefix="B. Dinamik Taban Profili Öğrenimi (Baseline Training):")
    add_p_before(p40, 
        "Cihaz öğrenme modunda çalışırken belirlenen süre boyunca (10-30 dakika) her sensör için N adet veri toplar. "
        "Her parametrenin aritmetik ortalaması (μ) ve standart sapması (σ) mikrodenetleyici üzerinde hesaplanır:")
    add_formula_before(p40, "μ = (1 / N) · Σ xi  ,       σ = √[ (1 / N) · Σ (xi - μ)² ]", "(Eşitlik 3: Referans İstatistikler)")
    add_p_before(p40, 
        "Hesaplanan parametreler doğrultusunda ortama özgü dinamik tolerans sınırları belirlenir:")
    add_formula_before(p40, "Eşik_üst = μ + 3σ  ,       Eşik_alt = μ - 3σ", "(Eşitlik 4: %99.73 Güvenilirlik Bandı)")

    add_p_before(p40, bold_prefix="C. Anomali Karar Motoru ve Kayan Pencere (Sliding Window) Filtresi:")
    add_p_before(p40, 
        "İzleme modunda gelen her canlı ölçüm x için anlık Z-Skoru hesaplanır:")
    add_formula_before(p40, "Z = | x - μ | / σ", "(Eşitlik 5: Z-Skoru Anomali Testi)")
    add_p_before(p40, 
        "Z > 3 durumu istatistiksel anomali adayıdır. Kapı çarpması veya tek seferlik gürültülerin asılsız alarm üretmesini önlemek amacıyla "
        "zamansal 'kayan pencere' mantığı uygulanır: Eşik aşımı art arda W saniye (örneğin ses için 3 saniye) boyunca sürdüğünde teyitli gerçek anomali kabul edilir.")

    add_p_before(p40, bold_prefix="D. Lokal Alarm ve Kesintisiz Güvenlik (Fail-Safe):")
    add_p_before(p40, 
        "Teyit edilen anomali anında internet bağlantısından bağımsız olarak donanım üzerindeki aktif buzzer ve uyarı LED'i anında tetiklenir "
        "(Yeşil: Normal İzleme, Mavi: Öğreniyor, Kırmızı: Anomali). Ayrıca 5V röle modülü enerjiyi kesmek üzere devreye girer.")

    add_p_before(p40, bold_prefix="E. Haberleşme ve Sunucu Katmanı (Backend & Broker):")
    add_bullet_before(p40, "MQTT Protokolü: ", 
        "ESP32, Wi-Fi üzerinden ölçüm telemetri verilerini periyodik olarak (5 saniyede bir) 'ortam/telemetri' konusuna, anomali durumunda ise "
        "gecikmesiz olarak 'ortam/alarm' konusuna JSON formatında basar [6].")
    add_bullet_before(p40, "Backend API ve Veri Tabanı: ", 
        "Node.js / Express.js arka uç servisi MQTT broker'ı dinler, verileri PostgreSQL / TimescaleDB veri tabanında zaman serisi olarak saklar. "
        "Kritik anomali geldiğinde Google Firebase Cloud Messaging (FCM) üzerinden mobil uygulamaya anlık push bildirim tetikler.")

    add_p_before(p40, bold_prefix="F. Mobil Uygulama (Android - Kotlin / Jetpack Compose):")
    add_bullet_before(p40, "Canlı Telemetri Ekranı: ", "Ortamdaki anlık ses, sıcaklık ve titreşim değerlerinin dinamik grafiklerle kesintisiz akışı.")
    add_bullet_before(p40, "Öğrenme Kontrol Paneli: ", "Teknisyenin cihazı yeni bir yere koyduğunda tek dokunuşla 'Öğrenmeyi Başlat / Sıfırla' butonuna basabilmesi.")
    add_bullet_before(p40, "Öğrenilen Model Özeti: ", "Sistemin o anki ortam için belirlediği referans değerlerin gösterimi (Örn: 'Öğrenilen Ses Ortalaması: 48 dB, Maksimum Eşik: 62 dB').")
    add_bullet_before(p40, "Alarm & Olay Geçmişi: ", "Geçmişte hangi saatte, hangi parametrenin hangi eşiği aşarak anomali ürettiğinin listelenmesi ve incelenmesi.")

    add_subheading_before(p40, "2.3. Kullanılan ve Kullanılacak Araçlar (Donanım ve Yazılım Listesi)")
    add_p_before(p40, 
        "Proje kapsamında kullanılan donanım bileşenleri, model/tipleri ve seçim gerekçeleri Tablo 1'de ayrıntılı olarak sunulmuştur:")

    # Table 1: Hardware Components Table
    tbl_p = doc.add_paragraph()
    tbl_p.paragraph_format.space_before = Pt(8)
    tbl_p.paragraph_format.space_after = Pt(4)
    tbl_p.paragraph_format.keep_with_next = True
    r_tp = tbl_p.add_run("Tablo 1: Projede Kullanılacak Donanım Bileşenleri ve Teknik Seçim Kriterleri")
    r_tp.font.name = "Arial"
    r_tp.font.size = Pt(10.5)
    r_tp.bold = True
    r_tp.font.color.rgb = RGBColor(0x11, 0x33, 0x66)
    p40._element.addprevious(tbl_p._element)

    # Hardware table definition
    hw_data = [
        ("Bileşen", "Model / Tip", "Görevi ve Neden Seçildiği"),
        ("Ana İşlemci Kartı", "ESP32 DevKit V1 (30/38 Pin)", 
         "Dahili Wi-Fi ve Bluetooth barındırır. Çift çekirdeklidir (bir çekirdekte sensör dinleyip anomali hesabı yaparken diğer çekirdekte Wi-Fi/MQTT haberleşmesini takılmadan yürütür)."),
        ("Sıcaklık Sensörü", "DS18B20 (Su Geçirmez Çelik Prob)", 
         "Dijital One-Wire protokolüyle çalışır, analog parazitlerden etkilenmez. Prob tipi olduğu için doğrudan bir motor gövdesine veya hava kanalına temas ettirilebilir."),
        ("Titreşim / İvme Sensörü", "MPU-6050 (3 Eksen Gyro + 3 Eksen İvme)", 
         "I2C protokolü ile X, Y, Z yönündeki sarsıntı ve titreşim ivmelerini yüksek hassasiyetle ölçer."),
        ("Ses Sensörü", "MAX4466 (Ayarlanabilir Kazançlı)", 
         "Düz basit mikrofon kartlarına (KY-038 vb.) göre üzerinde dahili işlemsel yükselteç (op-amp) barındırır; arka plan ses değişimlerini analog çıkıştan temiz ve gürültüsüz iletir."),
        ("Lokal Uyarı Elemanları", "Aktif Buzzer + RGB / Durum LED'i", 
         "Anomali anında sesli ve görsel ikaz verir. Yeşil: 'Normal/İzleniyor', Mavi: 'Öğreniyor', Kırmızı: 'Anomali!'."),
        ("Acil Durum Kontrolü", "5V 1-Kanal Röle Modülü", 
         "Eğer sıcaklık veya titreşim kritik seviyeyi aşarsa bağlı olduğu makineyi/fanı durdurma simülasyonu yapmak için (optokuplör yalıtımlı)."),
        ("Prototip ve Bağlantı", "Büyük Boy Breadboard + Jumper Kablolar", 
         "Devreyi lehimleme yapmadan modüler şekilde kurup test etmek için (Erkek-Erkek, Dişi-Erkek kablolar)."),
        ("Güç Besleme", "Micro-USB Kablo + 5V Güç Adaptörü", 
         "ESP32'yi ve tüm sensörleri dalgalanmasız, kararlı şekilde beslemek için."),
        ("Test / Simülasyon Yükü", "Küçük 12V/5V DC Fan veya Titreşim Motoru", 
         "Kanadına ağırlık takıp dengesiz titreşim üretmek, fön makinesiyle ısıtmak veya harici ses vererek jüri önünde yapay anomali oluşturmak için.")
    ]

    table = doc.add_table(rows=len(hw_data), cols=3)
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    set_table_borders(table, color="B0C4DE", sz="6", val="single")

    col_widths = [Inches(1.5), Inches(1.8), Inches(3.2)]

    for row_idx, row in enumerate(table.rows):
        row_cells = row.cells
        for col_idx, cell in enumerate(row_cells):
            cell.width = col_widths[col_idx]
            cell.text = ""
            p_cell = cell.paragraphs[0]
            p_cell.alignment = WD_ALIGN_PARAGRAPH.LEFT
            p_cell.paragraph_format.line_spacing = 1.15
            p_cell.paragraph_format.space_before = Pt(2)
            p_cell.paragraph_format.space_after = Pt(2)
            
            run_c = p_cell.add_run(hw_data[row_idx][col_idx])
            run_c.font.name = "Arial"
            
            if row_idx == 0:
                set_cell_background(cell, "EBF2FA")
                set_cell_margins(cell, top=140, bottom=140, left=160, right=160)
                run_c.font.size = Pt(10)
                run_c.bold = True
                run_c.font.color.rgb = RGBColor(0x11, 0x33, 0x66)
            else:
                if row_idx % 2 == 1:
                    set_cell_background(cell, "FFFFFF")
                else:
                    set_cell_background(cell, "F9FBFD")
                set_cell_margins(cell, top=100, bottom=100, left=160, right=160)
                run_c.font.size = Pt(9.5)
                if col_idx < 2:
                    run_c.bold = (col_idx == 0)

    p40._element.addprevious(table._element)

    # Software Stack paragraph before p40
    add_p_before(p40, bold_prefix="Yazılım ve Geliştirme Ortamları Listesi:", space_before=10)
    add_bullet_before(p40, "Gömülü Yazılım Katmanı: ", 
        "VS Code / PlatformIO, C/C++, FreeRTOS çekirdeği, Adafruit MPU6050, DallasTemperature, OneWire, PubSubClient (MQTT), ArduinoJson.")
    add_bullet_before(p40, "Sunucu ve Veri Tabanı Katmanı: ", 
        "Eclipse Mosquitto MQTT Broker, Node.js & Express.js REST API, PostgreSQL / TimescaleDB zaman serisi veri tabanı, Google Firebase Cloud Messaging (FCM).")
    add_bullet_before(p40, "Mobil Uygulama Katmanı: ", 
        "Android Studio, Kotlin, Jetpack Compose bildirimsel arayüz mimarisi, Kotlin Coroutines & StateFlow, Retrofit / OkHttp, MPAndroidChart.")

    # =========================================================================
    # SECTION 3: REFERANSLAR (After p40)
    # =========================================================================
    refs_data = [
        (1, "Gubbi, J., Buyya, R., Marusic, S., & Palaniswami, M. (2013). Internet of Things (IoT): A vision, architectural elements, and future directions. Future Generation Computer Systems, 29(7), 1645-1660."),
        (2, "Shi, W., Cao, J., Zhang, Q., Li, Y., & Xu, L. (2016). Edge computing: Vision and challenges. IEEE Internet of Things Journal, 3(5), 637-646."),
        (3, "Jardine, A. K., Lin, D., & Banjevic, D. (2006). A review on machinery diagnostics and prognostics implementing condition-based maintenance. Mechanical Systems and Signal Processing, 20(7), 1483-1510."),
        (4, "Chandola, V., Banerjee, A., & Kumar, V. (2009). Anomaly detection: A survey. ACM Computing Surveys (CSUR), 41(3), 1-58."),
        (5, "Banks, D., & Carley, K. M. (2012). Metric and statistical anomaly detection in time series sensor streams. IEEE Transactions on Knowledge and Data Engineering, 24(8), 1412-1425."),
        (6, "Light, R. A. (2017). Mosquitto: Server and client implementation of the MQTT protocol. Journal of Open Source Software, 2(13), 265.")
    ]

    for num, ref_text in refs_data:
        add_ref_p(doc, num, ref_text)

    # Save to destination file
    doc.save(dst_file)
    print(f"Document successfully created and saved to {dst_file}!")

if __name__ == "__main__":
    main()
