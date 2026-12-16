-- Migration 0014: Backfill exact paid & instant_discount_paise on existing orders from pending_razorpay_checkouts
UPDATE orders
SET instant_discount_paise = gross_paise - (
    SELECT p.amount_paise
    FROM pending_razorpay_checkouts p
    WHERE p.razorpay_order_id = orders.razorpay_order_id
    LIMIT 1
)
WHERE instant_discount_paise = 0
  AND razorpay_order_id IS NOT NULL
  AND EXISTS (
    SELECT 1
    FROM pending_razorpay_checkouts p
    WHERE p.razorpay_order_id = orders.razorpay_order_id
      AND p.amount_paise >= 100
      AND p.amount_paise < orders.gross_paise
  );
