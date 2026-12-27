-- 悦点演示数据。所有演示账号密码均为 123456。
INSERT INTO app_user (id, username, password, role, nickname, phone, avatar, openid, status, created_at, updated_at) VALUES
(1, 'admin', '$2b$10$u4iZxHHJ7W7.ac7wjXzpx.wJTaXWoPowEspMVSB44jApoe1fUDADi', 'ADMIN', '平台管理员', '13900000000', NULL, NULL, 'ACTIVE', '2026-01-01 09:00:00', '2026-11-29 09:00:00'),
(2, 'admin', '$2b$10$u4iZxHHJ7W7.ac7wjXzpx.wJTaXWoPowEspMVSB44jApoe1fUDADi', 'MERCHANT', '茶山有喜主理人', '13800001001', NULL, NULL, 'ACTIVE', '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(3, 'shop2', '$2b$10$u4iZxHHJ7W7.ac7wjXzpx.wJTaXWoPowEspMVSB44jApoe1fUDADi', 'MERCHANT', '炙野食堂主理人', '13800001002', NULL, NULL, 'ACTIVE', '2026-01-03 09:00:00', '2026-11-29 09:00:00'),
(4, 'shop3', '$2b$10$u4iZxHHJ7W7.ac7wjXzpx.wJTaXWoPowEspMVSB44jApoe1fUDADi', 'MERCHANT', '小满甜品主理人', '13800001003', NULL, NULL, 'ACTIVE', '2026-01-04 09:00:00', '2026-11-29 09:00:00'),
(5, 'newshop', '$2b$10$u4iZxHHJ7W7.ac7wjXzpx.wJTaXWoPowEspMVSB44jApoe1fUDADi', 'MERCHANT', '山野咖啡主理人', '13800001004', NULL, NULL, 'ACTIVE', '2026-11-28 16:20:00', '2026-11-29 09:00:00'),
(6, 'demo', '$2b$10$u4iZxHHJ7W7.ac7wjXzpx.wJTaXWoPowEspMVSB44jApoe1fUDADi', 'USER', '林小悦', '13800138000', NULL, 'mock-demo-user', 'ACTIVE', '2026-02-14 12:00:00', '2026-11-29 09:00:00'),
(7, 'rider', '$2b$10$u4iZxHHJ7W7.ac7wjXzpx.wJTaXWoPowEspMVSB44jApoe1fUDADi', 'RIDER', '陈师傅', '13700137000', NULL, NULL, 'ACTIVE', '2026-03-01 09:00:00', '2026-11-29 09:00:00'),
(8, 'xiaoyu', '$2b$10$u4iZxHHJ7W7.ac7wjXzpx.wJTaXWoPowEspMVSB44jApoe1fUDADi', 'USER', '苏小雨', '13600136000', NULL, NULL, 'ACTIVE', '2026-05-20 19:10:00', '2026-11-29 09:00:00'),
(9, 'rider2', '$2b$10$u4iZxHHJ7W7.ac7wjXzpx.wJTaXWoPowEspMVSB44jApoe1fUDADi', 'RIDER', '周骑手', '13700137002', NULL, NULL, 'ACTIVE', '2026-11-27 10:00:00', '2026-11-29 09:00:00');

INSERT INTO merchant (id, account_id, shop_name, logo, cover, description, contact_name, contact_phone, province, city, district, address, business_license, status, reject_reason, notice, business_hours, delivery_fee, min_order_amount, packing_fee, rating, monthly_sales, created_at, updated_at) VALUES
(1, 2, '茶山有喜·鲜果茶', 'seed/product-fruittea.jpg', 'seed/shop-tea.jpg', '当日鲜果现切，真茶真奶。一杯茶山，一口有喜。', '陈有喜', '13800001001', '浙江省', '杭州市', '西湖区', '文三路 188 号 1 幢 102 室', 'seed/shop-tea.jpg', 'APPROVED', NULL, '新客领 5 元券，鲜果茶第二杯半价（每周三）。', '07:30-22:30', 3.00, 15.00, 2.00, 4.90, 1268, '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(2, 3, '炙野食堂·烧肉饭', 'seed/product-rice.jpg', 'seed/shop-rice.jpg', '炭火现烤，一人食也认真。', '周炙', '13800001002', '浙江省', '杭州市', '西湖区', '黄姑山路 29 号 1 楼', NULL, 'APPROVED', NULL, '11:00 前下单，免费加一颗溏心蛋。', '10:30-21:30', 3.00, 20.00, 2.00, 4.80, 986, '2026-01-03 09:00:00', '2026-11-29 09:00:00'),
(3, 4, '小满手作甜品', 'seed/product-cake.jpg', 'seed/shop-dessert.jpg', '小满胜万全，今天也要吃点甜的。', '小满', '13800001003', '浙江省', '杭州市', '拱墅区', '湖墅南路 318 号', NULL, 'APPROVED', NULL, '14:00-17:00 下午茶套餐立减 6 元。', '10:00-22:00', 4.00, 18.00, 2.00, 4.90, 642, '2026-01-04 09:00:00', '2026-11-29 09:00:00'),
(4, 5, '山野咖啡研究所', 'seed/product-coffee.jpg', 'seed/shop-tea.jpg', '把山野的风，装进一杯咖啡里。', '林山', '13800001004', '浙江省', '杭州市', '余杭区', '良渚文化村玉鸟路 18 号', 'seed/shop-tea.jpg', 'PENDING', NULL, '试营业期间全场 8 折。', '09:00-18:00', 4.00, 18.00, 1.00, 5.00, 0, '2026-11-28 16:20:00', '2026-11-28 16:30:00');

INSERT INTO merchant_category (id, merchant_id, name, sort, status, created_at, updated_at) VALUES
(1, 1, '人气推荐', 1, 'ON', '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(2, 1, '鲜果茶', 2, 'ON', '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(3, 1, '醇香奶茶', 3, 'ON', '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(4, 1, '咖啡', 4, 'ON', '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(5, 2, '招牌主食', 1, 'ON', '2026-01-03 09:00:00', '2026-11-29 09:00:00'),
(6, 2, '暖心汤面', 2, 'ON', '2026-01-03 09:00:00', '2026-11-29 09:00:00'),
(7, 2, '小食饮品', 3, 'ON', '2026-01-03 09:00:00', '2026-11-29 09:00:00'),
(8, 3, '切块蛋糕', 1, 'ON', '2026-01-04 09:00:00', '2026-11-29 09:00:00'),
(9, 3, '冰淇淋', 2, 'ON', '2026-01-04 09:00:00', '2026-11-29 09:00:00'),
(10, 3, '轻食', 3, 'ON', '2026-01-04 09:00:00', '2026-11-29 09:00:00');

INSERT INTO product (id, merchant_id, category_id, name, image, description, price, original_price, stock, sales, status, sort, created_at, updated_at) VALUES
(1, 1, 2, '满杯葡萄冻冻', 'seed/product-fruittea.jpg', '整颗巨峰葡萄手剥去皮，搭配茉莉初雪茶底与葡萄冻冻。', 18.00, 22.00, 999, 368, 'ON', 1, '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(2, 1, 3, '黑糖珍珠鲜奶', 'seed/product-milktea.jpg', '慢熬黑糖挂壁，Q 弹珍珠与冷藏鲜奶的经典组合。', 16.00, 19.00, 999, 412, 'ON', 2, '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(3, 1, 4, '生椰拿铁', 'seed/product-coffee.jpg', 'IIAC 金奖咖啡豆，现萃浓缩遇上海南生椰乳。', 17.00, 20.00, 999, 286, 'ON', 3, '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(4, 1, 2, '青柠气泡茶', 'seed/product-matcha.jpg', '手打香水柠檬，茉莉绿茶与细密气泡，清爽解腻。', 13.00, 15.00, 999, 194, 'ON', 4, '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(5, 1, 1, '芝士莓莓', 'seed/product-dessert.jpg', '草莓果肉与海盐芝士奶盖，酸甜绵密。', 20.00, 23.00, 999, 326, 'ON', 5, '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(6, 2, 5, '炙野招牌烧肉饭', 'seed/product-rice.jpg', '炭火现烤梅花肉，秘制酱汁配越光米，附溏心蛋。', 26.00, 32.00, 499, 518, 'ON', 1, '2026-01-03 09:00:00', '2026-11-29 09:00:00'),
(7, 2, 6, '温泉蛋豚骨拉面', 'seed/product-ramen.jpg', '12 小时豚骨白汤，低温叉烧与温泉蛋。', 24.00, 28.00, 499, 287, 'ON', 2, '2026-01-03 09:00:00', '2026-11-29 09:00:00'),
(8, 2, 5, '和牛芝士堡', 'seed/product-burger.jpg', '现煎和牛饼、双层车打芝士与焦糖洋葱。', 29.00, 35.00, 499, 203, 'ON', 3, '2026-01-03 09:00:00', '2026-11-29 09:00:00'),
(9, 2, 7, '黄油可颂', 'seed/product-snack.jpg', '每日现烤，32 层黄油酥皮。', 8.00, 10.00, 499, 176, 'ON', 4, '2026-01-03 09:00:00', '2026-11-29 09:00:00'),
(10, 2, 7, '冰美式', 'seed/product-coffee.jpg', '深烘豆现萃，加冰更清爽。', 10.00, 12.00, 499, 154, 'ON', 5, '2026-01-03 09:00:00', '2026-11-29 09:00:00'),
(11, 3, 8, '巧克力榛果蛋糕', 'seed/product-cake.jpg', '70% 黑巧甘纳许与榛果脆层，浓郁不腻。', 32.00, 38.00, 199, 241, 'ON', 1, '2026-01-04 09:00:00', '2026-11-29 09:00:00'),
(12, 3, 9, '香草奥利奥圣代', 'seed/product-dessert.jpg', '马达加斯加香草冰淇淋，淋巧克力酱与奥利奥碎。', 15.00, 18.00, 199, 362, 'ON', 2, '2026-01-04 09:00:00', '2026-11-29 09:00:00'),
(13, 3, 10, '炙烤鸡肉能量碗', 'seed/product-roast.jpg', '香煎鸡胸、时蔬、藜麦与油醋汁，轻负担。', 28.00, 32.00, 199, 159, 'ON', 3, '2026-01-04 09:00:00', '2026-11-29 09:00:00');

INSERT INTO product_spec_group (id, product_id, name, required_flag, multiple_flag, sort) VALUES
(1, 1, '杯型', 1, 0, 1), (2, 1, '冰量', 1, 0, 2), (3, 1, '糖度', 1, 0, 3),
(4, 2, '杯型', 1, 0, 1), (5, 2, '温度', 1, 0, 2), (6, 2, '糖度', 1, 0, 3),
(7, 3, '杯型', 1, 0, 1), (8, 3, '温度', 1, 0, 2), (9, 3, '糖度', 1, 0, 3),
(10, 4, '杯型', 1, 0, 1), (11, 4, '冰量', 1, 0, 2),
(12, 5, '杯型', 1, 0, 1), (13, 5, '糖度', 1, 0, 2),
(14, 6, '份量', 1, 0, 1), (15, 6, '辣度', 1, 0, 2),
(16, 7, '面量', 1, 0, 1), (17, 7, '辣度', 1, 0, 2),
(18, 8, '熟度', 1, 0, 1), (19, 8, '配菜', 1, 0, 2),
(20, 9, '加热', 1, 0, 1),
(21, 11, '尺寸', 1, 0, 1), (22, 11, '餐具', 1, 0, 2),
(23, 12, '杯型', 1, 0, 1),
(24, 13, '酱汁', 1, 0, 1);

INSERT INTO product_spec_option (id, group_id, name, price_delta, sort, default_flag) VALUES
(1, 1, '中杯', 0.00, 1, 1), (2, 1, '大杯', 3.00, 2, 0),
(3, 2, '正常冰', 0.00, 1, 1), (4, 2, '少冰', 0.00, 2, 0), (5, 2, '去冰', 0.00, 3, 0),
(6, 3, '标准糖', 0.00, 1, 1), (7, 3, '七分糖', 0.00, 2, 0), (8, 3, '五分糖', 0.00, 3, 0), (9, 3, '三分糖', 0.00, 4, 0),
(10, 4, '中杯', 0.00, 1, 1), (11, 4, '大杯', 3.00, 2, 0),
(12, 5, '热饮', 0.00, 1, 0), (13, 5, '正常冰', 0.00, 2, 1), (14, 5, '少冰', 0.00, 3, 0),
(15, 6, '标准糖', 0.00, 1, 1), (16, 6, '七分糖', 0.00, 2, 0), (17, 6, '五分糖', 0.00, 3, 0),
(18, 7, '中杯', 0.00, 1, 1), (19, 7, '大杯', 3.00, 2, 0),
(20, 8, '冰', 0.00, 1, 1), (21, 8, '热', 0.00, 2, 0),
(22, 9, '标准糖', 0.00, 1, 1), (23, 9, '五分糖', 0.00, 2, 0),
(24, 10, '中杯', 0.00, 1, 1), (25, 10, '大杯', 3.00, 2, 0),
(26, 11, '正常冰', 0.00, 1, 1), (27, 11, '少冰', 0.00, 2, 0),
(28, 12, '中杯', 0.00, 1, 1), (29, 12, '大杯', 3.00, 2, 0),
(30, 13, '标准糖', 0.00, 1, 1), (31, 13, '三分糖', 0.00, 2, 0),
(32, 14, '标准份', 0.00, 1, 1), (33, 14, '加量', 4.00, 2, 0),
(34, 15, '不辣', 0.00, 1, 1), (35, 15, '微辣', 0.00, 2, 0), (36, 15, '中辣', 0.00, 3, 0),
(37, 16, '标准面', 0.00, 1, 1), (38, 16, '加面', 3.00, 2, 0),
(39, 17, '不辣', 0.00, 1, 1), (40, 17, '微辣', 0.00, 2, 0),
(41, 18, '七分熟', 0.00, 1, 1), (42, 18, '全熟', 0.00, 2, 0),
(43, 19, '薯条', 0.00, 1, 1), (44, 19, '沙拉', 0.00, 2, 0),
(45, 20, '常温', 0.00, 1, 1), (46, 20, '加热', 0.00, 2, 0),
(47, 21, '4 寸', 0.00, 1, 1), (48, 21, '6 寸', 38.00, 2, 0),
(49, 22, '不需要餐具', 0.00, 1, 1), (50, 22, '需要餐具', 0.00, 2, 0),
(51, 23, '中杯', 0.00, 1, 1), (52, 23, '大杯', 4.00, 2, 0),
(53, 24, '油醋汁', 0.00, 1, 1), (54, 24, '芝麻酱', 0.00, 2, 0), (55, 24, '和风汁', 0.00, 3, 0);

INSERT INTO product_addon (id, product_id, name, price, sort, status) VALUES
(1, 1, '多肉葡萄', 3.00, 1, 'ON'), (2, 1, '椰果', 2.00, 2, 'ON'), (3, 1, '脆波波', 2.00, 3, 'ON'),
(4, 2, '黑糖珍珠', 2.00, 1, 'ON'), (5, 2, '芋泥', 3.00, 2, 'ON'), (6, 2, '奶盖', 3.00, 3, 'ON'),
(7, 3, '浓缩加份', 4.00, 1, 'ON'), (8, 3, '椰浆', 2.00, 2, 'ON'),
(9, 6, '溏心蛋', 3.00, 1, 'ON'), (10, 6, '海苔碎', 1.00, 2, 'ON'),
(11, 7, '叉烧加量', 6.00, 1, 'ON'), (12, 8, '双层芝士', 3.00, 1, 'ON'),
(13, 12, '奥利奥碎', 2.00, 1, 'ON');

INSERT INTO coupon (id, merchant_id, name, type, threshold, amount, discount, max_discount, total, received, used, start_time, end_time, valid_days, per_limit, status, share_code, description, created_at, updated_at) VALUES
(1, 1, '满 25 减 6 元券', 'CASH', 25.00, 6.00, NULL, NULL, 500, 128, 36, '2026-01-01 00:00:00', '2027-12-31 23:59:59', 30, 1, 'ON', 'TEA6OFF', '全场饮品可用，不与其他券叠加。', '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(2, 1, '全场 8.5 折券', 'DISCOUNT', 20.00, 0.00, 0.85, 10.00, 300, 86, 22, '2026-01-01 00:00:00', '2027-12-31 23:59:59', 30, 1, 'ON', 'TEA85', '最高优惠 10 元，酒水不参与。', '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(3, 1, '新客立减 5 元', 'CASH', 15.00, 5.00, NULL, NULL, 1000, 320, 145, '2026-01-01 00:00:00', '2027-12-31 23:59:59', 15, 1, 'ON', 'NEW5', '新客专享，领取后 15 天内有效。', '2026-01-02 09:00:00', '2026-11-29 09:00:00'),
(4, 2, '满 30 减 8 元券', 'CASH', 30.00, 8.00, NULL, NULL, 400, 65, 19, '2026-01-01 00:00:00', '2027-12-31 23:59:59', 30, 1, 'ON', 'RICE8', '主食套餐均可使用。', '2026-01-03 09:00:00', '2026-11-29 09:00:00'),
(5, 3, '下午茶满 20 减 4', 'CASH', 20.00, 4.00, NULL, NULL, 300, 32, 8, '2026-01-01 00:00:00', '2027-12-31 23:59:59', 30, 1, 'ON', 'CAKE4', '甜点与饮品通用。', '2026-01-04 09:00:00', '2026-11-29 09:00:00');

INSERT INTO user_coupon (id, coupon_id, user_id, status, order_id, expire_time, used_time, created_at, updated_at) VALUES
(1, 1, 6, 'UNUSED', NULL, '2027-12-31 23:59:59', NULL, '2026-11-20 10:00:00', '2026-11-20 10:00:00'),
(2, 4, 6, 'USED', 2, '2027-12-31 23:59:59', '2026-11-29 12:18:00', '2026-11-25 10:00:00', '2026-11-29 12:18:00'),
(3, 3, 6, 'USED', 1, '2027-12-31 23:59:59', '2026-11-29 11:56:00', '2026-11-20 10:00:00', '2026-11-29 11:56:00'),
(4, 5, 6, 'USED', 5, '2027-12-31 23:59:59', '2026-11-28 15:20:00', '2026-11-26 10:00:00', '2026-11-28 15:20:00');

INSERT INTO user_address (id, user_id, receiver, phone, province, city, district, detail, label, default_flag, latitude, longitude, created_at, updated_at) VALUES
(1, 6, '林小悦', '13800138000', '浙江省', '杭州市', '西湖区', '文三路 90 号东部软件园 2 号楼 801', '公司', 1, 30.274100, 120.130000, '2026-02-14 12:00:00', '2026-11-29 09:00:00'),
(2, 6, '林小悦', '13800138000', '浙江省', '杭州市', '拱墅区', '湖墅南路 188 号 3 幢 2 单元 502', '家', 0, 30.294300, 120.150000, '2026-02-14 12:00:00', '2026-11-29 09:00:00'),
(3, 8, '苏小雨', '13600136000', '浙江省', '杭州市', '滨江区', '江南大道 588 号', '公司', 1, 30.208400, 120.211000, '2026-05-20 19:10:00', '2026-11-29 09:00:00');

INSERT INTO rider (id, account_id, name, phone, id_card_no, id_card_front, id_card_back, vehicle_type, status, online, rating, order_count, reject_reason, created_at, updated_at) VALUES
(1, 7, '陈师傅', '13700137000', '330106199001011234', NULL, NULL, '电动车', 'APPROVED', 1, 4.95, 128, NULL, '2026-03-01 09:00:00', '2026-11-29 09:00:00'),
(2, 9, '周骑手', '13700137002', '330106199505052345', NULL, NULL, '电动车', 'PENDING', 0, 5.00, 0, NULL, '2026-11-27 10:00:00', '2026-11-27 10:10:00');

INSERT INTO biz_order (id, order_no, user_id, merchant_id, rider_id, status, receiver_name, receiver_phone, receiver_address, address_json, product_amount, packing_fee, delivery_fee, coupon_amount, pay_amount, user_coupon_id, coupon_name, remark, pickup_code, pay_type, pay_time, transaction_id, estimated_delivery_time, accepted_at, ready_at, delivering_at, completed_at, cancelled_at, cancel_reason, created_at, updated_at) VALUES
(1, 'YD202611291156001', 6, 1, 1, 'COMPLETED', '林小悦', '13800138000', '浙江省杭州市西湖区文三路 90 号东部软件园 2 号楼 801', '{"receiver":"林小悦","phone":"13800138000","address":"浙江省杭州市西湖区文三路 90 号东部软件园 2 号楼 801","label":"公司"}', 42.00, 2.00, 3.00, 5.00, 42.00, 3, '新客立减 5 元', '少冰，谢谢', '4821', 'WECHAT', '2026-11-29 11:56:00', 'MOCK202611291156001', '2026-11-29 12:35:00', '2026-11-29 11:57:00', '2026-11-29 12:08:00', '2026-11-29 12:15:00', '2026-11-29 12:26:00', NULL, NULL, '2026-11-29 11:55:00', '2026-11-29 12:26:00'),
(2, 'YD202611291218002', 6, 2, 1, 'DELIVERING', '林小悦', '13800138000', '浙江省杭州市西湖区文三路 90 号东部软件园 2 号楼 801', '{"receiver":"林小悦","phone":"13800138000","address":"浙江省杭州市西湖区文三路 90 号东部软件园 2 号楼 801","label":"公司"}', 45.00, 2.00, 3.00, 8.00, 42.00, 2, '满 30 减 8 元券', '米饭少一点', '7392', 'WECHAT', '2026-11-29 12:18:00', 'MOCK202611291218002', '2026-11-29 12:55:00', '2026-11-29 12:20:00', '2026-11-29 12:33:00', '2026-11-29 12:40:00', NULL, NULL, NULL, '2026-11-29 12:17:00', '2026-11-29 12:40:00'),
(3, 'YD202611291245003', 6, 1, NULL, 'PAID', '林小悦', '13800138000', '浙江省杭州市拱墅区湖墅南路 188 号 3 幢 2 单元 502', '{"receiver":"林小悦","phone":"13800138000","address":"浙江省杭州市拱墅区湖墅南路 188 号 3 幢 2 单元 502","label":"家"}', 20.00, 2.00, 3.00, 0.00, 25.00, NULL, NULL, '请放门口', '9164', 'WECHAT', '2026-11-29 12:46:00', 'MOCK202611291245003', '2026-11-29 13:25:00', NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-29 12:45:00', '2026-11-29 12:46:00'),
(4, 'YD202611291300004', 8, 1, NULL, 'PENDING_PAYMENT', '苏小雨', '13600136000', '浙江省杭州市滨江区江南大道 588 号', '{"receiver":"苏小雨","phone":"13600136000","address":"浙江省杭州市滨江区江南大道 588 号","label":"公司"}', 13.00, 2.00, 3.00, 0.00, 18.00, NULL, NULL, NULL, '3580', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(5, 'YD202611281510005', 6, 3, 1, 'COMPLETED', '林小悦', '13800138000', '浙江省杭州市西湖区文三路 90 号东部软件园 2 号楼 801', '{"receiver":"林小悦","phone":"13800138000","address":"浙江省杭州市西湖区文三路 90 号东部软件园 2 号楼 801","label":"公司"}', 53.00, 2.00, 4.00, 4.00, 55.00, 4, '下午茶满 20 减 4', '蜡烛要一根', '6618', 'WECHAT', '2026-11-28 15:10:00', 'MOCK202611281510005', '2026-11-28 15:50:00', '2026-11-28 15:12:00', '2026-11-28 15:25:00', '2026-11-28 15:31:00', '2026-11-28 15:45:00', NULL, NULL, '2026-11-28 15:09:00', '2026-11-28 15:45:00');

INSERT INTO order_item (id, order_id, product_id, product_name, product_image, spec_text, addon_text, unit_price, quantity, total_price, snapshot_json, created_at) VALUES
(1, 1, 1, '满杯葡萄冻冻', 'seed/product-fruittea.jpg', '大杯 / 少冰 / 七分糖', '多肉葡萄', 21.00, 1, 21.00, '{"productId":1,"specOptionIds":[2,4,7],"addonIds":[1]}', '2026-11-29 11:55:00'),
(2, 1, 2, '黑糖珍珠鲜奶', 'seed/product-milktea.jpg', '中杯 / 热饮 / 五分糖', '黑糖珍珠', 18.00, 1, 18.00, '{"productId":2,"specOptionIds":[10,12,17],"addonIds":[4]}', '2026-11-29 11:55:00'),
(3, 2, 6, '炙野招牌烧肉饭', 'seed/product-rice.jpg', '标准份 / 微辣', '溏心蛋', 29.00, 1, 29.00, '{"productId":6,"specOptionIds":[32,35],"addonIds":[9]}', '2026-11-29 12:17:00'),
(4, 2, 9, '黄油可颂', 'seed/product-snack.jpg', '加热', NULL, 8.00, 2, 16.00, '{"productId":9,"specOptionIds":[46],"addonIds":[]}', '2026-11-29 12:17:00'),
(5, 3, 3, '生椰拿铁', 'seed/product-coffee.jpg', '大杯 / 冰 / 标准糖', NULL, 20.00, 1, 20.00, '{"productId":3,"specOptionIds":[19,20,22],"addonIds":[]}', '2026-11-29 12:45:00'),
(6, 4, 4, '青柠气泡茶', 'seed/product-matcha.jpg', '中杯 / 正常冰', NULL, 13.00, 1, 13.00, '{"productId":4,"specOptionIds":[24,26],"addonIds":[]}', '2026-11-29 13:00:00'),
(7, 5, 11, '巧克力榛果蛋糕', 'seed/product-cake.jpg', '4 寸 / 需要餐具', NULL, 32.00, 1, 32.00, '{"productId":11,"specOptionIds":[47,50],"addonIds":[]}', '2026-11-28 15:09:00'),
(8, 5, 12, '香草奥利奥圣代', 'seed/product-dessert.jpg', '中杯', '奥利奥碎', 17.00, 1, 17.00, '{"productId":12,"specOptionIds":[51],"addonIds":[13]}', '2026-11-28 15:09:00');

INSERT INTO order_status_log (id, order_id, status, remark, operator_type, created_at) VALUES
(1, 1, 'PENDING_PAYMENT', '订单创建', 'USER', '2026-11-29 11:55:00'),
(2, 1, 'PAID', '微信支付成功', 'SYSTEM', '2026-11-29 11:56:00'),
(3, 1, 'ACCEPTED', '商家已接单', 'MERCHANT', '2026-11-29 11:57:00'),
(4, 1, 'READY', '餐品已出餐', 'MERCHANT', '2026-11-29 12:08:00'),
(5, 1, 'DELIVERING', '骑手已取餐', 'RIDER', '2026-11-29 12:15:00'),
(6, 1, 'COMPLETED', '订单已送达', 'RIDER', '2026-11-29 12:26:00'),
(7, 2, 'PENDING_PAYMENT', '订单创建', 'USER', '2026-11-29 12:17:00'),
(8, 2, 'PAID', '微信支付成功', 'SYSTEM', '2026-11-29 12:18:00'),
(9, 2, 'ACCEPTED', '商家已接单', 'MERCHANT', '2026-11-29 12:20:00'),
(10, 2, 'READY', '餐品已出餐', 'MERCHANT', '2026-11-29 12:33:00'),
(11, 2, 'DELIVERING', '骑手已取餐', 'RIDER', '2026-11-29 12:40:00'),
(12, 3, 'PENDING_PAYMENT', '订单创建', 'USER', '2026-11-29 12:45:00'),
(13, 3, 'PAID', '微信支付成功', 'SYSTEM', '2026-11-29 12:46:00'),
(14, 4, 'PENDING_PAYMENT', '订单创建', 'USER', CURRENT_TIMESTAMP),
(15, 5, 'COMPLETED', '订单已送达', 'RIDER', '2026-11-28 15:45:00');

INSERT INTO payment_record (id, order_no, user_id, provider, amount, status, transaction_id, prepay_id, raw_response, created_at, updated_at) VALUES
(1, 'YD202611291156001', 6, 'MOCK', 42.00, 'SUCCESS', 'MOCK202611291156001', NULL, '{"mock":true}', '2026-11-29 11:56:00', '2026-11-29 11:56:00'),
(2, 'YD202611291218002', 6, 'MOCK', 42.00, 'SUCCESS', 'MOCK202611291218002', NULL, '{"mock":true}', '2026-11-29 12:18:00', '2026-11-29 12:18:00'),
(3, 'YD202611291245003', 6, 'MOCK', 25.00, 'SUCCESS', 'MOCK202611291245003', NULL, '{"mock":true}', '2026-11-29 12:46:00', '2026-11-29 12:46:00'),
(4, 'YD202611281510005', 6, 'MOCK', 55.00, 'SUCCESS', 'MOCK202611281510005', NULL, '{"mock":true}', '2026-11-28 15:10:00', '2026-11-28 15:10:00');

INSERT INTO merchant_audit_log (id, merchant_id, admin_id, action, reason, created_at) VALUES
(1, 1, 1, 'APPROVED', '资料完整，准予入驻', '2026-01-02 10:00:00'),
(2, 2, 1, 'APPROVED', '资料完整，准予入驻', '2026-01-03 10:00:00'),
(3, 3, 1, 'APPROVED', '资料完整，准予入驻', '2026-01-04 10:00:00');

ALTER TABLE app_user ALTER COLUMN id RESTART WITH 100;
ALTER TABLE merchant ALTER COLUMN id RESTART WITH 100;
ALTER TABLE merchant_category ALTER COLUMN id RESTART WITH 100;
ALTER TABLE product ALTER COLUMN id RESTART WITH 100;
ALTER TABLE product_spec_group ALTER COLUMN id RESTART WITH 100;
ALTER TABLE product_spec_option ALTER COLUMN id RESTART WITH 100;
ALTER TABLE product_addon ALTER COLUMN id RESTART WITH 100;
ALTER TABLE coupon ALTER COLUMN id RESTART WITH 100;
ALTER TABLE user_coupon ALTER COLUMN id RESTART WITH 100;
ALTER TABLE user_address ALTER COLUMN id RESTART WITH 100;
ALTER TABLE cart_item ALTER COLUMN id RESTART WITH 100;
ALTER TABLE biz_order ALTER COLUMN id RESTART WITH 100;
ALTER TABLE order_item ALTER COLUMN id RESTART WITH 100;
ALTER TABLE rider ALTER COLUMN id RESTART WITH 100;
ALTER TABLE payment_record ALTER COLUMN id RESTART WITH 100;
ALTER TABLE order_status_log ALTER COLUMN id RESTART WITH 100;
ALTER TABLE merchant_audit_log ALTER COLUMN id RESTART WITH 100;

INSERT INTO storage_config (id, provider, endpoint, region, bucket, access_key, secret_key, public_base_url, path_prefix, local_dir, active_flag, last_test_status, last_test_message, last_test_at, updated_by, created_at, updated_at) VALUES
(1, 'LOCAL', NULL, NULL, NULL, NULL, NULL, NULL, 'uploads', './uploads', 1, 'SUCCESS', '本地存储可用', '2026-11-29 09:00:00', 1, '2026-11-29 09:00:00', '2026-11-29 09:00:00'),
(2, 'MINIO', 'http://127.0.0.1:9000', NULL, 'yuedian', NULL, NULL, 'http://127.0.0.1:9000/yuedian', 'uploads', NULL, 0, NULL, NULL, NULL, 1, '2026-11-29 09:00:00', '2026-11-29 09:00:00'),
(3, 'OSS', 'https://oss-cn-hangzhou.aliyuncs.com', 'cn-hangzhou', 'yuedian', NULL, NULL, NULL, 'uploads', NULL, 0, NULL, NULL, NULL, 1, '2026-11-29 09:00:00', '2026-11-29 09:00:00');

ALTER TABLE storage_config ALTER COLUMN id RESTART WITH 100;

-- 平台管理员 admin 为超级管理员
UPDATE app_user SET super_admin = 1 WHERE username = 'admin' AND role = 'ADMIN';
