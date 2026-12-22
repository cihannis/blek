package com.kivrim.oyun;

/**
 * Bölümler, kolaydan zora. İlk 10 bölümde engel yoktur; kara delikler 11. bölümde başlar.
 * Yeni bölüm eklemek için listenin sonuna bir Level eklemek yeterlidir.
 */
public final class Levels {
    private Levels() {}

    public static final Level[] ALL = {
        // 1
        new Level("İlk Yıldız", "Yıldıza doğru bir çizgi çiz ve bırak",
            new float[][] {{500, 700, 120}},
            new float[][] {},
            new float[] {500, 1450, 500, 1200}),
        // 2
        new Level("İkiz Yıldızlar", "Işık, çizdiğin hareketi tekrarlar",
            new float[][] {{500, 950, 100}, {500, 500, 100}},
            new float[][] {},
            new float[] {500, 1500, 500, 1260}),
        // 3
        new Level("Orion'un Kemeri", "Yön de tekrarlanır",
            new float[][] {{370, 1040, 92}, {500, 740, 92}, {630, 440, 92}},
            new float[][] {},
            new float[] {190, 1455, 280, 1247}),
        // 4
        new Level("Samanyolu", "Biraz daha yatık, sola doğru",
            new float[][] {{740, 1040, 86}, {500, 800, 86}, {260, 560, 86}},
            new float[][] {},
            new float[] {970, 1270, 830, 1130}),
        // 5
        new Level("Güneş Rüzgârı", "Düz gitme, hafifçe salın",
            new float[][] {{385, 1000, 88}, {615, 780, 88}, {385, 560, 88}},
            new float[][] {},
            new float[] {500, 1550, 470, 1532, 442, 1513, 419, 1495, 400, 1477, 389, 1458, 385, 1440, 389, 1422, 400, 1403, 419, 1385, 442, 1367, 470, 1348, 500, 1330, 530, 1312, 558, 1293, 581, 1275, 600, 1257, 611, 1238, 615, 1220, 611, 1202, 600, 1183, 581, 1165, 558, 1147, 530, 1128, 500, 1110}),
        // 6
        new Level("Kozmik Ayna", "Uzayın kenarı ışığı geri çevirir",
            new float[][] {{620, 1080, 88}, {860, 840, 88}, {760, 460, 88}},
            new float[][] {},
            new float[] {270, 1430, 440, 1260}),
        // 7
        new Level("Yıldız Dalgası", "Çizgin bir sağa bir sola kıvrılsın",
            new float[][] {{340, 1060, 82}, {660, 840, 82}, {340, 620, 82}, {660, 400, 82}},
            new float[][] {},
            new float[] {500, 1610, 459, 1592, 420, 1573, 387, 1555, 361, 1537, 345, 1518, 340, 1500, 345, 1482, 361, 1463, 387, 1445, 420, 1427, 459, 1408, 500, 1390, 541, 1372, 580, 1353, 613, 1335, 639, 1317, 655, 1298, 660, 1280, 655, 1262, 639, 1243, 613, 1225, 580, 1207, 541, 1188, 500, 1170}),
        // 8
        new Level("Sarmal Kol", "Hem kıvrıl hem yana ilerle",
            new float[][] {{357, 1036, 80}, {560, 800, 80}, {715, 500, 80}, {640, 290, 80}},
            new float[][] {},
            new float[] {150, 1560, 177, 1556, 203, 1551, 227, 1545, 246, 1537, 260, 1527, 269, 1515, 273, 1500, 271, 1482, 264, 1463, 253, 1441, 240, 1418, 225, 1395, 210, 1372, 197, 1349, 186, 1327, 179, 1308, 177, 1290, 181, 1275, 190, 1263, 204, 1253, 223, 1245, 247, 1239, 273, 1234, 300, 1230}),
        // 9
        new Level("Çifte Ayna", "İki kenarı da kullan",
            new float[][] {{790, 1090, 84}, {440, 836, 88}, {125, 605, 96}, {320, 290, 110}},
            new float[][] {},
            new float[] {560, 1560, 740, 1430}),
        // 10
        new Level("Kozmik Yankı", "Kıvrılarak kenardan dön",
            new float[][] {{590, 1070, 76}, {910, 900, 76}, {820, 690, 76}, {640, 370, 76}, {370, 240, 76}},
            new float[][] {},
            new float[] {495, 1471, 489, 1432, 459, 1368, 422, 1297, 398, 1240, 404, 1214, 442, 1223, 504, 1257, 573, 1299, 628, 1325, 654, 1322}),
        // 11
        new Level("Kara Delik", "Ona değme, etrafından dolan",
            new float[][] {{500, 1000, 92}, {500, 460, 92}},
            new float[][] {{500, 730, 62}},
            new float[] {500, 1540, 534, 1518, 565, 1495, 592, 1472, 613, 1450, 626, 1428, 630, 1405, 626, 1382, 613, 1360, 592, 1338, 565, 1315, 534, 1292, 500, 1270, 466, 1248, 435, 1225, 408, 1202, 387, 1180, 374, 1158, 370, 1135, 374, 1112, 387, 1090, 408, 1068, 435, 1045, 466, 1022, 500, 1000}),
    };
}
