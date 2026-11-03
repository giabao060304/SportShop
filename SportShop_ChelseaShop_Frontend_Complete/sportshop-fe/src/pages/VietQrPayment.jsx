
import { Link, useParams } from "react-router-dom";
import { api } from "../api";
import { Spinner, useFetch } from "../components/ui";
import { money } from "../utils";

export default function VietQrPayment() {
  const { id } = useParams();

  const validId = /^[1-9]\d*$/.test(id || "");

  const payment = useFetch(
    () =>
      validId
        ? api.get(`/api/payments/${id}/vietqr`)
        : Promise.resolve(null),
    [id]
  );

  if (!validId) {
    return (
      <div className="card">
        <h2>Mã đơn hàng không hợp lệ</h2>
        <Link to="/orders">Xem đơn hàng</Link>
      </div>
    );
  }

  if (payment.loading) {
    return <Spinner />;
  }

  if (payment.error) {
    return (
      <div className="card">
        <h2>Không tải được mã VietQR</h2>
        <p>
          {payment.error.message ||
            "Vui lòng thử lại sau."}
        </p>
        <Link to={`/orders/${id}`}>
          Xem đơn hàng
        </Link>
      </div>
    );
  }

  const data = payment.data;

  if (!data) {
    return (
      <div className="card">
        Không có thông tin thanh toán.
      </div>
    );
  }

  const paid = data.paymentStatus === "PAID";

  const copyText = async (value) => {
    try {
      await navigator.clipboard.writeText(
        String(value)
      );
      window.alert("Đã sao chép!");
    } catch {
      window.prompt(
        "Sao chép nội dung:",
        String(value)
      );
    }
  };

  return (
    <section className="cfc-vietqr-page">
      <div className="cfc-vietqr-card">
        <div className="cfc-vietqr-heading">
          <span>SPORTSHOP CHECKOUT</span>
          <h1>Thanh toán TPBank</h1>
          <p>Đơn hàng #{id}</p>
        </div>

        {paid ? (
          <div className="cfc-payment-success">
            <h2>Đơn hàng đã thanh toán</h2>
            <p>
              Hệ thống đã ghi nhận trạng thái
              thanh toán thành công.
            </p>
          </div>
        ) : (
          <>
            <div className="cfc-vietqr-image">
              <img
                src={data.qrUrl}
                alt="Mã VietQR thanh toán TPBank"
              />
            </div>

            <p className="cfc-qr-instruction">
              Mở ứng dụng ngân hàng và quét
              mã QR để chuyển khoản.
            </p>

            <div className="cfc-vietqr-info">
              <div>
                <span>Ngân hàng</span>
                <strong>TPBank</strong>
              </div>

              <div>
                <span>Chủ tài khoản</span>
                <strong>{data.bankName}</strong>
              </div>

              <div>
                <span>Số tài khoản</span>
                <strong>
                  {data.bankAccount}
                  <button
                    type="button"
                    onClick={() =>
                      copyText(data.bankAccount)
                    }
                  >
                    Sao chép
                  </button>
                </strong>
              </div>

              <div>
                <span>Số tiền</span>
                <strong className="cfc-amount">
                  {money(data.amount)}
                </strong>
              </div>

              <div>
                <span>Nội dung chuyển khoản</span>
                <strong>
                  {data.transferContent}
                  <button
                    type="button"
                    onClick={() =>
                      copyText(
                        data.transferContent
                      )
                    }
                  >
                    Sao chép
                  </button>
                </strong>
              </div>
            </div>

            <div className="cfc-payment-warning">
              <strong>Đang chờ xác nhận thanh toán</strong>
              <p>
                Vui lòng chuyển đúng số tiền
                và nội dung chuyển khoản.
                Đơn hàng chỉ được xác nhận
                đã thanh toán sau khi cửa hàng
                đối soát giao dịch ngân hàng.
              </p>
            </div>
          </>
        )}

        <Link
          className="btn block"
          to={`/orders/${id}`}
        >
          Xem chi tiết đơn hàng
        </Link>
      </div>
    </section>
  );
}
