package com.sportshop.catalog.service;

import com.sportshop.catalog.dto.CatalogDtos.*;
import com.sportshop.catalog.entity.*;
import com.sportshop.catalog.repository.*;
import com.sportshop.common.dto.PageResponse;
import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.exception.ConflictException;
import com.sportshop.common.exception.NotFoundException;
import com.sportshop.common.util.SlugUtil;
import com.sportshop.storage.service.StorageService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final ProductImageRepository imageRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final CategoryService categoryService;
    private final StorageService storage;

    public ProductService(ProductRepository productRepository,
            ProductVariantRepository variantRepository,
            ProductImageRepository imageRepository,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository,
            CategoryService categoryService,
            StorageService storage) {
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.imageRepository = imageRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.categoryService = categoryService;
        this.storage = storage;
    }

    // ======================= Tìm kiếm / xem =======================

    /**
     * onlyActive = true cho khách (chỉ thấy hàng đang bán), false cho nhân viên.
     */
    @Transactional(readOnly = true)
    public PageResponse<ProductSummary> search(ProductFilter f, boolean onlyActive,
            String sort, int page, int size) {
        List<Long> categoryIds = f.categoryId() == null ? null : categoryService.descendantIds(f.categoryId());
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), sortOf(sort));

        Page<Product> result = productRepository.findAll(ProductSpecs.filter(f, categoryIds, onlyActive), pageable);
        return new PageResponse<>(toSummaries(result.getContent()), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isLast());
    }

    @Transactional(readOnly = true)
    public ProductDetail getBySlug(String slug) {
        Product p = productRepository.findBySlug(slug).filter(Product::isActive)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sản phẩm"));
        return detail(p, true);
    }

    @Transactional(readOnly = true)
    public ProductDetail getDetailById(Long id) {
        return detail(find(id), false);
    }

    /**
     * Module wishlist dùng: lấy tóm tắt theo danh sách id, giữ đúng thứ tự, bỏ sản
     * phẩm đã ẩn.
     */
    @Transactional(readOnly = true)
    public List<ProductSummary> getSummariesByIds(List<Long> ids) {
        Map<Long, Product> byId = productRepository.findAllById(ids).stream()
                .filter(Product::isActive)
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        List<Product> ordered = ids.stream().map(byId::get).filter(Objects::nonNull).toList();
        return toSummaries(ordered);
    }

    @Transactional(readOnly = true)
    public void requireActive(Long productId) {
        productRepository.findById(productId).filter(Product::isActive)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sản phẩm id = " + productId));
    }

    // ======================= Quản lý (nhân viên) =======================

    @Transactional
    public ProductDetail create(ProductRequest req) {
        if (req.variants() == null || req.variants().isEmpty()) {
            throw new BusinessException("Sản phẩm cần ít nhất 1 biến thể (size/màu)");
        }
        validateRefs(req);

        Product p = productRepository.save(Product.builder()
                .name(req.name().trim()).slug(uniqueSlug(req.name()))
                .description(req.description()).categoryId(req.categoryId()).brandId(req.brandId())
                .gender(req.gender())
                .sportType(blankToNull(req.sportType()))
                .ballType(blankToNull(req.ballType()))
                .price(req.price())
                .originalPrice(normalOriginal(req))
                .active(true)
                .newArrival(Boolean.TRUE.equals(req.newArrival()))
                .build());

        for (VariantRequest v : req.variants())
            addVariantInternal(p, v);
        return detail(p, false);
    }

    @Transactional
    public ProductDetail update(Long id, ProductRequest req) {
        Product p = find(id);
        validateRefs(req);
        p.setName(req.name().trim()); // slug giữ nguyên để đường dẫn không đổi
        p.setDescription(req.description());
        p.setCategoryId(req.categoryId());
        p.setBrandId(req.brandId());
        p.setGender(req.gender());
        p.setSportType(blankToNull(req.sportType()));
        p.setBallType(blankToNull(req.ballType()));
        p.setPrice(req.price());
        p.setOriginalPrice(normalOriginal(req));
        p.setNewArrival(Boolean.TRUE.equals(req.newArrival()));

        return detail(p, false);
    }

    /** Không xóa cứng: sản phẩm đã có trong đơn hàng cũ. Chỉ ẩn/hiện. */
    @Transactional
    public ProductDetail setActive(Long id, boolean active) {
        Product p = find(id);
        p.setActive(active);
        return detail(p, false);
    }

    @Transactional
    public VariantResponse addVariant(Long productId, VariantRequest req) {
        return VariantResponse.from(addVariantInternal(find(productId), req));
    }

    @Transactional
    public VariantResponse updateVariant(Long variantId, VariantUpdateRequest req) {
        ProductVariant v = variantRepository.findById(variantId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy biến thể id = " + variantId));
        String sku = req.sku().trim().toUpperCase();
        String size = req.size().trim().toUpperCase();
        String color = req.color().trim();

        if (variantRepository.existsBySkuAndIdNot(sku, variantId)) {
            throw new ConflictException("SKU đã tồn tại");
        }
        if (variantRepository.existsByProductIdAndSizeAndColorAndIdNot(v.getProduct().getId(), size, color,
                variantId)) {
            throw new ConflictException("Sản phẩm đã có biến thể size " + size + " màu " + color);
        }
        v.setSku(sku);
        v.setSize(size);
        v.setColor(color);
        v.setActive(req.active()); // KHÔNG sửa tồn kho ở đây: tồn kho chỉ đổi qua module inventory
        v.setPrice(req.price());
        return VariantResponse.from(v);
    }

    // ----- ảnh -----

    @Transactional
    public ImageResponse addImage(Long productId, MultipartFile file, boolean main) {
        find(productId);
        String url = storage.save(file);
        long count = imageRepository.countByProductId(productId);
        boolean makeMain = main || count == 0; // ảnh đầu tiên luôn là ảnh chính
        if (makeMain)
            imageRepository.clearMain(productId);

        ProductImage img = imageRepository.save(ProductImage.builder()
                .productId(productId).url(url).mainImage(makeMain).sortOrder((int) count).build());
        return ImageResponse.from(img);
    }

    @Transactional
    public void setMainImage(Long productId, Long imageId) {
        imageRepository.findByIdAndProductId(imageId, productId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy ảnh id = " + imageId));
        imageRepository.clearMain(productId);
        imageRepository.findByIdAndProductId(imageId, productId).orElseThrow().setMainImage(true);
    }

    @Transactional
    public void deleteImage(Long productId, Long imageId) {
        ProductImage img = imageRepository.findByIdAndProductId(imageId, productId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy ảnh id = " + imageId));
        boolean wasMain = img.isMainImage();
        String url = img.getUrl();
        imageRepository.delete(img);
        imageRepository.flush();
        storage.delete(url);

        if (wasMain) { // ảnh chính bị xóa: chọn ảnh còn lại đầu tiên
            imageRepository.findByProductIdOrderBySortOrderAscIdAsc(productId)
                    .stream().findFirst().ifPresent(first -> first.setMainImage(true));
        }
    }

    /** Sắp xếp lại thứ tự ảnh: danh sách phải gồm đúng tất cả ảnh của sản phẩm. */
    @Transactional
    public List<ImageResponse> reorderImages(Long productId, List<Long> imageIds) {
        find(productId);
        List<ProductImage> images = imageRepository.findByProductIdOrderBySortOrderAscIdAsc(productId);
        Set<Long> current = images.stream().map(ProductImage::getId).collect(Collectors.toSet());
        if (imageIds.size() != current.size() || !current.equals(new HashSet<>(imageIds))) {
            throw new BusinessException("Danh sách phải gồm đúng tất cả ảnh của sản phẩm, mỗi ảnh một lần");
        }
        Map<Long, ProductImage> byId = images.stream()
                .collect(Collectors.toMap(ProductImage::getId, Function.identity()));
        for (int i = 0; i < imageIds.size(); i++) {
            byId.get(imageIds.get(i)).setSortOrder(i);
        }
        return imageIds.stream().map(id -> ImageResponse.from(byId.get(id))).toList();
    }

    // ----- module review gọi -----

    @Transactional
    public void updateRating(Long productId, BigDecimal avg, int count) {
        Product p = find(productId);
        p.setRatingAvg(avg);
        p.setReviewCount(count);
    }

    // ======================= nội bộ =======================

    private ProductVariant addVariantInternal(Product p, VariantRequest r) {
        String sku = r.sku().trim().toUpperCase();
        String size = r.size().trim().toUpperCase();
        String color = r.color().trim();

        if (variantRepository.existsBySku(sku))
            throw new ConflictException("SKU đã tồn tại: " + sku);
        if (variantRepository.existsByProductIdAndSizeAndColor(p.getId(), size, color)) {
            throw new ConflictException("Sản phẩm đã có biến thể size " + size + " màu " + color);
        }
        return variantRepository.save(ProductVariant.builder()
                .product(p).sku(sku).size(size).color(color).price(r.price())
                .stockQuantity(0).active(true).build());

    }

    private Product find(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sản phẩm id = " + id));
    }

    private void validateRefs(ProductRequest req) {
        if (!categoryRepository.existsById(req.categoryId())) {
            throw new NotFoundException("Không tìm thấy danh mục id = " + req.categoryId());
        }
        if (req.brandId() != null && !brandRepository.existsById(req.brandId())) {
            throw new NotFoundException("Không tìm thấy thương hiệu id = " + req.brandId());
        }
    }

    /**
     * Giá gốc chỉ có ý nghĩa khi lớn hơn giá bán; ngược lại coi như không giảm giá.
     */
    private BigDecimal normalOriginal(ProductRequest req) {
        BigDecimal o = req.originalPrice();
        return (o != null && o.compareTo(req.price()) > 0) ? o : null;
    }

    private String uniqueSlug(String name) {
        String base = SlugUtil.slugify(name);
        String slug = base;
        int i = 2;
        while (productRepository.existsBySlug(slug))
            slug = base + "-" + i++;
        return slug;
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private Sort sortOf(String sort) {
        String s = sort == null ? "newest" : sort;
        return switch (s) {
            case "price_asc" -> Sort.by("price").ascending().and(Sort.by("id"));
            case "price_desc" -> Sort.by("price").descending().and(Sort.by("id"));
            case "name" -> Sort.by("name").ascending().and(Sort.by("id"));
            case "rating" -> Sort.by("ratingAvg").descending()
                    .and(Sort.by("reviewCount").descending()).and(Sort.by("id"));
            default -> Sort.by("createdAt").descending().and(Sort.by("id").descending());
        };
    }

    /**
     * Dựng danh sách tóm tắt bằng 3 truy vấn gộp (thương hiệu, ảnh chính, còn
     * hàng), tránh lỗi N+1.
     */
    private List<ProductSummary> toSummaries(List<Product> products) {
        if (products.isEmpty())
            return List.of();
        List<Long> ids = products.stream().map(Product::getId).toList();

        Map<Long, String> brandNames = brandRepository.findAllById(
                products.stream().map(Product::getBrandId).filter(Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(Brand::getId, Brand::getName));
        Map<Long, String> mainImages = imageRepository.findMainImages(ids).stream()
                .collect(Collectors.toMap(ProductImage::getProductId, ProductImage::getUrl, (a, b) -> a));
        Set<Long> inStock = new HashSet<>(variantRepository.findInStockProductIds(ids));

        return products.stream().map(p -> new ProductSummary(
                p.getId(),
                p.getName(),
                p.getSlug(),
                p.getPrice(),
                p.getOriginalPrice(),
                p.getGender(),
                p.getSportType(),
                brandNames.get(p.getBrandId()),
                mainImages.get(p.getId()),
                p.getRatingAvg(),
                p.getReviewCount(),
                inStock.contains(p.getId()),
                p.isActive(),
                p.isNewArrival())).toList();
    }

    private ProductDetail detail(Product p, boolean publicView) {
        String categoryName = categoryRepository.findById(p.getCategoryId()).map(Category::getName).orElse(null);
        String brandName = p.getBrandId() == null ? null
                : brandRepository.findById(p.getBrandId()).map(Brand::getName).orElse(null);

        List<ImageResponse> images = imageRepository.findByProductIdOrderBySortOrderAscIdAsc(p.getId())
                .stream().map(ImageResponse::from).toList();
        List<VariantResponse> variants = variantRepository.findByProductIdOrderByIdAsc(p.getId()).stream()
                .filter(v -> !publicView || v.isActive())
                .map(VariantResponse::from).toList();

        return new ProductDetail(
                p.getId(), p.getName(), p.getSlug(), p.getDescription(),
                p.getCategoryId(), categoryName, p.getBrandId(), brandName,
                p.getGender(), p.getSportType(),
                p.getPrice(), p.getOriginalPrice(), p.isActive(),
                p.getRatingAvg(), p.getReviewCount(),
                images, variants,
                p.isNewArrival());
    }
}