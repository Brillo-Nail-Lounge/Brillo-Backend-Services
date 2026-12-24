package com.brillo.catalog.service;

import com.brillo.catalog.dto.AddOnDto;
import com.brillo.catalog.dto.CategoryDto;
import com.brillo.catalog.dto.OfferDto;
import com.brillo.catalog.dto.ServiceDetailResponseDto;
import com.brillo.catalog.dto.ServiceDto;
import com.brillo.catalog.dto.ServiceVariantDto;
import com.brillo.catalog.dto.ServicesResponseDto;
import com.brillo.catalog.dto.StudioDto;
import com.brillo.catalog.entity.Category;
import com.brillo.catalog.entity.ServiceItem;
import com.brillo.catalog.repository.CategoryRepository;
import com.brillo.catalog.repository.ServiceItemRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Assembles the customer-facing catalog contract from the seeded brochure rows.
 * Multiple {@link ServiceItem} rows that share a groupKey become one service
 * with selectable variants; ADD_ON rows are returned separately.
 */
@Service
public class CatalogViewService {

    public static final List<OfferDto> OFFERS = List.of(
            new OfferDto(
                    "5% OFF",
                    "First Booking",
                    "Get 5% off your first booking on any single main service over ₹2,000."),
            new OfferDto(
                    "5% OFF",
                    "Two-Service Combo",
                    "Get 5% off any two main service combo on the final price. Add-ons not included."),
            new OfferDto(
                    "10% OFF",
                    "Three-Service Combo",
                    "Get 10% off any three main service combo on the final price (Make-up + Nail + Hair)."));

    public static final StudioDto STUDIO = new StudioDto(
            "Luxe Prism Studio",
            "Door Step Luxury Services",
            "Smriti Bhaskaram",
            "+91 9102430234",
            "@luxeprismstudio.hyd",
            List.of(
                    "Bridal Makeup",
                    "Reception Looks",
                    "Party Makeup",
                    "Engagement Glam",
                    "Editorial & Fashion",
                    "Occasion Styling"));

    private final ServiceItemRepository serviceItemRepository;
    private final CategoryRepository categoryRepository;

    public CatalogViewService(
            ServiceItemRepository serviceItemRepository,
            CategoryRepository categoryRepository) {
        this.serviceItemRepository = serviceItemRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public ServicesResponseDto getServices() {
        List<ServiceItem> all = sortedItems();
        Map<String, Category> categoryByKey = categoryByKey();

        List<ServiceDto> services = groupServices(
                all.stream().filter(this::isMain).toList(), categoryByKey);
        List<AddOnDto> addOns = all.stream()
                .filter(this::isAddOn)
                .map(this::toAddOn)
                .toList();
        List<CategoryDto> categories = categoryRepository
                .findAll(Sort.by(Sort.Direction.ASC, "sortOrder", "id"))
                .stream()
                .map(category -> new CategoryDto(
                        category.getCategoryKey(),
                        category.getName(),
                        category.getDescription(),
                        category.getImageUrl()))
                .toList();

        return new ServicesResponseDto(services, categories, addOns, OFFERS, STUDIO);
    }

    @Transactional(readOnly = true)
    public Optional<ServiceDetailResponseDto> getServiceDetail(long id) {
        ServiceItem item = serviceItemRepository.findById(id).orElse(null);
        if (item == null || isAddOn(item) || Boolean.FALSE.equals(item.getAvailable())) {
            return Optional.empty();
        }

        List<ServiceItem> all = sortedItems();
        List<ServiceItem> rows;
        if (item.getGroupKey() != null && !item.getGroupKey().isBlank()) {
            String groupKey = item.getGroupKey();
            rows = all.stream()
                    .filter(candidate -> groupKey.equals(candidate.getGroupKey()))
                    .toList();
        } else {
            rows = List.of(item);
        }

        Map<String, Category> categoryByKey = categoryByKey();
        List<ServiceDto> grouped = groupServices(rows, categoryByKey);
        if (grouped.isEmpty()) {
            return Optional.empty();
        }

        ServiceDto base = grouped.get(0);
        double requestedPrice = item.getPrice() != null ? item.getPrice() : base.price();
        ServiceDto service = new ServiceDto(
                String.valueOf(item.getId()),
                base.name(),
                base.description(),
                requestedPrice,
                base.imageUrl(),
                base.category(),
                base.categoryKey(),
                base.durationMinutes(),
                base.stylistName(),
                base.variants());

        List<AddOnDto> addOns = all.stream()
                .filter(this::isAddOn)
                .filter(addOn -> item.getCategoryKey() == null
                        || item.getCategoryKey().equals(addOn.getCategoryKey()))
                .map(this::toAddOn)
                .toList();

        return Optional.of(new ServiceDetailResponseDto(service, addOns, OFFERS, STUDIO));
    }

    private List<ServiceItem> sortedItems() {
        return serviceItemRepository.findAll(Sort.by(Sort.Direction.ASC, "sortOrder", "id"));
    }

    private Map<String, Category> categoryByKey() {
        return categoryRepository.findAll().stream()
                .filter(category -> category.getCategoryKey() != null)
                .collect(Collectors.toMap(
                        Category::getCategoryKey,
                        Function.identity(),
                        (first, second) -> first));
    }

    private List<ServiceDto> groupServices(
            List<ServiceItem> items,
            Map<String, Category> categoryByKey) {
        Map<String, List<ServiceItem>> groups = new LinkedHashMap<>();
        for (ServiceItem item : items) {
            String key = item.getGroupKey() != null && !item.getGroupKey().isBlank()
                    ? item.getGroupKey()
                    : "item-" + item.getId();
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(item);
        }

        List<ServiceDto> result = new ArrayList<>();
        for (List<ServiceItem> rows : groups.values()) {
            List<ServiceItem> available = rows.stream()
                    .filter(row -> !Boolean.FALSE.equals(row.getAvailable()))
                    .toList();
            if (available.isEmpty()) {
                continue;
            }

            ServiceItem representative = available.stream()
                    .filter(row -> !Boolean.TRUE.equals(row.getIncluded())
                            && row.getPrice() != null
                            && row.getPrice() > 0)
                    .min(Comparator
                            .comparingDouble(ServiceItem::getPrice)
                            .thenComparingInt(row -> row.getSortOrder() == null
                                    ? Integer.MAX_VALUE
                                    : row.getSortOrder())
                            .thenComparingLong(row -> row.getId() == null
                                    ? Long.MAX_VALUE
                                    : row.getId()))
                    .orElse(available.get(0));

            ServiceItem first = rows.get(0);
            String categoryKey = representative.getCategoryKey() != null
                    ? representative.getCategoryKey()
                    : first.getCategoryKey();
            Category category = categoryKey == null ? null : categoryByKey.get(categoryKey);
            String categoryName = category == null ? null : category.getName();
            String name = representative.getGroupName() != null
                    && !representative.getGroupName().isBlank()
                    ? representative.getGroupName()
                    : representative.getName();
            String description = rows.stream()
                    .map(ServiceItem::getDescription)
                    .filter(Objects::nonNull)
                    .filter(text -> !text.isBlank())
                    .findFirst()
                    .orElse("");

            List<ServiceVariantDto> variants = rows.stream()
                    .map(row -> new ServiceVariantDto(
                            String.valueOf(row.getId()),
                            row.getVariantLabel(),
                            row.getPrice() == null ? 0.0 : row.getPrice(),
                            row.getPriceLabel(),
                            Boolean.TRUE.equals(row.getIncluded()),
                            !Boolean.FALSE.equals(row.getAvailable())))
                    .toList();

            result.add(new ServiceDto(
                    String.valueOf(representative.getId()),
                    name,
                    description,
                    representative.getPrice() == null ? 0.0 : representative.getPrice(),
                    first.getImageUrl(),
                    categoryName,
                    categoryKey,
                    representative.getDurationMinutes(),
                    representative.getStylistName(),
                    variants));
        }
        return result;
    }

    private boolean isMain(ServiceItem item) {
        return item.getKind() == null || "MAIN".equalsIgnoreCase(item.getKind());
    }

    private boolean isAddOn(ServiceItem item) {
        return "ADD_ON".equalsIgnoreCase(item.getKind());
    }

    private AddOnDto toAddOn(ServiceItem item) {
        boolean included = Boolean.TRUE.equals(item.getIncluded());
        double price = included || item.getPrice() == null ? 0.0 : item.getPrice();
        return new AddOnDto(
                String.valueOf(item.getId()),
                item.getName(),
                price,
                item.getCategoryKey(),
                item.getDetail(),
                included);
    }
}
