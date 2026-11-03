package com.sportshop.common.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

import com.sportshop.common.exception.CatalogException;

public final class Slugs {
    private Slugs() {
    }

    public static String of(String input) {
        if (input == null)
            return "";
        String s = input.trim().toLowerCase(Locale.ROOT).replace('đ', 'd');
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return s.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
    }

    /**
     * given có giá trị: dùng nó, trùng thì báo 409.
     * given trống khi sửa: giữ slug cũ (không đổi URL).
     * given trống khi tạo: sinh từ name, trùng thì thêm -2, -3...
     */
    public static String resolve(String current, String given, String name, Predicate<String> taken) {
        if (given != null && !given.isBlank()) {
            String s = of(given);
            if (s.isEmpty())
                throw CatalogException.badRequest("Slug không hợp lệ");
            if (!s.equals(current) && taken.test(s))
                throw CatalogException.conflict("Slug đã tồn tại: " + s);
            return s;
        }
        if (current != null)
            return current;
        String base = of(name);
        if (base.isEmpty())
            base = "item";
        String s = base;
        int i = 2;
        while (taken.test(s))
            s = base + "-" + i++;
        return s;
    }
}