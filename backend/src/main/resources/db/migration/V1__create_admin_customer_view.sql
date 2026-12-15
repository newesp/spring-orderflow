CREATE OR REPLACE VIEW public.admin_customer_view AS
SELECT
    COALESCE(u.id, p.id) AS id,
    u.email AS email,
    COALESCE(p.display_name, split_part(u.email, '@', 1)) AS display_name,
    COALESCE(p.role, 'customer') AS role,
    COALESCE(p.created_at, u.created_at, CURRENT_TIMESTAMP) AS created_at,
    COALESCE(p.updated_at, CURRENT_TIMESTAMP) AS updated_at
FROM public.profiles p
FULL OUTER JOIN auth.users u ON u.id = p.id;
