
import { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api, imgUrl } from '../api';
import {
  Empty,
  Pagination,
  Spinner,
  Stars,
  useFetch,
} from '../components/ui';
import { useAuth, useCart, useToast } from '../state';
import { useWishIds } from '../hooks';
import {
  GENDERS,
  dateOnly,
  money,
  discountPercent,
} from '../utils';

/* ============== GALLERY ============== */

function Gallery({ images, name }) {
  const [index, setIndex] = useState(0);
  const [thumbStart, setThumbStart] = useState(0);
  const touchX = useRef(null);
  const galleryRef = useRef(null);

  const count = images.length;
  const visibleCount = 5;

  useEffect(() => {
    setIndex(0);
    setThumbStart(0);
  }, [images]);

  const selectImage = (next) => {
    if (count <= 1) return;

    const target = (next + count) % count;
    setIndex(target);

    setThumbStart((start) => {
      if (target < start) return target;
      if (target >= start + visibleCount) {
        return target - visibleCount + 1;
      }
      return start;
    });
  };

  useEffect(() => {
    const handleKey = (event) => {
      if (!galleryRef.current?.contains(document.activeElement)) {
        return;
      }

      if (event.key === 'ArrowLeft') {
        event.preventDefault();
        selectImage(index - 1);
      }

      if (event.key === 'ArrowRight') {
        event.preventDefault();
        selectImage(index + 1);
      }
    };

    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [index, count]);

  const visibleImages = images.slice(
    thumbStart,
    thumbStart + visibleCount
  );

  return (
    <div className="pd-gallery" ref={galleryRef}>
      <div
        className="pd-gallery-main"
        onTouchStart={(e) => {
          touchX.current = e.touches[0].clientX;
        }}
        onTouchEnd={(e) => {
          if (touchX.current == null) return;

          const dx =
            e.changedTouches[0].clientX - touchX.current;

          if (Math.abs(dx) > 45) {
            selectImage(index + (dx < 0 ? 1 : -1));
          }

          touchX.current = null;
        }}
      >
        <img
          src={imgUrl(images[index]?.url)}
          alt={`${name} - ảnh ${index + 1}`}
          className="pd-gallery-hero"
        />

        {count > 1 && (
          <>
            <button
              type="button"
              className="pd-gallery-arrow pd-gallery-prev"
              onClick={() => selectImage(index - 1)}
              aria-label="Xem ảnh trước"
            >
              ‹
            </button>

            <button
              type="button"
              className="pd-gallery-arrow pd-gallery-next"
              onClick={() => selectImage(index + 1)}
              aria-label="Xem ảnh tiếp theo"
            >
              ›
            </button>

            <span className="pd-gallery-counter">
              {index + 1} / {count}
            </span>
          </>
        )}
      </div>

      {count > 1 && (
        <div className="pd-gallery-strip">
          <button
            type="button"
            className="pd-strip-arrow"
            disabled={thumbStart === 0}
            onClick={() =>
              setThumbStart((s) => Math.max(0, s - 1))
            }
            aria-label="Cuộn ảnh nhỏ sang trái"
          >
            ‹
          </button>

          <div className="pd-gallery-thumbs">
            {visibleImages.map((image, offset) => {
              const actualIndex = thumbStart + offset;

              return (
                <button
                  type="button"
                  key={image.id ?? actualIndex}
                  className={
                    'pd-gallery-thumb' +
                    (actualIndex === index ? ' active' : '')
                  }
                  onClick={() => selectImage(actualIndex)}
                  aria-label={`Xem ảnh ${actualIndex + 1}`}
                  aria-pressed={actualIndex === index}
                >
                  <img
                    src={imgUrl(image.url)}
                    alt={`${name} - ảnh nhỏ ${actualIndex + 1}`}
                    loading="lazy"
                  />
                </button>
              );
            })}
          </div>

          <button
            type="button"
            className="pd-strip-arrow"
            disabled={thumbStart + visibleCount >= count}
            onClick={() =>
              setThumbStart((s) =>
                Math.min(
                  Math.max(0, count - visibleCount),
                  s + 1
                )
              )
            }
            aria-label="Cuộn ảnh nhỏ sang phải"
          >
            ›
          </button>
        </div>
      )}
    </div>
  );
}

/* ============== PRODUCT DETAIL ============== */

export default function ProductDetail() {
  const { slug } = useParams();
  const nav = useNavigate();
  const toast = useToast();

  const { user, isStaff } = useAuth();
  const cart = useCart();
  const wish = useWishIds();

  const {
    data: p,
    loading,
    error,
  } = useFetch(
    () => api.get('/api/products/' + slug),
    [slug]
  );

  const [color, setColor] = useState('');
  const [qtys, setQtys] = useState({});

  const [printingType, setPrintingType] = useState('NONE');
  const [printName, setPrintName] = useState('');
  const [printNumber, setPrintNumber] = useState('');
  const [printDescription, setPrintDescription] = useState('');

  const [busy, setBusy] = useState(false);
  const [reviewPage, setReviewPage] = useState(0);

  const reviews = useFetch(
    () =>
      p
        ? api.get(`/api/products/${p.id}/reviews`, {
            page: reviewPage,
            size: 5,
          })
        : Promise.resolve(null),
    [p?.id, reviewPage]
  );

  const variants = useMemo(
    () => (p?.variants || []).filter((v) => v.active),
    [p]
  );

  const colors = useMemo(
    () => [...new Set(variants.map((v) => v.color))],
    [variants]
  );

  useEffect(() => {
    setQtys({});
    setColor('');
    setPrintingType('NONE');
    setPrintName('');
    setPrintNumber('');
    setPrintDescription('');
    setReviewPage(0);
  }, [slug]);

  useEffect(() => {
    if (colors.length && !colors.includes(color)) {
      setColor(colors[0]);
    }
  }, [colors, color]);

  const rows = variants.filter((v) => v.color === color);

  const chosen = variants.filter(
    (v) => (qtys[v.id] || 0) > 0
  );

  const totalQty = chosen.reduce(
    (sum, v) => sum + (qtys[v.id] || 0),
    0
  );

  const totalMoney = chosen.reduce(
    (sum, v) =>
      sum +
      (qtys[v.id] || 0) * Number(v.price ?? p?.price ?? 0),
    0
  );

  const setQty = (variant, quantity) => {
    const max = Math.min(99, variant.stockQuantity);

    setQtys((old) => ({
      ...old,
      [variant.id]: Math.max(
        0,
        Math.min(max, quantity)
      ),
    }));
  };

  const addToCart = async (buyNow) => {
    if (!user) {
      nav('/login', {
        state: { from: '/products/' + slug },
      });
      return;
    }

    if (!chosen.length) {
      toast.err({
        message: 'Hãy chọn số lượng cho ít nhất một size',
      });
      return;
    }

    if (
      isJersey &&
      printingType === 'PLAYER' &&
      (
        !printName.trim() ||
        !/^\d{1,2}$/.test(printNumber.trim())
      )
    ) {
      toast.err({
        message: 'Hãy nhập tên cầu thủ và số áo từ 0 đến 99',
      });
      return;
    }

    if (
      isJersey &&
      printingType === 'CUSTOM' &&
      !printDescription.trim()
    ) {
      toast.err({
        message: 'Hãy mô tả nội dung cần in',
      });
      return;
    }

    setBusy(true);
    const failed = [];

    try {
      for (const variant of chosen) {
        try {
          await cart.add(
            variant.id,
            qtys[variant.id],
            {
              printingType: isJersey ? printingType : 'NONE',
              printName:
                isJersey && printingType === 'PLAYER'
                  ? printName.trim()
                  : null,
              printNumber:
                isJersey && printingType === 'PLAYER'
                  ? printNumber.trim()
                  : null,
              printDescription:
                isJersey && printingType === 'CUSTOM'
                  ? printDescription.trim()
                  : null,
            }
          );
        } catch (e) {
          failed.push(
            `${variant.size}/${variant.color}: ${
              e.full || e.message
            }`
          );
        }
      }

      if (failed.length) {
        toast.err({
          message:
            'Một số size chưa thêm được — ' +
            failed.join(' | '),
        });
      }

      if (failed.length < chosen.length) {
        toast.ok(
          `Đã thêm ${
            chosen.length - failed.length
          } size vào giỏ hàng`
        );

        setQtys({});

        if (buyNow && failed.length === 0) {
          nav('/cart');
        }
      }
    } finally {
      setBusy(false);
    }
  };

  const toggleWish = async () => {
    if (!user) {
      nav('/login', {
        state: { from: '/products/' + slug },
      });
      return;
    }

    try {
      const on = await wish.toggle(p.id);
      toast.ok(
        on
          ? 'Đã thêm vào yêu thích'
          : 'Đã bỏ yêu thích'
      );
    } catch (e) {
      toast.err(e);
    }
  };

  const deleteReview = async (id) => {
    if (!window.confirm('Xóa đánh giá này?')) return;

    try {
      await api.del('/api/staff/reviews/' + id);
      toast.ok('Đã xóa');
      reviews.reload();
    } catch (e) {
      toast.err(e);
    }
  };

  if (loading) return <Spinner />;

  if (error) {
    return (
      <Empty>
        {error.status === 404
          ? 'Không tìm thấy sản phẩm.'
          : error.message}
      </Empty>
    );
  }

  if (!p) return <Empty>Không tìm thấy sản phẩm.</Empty>;

  const images = p.images?.length
    ? p.images
    : [{ id: 0, url: null }];

  const categoryText = String(p.categoryName || '')
    .toLowerCase();

  const isJersey =
    categoryText.includes('áo đấu') ||
    categoryText.includes('áo di chuyển') ||
    categoryText.includes('áo sân khách') ||
    categoryText.includes('áo bóng đá');

  const discount = discountPercent(
    p.originalPrice,
    p.price
  );

  const availableStock = variants.reduce(
    (sum, v) => sum + Math.max(0, v.stockQuantity),
    0
  );

  return (
    <div className="pd-page">

      {/* BREADCRUMB */}

      <div className="crumbs pd-breadcrumb">
        <Link to="/">Trang chủ</Link>
        {' / '}
        <Link to="/products">Sản phẩm</Link>
        {' / '}
        <span>{p.categoryName || 'Chi tiết sản phẩm'}</span>
      </div>

      {/* MAIN PRODUCT CARD */}

      <div className="pd-product-card">

        <Gallery images={images} name={p.name} />

        <div className="pd-info">

          <div className="pd-topline">
            <span className="pd-label">
              SPORTSHOP
            </span>

            <button
              type="button"
              className={
                'pd-wish-top' +
                (wish.ids.has(p.id) ? ' active' : '')
              }
              onClick={toggleWish}
              aria-label="Yêu thích sản phẩm"
              title="Yêu thích"
            >
              {wish.ids.has(p.id) ? '♥' : '♡'}
            </button>
          </div>

          <div className="pd-meta">
            {[
              p.brandName,
              GENDERS[p.gender],
              p.sportType,
            ]
              .filter(Boolean)
              .join(' · ')}
          </div>

          <h1 className="pd-title">{p.name}</h1>

          <div className="pd-rating">
            <span className="pd-rating-number">
              {Number(p.ratingAvg || 0).toFixed(1)}
            </span>

            <Stars value={p.ratingAvg} />

            <span className="pd-rating-divider" />

            <span>
              {p.reviewCount || 0} đánh giá
            </span>
          </div>

          <div className="pd-price-box">
            <div className="pd-price-row">
              <strong className="pd-current-price">
                {money(p.price)}
              </strong>

              {discount > 0 && (
                <>
                  <s className="pd-old-price">
                    {money(p.originalPrice)}
                  </s>

                  <span className="pd-discount">
                    -{discount}%
                  </span>
                </>
              )}
            </div>

            <span className="pd-price-note">
              Giá bán tại SportShop
            </span>
          </div>

          <div className="pd-benefits">
            <div>
              <span className="pd-benefit-icon">✓</span>
              Hàng chính hãng theo thông tin sản phẩm
            </div>

            <div>
              <span className="pd-benefit-icon">↗</span>
              Phí vận chuyển hiển thị khi đặt hàng
            </div>
          </div>

          {/* COLOR */}

          {colors.length > 0 && (
            <div className="pd-option-block">
              <div className="pd-option-heading">
                <strong>Màu sắc</strong>
                <span>{color}</span>
              </div>

              <div className="pd-color-list">
                {colors.map((c) => (
                  <button
                    type="button"
                    key={c}
                    className={
                      'pd-color-button' +
                      (color === c ? ' active' : '')
                    }
                    onClick={() => setColor(c)}
                  >
                    {c}
                  </button>
                ))}
              </div>
            </div>
          )}

          {/* SIZE AND QUANTITY */}

          {variants.length === 0 ? (
            <div className="pd-stock-warning">
              Sản phẩm hiện chưa có phiên bản để bán.
            </div>
          ) : (
            <>
              <div className="pd-option-block">
                <div className="pd-option-heading">
                  <strong>
                    {isJersey
                      ? 'Chọn size áo và số lượng'
                      : 'Chọn phân loại và số lượng'}
                  </strong>

                  <span>
                    {availableStock > 0
                      ? `Tổng tồn kho: ${availableStock}`
                      : 'Tạm hết hàng'}
                  </span>
                </div>

                <div className="pd-variant-list">
                  {rows.map((v) => {
                    const quantity = qtys[v.id] || 0;
                    const out = v.stockQuantity <= 0;

                    return (
                      <div
                        key={v.id}
                        className={
                          'pd-variant-row' +
                          (quantity > 0 ? ' active' : '') +
                          (out ? ' unavailable' : '')
                        }
                      >
                        <div className="pd-variant-info">
                          <strong>{v.size}</strong>

                          <span>
                            {out
                              ? 'Hết hàng'
                              : `Còn ${v.stockQuantity} sản phẩm`}
                          </span>

                          {Number(v.price) !== Number(p.price) && (
                            <small>{money(v.price)}</small>
                          )}
                        </div>

                        <div className="pd-quantity">
                          <button
                            type="button"
                            disabled={out || quantity === 0}
                            onClick={() =>
                              setQty(v, quantity - 1)
                            }
                            aria-label={`Giảm số lượng size ${v.size}`}
                          >
                            −
                          </button>

                          <input
                            value={quantity}
                            disabled={out}
                            inputMode="numeric"
                            aria-label={`Số lượng size ${v.size}`}
                            onChange={(e) =>
                              setQty(
                                v,
                                Number(
                                  e.target.value.replace(/\D/g, '')
                                ) || 0
                              )
                            }
                          />

                          <button
                            type="button"
                            disabled={
                              out ||
                              quantity >= Math.min(
                                99,
                                v.stockQuantity
                              )
                            }
                            onClick={() =>
                              setQty(v, quantity + 1)
                            }
                            aria-label={`Tăng số lượng size ${v.size}`}
                          >
                            +
                          </button>
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>

              {/* JERSEY PRINTING */}

              {isJersey && (
                <div className="pd-option-block pd-print-block">
                  <div className="pd-option-heading">
                    <strong>Tùy chọn in áo</strong>
                  </div>

                  <div className="pd-print-choices">
                    {[
                      ['NONE', 'Không in'],
                      ['PLAYER', 'In tên và số áo cầu thủ'],
                      ['CUSTOM', 'In theo sở thích'],
                    ].map(([value, label]) => (
                      <label
                        key={value}
                        className={
                          'pd-print-choice' +
                          (printingType === value
                            ? ' active'
                            : '')
                        }
                      >
                        <input
                          type="radio"
                          name="printingType"
                          value={value}
                          checked={printingType === value}
                          onChange={() =>
                            setPrintingType(value)
                          }
                        />
                        {label}
                      </label>
                    ))}
                  </div>

                  {printingType === 'PLAYER' && (
                    <div className="pd-print-fields">
                      <label>
                        Tên cầu thủ
                        <input
                          value={printName}
                          onChange={(e) =>
                            setPrintName(e.target.value)
                          }
                          maxLength={30}
                          placeholder="Ví dụ: MESSI"
                        />
                      </label>

                      <label>
                        Số áo
                        <input
                          value={printNumber}
                          onChange={(e) =>
                            setPrintNumber(
                              e.target.value
                                .replace(/\D/g, '')
                                .slice(0, 2)
                            )
                          }
                          inputMode="numeric"
                          placeholder="Ví dụ: 10"
                        />
                      </label>
                    </div>
                  )}

                  {printingType === 'CUSTOM' && (
                    <div className="pd-print-fields">
                      <label>
                        Nội dung cần in
                        <textarea
                          value={printDescription}
                          onChange={(e) =>
                            setPrintDescription(e.target.value)
                          }
                          maxLength={255}
                          placeholder="Mô tả nội dung muốn in lên áo..."
                        />
                      </label>
                    </div>
                  )}
                </div>
              )}

              {/* SUMMARY */}

              {totalQty > 0 && (
                <div className="pd-selected-summary">
                  <div>
                    <strong>
                      Đã chọn {totalQty} sản phẩm
                    </strong>

                    <p>
                      {chosen
                        .map(
                          (v) =>
                            `${v.size}/${v.color} ×${qtys[v.id]}`
                        )
                        .join(', ')}
                    </p>
                  </div>

                  <div className="pd-selected-total">
                    Tạm tính
                    <strong>{money(totalMoney)}</strong>
                  </div>
                </div>
              )}

              {/* ACTIONS */}

              <div className="pd-actions">
                <button
                  type="button"
                  className="pd-add-cart"
                  disabled={busy || availableStock === 0}
                  onClick={() => addToCart(false)}
                >
                  <span>＋</span>
                  {busy ? 'Đang xử lý...' : 'Thêm vào giỏ hàng'}
                </button>

                <button
                  type="button"
                  className="pd-buy-now"
                  disabled={busy || availableStock === 0}
                  onClick={() => addToCart(true)}
                >
                  Mua ngay
                  <span>→</span>
                </button>
              </div>
            </>
          )}

          <div className="pd-trust">
            <div>
              <span>♢</span>
              <p>
                <strong>Thanh toán</strong>
                <small>Thực hiện theo phương thức tại trang đặt hàng</small>
              </p>
            </div>

            <div>
              <span>◎</span>
              <p>
                <strong>Hỗ trợ khách hàng</strong>
                <small>Liên hệ SportShop khi cần tư vấn</small>
              </p>
            </div>
          </div>

        </div>
      </div>

      {/* DESCRIPTION */}

      <section className="pd-section">
        <div className="pd-section-heading">
          <span>PRODUCT INFORMATION</span>
          <h2>Thông tin sản phẩm</h2>
        </div>

        <div className="pd-description">
          <div className="pd-specs">
            <div>
              <span>Tên sản phẩm</span>
              <strong>{p.name}</strong>
            </div>

            <div>
              <span>Danh mục</span>
              <strong>{p.categoryName || '—'}</strong>
            </div>

            <div>
              <span>Thương hiệu</span>
              <strong>{p.brandName || '—'}</strong>
            </div>

            <div>
              <span>Giới tính</span>
              <strong>{GENDERS[p.gender] || '—'}</strong>
            </div>
          </div>

          <div className="pd-description-text">
            <h3>Mô tả chi tiết</h3>

            <p>
              {p.description ||
                'Sản phẩm chưa có mô tả chi tiết.'}
            </p>
          </div>
        </div>
      </section>

      {/* REVIEWS */}

      <section className="pd-section">
        <div className="pd-section-heading">
          <span>CUSTOMER REVIEWS</span>
          <h2>Đánh giá từ khách hàng</h2>
        </div>

        <p className="pd-review-note">
          Chỉ khách đã nhận hàng mới có thể đánh giá.
          Bạn có thể đánh giá trong mục Đơn hàng của tôi.
        </p>

        {reviews.loading ? (
          <Spinner />
        ) : reviews.data?.content?.length ? (
          <>
            <div className="pd-review-list">
              {reviews.data.content.map((review) => (
                <article
                  className="pd-review-item"
                  key={review.id}
                >
                  <div className="pd-review-head">
                    <strong>{review.userName}</strong>

                    <Stars
                      value={review.rating}
                      size={14}
                    />

                    <span>
                      {dateOnly(review.createdAt)}
                    </span>

                    {isStaff && (
                      <button
                        type="button"
                        className="link danger"
                        onClick={() =>
                          deleteReview(review.id)
                        }
                      >
                        Xóa
                      </button>
                    )}
                  </div>


{review.comment && (
  <p>{review.comment}</p>
)}

{Array.isArray(review.media) &&
  review.media.length > 0 && (
    <div className="pd-review-media-grid">
      {review.media.map((media) => (
        <div
          className="pd-review-media-item"
          key={media.id}
        >
          {media.type === 'VIDEO' ? (
            <video
              src={media.url}
              controls
              preload="metadata"
            />
          ) : (
            <a
              href={media.url}
              target="_blank"
              rel="noopener noreferrer"
              aria-label="Xem ảnh đánh giá"
            >
              <img
                src={media.url}
                alt="Ảnh đánh giá sản phẩm"
                loading="lazy"
              />
            </a>
          )}
        </div>
      ))}
    </div>
  )}

                </article>
              ))}
            </div>

            <Pagination
              page={reviewPage}
              totalPages={reviews.data.totalPages}
              onChange={setReviewPage}
            />
          </>
        ) : (
          <Empty>Chưa có đánh giá nào.</Empty>
        )}
      </section>

    </div>
  );
}
