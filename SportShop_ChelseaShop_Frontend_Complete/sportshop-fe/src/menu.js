
export const JERSEY_CAT = 'Áo bóng đá';
export const ACC_CAT = 'Phụ kiện';

// ================================
// DANH SÁCH CÁC GIẢI ĐẤU
// ================================

export const LEAGUE_GROUPS = [
  {
    label: 'Premier League',
    logo: '/images/leagues/premier-league.png',
    clubs: [
      'Chelsea',
      'Arsenal',
      'Liverpool',
      'Manchester City',
      'Manchester United',
      'Tottenham',
      'Newcastle United',
      'Aston Villa'
    ]
  },
  {
    label: 'La Liga',
    logo: '/images/leagues/la-liga.png',
    clubs: [
      'Real Madrid',
      'Barcelona',
      'Atlético Madrid',
      'Athletic Club',
      'Real Sociedad',
      'Villarreal'
    ]
  },
  {
    label: 'Serie A',
    logo: '/images/leagues/serie-a.png',
    clubs: [
      'Inter Milan',
      'AC Milan',
      'Juventus',
      'Napoli',
      'AS Roma',
      'Atalanta'
    ]
  },
  {
    label: 'Bundesliga',
    logo: '/images/leagues/bundesliga.png',
    clubs: [
      'Bayern Munich',
      'Borussia Dortmund',
      'Bayer Leverkusen',
      'RB Leipzig',
      'Eintracht Frankfurt'
    ]
  },
  {
    label: 'Ligue 1',
    logo: '/images/leagues/ligue-1.png',
    clubs: [
      'Paris Saint-Germain',
      'Marseille',
      'Lyon',
      'Monaco',
      'Lille',
      'Lens'
    ]
  },
  {
    label: 'V.League 1',
    logo: '/images/leagues/v-league.png',
    clubs: [
      'Hà Nội FC',
      'Công An Hà Nội',
      'Thể Công Viettel',
      'Hải Phòng FC',
      'Thép Xanh Nam Định',
      'Đông Á Thanh Hóa',
      'Sông Lam Nghệ An',
      'Hoàng Anh Gia Lai',
      'Becamex TP.HCM',
      'SHB Đà Nẵng',
      'Hồng Lĩnh Hà Tĩnh',
      'PVF-CAND',
      'Ninh Bình FC',
      'TP.HCM'
    ]
  }
];

// Danh sách CLB dùng cho menu áo đấu
export const CLUBS = LEAGUE_GROUPS.flatMap(
  (g) => g.clubs.map((c) => ({
    label: c,
    k: c
  }))
);

// Danh sách giải đấu dùng cho menu
export const LEAGUES = LEAGUE_GROUPS.map(
  (g) => ({
    label: g.label,
    k: g.label
  })
);

// ================================
// DANH SÁCH PHỤ KIỆN
// ================================

export const ACCESSORY_GROUPS = [
  {
    label: 'Giày & tất',
    items: [
      'Giày sân cỏ nhân tạo',
      'Giày sân cỏ tự nhiên',
      'Giày futsal',
      'Tất bóng đá',
      'Tất chống trượt'
    ]
  },
  {
    label: 'Bảo hộ',
    items: [
      'Bọc ống đồng',
      'Găng tay thủ môn',
      'Băng cổ chân',
      'Băng đội trưởng',
      'Băng keo thể thao'
    ]
  },
  {
    label: 'Tập luyện',
    items: [
      'Bóng đá',
      'Áo bib',
      'Bơm bóng',
      'Cọc tiêu',
      'Thang dây tập luyện'
    ]
  },
  {
    label: 'Đồ dùng',
    items: [
      'Balo thể thao',
      'Túi đựng giày',
      'Bình nước',
      'Khăn thể thao',
      'Khăn cổ động',
      'Móc khóa'
    ]
  }
];

// Giữ nguyên cấu trúc dữ liệu phụ kiện
export const ACCESSORIES = ACCESSORY_GROUPS.flatMap(
  (g) => g.items.map((item) => ({
    label: item,
    k: item
  }))
);

// ================================
// MẠNG XÃ HỘI
// ================================

export const SOCIAL = [
  {
    key: 'facebook',
    label: 'Facebook',
    href: 'https://facebook.com/'
  },
  {
    key: 'zalo',
    label: 'Zalo',
    href: 'https://zalo.me/'
  },
  {
    key: 'instagram',
    label: 'Instagram',
    href: 'https://instagram.com/'
  },
  {
    key: 'youtube',
    label: 'YouTube',
    href: 'https://youtube.com/'
  },
  {
    key: 'tiktok',
    label: 'TikTok',
    href: 'https://tiktok.com/'
  }
];

export const MESSENGER = 'https://m.me/';
