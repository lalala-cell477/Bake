-- ============================================================================
-- FRESH BAKERY 販売管理システム - Seed Data (DML) Script (MySQL 8.0)
-- Bao gồm: 5 danh mục, 50 loại bánh (khớp CSS Sprite), 10 đồ uống (4 có cồn),
--          tồn kho hôm nay (có đủ trạng thái: bình thường / <=5 / =0),
--          lịch sử nhập kho và 8 đơn hàng mẫu (3 ngày) để test Dashboard/History.
-- ============================================================================

-- Database đích trên Aiven: bake_db
USE bake_db;

-- Xóa sạch dữ liệu cũ để có thể chạy lại script nhiều lần (Reset Demo Data)
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE order_sequences;
TRUNCATE TABLE refunds;
TRUNCATE TABLE order_details;
TRUNCATE TABLE orders;
TRUNCATE TABLE stock_ins;
TRUNCATE TABLE daily_stocks;
TRUNCATE TABLE products;
TRUNCATE TABLE categories;
SET FOREIGN_KEY_CHECKS = 1;

-- ----------------------------------------------------------------------------
-- 1. categories (5 商品分類)
-- ----------------------------------------------------------------------------
INSERT INTO categories (category_id, category_name, product_type, sort_order) VALUES
  (1, '食事パン', 'BREAD', 1),
  (2, '菓子パン', 'BREAD', 2),
  (3, '調理パン・惣菜パン', 'BREAD', 3),
  (4, 'その他', 'BREAD', 4),
  (5, 'ドリンク', 'DRINK', 5);

-- ----------------------------------------------------------------------------
-- 2. products (50 パン + 10 ドリンク [うちアルコール 4 種])
-- ----------------------------------------------------------------------------
INSERT INTO products (product_id, category_id, product_name, product_name_kana, price, is_alcohol, description, image_path, sort_order) VALUES
  (1, 1, '食パン', 'しょくぱん', 320, 0, 'ふんわり焼き上げた定番の角食パン', 'bread-shokupan', 1),
  (2, 1, 'バゲット', 'ばげっと', 300, 0, '外はパリッと中はもっちりしたフランスパン', 'bread-baguette', 2),
  (3, 1, 'クロワッサン', 'くろわっさん', 260, 0, '発酵バター香るサクサク食感のクロワッサン', 'bread-croissant', 3),
  (4, 1, 'バターロール', 'ばたーろーる', 140, 0, '優しい甘みとバター風味のロールパン', 'bread-butter-roll', 4),
  (5, 1, 'カンパーニュ', 'かんぱーにゅ', 420, 0, 'ライ麦と全粒粉の風味豊かな田舎パン', 'bread-campagne', 5),
  (6, 1, 'ライ麦パン', 'らいむぎぱん', 360, 0, '香ばしいライ麦を使用したヘルシーなパン', 'bread-rye', 6),
  (7, 1, 'イングリッシュマフィン', 'いんぐりっしゅまふぃん', 180, 0, 'コーングリッツをまぶした朝食向けマフィン', 'bread-english-muffin', 7),
  (8, 1, 'チャバタ', 'ちゃばた', 220, 0, 'オリーブオイル香るイタリアの食事パン', 'bread-ciabatta', 8),
  (9, 1, 'ブリオッシュ', 'ぶりおっしゅ', 250, 0, '卵とバターをたっぷり使ったリッチなパン', 'bread-brioche', 9),
  (10, 1, 'カイザーロール', 'かいざーろーる', 190, 0, '王冠模様が特徴の香ばしいドイツパン', 'bread-kaiser-roll', 10),
  (11, 2, 'メロンパン', 'めろんぱん', 210, 0, 'サクサクのクッキー生地とふわふわの中身', 'bread-melonpan', 1),
  (12, 2, 'あんぱん', 'あんぱん', 200, 0, '北海道産小豆の粒あんをたっぷり包みました', 'bread-anpan', 2),
  (13, 2, 'クリームパン', 'くりーむぱん', 210, 0, '自家製カスタードクリームがとろける定番', 'bread-cream-pan', 3),
  (14, 2, 'ジャムパン', 'じゃむぱん', 190, 0, '甘酸っぱい国産いちごジャム入り', 'bread-jam-pan', 4),
  (15, 2, 'チョココロネ', 'ちょこころね', 220, 0, '濃厚なチョコクリームを詰めた巻貝パン', 'bread-choco-cornet', 5),
  (16, 2, 'シナモンロール', 'しなもんろーる', 280, 0, '香り高いシナモンとアイシングが絶妙', 'bread-cinnamon-roll', 6),
  (17, 2, 'レーズンロール', 'れーずんろーる', 180, 0, 'ジューシーなレーズンを練り込んだロールパン', 'bread-raisin-roll', 7),
  (18, 2, '抹茶メロンパン', 'まっちゃめろんぱん', 240, 0, '宇治抹茶を練り込んだ香り豊かなメロンパン', 'bread-matcha-melonpan', 8),
  (19, 2, 'ツイストパン', 'ついすとぱん', 190, 0, 'シュガーをまぶしたふんわりねじりパン', 'bread-twist-bread', 9),
  (20, 2, 'さつまいもパン', 'さつまいもぱん', 240, 0, 'ほくほくの紅あずま甘露煮がゴロゴロ', 'bread-sweet-potato-pan', 10),
  (21, 3, 'カレーパン', 'かれーぱん', 260, 0, 'スパイス香る自家製ビーフカレーを包んで揚げました', 'bread-curry-pan', 1),
  (22, 3, '焼きそばパン', 'やきそばぱん', 250, 0, '特製ソース焼きそばをコッペパンにたっぷり', 'bread-yakisoba-pan', 2),
  (23, 3, 'ウインナーロール', 'ういんなーろーる', 240, 0, 'パリッとジューシーな粗挽きウインナー入り', 'bread-wiener-roll', 3),
  (24, 3, 'ベーコンエピ', 'べーこんえぴ', 280, 0, '黒胡椒とベーコンの旨味が広がる麦穂型パン', 'bread-bacon-epi', 4),
  (25, 3, 'ハムチーズパン', 'はむちーずぱん', 250, 0, 'ロースハムととろけるチーズの相性抜群', 'bread-ham-cheese', 5),
  (26, 3, 'コーンマヨパン', 'こーんまよぱん', 220, 0, '甘いスイートコーンとマヨネーズをこんがり', 'bread-corn-mayo', 6),
  (27, 3, 'ピザパン', 'ぴざぱん', 270, 0, 'トマトソースとたっぷりチーズの焼きたてピザパン', 'bread-pizza-pan', 7),
  (28, 3, 'クロックムッシュ', 'くろっくむっしゅ', 340, 0, 'ホワイトソースとハムチーズを重ねて焼き上げ', 'bread-croque-monsieur', 8),
  (29, 3, 'たまごサラダパン', 'たまごさらだぱん', 230, 0, 'まろやかな自家製たまごサラダをサンド', 'bread-egg-salad-pan', 9),
  (30, 3, 'ポテトサラダパン', 'ぽてとさらだぱん', 230, 0, 'ホクホクのポテトサラダをのせて焼き上げ', 'bread-potato-salad-pan', 10),
  (31, 4, 'シュガードーナツ', 'しゅがーどーなつ', 180, 0, 'ふんわり揚げた生地にきび砂糖をまぶしました', 'bread-sugar-donut', 1),
  (32, 4, 'チョコドーナツ', 'ちょこどーなつ', 210, 0, 'ビターチョコレートをコーティングしたドーナツ', 'bread-choco-donut', 2),
  (33, 4, 'ブルーベリースコーン', 'ぶるーべりーすこーん', 260, 0, '大粒ブルーベリーが入ったさっくりスコーン', 'bread-blueberry-scone', 3),
  (34, 4, 'アップルデニッシュ', 'あっぷるでにっしゅ', 290, 0, 'シナモン香る煮りんごとカスタードのデニッシュ', 'bread-apple-danish', 4),
  (35, 4, 'ベーグル', 'べーぐる', 220, 0, 'もっちり弾力のあるプレーンベーグル', 'bread-bagel', 5),
  (36, 4, 'プレッツェル', 'ぷれっつぇる', 240, 0, '岩塩がアクセントの香ばしいドイツ風パン', 'bread-pretzel', 6),
  (37, 4, 'フレンチトースト', 'ふれんちとーすと', 250, 0, 'アパレイユをじっくり染み込ませたふわふわ食感', 'bread-french-toast', 7),
  (38, 4, 'パン・オ・ショコラ', 'ぱんおしょこら', 280, 0, 'クロワッサン生地でバトンチョコを包みました', 'bread-pain-au-chocolat', 8),
  (39, 4, 'フォカッチャ', 'ふぉかっちゃ', 230, 0, 'ローズマリーと岩塩が香るもっちりパン', 'bread-focaccia', 9),
  (40, 4, 'ラスク', 'らすく', 200, 0, 'バゲットを薄切りにしてバター砂糖でカリッと', 'bread-rusk', 10),
  (41, 2, 'チョコチップメロンパン', 'ちょこちっぷめろんぱん', 230, 0, 'チョコチップたっぷりのサクサクメロンパン', 'bread-choco-chip-melon', 11),
  (42, 2, 'ミルクフランス', 'みるくふらんす', 240, 0, 'ソフトフランスに濃厚練乳クリームをサンド', 'bread-milk-french-stick', 12),
  (43, 2, 'チーズ蒸しパン', 'ちーずむしぱん', 210, 0, 'しっとりふわふわのチェダーチーズ蒸しパン', 'bread-cheese-steamed', 13),
  (44, 3, 'ガーリックフランス', 'がーりっくふらんす', 260, 0, '自家製ガーリックバターがジュワッと染み込む', 'bread-garlic-baguette', 11),
  (45, 3, 'ツナマヨパン', 'つなまよぱん', 230, 0, 'オニオン入りツナマヨをたっぷりトッピング', 'bread-tuna-mayo', 12),
  (46, 4, 'カルダモンロール', 'かるだもんろーる', 290, 0, '北欧風スパイスが爽やかに香る結びパン', 'bread-cardamom-knot', 11),
  (47, 4, 'アーモンドクロワッサン', 'あーもんどくろわっさん', 310, 0, 'アーモンドクリームとスライスをのせて焼き上げ', 'bread-almond-croissant', 12),
  (48, 3, 'チーズツイスト', 'ちーずついすと', 240, 0, '香ばしいチーズを折り込んだサクサクツイスト', 'bread-cheese-twist', 13),
  (49, 1, 'くるみパン', 'くるみぱん', 230, 0, 'ローストくるみをたっぷり練り込んだ食事パン', 'bread-walnut-bread', 11),
  (50, 4, 'フルーツデニッシュ', 'ふるーつでにっしゅ', 320, 0, '季節のフルーツを彩りよくのせたデニッシュ', 'bread-fruit-danish', 13),
  (51, 5, 'ホットコーヒー', 'ほっとこーひー', 350, 0, '挽きたて豆の香り豊かなブレンドコーヒー', '/images/drinks/hot-coffee.jpg', 1),
  (52, 5, 'アイスコーヒー', 'あいすこーひー', 350, 0, 'すっきりとした後味の深煎りアイスコーヒー', '/images/drinks/ice-coffee.jpg', 2),
  (53, 5, 'カフェラテ', 'かふぇらて', 420, 0, 'エスプレッソとスチームミルクのまろやかな一杯', '/images/drinks/cafe-latte.jpg', 3),
  (54, 5, 'アールグレイティー', 'あーるぐれいてぃー', 380, 0, 'ベルガモット香る上品な紅茶', '/images/drinks/earl-grey.jpg', 4),
  (55, 5, 'オレンジジュース', 'おれんじじゅーす', 320, 0, '果汁100%のフレッシュオレンジジュース', '/images/drinks/orange-juice.jpg', 5),
  (56, 5, 'ホットミルク', 'ほっとみるく', 300, 0, '北海道産牛乳の優しい甘み', '/images/drinks/hot-milk.jpg', 6),
  (57, 5, '生ビール', 'なまびーる', 580, 1, '17:00以降限定。キレのある生ビール', '/images/drinks/draft-beer.jpg', 7),
  (58, 5, 'グラスワイン（赤）', 'ぐらすわいんあか', 600, 1, '17:00以降限定。パンに合うミディアムボディ', '/images/drinks/red-wine.jpg', 8),
  (59, 5, 'グラスワイン（白）', 'ぐらすわいんしろ', 600, 1, '17:00以降限定。爽やかな辛口白ワイン', '/images/drinks/white-wine.jpg', 9),
  (60, 5, 'ハイボール', 'はいぼーる', 500, 1, '17:00以降限定。すっきり爽快なハイボール', '/images/drinks/highball.jpg', 10);

-- ----------------------------------------------------------------------------
-- 3. daily_stocks (本日のパン在庫：通常 / 低在庫<=5 / 売切=0 を混在)
-- ----------------------------------------------------------------------------
INSERT INTO daily_stocks (stock_date, product_id, quantity) VALUES
  (CURDATE(), 1, 11),
  (CURDATE(), 2, 12),
  (CURDATE(), 3, 5),
  (CURDATE(), 4, 14),
  (CURDATE(), 5, 0),
  (CURDATE(), 6, 16),
  (CURDATE(), 7, 17),
  (CURDATE(), 8, 18),
  (CURDATE(), 9, 19),
  (CURDATE(), 10, 20),
  (CURDATE(), 11, 5),
  (CURDATE(), 12, 22),
  (CURDATE(), 13, 23),
  (CURDATE(), 14, 24),
  (CURDATE(), 15, 10),
  (CURDATE(), 16, 11),
  (CURDATE(), 17, 12),
  (CURDATE(), 18, 0),
  (CURDATE(), 19, 14),
  (CURDATE(), 20, 15),
  (CURDATE(), 21, 3),
  (CURDATE(), 22, 17),
  (CURDATE(), 23, 18),
  (CURDATE(), 24, 2),
  (CURDATE(), 25, 20),
  (CURDATE(), 26, 21),
  (CURDATE(), 27, 22),
  (CURDATE(), 28, 23),
  (CURDATE(), 29, 0),
  (CURDATE(), 30, 10),
  (CURDATE(), 31, 11),
  (CURDATE(), 32, 2),
  (CURDATE(), 33, 13),
  (CURDATE(), 34, 14),
  (CURDATE(), 35, 15),
  (CURDATE(), 36, 16),
  (CURDATE(), 37, 17),
  (CURDATE(), 38, 18),
  (CURDATE(), 39, 19),
  (CURDATE(), 40, 0),
  (CURDATE(), 41, 21),
  (CURDATE(), 42, 22),
  (CURDATE(), 43, 23),
  (CURDATE(), 44, 24),
  (CURDATE(), 45, 10),
  (CURDATE(), 46, 11),
  (CURDATE(), 47, 5),
  (CURDATE(), 48, 13),
  (CURDATE(), 49, 14),
  (CURDATE(), 50, 15);

-- ----------------------------------------------------------------------------
-- 4. stock_ins (本日の朝焼き上がり入庫履歴：上限 1〜30)
-- ----------------------------------------------------------------------------
INSERT INTO stock_ins (stock_date, product_id, quantity) VALUES
  (CURDATE(), 1, 11),
  (CURDATE(), 2, 12),
  (CURDATE(), 3, 5),
  (CURDATE(), 4, 14),
  (CURDATE(), 6, 16),
  (CURDATE(), 7, 17),
  (CURDATE(), 8, 18),
  (CURDATE(), 9, 19),
  (CURDATE(), 10, 20),
  (CURDATE(), 11, 5),
  (CURDATE(), 12, 22),
  (CURDATE(), 13, 23),
  (CURDATE(), 14, 24),
  (CURDATE(), 15, 10),
  (CURDATE(), 16, 11),
  (CURDATE(), 17, 12),
  (CURDATE(), 19, 14),
  (CURDATE(), 20, 15),
  (CURDATE(), 21, 3),
  (CURDATE(), 22, 17),
  (CURDATE(), 23, 18),
  (CURDATE(), 24, 2),
  (CURDATE(), 25, 20),
  (CURDATE(), 26, 21),
  (CURDATE(), 27, 22),
  (CURDATE(), 28, 23),
  (CURDATE(), 30, 10),
  (CURDATE(), 31, 11),
  (CURDATE(), 32, 2),
  (CURDATE(), 33, 13),
  (CURDATE(), 34, 14),
  (CURDATE(), 35, 15),
  (CURDATE(), 36, 16),
  (CURDATE(), 37, 17),
  (CURDATE(), 38, 18),
  (CURDATE(), 39, 19),
  (CURDATE(), 41, 21),
  (CURDATE(), 42, 22),
  (CURDATE(), 43, 23),
  (CURDATE(), 44, 24),
  (CURDATE(), 45, 10),
  (CURDATE(), 46, 11),
  (CURDATE(), 47, 5),
  (CURDATE(), 48, 13),
  (CURDATE(), 49, 14),
  (CURDATE(), 50, 15);

-- ----------------------------------------------------------------------------
-- 5. orders (過去2日〜本日のサンプル注文 8 件)
-- ----------------------------------------------------------------------------
INSERT INTO orders (order_id, order_date, order_no, dining_type, status, total_quantity, total_amount, target_amount_8, tax_amount_8, target_amount_10, tax_amount_10, payment_method, received_amount, change_amount, ordered_at, paid_at, cancelled_at, cancel_type) VALUES
  (1, DATE_SUB(CURDATE(), INTERVAL 2 DAY), 1, 'TAKE_OUT', 'PAID', 3, 730, 730, 54, 0, 0, 'CASH', 1000, 270, CONCAT(DATE_SUB(CURDATE(), INTERVAL 2 DAY), ' 10:15:00'), CONCAT(DATE_SUB(CURDATE(), INTERVAL 2 DAY), ' 10:16:00'), NULL, NULL),
  (2, DATE_SUB(CURDATE(), INTERVAL 2 DAY), 2, 'EAT_IN', 'PAID', 4, 1220, 0, 0, 1220, 110, 'CARD', NULL, NULL, CONCAT(DATE_SUB(CURDATE(), INTERVAL 2 DAY), ' 12:30:00'), CONCAT(DATE_SUB(CURDATE(), INTERVAL 2 DAY), ' 12:31:00'), NULL, NULL),
  (3, DATE_SUB(CURDATE(), INTERVAL 1 DAY), 1, 'TAKE_OUT', 'PAID', 4, 1460, 860, 63, 600, 54, 'CARD', NULL, NULL, CONCAT(DATE_SUB(CURDATE(), INTERVAL 1 DAY), ' 18:10:00'), CONCAT(DATE_SUB(CURDATE(), INTERVAL 1 DAY), ' 18:11:00'), NULL, NULL),
  (4, DATE_SUB(CURDATE(), INTERVAL 1 DAY), 2, 'EAT_IN', 'REFUNDED', 3, 820, 0, 0, 820, 74, 'CASH', 1000, 180, CONCAT(DATE_SUB(CURDATE(), INTERVAL 1 DAY), ' 14:20:00'), CONCAT(DATE_SUB(CURDATE(), INTERVAL 1 DAY), ' 14:21:00'), NULL, NULL),
  (5, CURDATE(), 1, 'TAKE_OUT', 'PAID', 5, 1310, 1310, 97, 0, 0, 'CASH', 1500, 190, CONCAT(CURDATE(), ' 09:30:00'), CONCAT(CURDATE(), ' 09:31:00'), NULL, NULL),
  (6, CURDATE(), 2, 'EAT_IN', 'PAID', 2, 690, 0, 0, 690, 62, 'CARD', NULL, NULL, CONCAT(CURDATE(), ' 10:05:00'), CONCAT(CURDATE(), ' 10:06:00'), NULL, NULL),
  (7, CURDATE(), 3, 'TAKE_OUT', 'CANCELLED', 2, 440, 440, 32, 0, 0, NULL, NULL, NULL, CONCAT(CURDATE(), ' 10:20:00'), NULL, CONCAT(CURDATE(), ' 10:22:00'), 'MANUAL'),
  (8, CURDATE(), 4, 'EAT_IN', 'UNPAID', 2, 670, 0, 0, 670, 60, NULL, NULL, NULL, CONCAT(CURDATE(), ' 10:40:00'), NULL, NULL, NULL);

-- ----------------------------------------------------------------------------
-- 6. order_details (注文明細)
-- ----------------------------------------------------------------------------
INSERT INTO order_details (order_id, line_no, product_id, product_name, unit_price, quantity, subtotal, tax_rate, note) VALUES
  (1, 1, 3, 'クロワッサン', 260, 2, 520, 8, NULL),
  (1, 2, 11, 'メロンパン', 210, 1, 210, 8, NULL),
  (2, 1, 21, 'カレーパン', 260, 2, 520, 10, '温め'),
  (2, 2, 51, 'ホットコーヒー', 350, 2, 700, 10, NULL),
  (3, 1, 2, 'バゲット', 300, 1, 300, 8, NULL),
  (3, 2, 24, 'ベーコンエピ', 280, 2, 560, 8, NULL),
  (3, 3, 58, 'グラスワイン（赤）', 600, 1, 600, 10, NULL),
  (4, 1, 12, 'あんぱん', 200, 2, 400, 10, NULL),
  (4, 2, 53, 'カフェラテ', 420, 1, 420, 10, NULL),
  (5, 1, 1, '食パン', 320, 1, 320, 8, '6枚切り'),
  (5, 2, 3, 'クロワッサン', 260, 3, 780, 8, NULL),
  (5, 3, 13, 'クリームパン', 210, 1, 210, 8, NULL),
  (6, 1, 28, 'クロックムッシュ', 340, 1, 340, 10, '温め'),
  (6, 2, 52, 'アイスコーヒー', 350, 1, 350, 10, NULL),
  (7, 1, 15, 'チョココロネ', 220, 2, 440, 8, NULL),
  (8, 1, 34, 'アップルデニッシュ', 290, 1, 290, 10, NULL),
  (8, 2, 54, 'アールグレイティー', 380, 1, 380, 10, NULL);

-- ----------------------------------------------------------------------------
-- 7. refunds (返金記録)
-- ----------------------------------------------------------------------------
INSERT INTO refunds (order_id, refund_amount, refund_method, reason, reason_note, refunded_at) VALUES
  (4, 820, 'CASH', 'WRONG_ORDER', 'テイクアウトと誤登録のため全額返金', CONCAT(DATE_SUB(CURDATE(), INTERVAL 1 DAY), ' 14:35:00'));

-- ----------------------------------------------------------------------------
-- 8. order_sequences (注文採番：各日の最大 order_no と同期)
-- ----------------------------------------------------------------------------
INSERT INTO order_sequences (order_date, last_no) VALUES
  (DATE_SUB(CURDATE(), INTERVAL 2 DAY), 2),
  (DATE_SUB(CURDATE(), INTERVAL 1 DAY), 2),
  (CURDATE(), 4);
