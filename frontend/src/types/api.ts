export interface ApiResponse<T> {
  success: boolean
  message?: string | null
  data: T
}

export interface PageResponse<T> {
  items: T[]
  page: number
  per_page: number
  total: number
  total_pages: number
}

export interface AdminUser {
  id: string
  email: string
  name: string
  role: string
  is_demo: boolean
}

export interface LoginResponse {
  access_token: string
  token_type: string
  expires_in: number
  user: AdminUser
}

export type OrderStatus = 'pending' | 'processing' | 'received' | 'completed' | 'cancelled'

export interface OrderItem {
  id: number
  product_id: string | null
  product_name: string
  unit_price: number
  quantity: number
  line_total: number
}

export interface Order {
  id: string
  user_id: string
  customer_name: string | null
  customer_email: string | null
  status: OrderStatus
  allowed_next_statuses: OrderStatus[]
  total: number
  created_at: string
  updated_at: string
  order_items: OrderItem[]
}

export interface Product {
  id: string
  name: string
  slug: string
  description: string
  price: number
  image_paths: string[]
  featured: boolean
  active: boolean
  is_digital: boolean
  digital_file_path: string | null
  created_at: string
  updated_at: string
}

export interface ProductPayload {
  name: string
  slug?: string
  description?: string
  price: number
  featured?: boolean
  active?: boolean
  is_digital?: boolean
  digital_file_path?: string | null
  image_url?: string
  image_paths?: string[]
}

export interface CustomerSummary {
  id: string
  email: string | null
  display_name: string | null
  role: string
  orders_count: number
  total_spent: number
  formatted_total_spent: string
  created_at: string
}

export interface CustomerDetail extends CustomerSummary {
  orders: Order[]
}

export interface DashboardMetrics {
  total_products: number
  active_products: number
  total_customers: number
  total_orders: number
  pending_orders: number
  processing_orders: number
  received_orders: number
  completed_orders: number
  cancelled_orders: number
  total_revenue: number
  formatted_total_revenue: string
  recent_orders: Order[]
}

export interface IntegrationLog {
  id: number
  event_type: string
  reference_type: string
  reference_id: string
  target: string
  status: string
  payload: Record<string, unknown> | null
  response: Record<string, unknown> | null
  error_message: string | null
  created_at: string
}
