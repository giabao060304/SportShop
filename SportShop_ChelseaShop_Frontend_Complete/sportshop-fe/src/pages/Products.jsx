
import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api } from '../api';
import {
  Empty,
  Pagination,
  ProductCard,
  Spinner,
  useFetch,
} from '../components/ui';
import { useAuth, useToast } from '../state';
import { useWishIds } from '../hooks';
import {
  GENDERS,
  flattenCategories,
  money,
} from '../utils';
import './ProductsVibe.css';
const SORTS = [
  ['newest', 'Mới nhất'],
  ['price_asc', 'Giá tăng dần'],
  ['price_desc', 'Giá giảm dần'],
  ['rating', 'Đánh giá cao'],
  ['name', 'Tên A-Z'],
];

const CLOTHING_SIZES = [
  'XS', 'S', 'M', 'L', 'XL', 'XXL', 'XXXL',
];

const SHOE_SIZES = [
  '35', '36', '37', '38', '39', '40',
  '41', '42', '43', '44', '45', '46',
];

const BALL_SIZES = ['3', '4', '5'];

const BALL_TYPES = [
  ['MATCH', 'Bóng thi đấu'],
  ['TRAINING', 'Bóng tập luyện'],
  ['FUTSAL', 'Bóng Futsal'],
];

const COLORS = [
  ['Đen', '#111111'],
  ['Trắng', '#ffffff'],
  ['Xám', '#9ca3af'],
  ['Đỏ', '#dc2626'],
  ['Cam', '#f97316'],
  ['Vàng', '#facc15'],
  ['Xanh lá', '#16a34a'],
  ['Xanh dương', '#2563eb'],
  ['Xanh đen', '#312e5b'],
  ['Tím', '#7c3aed'],
  ['Hồng', '#f9c5c0'],
  ['Nâu đậm', '#4a2c20'],
  ['Nâu nhạt', '#a87a52'],
];

const PRICES = [
  { label: 'Dưới ' + money(500000), max: 500000 },
  {
    label: money(500000) + ' - ' + money(1000000),
    min: 500000,
    max: 1000000,
  },
  {
    label: money(1000000) + ' - ' + money(2000000),
    min: 1000000,
    max: 2000000,
  },
  {
    label: money(2000000) + ' - ' + money(3000000),
    min: 2000000,
    max: 3000000,
  },
  {
    label: money(3000000) + ' - ' + money(5000000),
    min: 3000000,
    max: 5000000,
  },
  {
    label: 'Trên ' + money(5000000),
    min: 5000000,
  },
];

const SHOW = 6;

// Chuẩn hóa tiếng Việt để nhận diện danh mục.
// Không dùng includes('bong') đơn lẻ vì
// "giày bóng đá" cũng chứa chữ "bóng".
function normalize(value) {
  return String(value || '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-|-$/g, '');
}

function detectCategoryType(category) {
  if (!category) return 'ALL';

  const value = normalize(
    `${category.slug || ''} ${category.name || ''}`
  );

  // Ưu tiên giày trước bóng.
  if (
    value.includes('giay') ||
    value.includes('shoe') ||
    value.includes('boot') ||
    value.includes('cleat')
  ) {
    return 'SHOES';
  }

  if (
    value.includes('ao-dau') ||
    value.includes('ao-bong') ||
    value.includes('jersey') ||
    value.includes('shirt') ||
    value.includes('quần-áo') ||
    value.includes('quan-ao')
  ) {
    return 'CLOTHING';
  }

  if (
    value.includes('gang-tay') ||
    value.includes('glove') ||
    value.includes('tat-bong') ||
    value.includes('vo-bong')
  ) {
    return 'SIZED_ACCESSORY';
  }

  if (
    value.includes('phu-kien') ||
    value.includes('accessor') ||
    value.includes('bao-ve') ||
    value.includes('tui') ||
    value.includes('binh-nuoc')
  ) {
    return 'ACCESSORIES';
  }

  if (
    value === 'bong' ||
    value === 'bong-da' ||
    value.includes('bong-thi-dau') ||
    value.includes('bong-tap') ||
    value.includes('bong-futsal') ||
    value.includes('football-ball') ||
    value.includes('soccer-ball')
  ) {
    return 'BALLS';
  }

  return 'OTHER';
}

function Group({ title, children }) {
  return (
    <div className="fg">
      <h4>{title}</h4>
      {children}
    </div>
  );
}

function OptList({ items, limit = SHOW }) {
  const [all, setAll] = useState(false);
  const shown = all ? items : items.slice(0, limit);

  return (
    <div className="opt-list">
      {shown}

      {items.length > limit && (
        <button
          type="button"
          className="more"
          onClick={() => setAll((v) => !v)}
        >
          {all ? 'Thu gọn ⌃' : 'Xem thêm ⌄'}
        </button>
      )}
    </div>
  );
}

function Check({ on, onClick, children }) {
  return (
    <button
      type="button"
      className={'opt' + (on ? ' on' : '')}
      onClick={onClick}
    >
      <span className="cb" />
      {children}
    </button>
  );
}

export default function Products() {
  const [sp, setSp] = useSearchParams();
  const [fopen, setFopen] = useState(false);

  const toast = useToast();
  const { user } = useAuth();
  const wish = useWishIds();

  const cats = useFetch(
    () => api.get('/api/categories'),
    []
  );

  const brands = useFetch(
    () => api.get('/api/brands'),
    []
  );

  const q = Object.fromEntries(sp.entries());
  const page = Math.max(0, Number(q.page || 0) || 0);

  const flatCategories = flattenCategories(cats.data || []);

  const selectedCategory = flatCategories.find(
    (c) => String(c.id) === String(q.categoryId)
  );

  const categoryType = detectCategoryType(selectedCategory);

  const isShoes = categoryType === 'SHOES';
  const isBalls = categoryType === 'BALLS';
  const isClothing = categoryType === 'CLOTHING';
  const isSizedAccessory =
    categoryType === 'SIZED_ACCESSORY';

  const showClothingSize =
    isClothing || isSizedAccessory;

  const showSize =
    isShoes || isBalls || showClothingSize;

  const showGender =
    isShoes || isClothing || categoryType === 'ALL';

  const showColor = !isBalls;

  const currentSize = String(q.size || '').toUpperCase();

  const res = useFetch(
    () => api.get('/api/products', {
      ...q,
      page,
      limit: 12,
    }),
    [sp.toString()]
  );

  const setFilter = (patch) => {
    const next = { ...q, ...patch };

    Object.keys(next).forEach((key) => {
      if (
        next[key] === '' ||
        next[key] === null ||
        next[key] === undefined
      ) {
        delete next[key];
      }
    });

    delete next.page;
    setSp(next);
  };

  const changeCategory = (category) => {
    const same =
      String(q.categoryId) === String(category.id);

    setFilter({
      categoryId: same ? null : category.id,
      size: null,
      ballType: null,
      shoeType: null,
      brandId: null,
      gender: null,
      color: null,
      minPrice: null,
      maxPrice: null,
    });
  };

  const setPage = (nextPage) => {
    setSp({
      ...q,
      page: String(nextPage),
    });

    window.scrollTo({
      top: 0,
      behavior: 'smooth',
    });
  };

  const onWish = async (p) => {
    if (!user) {
      toast.err({
        message: 'Hãy đăng nhập để dùng danh sách yêu thích',
      });
      return;
    }

    try {
      await wish.toggle(p.id);
    } catch (error) {
      toast.err(error);
    }
  };

  const priceOn = (r) =>
    String(q.minPrice || '') === String(r.min ?? '') &&
    String(q.maxPrice || '') === String(r.max ?? '');

  const hasFilter = [
    'keyword',
    'categoryId',
    'brandId',
    'gender',
    'size',
    'color',
    'minPrice',
    'maxPrice',
    'ballType',
    'newArrival',
  ].some((key) => Boolean(q[key]));

  const sizeOptions = isShoes
    ? SHOE_SIZES
    : isBalls
      ? BALL_SIZES
      : CLOTHING_SIZES;

  const sizeTitle = isShoes
    ? 'Size giày'
    : isBalls
      ? 'Size bóng'
      : 'Size sản phẩm';

  const title = q.newArrival === 'true'
    ? 'HÀNG MỚI VỀ'
    : selectedCategory?.name || 'TẤT CẢ SẢN PHẨM';

  return (
  <div className="sportshop-vibe">
    <div className="crumbs">
        <Link to="/">Trang chủ</Link>
        {' / '}
        {title}
      </div>

      <div className="banner">
        <h1>{title}</h1>
        <p>
          Khám phá sản phẩm bóng đá phù hợp với phong cách
          và nhu cầu của bạn.
        </p>
      </div>

      <div className="shoplayout">
        <div>
          <button
            type="button"
            className="btn ghost block filtertoggle"
            onClick={() => setFopen((v) => !v)}
          >
            {fopen ? 'Ẩn bộ lọc' : 'Bộ lọc sản phẩm'}
          </button>

          <aside className={'filters fx' + (fopen ? ' show' : '')}>

            {q.keyword && (
              <div className="fg kwchip">
                Từ khóa: <b>{q.keyword}</b>
                <button
                  type="button"
                  aria-label="Bỏ từ khóa"
                  onClick={() => setFilter({ keyword: null })}
                >
                  ✕
                </button>
              </div>
            )}

            {/* DANH MỤC */}
            {flatCategories.length > 0 && (
              <Group title="Danh mục sản phẩm">
                <OptList
                  items={flatCategories.map((category) => (
                    <Check
                      key={category.id}
                      on={
                        String(q.categoryId) ===
                        String(category.id)
                      }
                      onClick={() => changeCategory(category)}
                    >
                      <span
                        style={{
                          paddingLeft: (category.depth || 0) * 12,
                        }}
                      >
                        {category.name}
                      </span>
                    </Check>
                  ))}
                />
              </Group>
            )}

            {/* SIZE THEO DANH MỤC */}
            {showSize && (
              <Group title={sizeTitle}>
                <div className="sizes">
                  {sizeOptions.map((size) => (
                    <button
                      type="button"
                      key={size}
                      className={
                        'sz' +
                        (currentSize === size ? ' on' : '')
                      }
                      onClick={() =>
                        setFilter({
                          size:
                            currentSize === size
                              ? null
                              : size,
                        })
                      }
                    >
                      {size}
                    </button>
                  ))}
                </div>
              </Group>
            )}

            {/* LOẠI BÓNG - CHỈ DÀNH CHO BÓNG */}
            {isBalls && (
              <Group title="Loại bóng">
                {BALL_TYPES.map(([value, label]) => (
                  <Check
                    key={value}
                    on={q.ballType === value}
                    onClick={() =>
                      setFilter({
                        ballType:
                          q.ballType === value
                            ? null
                            : value,
                      })
                    }
                  >
                    {label}
                  </Check>
                ))}
              </Group>
            )}

            {/* THƯƠNG HIỆU */}
            {(brands.data || []).length > 0 && (
              <Group title="Thương hiệu">
                <OptList
                  limit={8}
                  items={brands.data.map((brand) => (
                    <Check
                      key={brand.id}
                      on={
                        String(q.brandId) ===
                        String(brand.id)
                      }
                      onClick={() =>
                        setFilter({
                          brandId:
                            String(q.brandId) ===
                            String(brand.id)
                              ? null
                              : brand.id,
                        })
                      }
                    >
                      {brand.name}
                    </Check>
                  ))}
                />
              </Group>
            )}

            {/* MÀU SẮC */}
            {showColor && (
              <Group title="Màu sắc">
                <OptList
                  items={COLORS.map(([name, hex]) => {
                    const selected =
                      String(q.color || '').toLowerCase() ===
                      name.toLowerCase();

                    return (
                      <button
                        type="button"
                        key={name}
                        className={'opt' + (selected ? ' on' : '')}
                        onClick={() =>
                          setFilter({
                            color: selected ? null : name,
                          })
                        }
                      >
                        <span
                          className="sw"
                          style={{ background: hex }}
                        />
                        {name}
                      </button>
                    );
                  })}
                />
              </Group>
            )}

            {/* GIỚI TÍNH */}
            {showGender && (
              <Group title="Giới tính">
                {Object.entries(GENDERS).map(
                  ([key, label]) => (
                    <Check
                      key={key}
                      on={q.gender === key}
                      onClick={() =>
                        setFilter({
                          gender:
                            q.gender === key ? null : key,
                        })
                      }
                    >
                      {label}
                    </Check>
                  )
                )}
              </Group>
            )}

            {/* MỨC GIÁ */}
            <Group title="Mức giá">
              <div className="price-filter-list">
                {PRICES.map((r) => (
                  <Check
                    key={r.label}
                    on={priceOn(r)}
                    onClick={() =>
                      setFilter(
                        priceOn(r)
                          ? {
                              minPrice: null,
                              maxPrice: null,
                            }
                          : {
                              minPrice: r.min ?? null,
                              maxPrice: r.max ?? null,
                            }
                      )
                    }
                  >
                    {r.label}
                  </Check>
                ))}
              </div>
            </Group>

            {/* XÓA BỘ LỌC */}
            {hasFilter && (
              <button
                type="button"
                className="btn ghost block"
                onClick={() => setSp({})}
              >
                Xóa tất cả bộ lọc
              </button>
            )}
          </aside>
        </div>

        {/* DANH SÁCH SẢN PHẨM */}
        <div>
          <div className="between">
            <b>
              {res.data
                ? `${res.data.totalElements} sản phẩm`
                : ' '}
            </b>

            <select
              value={q.sort || 'newest'}
              onChange={(e) =>
                setSp({
                  ...q,
                  sort: e.target.value,
                  page: '0',
                })
              }
            >
              {SORTS.map(([key, label]) => (
                <option key={key} value={key}>
                  {label}
                </option>
              ))}
            </select>
          </div>

          {res.loading ? (
            <Spinner />
          ) : res.error ? (
            <Empty>{res.error.message}</Empty>
          ) : !res.data?.content?.length ? (
            <Empty>
              Không tìm thấy sản phẩm phù hợp.
            </Empty>
          ) : (
            <div className="grid g3">
              {res.data.content.map((p) => (
                <ProductCard
                  key={p.id}
                  p={p}
                  onWish={onWish}
                  wished={wish.ids.has(p.id)}
                />
              ))}
            </div>
          )}

          <Pagination
            page={page}
            totalPages={res.data?.totalPages}
            onChange={setPage}
          />
        </div>
            </div>
    </div>
  );
}
