-- ============================================================================
-- OrderFlow: 清空現有業務資料並生成中文商品 + 200 位模擬客戶 + 10,000 筆模擬訂單
-- 適用環境: Supabase SQL Editor 與本地 Docker PostgreSQL 16
-- 安全機制: 保留既有 role = 'admin' 的管理員帳號（含 auth.users 與 public.profiles）
-- 執行時間: 約 2~5 秒（視 Supabase 方案與規格而定）
-- ============================================================================

BEGIN;

-- 1. 清空既有業務資料（保留 role = 'admin' 的正式管理員帳號）
DELETE FROM public.integration_logs;
DELETE FROM public.order_items;
DELETE FROM public.orders;
DELETE FROM public.products;

-- 刪除非管理員的客戶與過去的模擬客戶
DELETE FROM public.profiles
WHERE COALESCE(role, 'customer') <> 'admin';

DELETE FROM auth.users
WHERE id NOT IN (SELECT id FROM public.profiles WHERE role = 'admin');

-- 2. 建立 20 項繁體中文商品（含實體商品、數位商品、精選與停用狀態）
INSERT INTO public.products (
    id, name, slug, description, price, image_paths, featured, active, is_digital, digital_file_path, created_at, updated_at
)
VALUES
    ('10000000-0000-4000-8000-000000000001', '職人手沖濾杯咖啡禮盒', 'artisan-pour-over-coffee-set', '包含陶瓷 V60 濾杯、耐熱分享壺與 100 張無漂白濾紙，適合居家手沖入門。', 1680, ARRAY['https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?w=800'], TRUE, TRUE, FALSE, NULL, NOW() - INTERVAL '180 days', NOW()),
    ('10000000-0000-4000-8000-000000000002', '阿里山高冷金萱烏龍茶（150g）', 'alishan-jinxuan-oolong-150g', '海拔 1,400 公尺手採春茶，帶有淡雅奶香與清甜回甘。', 880, ARRAY['https://images.unsplash.com/photo-1564890369478-c89ca6d9cde9?w=800'], TRUE, TRUE, FALSE, NULL, NOW() - INTERVAL '175 days', NOW()),
    ('10000000-0000-4000-8000-000000000003', '耶加雪菲水洗淺焙咖啡豆（半磅）', 'yirgacheffe-washed-light-roast', '衣索比亞單品原豆，風味呈現茉莉花香、佛手柑與白桃尾韻。', 520, ARRAY['https://images.unsplash.com/photo-1559056199-641a0ac8b55e?w=800'], TRUE, TRUE, FALSE, NULL, NOW() - INTERVAL '170 days', NOW()),
    ('10000000-0000-4000-8000-000000000004', '溫控細口不鏽鋼手沖壺（800ml）', 'temperature-control-gooseneck-kettle', '支援一度精準控溫與 60 分鐘保溫，水流穩定好控制。', 2480, ARRAY['https://images.unsplash.com/photo-1517668808822-9ebb02f2a0e6?w=800'], TRUE, TRUE, FALSE, NULL, NOW() - INTERVAL '165 days', NOW()),
    ('10000000-0000-4000-8000-000000000005', '手工窯變陶藝馬克杯（霧灰藍）', 'kiln-glazed-ceramic-mug-slate', '台灣陶藝師手工拉坯燒製，每只釉色皆獨一無二，容量 320ml。', 690, ARRAY['https://images.unsplash.com/photo-1514228742587-6b1558fcca3d?w=800'], FALSE, TRUE, FALSE, NULL, NOW() - INTERVAL '160 days', NOW()),
    ('10000000-0000-4000-8000-000000000006', '精密手搖磨豆機（不鏽鋼六角刀盤）', 'precision-manual-coffee-grinder', '雙軸承定位結構，36 段粗細微調，研磨均勻省力。', 1950, ARRAY['https://images.unsplash.com/photo-1517701604599-bb29b565090c?w=800'], TRUE, TRUE, FALSE, NULL, NOW() - INTERVAL '155 days', NOW()),
    ('10000000-0000-4000-8000-000000000007', '日月潭紅玉紅茶台茶十八號（75g）', 'sun-moon-lake-ruby-black-tea', '魚池鄉有機茶園精選，散發天然肉桂與薄荷清香。', 760, ARRAY['https://images.unsplash.com/photo-1576092768241-dec231879fc3?w=800'], FALSE, TRUE, FALSE, NULL, NOW() - INTERVAL '150 days', NOW()),
    ('10000000-0000-4000-8000-000000000008', '雙層耐熱玻璃冷萃咖啡瓶（600ml）', 'cold-brew-glass-carafe-600ml', '高硼矽玻璃搭配超細不鏽鋼濾網，冷藏浸泡 12 小時即可享用。', 790, ARRAY['https://images.unsplash.com/photo-1461023058943-07fcbe16d735?w=800'], FALSE, TRUE, FALSE, NULL, NOW() - INTERVAL '145 days', NOW()),
    ('10000000-0000-4000-8000-000000000009', '極簡實木桌面收納托盤（胡桃木）', 'minimalist-walnut-desk-tray', '北美黑胡桃木整塊銑削成型，適用鍵盤配件、手錶與文具收納。', 1120, ARRAY['https://images.unsplash.com/photo-1586023492125-27b2c045efd7?w=800'], FALSE, TRUE, FALSE, NULL, NOW() - INTERVAL '140 days', NOW()),
    ('10000000-0000-4000-8000-000000000010', '無線機械鍵盤（靜音紅軸 75% 配列）', 'wireless-mechanical-keyboard-75', '支援藍牙 5.1、2.4G 與有線三模切換，PBT 雙色注塑鍵帽。', 3290, ARRAY['https://images.unsplash.com/photo-1587829741301-dc798b83add3?w=800'], TRUE, TRUE, FALSE, NULL, NOW() - INTERVAL '135 days', NOW()),
    ('10000000-0000-4000-8000-000000000011', '人體工學鋁合金筆電支架', 'ergonomic-aluminum-laptop-stand', '航太級陽極鋁合金材質，六段高度調節，兼容 13 至 17 吋筆電。', 980, ARRAY['https://images.unsplash.com/photo-1527864550417-7fd91fc51a46?w=800'], FALSE, TRUE, FALSE, NULL, NOW() - INTERVAL '130 days', NOW()),
    ('10000000-0000-4000-8000-000000000012', '防潑水再生尼龍通勤後背包（20L）', 'recycled-nylon-commuter-backpack', '獨立 16 吋防震筆電夾層與隱藏式防盜暗袋，輕量減壓背帶。', 2680, ARRAY['https://images.unsplash.com/photo-1553062407-98eeb64c6a62?w=800'], TRUE, TRUE, FALSE, NULL, NOW() - INTERVAL '125 days', NOW()),
    ('10000000-0000-4000-8000-000000000013', '天然雪松與佛手柑擴香瓶（150ml）', 'cedar-bergamot-reed-diffuser', '使用植物萃取精油與天然藤枝，持久散香約 8 至 10 週。', 1050, ARRAY['https://images.unsplash.com/photo-1602928321679-560bb453f190?w=800'], FALSE, TRUE, FALSE, NULL, NOW() - INTERVAL '120 days', NOW()),
    ('10000000-0000-4000-8000-000000000014', '有機純棉華夫格浴巾組（兩入）', 'organic-cotton-waffle-towel-set', '100% GOTS 認證有機棉，透氣快乾不掉絮，觸感蓬鬆柔軟。', 1280, ARRAY['https://images.unsplash.com/photo-1583845112203-29329902332e?w=800'], FALSE, TRUE, FALSE, NULL, NOW() - INTERVAL '115 days', NOW()),
    ('10000000-0000-4000-8000-000000000015', '電子計時手沖咖啡磅秤（0.1g 精度）', 'digital-coffee-scale-timer', 'Type-C 充電設計，內建自動計時與防水矽膠隔熱墊。', 1180, ARRAY['https://images.unsplash.com/photo-1509042239860-f550ce710b93?w=800'], FALSE, TRUE, FALSE, NULL, NOW() - INTERVAL '110 days', NOW()),
    ('10000000-0000-4000-8000-000000000016', 'Spring Boot 3 分散式架構實戰電子書', 'spring-boot-3-distributed-ebook', '深入解析 JPA 效能優化、Redis 快取一致性、Lua 限流與整合測試（PDF/EPUB）。', 680, ARRAY['https://images.unsplash.com/photo-1532012197267-da84d127e765?w=800'], TRUE, TRUE, TRUE, 'downloads/spring-boot-3-distributed-ebook.pdf', NOW() - INTERVAL '105 days', NOW()),
    ('10000000-0000-4000-8000-000000000017', 'PostgreSQL 索引與查詢調校完全手冊', 'postgresql-tuning-handbook-digital', '從 EXPLAIN ANALYZE 到高併發鎖機制實戰案例（數位下載版）。', 590, ARRAY['https://images.unsplash.com/photo-1544716278-ca5e3f4abd8c?w=800'], FALSE, TRUE, TRUE, 'downloads/postgresql-tuning-handbook.pdf', NOW() - INTERVAL '100 days', NOW()),
    ('10000000-0000-4000-8000-000000000018', '精品咖啡手沖風味沖煮紀錄模板（Notion）', 'coffee-brewing-log-notion-template', '內建豆單管理、粉水比換算與風味輪評分表的數位模板。', 290, ARRAY['https://images.unsplash.com/photo-1455390582262-044cdead277a?w=800'], FALSE, TRUE, TRUE, 'downloads/coffee-brewing-notion-template.zip', NOW() - INTERVAL '95 days', NOW()),
    ('10000000-0000-4000-8000-000000000019', '冬季限定肉桂蘋果掛耳咖啡盒（10 入）', 'winter-cinnamon-apple-drip-box', '季節限定特調配方，目前為非產季已下架。', 450, ARRAY['https://images.unsplash.com/photo-1511920170033-f8396924c348?w=800'], FALSE, FALSE, FALSE, NULL, NOW() - INTERVAL '90 days', NOW()),
    ('10000000-0000-4000-8000-000000000020', '舊款陶瓷保溫隨行杯（已停產）', 'legacy-ceramic-travel-tumbler', '第一代陶瓷內膽隨行杯，目前已停止販售。', 850, ARRAY['https://images.unsplash.com/photo-1577937927133-66ef06acdf18?w=800'], FALSE, FALSE, FALSE, NULL, NOW() - INTERVAL '85 days', NOW());

-- 3. 生成 200 位模擬台灣客戶（同時相容 Supabase auth.users 與本地 Docker auth.users）
DO $$
DECLARE
    v_is_supabase BOOLEAN;
    v_surnames TEXT[] := ARRAY['陳','林','黃','張','李','王','吳','劉','蔡','楊','許','鄭','謝','郭','洪','邱','曾','廖','賴','徐'];
    v_given_names TEXT[] := ARRAY['志明','雅婷','冠宇','怡君','家豪','佳穎','宗翰','詩涵','宇軒','郁婷','承恩','欣怡','柏翰','思妤','建宏','佩珊','彥廷','宜蓁','哲瑋','品妍'];
    i INT;
    v_uid UUID;
    v_email TEXT;
    v_name TEXT;
    v_created TIMESTAMPTZ;
BEGIN
    SELECT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = 'auth'
          AND table_name = 'users'
          AND column_name = 'aud'
    ) INTO v_is_supabase;

    FOR i IN 1..200 LOOP
        v_uid := ('20000000-0000-4000-8000-' || LPAD(i::TEXT, 12, '0'))::UUID;
        v_email := 'customer' || LPAD(i::TEXT, 3, '0') || '@example.com';
        v_name := v_surnames[((i - 1) % array_length(v_surnames, 1)) + 1]
                  || v_given_names[(((i - 1) / array_length(v_surnames, 1)) % array_length(v_given_names, 1)) + 1]
                  || CASE WHEN i > 20 THEN ' ' || LPAD(i::TEXT, 3, '0') ELSE '' END;
        v_created := NOW() - ((180 - (i % 150)) || ' days')::INTERVAL;

        IF v_is_supabase THEN
            INSERT INTO auth.users (
                id,
                instance_id,
                aud,
                role,
                email,
                encrypted_password,
                email_confirmed_at,
                raw_app_meta_data,
                raw_user_meta_data,
                created_at,
                updated_at
            )
            VALUES (
                v_uid,
                '00000000-0000-0000-0000-000000000000'::UUID,
                'authenticated',
                'authenticated',
                v_email,
                '',
                v_created,
                '{"provider":"email","providers":["email"]}'::JSONB,
                jsonb_build_object('display_name', v_name),
                v_created,
                v_created
            )
            ON CONFLICT (id) DO NOTHING;
        ELSE
            INSERT INTO auth.users (id, email, created_at, updated_at)
            VALUES (v_uid, v_email, v_created, v_created)
            ON CONFLICT (id) DO NOTHING;
        END IF;

        -- 若 Supabase 有 on_auth_user_created trigger，這裡使用 UPSERT 安全覆寫顯示名稱與角色
        INSERT INTO public.profiles (id, display_name, role, created_at, updated_at)
        VALUES (v_uid, v_name, 'customer', v_created, v_created)
        ON CONFLICT (id) DO UPDATE
        SET display_name = EXCLUDED.display_name,
            role = EXCLUDED.role,
            created_at = EXCLUDED.created_at,
            updated_at = EXCLUDED.updated_at;
    END LOOP;
END $$;

-- 4. 生成 10,000 筆模擬訂單（分佈於近 180 天，含五種狀態比例）
-- 狀態比例: pending 15%、processing 20%、received 20%、completed 35%、cancelled 10%
INSERT INTO public.orders (id, user_id, status, total, created_at, updated_at)
SELECT
    ('30000000-0000-4000-8000-' || LPAD(gs::TEXT, 12, '0'))::UUID AS id,
    ('20000000-0000-4000-8000-' || LPAD((((gs * 37) % 200) + 1)::TEXT, 12, '0'))::UUID AS user_id,
    CASE
        WHEN gs % 20 < 3 THEN 'pending'
        WHEN gs % 20 < 7 THEN 'processing'
        WHEN gs % 20 < 11 THEN 'received'
        WHEN gs % 20 < 18 THEN 'completed'
        ELSE 'cancelled'
    END AS status,
    0 AS total,
    NOW() - ((gs % 180) || ' days')::INTERVAL - ((gs % 1440) || ' minutes')::INTERVAL AS created_at,
    NOW() - ((gs % 180) || ' days')::INTERVAL - ((gs % 1440) || ' minutes')::INTERVAL AS updated_at
FROM generate_series(1, 10000) AS gs;

-- 5. 生成每筆訂單 1~3 項商品明細（共約 20,000 筆 order_items）
WITH order_slots AS (
    SELECT
        ('30000000-0000-4000-8000-' || LPAD(gs::TEXT, 12, '0'))::UUID AS order_id,
        gs AS order_seq,
        item_idx
    FROM generate_series(1, 10000) AS gs
    CROSS JOIN LATERAL generate_series(1, (gs % 3) + 1) AS item_idx
),
resolved_items AS (
    SELECT
        s.order_id,
        ('10000000-0000-4000-8000-' || LPAD((((s.order_seq * 7 + s.item_idx * 5) % 18) + 1)::TEXT, 12, '0'))::UUID AS product_id,
        ((s.order_seq + s.item_idx) % 3) + 1 AS quantity
    FROM order_slots s
)
INSERT INTO public.order_items (order_id, product_id, product_name, unit_price, quantity)
SELECT
    r.order_id,
    p.id,
    p.name,
    p.price,
    r.quantity
FROM resolved_items r
JOIN public.products p ON p.id = r.product_id;

-- 6. 回寫每筆訂單的精確總金額（確保 orders.total 與 order_items 加總完全一致）
UPDATE public.orders o
SET total = agg.order_total
FROM (
    SELECT order_id, SUM(unit_price * quantity)::INTEGER AS order_total
    FROM public.order_items
    GROUP BY order_id
) agg
WHERE o.id = agg.order_id;

COMMIT;

-- 7. 驗證結果摘要
SELECT
    (SELECT COUNT(*) FROM public.products) AS total_products,
    (SELECT COUNT(*) FROM public.products WHERE active = TRUE) AS active_products,
    (SELECT COUNT(*) FROM public.profiles WHERE role = 'customer') AS total_customers,
    (SELECT COUNT(*) FROM public.orders) AS total_orders,
    (SELECT COUNT(*) FROM public.order_items) AS total_order_items;

SELECT status, COUNT(*) AS order_count, SUM(total) AS status_revenue
FROM public.orders
GROUP BY status
ORDER BY status;
