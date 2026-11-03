export const money = (n) =>
  (Number(n) || 0).toLocaleString('vi-VN') + '₫';
/** % giảm giá làm tròn; 0 nếu không giảm. */
export const discountPercent = (original, price) => {
  const o = Number(original), p = Number(price);
  return o > p && p >= 0 ? Math.round(((o - p) / o) * 100) : 0;
};
export const dateTime = (s) => {
  if (!s) return '';
  const d = new Date(s);
  return isNaN(d) ? s : d.toLocaleString('vi-VN');
};
export const dateOnly = (s) => {
  if (!s) return '';
  const d = new Date(s);
  return isNaN(d) ? s : d.toLocaleDateString('vi-VN');
};

export const ORDER_STATUS = {
  PENDING: { label: 'Chờ xác nhận', tone: 'amber' },
  CONFIRMED: { label: 'Đã xác nhận', tone: 'blue' },
  PACKING: { label: 'Đang đóng gói', tone: 'blue' },
  SHIPPING: { label: 'Đang giao', tone: 'violet' },
  COMPLETED: { label: 'Hoàn thành', tone: 'green' },
  CANCELLED: { label: 'Đã hủy', tone: 'gray' },
  DELIVERY_FAILED: { label: 'Giao thất bại', tone: 'red' },
  RETURNED: { label: 'Đã trả hàng', tone: 'gray' },
};
export const PAYMENT_STATUS = {
  UNPAID: { label: 'Chưa thanh toán', tone: 'amber' },
  PAID: { label: 'Đã thanh toán', tone: 'green' },
  REFUNDED: { label: 'Đã hoàn tiền', tone: 'gray' },
};
export const TX_STATUS = {
  PENDING: { label: 'Đang chờ', tone: 'amber' },
  SUCCESS: { label: 'Thành công', tone: 'green' },
  FAILED: { label: 'Thất bại', tone: 'red' },
  REFUNDED: { label: 'Đã hoàn', tone: 'gray' },
};
export const RETURN_STATUS = {
  PENDING: { label: 'Chờ duyệt', tone: 'amber' },
  APPROVED: { label: 'Đã chấp nhận', tone: 'green' },
  REJECTED: { label: 'Từ chối', tone: 'red' },
};
export const PAY_METHOD = { COD: 'Thanh toán khi nhận hàng (COD)', VNPAY: 'VNPay' };
export const GENDERS = { MEN: 'Nam', WOMEN: 'Nữ', UNISEX: 'Unisex', KIDS: 'Trẻ em' };

/** Các trạng thái nhân viên được chuyển tiếp từ trạng thái hiện tại. */
export const NEXT_STATUS = {
  PENDING: ['CONFIRMED', 'CANCELLED'],
  CONFIRMED: ['PACKING', 'CANCELLED'],
  PACKING: ['SHIPPING'],
  SHIPPING: ['COMPLETED', 'DELIVERY_FAILED'],
};

export function flattenCategories(nodes, depth = 0, out = []) {
  (nodes || []).forEach((n) => {
    out.push({ id: n.id, name: n.name, depth });
    flattenCategories(n.children, depth + 1, out);
  });
  return out;
}
