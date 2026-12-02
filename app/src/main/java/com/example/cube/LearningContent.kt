package com.example.cube

enum class SolvingMethod(
    val id: String,
    val title: String,
    val shortTitle: String,
    val level: String,
    val summary: String
) {
    NOTATION(
        id = "NOTATION",
        title = "Notasi Dasar 3x3",
        shortTitle = "Notasi",
        level = "Dasar",
        summary = "Pahami huruf gerakan R, L, U, D, F, B, tanda aksen ('), dan angka 2 sebelum mempelajari rumus."
    ),
    LBL(
        id = "LBL",
        title = "Metode Pemula (Layer by Layer)",
        shortTitle = "Pemula",
        level = "Pemula",
        summary = "Metode lapis demi lapis paling ramah pemula dari Cross putih hingga menyusun seluruh sisi kubus."
    ),
    CFOP(
        id = "CFOP",
        title = "Metode CFOP (Fridrich)",
        shortTitle = "CFOP",
        level = "Menengah - Pro",
        summary = "Metode speedcubing terpopuler dunia: Cross, F2L (dua lapis sekaligus), OLL, dan PLL."
    ),
    ROUX(
        id = "ROUX",
        title = "Metode Roux (Block Building)",
        shortTitle = "Roux",
        level = "Menengah",
        summary = "Fokus membangun dua blok 1x2x3 di kiri dan kanan, lalu menyelesaikan dengan gerakan M dan U."
    ),
    ZZ(
        id = "ZZ",
        title = "Metode ZZ (EOLine)",
        shortTitle = "ZZ",
        level = "Mahir",
        summary = "Orientasi seluruh edge di awal (EOLine) sehingga sisa penyelesaian bebas rotasi kubus."
    )
}

data class LessonItem(
    val id: String,
    val method: SolvingMethod,
    val stepNumber: Int,
    val title: String,
    val subtitle: String,
    val explanation: String,
    val tip: String,
    val algorithm: String,
    val demoFromSolved: Boolean = false
)

object LearningCurriculum {
    val lessons: List<LessonItem> = listOf(
        // 1. NOTATION
        LessonItem(
            id = "not_outer_faces",
            method = SolvingMethod.NOTATION,
            stepNumber = 1,
            title = "Gerakan Sisi Utama (R, L, U, D, F, B)",
            subtitle = "Huruf tanpa tanda berarti putar 90° searah jarum jam",
            explanation = "R = Kanan (Right), L = Kiri (Left), U = Atas (Up), D = Bawah (Down), F = Depan (Front), B = Belakang (Back). Bayangkan Anda menatap langsung sisi tersebut: huruf biasa diputar 90° searah jarum jam.",
            tip = "Uji di kubus 3D: R memutar sisi kanan ke atas menjauhi Anda, sedangkan L memutar sisi kiri ke bawah mendekati Anda.",
            algorithm = "R U F L D B",
            demoFromSolved = true
        ),
        LessonItem(
            id = "not_prime_double",
            method = SolvingMethod.NOTATION,
            stepNumber = 2,
            title = "Aksen (') dan Gerakan Ganda (2)",
            subtitle = "Berlawanan jarum jam & putaran 180°",
            explanation = "Tanda petik (') dibaca 'aksen' atau 'prime', artinya putar 90° berlawanan arah jarum jam (contoh: R', U'). Angka 2 artinya putar setengah lingkaran 180° (contoh: R2, U2).",
            tip = "Kombinasi paling terkenal disebut 'Sexy Move': R U R' U'. Ulangi 6 kali pada kubus utuh dan kubus akan kembali rapi!",
            algorithm = "R U R' U'",
            demoFromSolved = true
        ),
        LessonItem(
            id = "not_slice_moves",
            method = SolvingMethod.NOTATION,
            stepNumber = 3,
            title = "Gerakan Lapisan Tengah (M, E, S)",
            subtitle = "Penting untuk PLL dan metode Roux",
            explanation = "M adalah lapisan tengah vertikal di antara L dan R (arah M mengikuti L, sehingga M' mengarah ke atas bersama R). E berada di tengah U-D, dan S di tengah F-B.",
            tip = "Anda dapat menggeser petak bagian tengah langsung pada kubus 3D di aplikasi ini untuk melakukan gerakan M, E, atau S.",
            algorithm = "M' U2 M U2",
            demoFromSolved = true
        ),

        // 2. BEGINNER LBL
        LessonItem(
            id = "lbl_white_cross",
            method = SolvingMethod.LBL,
            stepNumber = 1,
            title = "White Cross (Silang Putih)",
            subtitle = "Membentuk tanda tambah putih yang cocok dengan center samping",
            explanation = "Letakkan center putih di atas (U). Cari 4 bagian edge (2 warna) yang memiliki warna putih, lalu bawa ke atas membentuk tanda '+'. Pastikan warna samping setiap edge putih cocok dengan warna center di sisinya.",
            tip = "Jika posisi edge terbalik di depan, gunakan gerakan singkat F' U L' U' untuk membalik orientasinya.",
            algorithm = "F' U L' U'"
        ),
        LessonItem(
            id = "lbl_first_corners",
            method = SolvingMethod.LBL,
            stepNumber = 2,
            title = "Sudut Lapisan Pertama (White Corners)",
            subtitle = "Menyelesaikan seluruh sisi putih dan baris pertama",
            explanation = "Posisikan putih di bawah (D) atau atas. Dengan putih di bawah, tempatkan sudut (corner) putih di lapisan atas tepat di atas slot tujuannya, lalu ulangi rumus R U R' U' sebanyak 1, 3, atau 5 kali sampai masuk rapi.",
            tip = "Latih urutan R U R' U' hingga otomatis di jari tangan kanan Anda.",
            algorithm = "R U R' U'"
        ),
        LessonItem(
            id = "lbl_middle_edges",
            method = SolvingMethod.LBL,
            stepNumber = 3,
            title = "Lapisan Tengah (Middle Layer Edges)",
            subtitle = "Memasukkan 4 edge tanpa warna kuning",
            explanation = "Cari edge di lapisan atas yang tidak berwarna kuning. Sejajarkan warna depannya dengan center yang cocok membentuk huruf T terbalik. Jika harus masuk ke kanan, jalankan rumus kanan; jika ke kiri, cerminkan.",
            tip = "Rumus masuk ke slot KANAN: jauhkan ke kiri (U), angkat kanan (R U R' U'), lalu pasang sudutnya (F' U' F).",
            algorithm = "U R U' R' U' F' U F"
        ),
        LessonItem(
            id = "lbl_yellow_cross",
            method = SolvingMethod.LBL,
            stepNumber = 4,
            title = "Silang Kuning (Yellow Cross)",
            subtitle = "Mengubah titik/L/garis kuning menjadi tanda + kuning",
            explanation = "Pegang kuning di atas (U). Amati pola kuning di atas: Titik -> bentuk L (arah jam 9) -> Garis horizontal -> Silang (+). Terapkan rumus F R U R' U' F' berulang hingga terbentuk silang kuning.",
            tip = "Untuk pola L, posisikan kedua lengannya di kiri dan belakang (jam 9) sebelum menjalankan rumus.",
            algorithm = "F R U R' U' F'"
        ),
        LessonItem(
            id = "lbl_align_yellow_edges",
            method = SolvingMethod.LBL,
            stepNumber = 5,
            title = "Menyamakan Sisi Silang Kuning",
            subtitle = "Menyelaraskan 4 edge kuning dengan center samping",
            explanation = "Putar sisi U hingga minimal 2 edge kuning cocok dengan centernya. Jika 2 edge yang cocok bersebelahan, posisikan satu di belakang dan satu di kanan, lalu jalankan rumus Sune: R U R' U R U2 R' U.",
            tip = "Jika 2 edge yang cocok saling berhadapan, jalankan rumus sekali dari mana saja lalu posisikan ulang.",
            algorithm = "R U R' U R U2 R'"
        ),
        LessonItem(
            id = "lbl_position_corners",
            method = SolvingMethod.LBL,
            stepNumber = 6,
            title = "Menempatkan Sudut Kuning (Niklas)",
            subtitle = "Menukar posisi 3 sudut agar berada di tempat yang benar",
            explanation = "Cari 1 sudut atas yang warnanya sudah berada di antara 3 center yang tepat (meski masih miring). Pegang sudut tersebut di kanan-depan, lalu jalankan rumus untuk memutar posisi 3 sudut lainnya.",
            tip = "Jika belum ada sudut yang cocok, jalankan rumus sekali lalu periksa kembali keempat sudut.",
            algorithm = "U R U' L' U R' U' L"
        ),
        LessonItem(
            id = "lbl_orient_corners",
            method = SolvingMethod.LBL,
            stepNumber = 7,
            title = "Langkah Terakhir: Orientasi Sudut",
            subtitle = "Membalik sudut kuning hingga kubus selesai 100%",
            explanation = "Pegang kubus stabil tanpa memutar keseluruhan bodi kubus! Letakkan sudut yang belum menghadap kuning di kanan-depan-atas, lalu ulangi R' D' R D (2 atau 4 kali) sampai kuning menghadap atas. Setelah itu putar HANYA lapisan U untuk menggeser sudut berikutnya ke kanan-depan-atas.",
            tip = "PENTING: Jangan panik jika lapisan bawah tampak berantakan di tengah proses; semua akan kembali utuh saat sudut terakhir selesai!",
            algorithm = "R' D' R D R' D' R D"
        ),

        // 3. CFOP (FRIDRICH)
        LessonItem(
            id = "cfop_cross",
            method = SolvingMethod.CFOP,
            stepNumber = 1,
            title = "Cross Efisien (Maks. 8 Gerakan)",
            subtitle = "Menyelesaikan silang langsung di bawah (D)",
            explanation = "Di CFOP, Cross langsung disusun di bagian bawah (D) agar transisi ke F2L tanpa membalik kubus. Fokus pada hubungan relatif antar warna edge (Merah berseberangan Oranye, Biru berseberangan Hijau) baru diselaraskan di akhir dengan gerakan D.",
            tip = "Gunakan waktu inspeksi untuk merencanakan minimal 3 hingga 4 bagian Cross sebelum timer dimulai.",
            algorithm = "R' D' F R2 D"
        ),
        LessonItem(
            id = "cfop_f2l_basic",
            method = SolvingMethod.CFOP,
            stepNumber = 2,
            title = "F2L (First Two Layers)",
            subtitle = "Memasangkan corner dan edge sekaligus dalam 1 slot",
            explanation = "Alih-alih menyelesaikan sudut putih lalu edge tengah secara terpisah, F2L menggabungkan pasangan corner-edge di lapisan atas menjadi satu blok 1x1x2 lalu memasukkannya langsung ke slot depan-kanan.",
            tip = "Dua pola dasar paling sering muncul: pasangan sudah menyatu (R U' R') atau tiga langkah penggabungan (U R U' R').",
            algorithm = "U R U' R'"
        ),
        LessonItem(
            id = "cfop_2look_oll",
            method = SolvingMethod.CFOP,
            stepNumber = 3,
            title = "2-Look OLL (Antisune & Sune)",
            subtitle = "Membuat seluruh sisi atas berwarna kuning dalam 2 tahap",
            explanation = "Tahap 1 membuat silang kuning (F R U R' U' F' untuk garis, atau F U R U' R' F' untuk L). Tahap 2 memakai salah satu dari 7 rumus OLL sudut seperti Sune atau Antisune.",
            tip = "Antisune adalah kebalikan persis dari Sune dan sangat cepat dieksekusi dengan jari telunjuk kiri.",
            algorithm = "R U2 R' U' R U' R'"
        ),
        LessonItem(
            id = "cfop_2look_pll_t",
            method = SolvingMethod.CFOP,
            stepNumber = 4,
            title = "2-Look PLL: T-Perm (Menukar Sudut)",
            subtitle = "Rumus ikonik untuk menyelaraskan seluruh sudut atas",
            explanation = "Setelah OLL selesai, cari sepasang sudut dengan warna samping sama ('headlights') lalu taruh di sisi KIRI. Jalankan T-Perm untuk menukar sudut kanan secara rapi.",
            tip = "T-Perm merupakan gabungan dua blok gerakan pendek: (R U R' U') (R' F R2 U') (R' U' R U R' F').",
            algorithm = "R U R' U' R' F R2 U' R' U' R U R' F'"
        ),
        LessonItem(
            id = "cfop_2look_pll_u",
            method = SolvingMethod.CFOP,
            stepNumber = 5,
            title = "2-Look PLL: Ua-Perm & H-Perm",
            subtitle = "Memutar 3 edge terakhir di lapisan atas",
            explanation = "Jika 1 sisi sudah utuh sempurna, letakkan di belakang (B) lalu jalankan Ua-Perm untuk memutar 3 edge berlawanan jarum jam. Jika semua edge saling berhadapan tertukar, gunakan H-Perm berbasis gerakan M2.",
            tip = "H-Perm (M2 U M2 U2 M2 U M2) dapat diselesaikan dalam kurang dari 1 detik!",
            algorithm = "M2 U M2 U2 M2 U M2"
        ),

        // 4. ROUX
        LessonItem(
            id = "roux_blocks",
            method = SolvingMethod.ROUX,
            stepNumber = 1,
            title = "First & Second Block (Blok 1x2x3)",
            subtitle = "Membangun dua dinding di sisi kiri dan kanan",
            explanation = "Metode Roux tidak membuat Cross! Anda membangun blok 1x2x3 di sisi kiri bawah terlebih dahulu, kemudian blok 1x2x3 di sisi kanan bawah hanya dengan gerakan R, r, dan U sehingga lapisan M dan U tetap bebas.",
            tip = "Manfaatkan kebebasan lapisan tengah (M) yang belum terkunci untuk memasukkan edge lebih hemat gerakan.",
            algorithm = "R2 U' R' U R U' R'"
        ),
        LessonItem(
            id = "roux_cmll",
            method = SolvingMethod.ROUX,
            stepNumber = 2,
            title = "CMLL (Sudut Lapisan Atas)",
            subtitle = "Mengorientasi & menyusun sudut tanpa peduli lapisan tengah",
            explanation = "Karena lapisan tengah (M) belum jadi, algoritma CMLL bebas merusak posisi edge tengah demi mendapatkan kombinasi jari yang jauh lebih singkat daripada PLL.",
            tip = "Untuk pemula Roux, rumus Sune dan T-Perm sudah cukup untuk menyelesaikan CMLL dalam 2 langkah.",
            algorithm = "R U R' U R U2 R'"
        ),
        LessonItem(
            id = "roux_lse",
            method = SolvingMethod.ROUX,
            stepNumber = 3,
            title = "LSE (Last Six Edges)",
            subtitle = "Menyelesaikan 6 edge terakhir hanya dengan M dan U",
            explanation = "Tahap penutup paling khas dari Roux: orientasikan 6 edge tersisa menggunakan gerakan M' U M, masukkan edge kiri-kanan (UL/UR), lalu tutup dengan putaran M2 U2.",
            tip = "Latih gerakan dorong M' memakai jari manis kanan pada sticker DB agar sangat cepat.",
            algorithm = "M' U2 M U M' U2 M"
        ),

        // 5. ZZ
        LessonItem(
            id = "zz_eoline",
            method = SolvingMethod.ZZ,
            stepNumber = 1,
            title = "EOLine (Orientasi Semua Edge)",
            subtitle = "Memastikan seluruh 12 edge berada dalam orientasi benar",
            explanation = "Di awal penyelesaian, Anda mengenali 'bad edges' lalu memutar F atau B sekali untuk memperbaikinya sambil menempatkan edge DF dan DB di bawah. Setelah EOLine selesai, Anda tidak perlu lagi memutar F, B, atau merotasi kubus!",
            tip = "Aturan cek 'bad edge': cek warna atas/bawah pada semua posisi edge; setelah EOLine, F2L hanya butuh R, U, dan L.",
            algorithm = "F R U' R' F'"
        ),
        LessonItem(
            id = "zz_zzf2l",
            method = SolvingMethod.ZZ,
            stepNumber = 2,
            title = "ZZF2L & Last Layer (3-Gen RUL)",
            subtitle = "Menyelesaikan sisa kubus tanpa pernah memutar sisi F atau B",
            explanation = "Karena semua edge sudah terorientasi benar, seluruh slot F2L kiri dan kanan dapat diselesaikan sangat mulus hanya dengan gerakan R, U, dan L, dan sisi atas otomatis memiliki tanda silang saat F2L selesai!",
            tip = "Keuntungan terbesar ZZ: saat mencapai Last Layer, Cross atas sudah pasti terbentuk otomatis.",
            algorithm = "R U R' U' L' U' L U"
        )
    )

    fun lessonsFor(method: SolvingMethod?): List<LessonItem> =
        if (method == null) lessons else lessons.filter { it.method == method }
}
