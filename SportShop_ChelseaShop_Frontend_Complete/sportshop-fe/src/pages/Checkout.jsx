
import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { api } from "../api";
import AddressForm, { addrLine } from "../components/AddressForm";
import { Empty, Spinner, useFetch } from "../components/ui";
import { useCart, useShop, useToast } from "../state";
import { money } from "../utils";

const PAYMENT_OPTIONS = [
  {
    value: "COD",
    title: "Thanh toán khi nhận hàng (COD)",
    description: "Thanh toán cho nhân viên giao hàng khi nhận sản phẩm.",
  },
  {
    value: "BANK_TRANSFER",
    title: "Chuyển khoản TPBank bằng VietQR",
    description: "Quét mã QR và chuyển khoản trực tiếp đến TPBank.",
  },
];

export default function Checkout() {
  const { cart, refresh } = useCart();
  const shop = useShop();
  const toast = useToast();
  const navigate = useNavigate();

  const addresses = useFetch(
    () => api.get("/api/users/me/addresses"),
    []
  );

  const [addressId, setAddressId] = useState(null);
  const [adding, setAdding] = useState(false);
  const [method, setMethod] = useState("COD");
  const [note, setNote] = useState("");
  const [couponCode, setCouponCode] = useState("");
  const [coupon, setCoupon] = useState(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (
      addresses.data?.length &&
      addressId === null
    ) {
      const preferred =
        addresses.data.find((a) => a.defaultAddress) ||
        addresses.data[0];

      setAddressId(preferred.id);
    }
  }, [addresses.data, addressId]);

  useEffect(() => {
    refresh();
  }, [refresh]);

  if (!cart || addresses.loading) {
    return <Spinner />;
  }

  if (!cart.items?.length) {
    return (
      <Empty>
        Giỏ hàng đang trống.{" "}
        <Link to="/products">Tiếp tục mua sắm</Link>
      </Empty>
    );
  }

  const subtotal = Number(cart.subtotal || 0);
  const discount = Number(coupon?.discountAmount || 0);

  const freeShipThreshold = Number(
    shop?.freeShipThreshold || 0
  );

  const shipping =
    freeShipThreshold > 0 &&
    subtotal >= freeShipThreshold
      ? 0
      : Number(shop?.shippingFee || 0);

  const total = Math.max(
    0,
    subtotal - discount + shipping
  );

  const applyCoupon = async () => {
    if (!couponCode.trim()) return;

    try {
      const result = await api.post(
        "/api/coupons/validate",
        {
          code: couponCode.trim(),
          subtotal,
        }
      );

      setCoupon(result);
      toast.ok("Đã áp dụng mã giảm giá");
    } catch (error) {
      setCoupon(null);
      toast.err(error);
    }
  };

  const placeOrder = async () => {
    if (busy) return;

    if (!addressId) {
      toast.err({
        message: "Vui lòng chọn địa chỉ giao hàng",
      });
      return;
    }

    setBusy(true);

    let createdOrderId = null;

    try {
      const order = await api.post("/api/orders", {
        addressId,
        paymentMethod: method,
        couponCode: coupon?.code || null,
        note: note.trim() || null,
      });

      createdOrderId =
        order?.id ??
        order?.orderId ??
        order?.data?.id;

      if (!createdOrderId) {
        toast.err({
          message:
            "Đơn hàng có thể đã được tạo. " +
            "Vui lòng kiểm tra danh sách đơn hàng.",
        });
        navigate("/orders");
        return;
      }

      await refresh();

      if (method === "BANK_TRANSFER") {
        navigate(
          `/payment/vietqr/${createdOrderId}`
        );
        return;
      }

      toast.ok("Đặt hàng thành công!");
      navigate(`/orders/${createdOrderId}`);
    } catch (error) {
      toast.err(error);

      if (createdOrderId) {
        navigate(`/orders/${createdOrderId}`);
      }
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="cfc-checkout">
      <h1>Thanh toán đơn hàng</h1>

      <div className="cartgrid">
        <div>
          <section className="card">
            <div className="between">
              <h3>1. Địa chỉ giao hàng</h3>

              {!adding && (
                <button
                  type="button"
                  className="link"
                  onClick={() => setAdding(true)}
                >
                  + Thêm địa chỉ
                </button>
              )}
            </div>

            {adding ? (
              <AddressForm
                onCancel={() => setAdding(false)}
                onSaved={(address) => {
                  setAdding(false);
                  setAddressId(address.id);
                  addresses.reload();
                }}
              />
            ) : addresses.data?.length ? (
              addresses.data.map((address) => (
                <label
                  key={address.id}
                  className={
                    "radio" +
                    (addressId === address.id
                      ? " on"
                      : "")
                  }
                >
                  <input
                    type="radio"
                    name="shippingAddress"
                    checked={
                      addressId === address.id
                    }
                    onChange={() =>
                      setAddressId(address.id)
                    }
                  />

                  <span>
                    <b>{address.receiverName}</b>
                    {" · "}
                    {address.phone}

                    {address.defaultAddress && (
                      <em className="tag">
                        Mặc định
                      </em>
                    )}

                    <br />

                    <span className="muted">
                      {addrLine(address)}
                    </span>
                  </span>
                </label>
              ))
            ) : (
              <p className="muted">
                Bạn chưa có địa chỉ giao hàng.
              </p>
            )}
          </section>

          <section className="card">
            <h3>2. Phương thức thanh toán</h3>

            <div className="cfc-payment-options">
              {PAYMENT_OPTIONS.map((option) => (
                <label
                  key={option.value}
                  className={
                    "cfc-payment-option" +
                    (method === option.value
                      ? " selected"
                      : "")
                  }
                >
                  <input
                    type="radio"
                    name="paymentMethod"
                    value={option.value}
                    checked={
                      method === option.value
                    }
                    onChange={() =>
                      setMethod(option.value)
                    }
                  />

                  <span>
                    <strong>
                      {option.title}
                    </strong>
                    <small>
                      {option.description}
                    </small>
                  </span>
                </label>
              ))}
            </div>

            {method === "BANK_TRANSFER" && (
              <div className="cfc-bank-preview">
                <strong>Thông tin chuyển khoản</strong>

                <p>Ngân hàng: TPBank</p>
                <p>Số tài khoản: 75822333333</p>
                <p>Chủ tài khoản: DONG GIA BAO</p>

                <small>
                  Mã QR và số tiền chính thức
                  sẽ hiển thị sau khi tạo đơn hàng.
                </small>
              </div>
            )}
          </section>

          <section className="card">
            <h3>3. Ghi chú đơn hàng</h3>

            <textarea
              maxLength={255}
              value={note}
              onChange={(e) =>
                setNote(e.target.value)
              }
              placeholder="Ghi chú cho người giao hàng..."
            />
          </section>
        </div>

        <aside className="card sum">
          <h3>Đơn hàng của bạn</h3>

          {cart.items.map((item) => (
            <div
              key={item.itemId}
              className="between small"
            >
              <span>
                {item.productName}
                {" × "}
                {item.quantity}

                {(item.size || item.color) && (
                  <div className="muted">
                    {[item.size, item.color]
                      .filter(Boolean)
                      .join(" / ")}
                  </div>
                )}

                {item.printingType === "PLAYER" && (
                  <div className="muted">
                    In áo: {item.printName}
                    {" · "}
                    Số {item.printNumber}
                  </div>
                )}

                {item.printingType === "CUSTOM" && (
                  <div className="muted">
                    Yêu cầu in:{" "}
                    {item.printDescription}
                  </div>
                )}
              </span>

              <span>
                {money(item.lineTotal)}
              </span>
            </div>
          ))}

          <hr />

          <div className="couponbox">
            <input
              value={couponCode}
              onChange={(e) =>
                setCouponCode(
                  e.target.value.toUpperCase()
                )
              }
              placeholder="Mã giảm giá"
            />

            <button
              type="button"
              className="btn sm"
              onClick={applyCoupon}
            >
              Áp dụng
            </button>
          </div>

          <div className="between">
            <span>Tạm tính</span>
            <span>{money(subtotal)}</span>
          </div>

          {coupon && (
            <div className="between ok">
              <span>
                Giảm giá ({coupon.code})
              </span>
              <span>
                −{money(discount)}
              </span>
            </div>
          )}

          <div className="between">
            <span>Phí vận chuyển</span>
            <span>
              {shipping
                ? money(shipping)
                : "Miễn phí"}
            </span>
          </div>

          <div className="between total">
            <strong>Tổng cộng</strong>
            <b>{money(total)}</b>
          </div>

          <button
            type="button"
            className="btn block lg"
            disabled={
              busy ||
              cart.hasUnavailableItems
            }
            onClick={placeOrder}
          >
            {busy
              ? "Đang xử lý..."
              : method === "BANK_TRANSFER"
                ? "Đặt hàng & lấy mã VietQR"
                : "Đặt hàng COD"}
          </button>

          <p className="muted small">
            Tổng tiền chính thức được xác nhận
            bởi hệ thống khi tạo đơn hàng.
          </p>
        </aside>
      </div>
    </div>
  );
}
