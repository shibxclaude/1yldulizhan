package com.globalshop.cart;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.globalshop.catalog.Product;
import com.globalshop.catalog.ProductStatus;
import com.globalshop.catalog.ProductVariant;
import com.globalshop.catalog.ProductVariantRepository;
import com.globalshop.common.BusinessException;
import com.globalshop.config.ShopProperties;

@Service
public class CartService {

    private final ProductVariantRepository variants;
    private final ShippingCalculator shipping;
    private final String currency;

    public CartService(ProductVariantRepository variants, ShippingCalculator shipping, ShopProperties props) {
        this.variants = variants;
        this.shipping = shipping;
        this.currency = props.currency();
    }

    @Transactional(readOnly = true)
    public void add(Cart cart, Long variantId, int quantity) {
        ProductVariant v = variants.findById(variantId)
                .filter(ProductVariant::isActive)
                .filter(x -> x.getProduct().getStatus() == ProductStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException("This item is no longer available."));
        int already = cart.getItems().getOrDefault(variantId, 0);
        if (v.getStock() < already + quantity) {
            throw new BusinessException(v.getStock() <= 0
                    ? "Sorry, this item is sold out."
                    : "Only " + v.getStock() + " left in stock.");
        }
        cart.add(variantId, quantity);
    }

    /** Builds a priced view of the cart from current DB prices; drops lines whose SKU no longer exists. */
    @Transactional(readOnly = true)
    public CartView view(Cart cart) {
        Map<Long, Integer> items = cart.getItems();
        if (items.isEmpty()) {
            BigDecimal zero = BigDecimal.ZERO.setScale(2);
            return new CartView(List.of(), zero, zero, zero, currency, List.of());
        }
        Map<Long, ProductVariant> byId = variants.findWithProductByIdIn(items.keySet()).stream()
                .collect(Collectors.toMap(ProductVariant::getId, Function.identity()));

        List<CartLine> lines = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO.setScale(2);

        for (var entry : items.entrySet()) {
            ProductVariant v = byId.get(entry.getKey());
            if (v == null) {
                cart.remove(entry.getKey());
                continue;
            }
            Product p = v.getProduct();
            int qty = entry.getValue();
            boolean purchasable = v.isActive() && p.getStatus() == ProductStatus.ACTIVE;
            boolean enoughStock = v.getStock() >= qty;
            CartLine line = new CartLine(v.getId(), p.getId(), p.getName(), p.getSlug(), v.getTitle(), v.getSku(),
                    p.getCoverUrl(), v.getPrice(), qty, v.getStock(), purchasable && enoughStock);
            lines.add(line);
            if (!purchasable) {
                warnings.add("\"" + line.displayName() + "\" is no longer available. Please remove it.");
            } else if (!enoughStock) {
                warnings.add(v.getStock() <= 0
                        ? "\"" + line.displayName() + "\" is sold out. Please remove it."
                        : "Only " + v.getStock() + " of \"" + line.displayName() + "\" left. Please reduce the quantity.");
            }
            subtotal = subtotal.add(line.lineTotal());
        }
        BigDecimal ship = shipping.fee(subtotal);
        return new CartView(List.copyOf(lines), subtotal, ship, subtotal.add(ship), currency, List.copyOf(warnings));
    }
}
