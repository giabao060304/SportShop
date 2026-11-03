
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { ProductCard, Spinner, Empty, useFetch } from '../components/ui';
import { LEAGUE_GROUPS, ACCESSORY_GROUPS } from '../menu';

const categories = [
  {
    name: 'ÁO ĐẤU CLB',
    subtitle: 'ĐẠI DIỆN CHO MÀU CỜ SẮC ÁO',
    key: 'Chelsea',
    image: '/images/ao-dau-clb.jpg',
    number: '01'
  },
  {
    name: 'ÁO ĐẤU MỚI',
    subtitle: 'BỘ SƯU TẬP MỚI NHẤT',
    key: 'áo đấu',
    image: '/images/ao-dau-moi.jpg',
    number: '02'
  },
  {
    name: 'GIÀY BÓNG ĐÁ',
    subtitle: 'BỨT PHÁ TRÊN SÂN CỎ',
    key: 'giày',
    image: '/images/giay-bong-da.jpg',
    number: '03'
  },
  {
    name: 'PHỤ KIỆN',
    subtitle: 'SẴN SÀNG CHO MỌI TRẬN ĐẤU',
    key: 'phụ kiện',
    image: '/images/phu-kien.jpg',
    number: '04'
  }
];

const heroSlides = [
  {
    image: '/chelsea-champions-2021.png',
    kicker: 'CHELSEA FOOTBALL CLUB',
    title: 'CHAMPIONS',
    highlight: 'LEAGUE 2020/21',
    description:
      'Khoảnh khắc lịch sử của The Blues. Vinh quang châu Âu và niềm tự hào Chelsea.',
    button: 'KHÁM PHÁ ÁO ĐẤU',
    link: '/products?keyword=Chelsea'
  },
  {
    image: '/chelsea-banner-2.jpg',
    kicker: 'THE BLUES COLLECTION',
    title: 'BLUE IS',
    highlight: 'THE COLOR.',
    description:
      'Thể hiện tình yêu Chelsea với những mẫu áo đấu và phụ kiện dành cho người hâm mộ.',
    button: 'MUA SẮM NGAY',
    link: '/products?keyword=Chelsea'
  },
  {
    image: '/chelsea-banner-3.jpg',
    kicker: '2026 / FOOTBALL COLLECTION',
    title: 'LIVE FOR',
    highlight: 'THE GAME.',
    description:
      'Khoác lên niềm đam mê. Khám phá những bộ sưu tập bóng đá và sản phẩm mới nhất.',
    button: 'XEM HÀNG MỚI',
    link: '/products?sort=newest&newArrival=true'
  }
];

const leagueLogoByName = {
  'Premier League': '/images/leagues/premier-league.png',
  'La Liga': '/images/leagues/la-liga.png',
  'Serie A': '/images/leagues/serie-a.png',
  Bundesliga: '/images/leagues/bundesliga.png',
  'Ligue 1': '/images/leagues/ligue-1.png',
  'V.League 1': '/images/leagues/v-league.png'
};

function HeroSlider() {
  const [current, setCurrent] = useState(0);
  const [paused, setPaused] = useState(false);
  const [touchStart, setTouchStart] = useState(null);

  const total = heroSlides.length;

  useEffect(() => {
    if (paused) return undefined;

    const timer = setInterval(() => {
      setCurrent((prev) => (prev + 1) % total);
    }, 5000);

    return () => clearInterval(timer);
  }, [paused, total]);

  const goTo = (index) => {
    setCurrent((index + total) % total);
  };

  const previous = () => {
    setCurrent((prev) => (prev - 1 + total) % total);
  };

  const next = () => {
    setCurrent((prev) => (prev + 1) % total);
  };

  const handleTouchEnd = (e) => {
    if (touchStart === null) return;

    const diff = touchStart - e.changedTouches[0].clientX;

    if (Math.abs(diff) > 50) {
      if (diff > 0) next();
      else previous();
    }

    setTouchStart(null);
  };

  return (
    <section
      className="cs-hero-slider cs-premium-hero"
      aria-label="Bộ sưu tập Chelsea"
      aria-roledescription="carousel"
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
      onFocusCapture={() => setPaused(true)}
      onBlurCapture={(e) => {
        if (!e.currentTarget.contains(e.relatedTarget)) {
          setPaused(false);
        }
      }}
      onTouchStart={(e) => {
        setTouchStart(e.touches[0].clientX);
      }}
      onTouchEnd={handleTouchEnd}
      onKeyDown={(e) => {
        if (e.key === 'ArrowLeft') {
          e.preventDefault();
          previous();
        }

        if (e.key === 'ArrowRight') {
          e.preventDefault();
          next();
        }
      }}
    >
      <div className="cs-slider-track">
        {heroSlides.map((slide, index) => {
          const offset = (index - current + total) % total;

          const position =
            offset === 0
              ? 'active'
              : offset === 1
              ? 'next'
              : 'previous';

          return (
            <article
              key={slide.image}
              className={'cs-slide cs-slide-' + position}
              aria-hidden={position !== 'active'}
              inert={position !== 'active'}
            >
              <div
                className="cs-slide-image"
                style={{
                  backgroundImage: `url("${slide.image}")`
                }}
              />

              <div className="cs-slide-overlay" />

              <div className="cs-slide-content">
                <span className="cs-slide-kicker">
                  ✦ {slide.kicker}
                </span>

                <h1>
                  {slide.title}
                  <br />
                  <em>{slide.highlight}</em>
                </h1>

                <p>{slide.description}</p>

                <Link
                  to={slide.link}
                  className="cs-slide-button"
                  tabIndex={position === 'active' ? 0 : -1}
                >
                  {slide.button}
                  <span aria-hidden="true">↗</span>
                </Link>
              </div>
            </article>
          );
        })}
      </div>

      <button
        type="button"
        className="cs-slider-arrow cs-slider-prev"
        onClick={previous}
        aria-label="Ảnh trước"
      >
        ‹
      </button>

      <button
        type="button"
        className="cs-slider-arrow cs-slider-next"
        onClick={next}
        aria-label="Ảnh tiếp theo"
      >
        ›
      </button>

      <div className="cs-slider-dots" aria-label="Chọn ảnh banner">
        {heroSlides.map((slide, index) => (
          <button
            key={slide.image}
            type="button"
            className={current === index ? 'active' : ''}
            onClick={() => goTo(index)}
            aria-label={`Chuyển đến ảnh ${index + 1}`}
            aria-current={
              current === index ? 'true' : undefined
            }
          />
        ))}
      </div>

      <div className="cs-slider-counter">
        {String(current + 1).padStart(2, '0')}
        <span> / {String(total).padStart(2, '0')}</span>
      </div>

      <div className="cs-hero-side-label" aria-hidden="true">
        THE PRIDE OF LONDON · SPORTSHOP
      </div>
    </section>
  );
}

function SectionHeading({ eyebrow, title, sub, href }) {
  return (
    <div className="cs-section-heading cs-premium-heading">
      <div>
        <span className="cs-eyebrow">{eyebrow}</span>
        <h2>{title}</h2>
        <p>{sub}</p>
      </div>

      {href && (
        <Link to={href}>
          XEM TẤT CẢ ↗
        </Link>
      )}
    </div>
  );
}

function ProductsSection({
  title,
  sub,
  sort = 'newest',
  limit = 8,
  eyebrow = 'THE FOOTBALL STORE',
  newArrival = false
}) {
  const { data, loading, error } = useFetch(
    () =>
      api.get('/api/products', {
        sort,
        limit,
        page: 0,
        ...(newArrival ? { newArrival: true } : {})
      }),
    [sort, limit, newArrival]
  );

  const products = newArrival
    ? (data?.content || []).filter(
        (p) => p.newArrival === true
      )
    : data?.content || [];

  const href = newArrival
    ? '/products?sort=newest&newArrival=true'
    : '/products?sort=' + sort;

  return (
    <section className="cs-section cs-shell cs-premium-products">
      <SectionHeading
        eyebrow={eyebrow}
        title={title}
        sub={sub}
        href={href}
      />

      {loading ? (
        <Spinner />
      ) : error ? (
        <Empty>
          Không tải được sản phẩm. Vui lòng thử lại.
        </Empty>
      ) : products.length ? (
        <div className="cs-product-grid">
          {products.map((p) => (
            <ProductCard key={p.id} p={p} />
          ))}
        </div>
      ) : (
        <Empty>
          {newArrival
            ? 'Chưa có sản phẩm được đánh dấu HÀNG MỚI VỀ.'
            : 'Chưa có sản phẩm trong danh mục này.'}
        </Empty>
      )}
    </section>
  );
}

function LeagueCard({ league }) {
  const [logoFailed, setLogoFailed] = useState(false);

  const logo =
    league.logo || leagueLogoByName[league.label];

  return (
    <details className="cs-league-logo-card cs-premium-league">
      <summary>
        <div className="cs-premium-league-identity">
          {logo && !logoFailed ? (
            <img
              src={logo}
              alt={league.label}
              loading="lazy"
              onError={() => setLogoFailed(true)}
            />
          ) : (
            <strong className="cs-league-fallback">
              {league.label}
            </strong>
          )}
        </div>

        <span
          className="cs-league-chevron"
          aria-hidden="true"
        >
          +
        </span>

        <span className="cs-premium-league-label">
          {league.label}
        </span>
      </summary>

      <div className="cs-league-clubs">
        {(league.clubs || []).map((club) => (
          <Link
            key={club}
            to={
              '/products?keyword=' +
              encodeURIComponent(club)
            }
          >
            {club}
            <span aria-hidden="true">↗</span>
          </Link>
        ))}
      </div>
    </details>
  );
}

export default function Home() {
  return (
    <div className="cs-home-premium cs-home-glow">
      <HeroSlider />

      <div
        className="cs-glow-marquee"
        aria-label="Khẩu hiệu SportShop"
      >
        <div className="cs-glow-marquee-inner">
          <span>✦ PLAY WITH PASSION</span>
          <span>⚡ OWN YOUR STYLE</span>
          <span>✦ THE FOOTBALL CULTURE</span>
          <span>⚡ LIVE FOR THE GAME</span>
          <span>✦ PLAY WITH PASSION</span>
          <span>⚡ OWN YOUR STYLE</span>
        </div>
      </div>

      <div className="cs-benefits cs-premium-benefits">
        <div className="cs-shell cs-benefits-inner">
          <span>
            <b>✦</b> PHONG CÁCH BÓNG ĐÁ
          </span>

          <span>
            <b>◈</b> THANH TOÁN VIETQR / COD
          </span>

          <span>
            <b>↗</b> GIAO HÀNG TOÀN QUỐC
          </span>

          <span>
            <b>♡</b> HỖ TRỢ TẬN TÂM
          </span>
        </div>
      </div>

      <section className="cs-section cs-shell cs-premium-categories">
        <SectionHeading
          eyebrow="EXPLORE THE GAME"
          title="KHÁM PHÁ DANH MỤC"
          sub="Tìm phong cách của bạn, từ sân cỏ đến khán đài."
          href="/products"
        />

        <div className="cs-glow-intro">
          BỘ SƯU TẬP DÀNH CHO MỌI NHỊP ĐẬP SÂN CỎ
          <span> ✦</span>
        </div>

        <div className="cs-category-grid">
          {categories.map((category) => (
            <Link
              key={category.name}
              className="cs-category cs-premium-category"
              to={
                '/products?keyword=' +
                encodeURIComponent(category.key)
              }
            >
              <img
                src={category.image}
                alt={category.name}
                loading="lazy"
              />

              <span className="cs-category-gradient" />

              <span className="cs-category-number">
                {category.number} / 04
              </span>

              <span className="cs-category-copy">
                <small className="cs-category-subtitle">
                  {category.subtitle}
                </small>

                <strong>{category.name}</strong>

                <small className="cs-category-explore">
                  KHÁM PHÁ
                  <span aria-hidden="true"> ↗</span>
                </small>
              </span>
            </Link>
          ))}
        </div>
      </section>

      <ProductsSection
        title="HÀNG MỚI VỀ"
        sub="Những sản phẩm mới nhất dành cho bạn."
        sort="newest"
        newArrival
      />

      <div
        className="cs-glow-divider cs-shell"
        aria-hidden="true"
      >
        <span>✦</span>
        <span>YOUR GAME. YOUR RULES.</span>
        <span>✦</span>
      </div>

      <section className="cs-feature cs-premium-feature">
        <div
          className="cs-feature-image"
          role="img"
          aria-label="Không khí bóng đá"
        />

        <div className="cs-feature-content">
          <span>THE CLUB COLLECTION · 2026</span>

          <h2>
            YOUR CLUB.
            <br />
            YOUR COLORS.
          </h2>

          <p>
            Từ Premier League, La Liga, Serie A,
            Bundesliga, Ligue 1 đến V.League 1 —
            khám phá áo đấu của đội bóng bạn yêu thích.
          </p>

          <Link
            className="cs-button cs-button-white"
            to="/products?keyword=Chelsea"
          >
            KHÁM PHÁ ÁO ĐẤU ↗
          </Link>
        </div>
      </section>

      <section className="cs-section cs-shell cs-premium-leagues-section">
        <SectionHeading
          eyebrow="SIX FOOTBALL LEAGUES"
          title="CHỌN CÂU LẠC BỘ"
          sub="Chọn logo giải đấu để xem danh sách các đội bóng."
        />

        <div className="cs-league-logo-grid">
          {LEAGUE_GROUPS.map((league) => (
            <LeagueCard
              key={league.label}
              league={league}
            />
          ))}
        </div>
      </section>

      <ProductsSection
        title="GIÁ TỐT MỖI NGÀY"
        sub="Sản phẩm đáng chọn với mức giá hợp lý."
        sort="price_asc"
        limit={4}
        eyebrow="SMART PICKS"
      />

      <section className="cs-section cs-shell cs-premium-accessories">
        <SectionHeading
          eyebrow="GEAR UP"
          title="PHỤ KIỆN BÓNG ĐÁ"
          sub="Đầy đủ đồ dùng cho luyện tập, thi đấu và cổ vũ."
        />

        <div className="cs-accessory-grid">
          {ACCESSORY_GROUPS.map((group, index) => (
            <div
              key={group.label}
              className="cs-premium-accessory"
            >
              <span className="cs-accessory-index">
                0{index + 1} / GEAR
              </span>

              <h3>{group.label}</h3>

              {(group.items || []).map((item) => (
                <Link
                  key={item}
                  to={
                    '/products?keyword=' +
                    encodeURIComponent(item)
                  }
                >
                  {item}
                  <span aria-hidden="true">↗</span>
                </Link>
              ))}
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
