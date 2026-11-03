package com.sportshop.catalog.service;

import com.sportshop.catalog.dto.CatalogDtos.*;
import com.sportshop.catalog.entity.Category;
import com.sportshop.catalog.repository.CategoryRepository;
import com.sportshop.catalog.repository.ProductRepository;
import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.exception.NotFoundException;
import com.sportshop.common.util.SlugUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public List<CategoryNode> tree() {
        List<Category> all = categoryRepository.findAll(Sort.by("name"));
        Map<Long, List<Category>> byParent = all.stream()
                .filter(c -> c.getParentId() != null)
                .collect(Collectors.groupingBy(Category::getParentId));
        return all.stream().filter(c -> c.getParentId() == null)
                .map(c -> toNode(c, byParent)).toList();
    }

    @Transactional
    public CategoryResponse create(CategoryRequest req) {
        checkParent(req.parentId());
        Category c = Category.builder()
                .name(req.name().trim()).slug(uniqueSlug(req.name())).parentId(req.parentId()).build();
        return CategoryResponse.from(categoryRepository.save(c));
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest req) {
        Category c = find(id);
        checkParent(req.parentId());
        // Cha không được là chính nó hoặc con cháu của nó (sẽ tạo vòng lặp)
        if (req.parentId() != null && descendantIds(id).contains(req.parentId())) {
            throw new BusinessException("Danh mục cha không hợp lệ");
        }
        c.setName(req.name().trim()); // slug giữ nguyên để đường dẫn không đổi
        c.setParentId(req.parentId());
        return CategoryResponse.from(c);
    }

    @Transactional
    public void delete(Long id) {
        Category c = find(id);
        if (categoryRepository.existsByParentId(id))
            throw new BusinessException("Danh mục còn danh mục con");
        if (productRepository.existsByCategoryId(id))
            throw new BusinessException("Danh mục còn sản phẩm");
        categoryRepository.delete(c);
    }

    /**
     * Id của danh mục và toàn bộ con cháu (lọc "Áo" thì lấy cả "Áo thun", "Áo
     * khoác").
     */
    @Transactional(readOnly = true)
    public List<Long> descendantIds(Long id) {
        Map<Long, List<Long>> children = categoryRepository.findAll().stream()
                .filter(c -> c.getParentId() != null)
                .collect(Collectors.groupingBy(Category::getParentId,
                        Collectors.mapping(Category::getId, Collectors.toList())));
        List<Long> result = new ArrayList<>();
        Deque<Long> stack = new ArrayDeque<>();
        stack.push(id);
        while (!stack.isEmpty()) {
            Long cur = stack.pop();
            if (result.contains(cur))
                continue;
            result.add(cur);
            children.getOrDefault(cur, List.of()).forEach(stack::push);
        }
        return result;
    }

    private CategoryNode toNode(Category c, Map<Long, List<Category>> byParent) {
        List<CategoryNode> kids = byParent.getOrDefault(c.getId(), List.of()).stream()
                .map(k -> toNode(k, byParent)).toList();
        return new CategoryNode(c.getId(), c.getName(), c.getSlug(), kids);
    }

    private Category find(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy danh mục id = " + id));
    }

    private void checkParent(Long parentId) {
        if (parentId != null && !categoryRepository.existsById(parentId)) {
            throw new NotFoundException("Không tìm thấy danh mục cha id = " + parentId);
        }
    }

    private String uniqueSlug(String name) {
        String base = SlugUtil.slugify(name);
        String slug = base;
        int i = 2;
        while (categoryRepository.existsBySlug(slug))
            slug = base + "-" + i++;
        return slug;
    }
}