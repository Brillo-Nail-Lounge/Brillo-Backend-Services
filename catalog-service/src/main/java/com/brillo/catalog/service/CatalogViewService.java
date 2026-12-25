package com.brillo.catalog.service;

import com.brillo.catalog.dto.AddOnDto;
import com.brillo.catalog.dto.CategoryDto;
import com.brillo.catalog.dto.OfferDto;
import com.brillo.catalog.dto.ServiceDetailResponseDto;
import com.brillo.catalog.dto.ServiceDto;
import com.brillo.catalog.dto.ServiceVariantDto;
import com.brillo.catalog.dto.ServicesResponseDto;
import com.brillo.catalog.dto.StudioDto;
import com.brillo.catalog.entity.CatalogOffer;
import com.brillo.catalog.entity.Category;
import com.brillo.catalog.entity.ServiceItem;
import com.brillo.catalog.entity.StudioProfile;
import com.brillo.catalog.repository.CatalogOfferRepository;
import com.brillo.catalog.repository.CategoryRepository;
import com.brillo.catalog.repository.ServiceItemRepository;
import com.brillo.catalog.repository.StudioProfileRepository;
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
 * Assembles the customer-facing catalog contract from owner-managed rows.
 * Multiple {@link ServiceItem} rows that share a groupKey become one service
 * with selectable variants; ADD_ON rows are returned separately. Inactive
 * offers and unavailable services/add-ons are omitted from customer responses.
 */
@Service
public class CatalogViewService {

    private final ServiceItemRepository serviceItemRepository;
    private final CategoryRepository categoryRepository;
    private final CatalogOfferRepository offerRepository;
    private final StudioProfileRepository studioRepository;

    public CatalogViewService(
            ServiceItemRepository serviceItemRepository,
            CategoryRepository categoryRepository,
            CatalogOfferRepository offerRepository,
            StudioProfileRepository studioRepository) {
        this.serviceItemRepository = serviceItemRepository;
        this.categoryRepository = categoryRepository;
        this.offerRepository = offerRepository;
        this.studioRepository = studioRepository;
    }

    @Transactional(readOnly = true)
    public ServicesResponseDto getServices() {
        List<ServiceItem> all = sortedItems();
        Map<String, Category> categoryByKey = categoryByKey();

        List<ServiceDto> services = groupServices(
                all.stream().filter(this::isMain).toList(), categoryByKey);
        List<AddOnDto> addOns = all.stream()
                .filter(this::isAddOn)
                .filter(this::isAvailable)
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

        return new ServicesResponseDto(
                services, categories, addOns, currentOffers(), currentStudio());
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
                .filter(this::isAvailable)
                .filter(addOn -> item.getCategoryKey() == null
                        || item.getCategoryKey().equals(addOn.getCategoryKey()))
                .map(this::toAddOn)
                .toList();

        return Optional.of(new ServiceDetailResponseDto(
                service, addOns, currentOffers(), currentStudio()));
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
            List<ServiceItem> orderedRows = rows.stream()
                    .sorted(variantComparator())
                    .toList();
            List<ServiceItem> available = orderedRows.stream()
                    .filter(this::isAvailable)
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
                            .thenComparingInt(row -> row.getVariantOrder() == null
                                    ? Integer.MAX_VALUE
                                    : row.getVariantOrder())
                            .thenComparingInt(row -> row.getSortOrder() == null
                                    ? Integer.MAX_VALUE
                                    : row.getSortOrder())
                            .thenComparingLong(row -> row.getId() == null
                                    ? Long.MAX_VALUE
                                    : row.getId()))
                    .orElse(available.get(0));

            ServiceItem first = orderedRows.get(0);
            String categoryKey = representative.getCategoryKey() != null
                    ? representative.getCategoryKey()
                    : first.getCategoryKey();
            Category category = categoryKey == null ? null : categoryByKey.get(categoryKey);
            String categoryName = category == null ? null : category.getName();
            String name = representative.getGroupName() != null
                    && !representative.getGroupName().isBlank()
                    ? representative.getGroupName()
                    : representative.getName();
            String description = orderedRows.stream()
                    .map(ServiceItem::getDescription)
                    .filter(Objects::nonNull)
                    .filter(text -> !text.isBlank())
                    .findFirst()
                    .orElse("");

            List<ServiceVariantDto> variants = orderedRows.stream()
                    .map(row -> new ServiceVariantDto(
                            String.valueOf(row.getId()),
                            row.getVariantLabel(),
                            row.getPrice() == null ? 0.0 : row.getPrice(),
                            row.getPriceLabel(),
                            Boolean.TRUE.equals(row.getIncluded()),
                            isAvailable(row)))
                    .toList();

            result.add(new ServiceDto(
                    String.valueOf(representative.getId()),
                    name,
                    description,
                    representative.getPrice() == null ? 0.0 : representative.getPrice(),
                    representative.getImageUrl() != null
                            ? representative.getImageUrl()
                            : first.getImageUrl(),
                    categoryName,
                    categoryKey,
                    representative.getDurationMinutes(),
                    representative.getStylistName(),
                    variants));
        }
        return result;
    }

    private List<OfferDto> currentOffers() {
        return offerRepository
                .findAll(Sort.by(Sort.Direction.ASC, "sortOrder", "id"))
                .stream()
                .filter(offer -> offer.getActive() == null || offer.getActive())
                .map(offer -> new OfferDto(
                        offer.getBadge(),
                        offer.getTitle(),
                        offer.getDescription()))
                .toList();
    }

    private StudioDto currentStudio() {
        return studioRepository.findById(1L)
                .map(this::toStudioDto)
                .orElseGet(() -> new StudioDto(
                        "", "", "", "", "", List.of()));
    }

    private StudioDto toStudioDto(StudioProfile studio) {
        return new StudioDto(
                studio.getName(),
                studio.getTagline(),
                studio.getArtist(),
                studio.getPhone(),
                studio.getInstagram(),
                splitCsv(studio.getSpecialties()));
    }

    private static List<String> splitCsv(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (String part : raw.split(",")) {
            String value = part.trim();
            if (!value.isEmpty()) {
                values.add(value);
            }
        }
        return values;
    }

    private static Comparator<ServiceItem> variantComparator() {
        return Comparator
                .comparingInt((ServiceItem row) -> row.getVariantOrder() == null
                        ? Integer.MAX_VALUE
                        : row.getVariantOrder())
                .thenComparingInt(row -> row.getSortOrder() == null
                        ? Integer.MAX_VALUE
                        : row.getSortOrder())
                .thenComparingLong(row -> row.getId() == null
                        ? Long.MAX_VALUE
                        : row.getId());
    }

    private boolean isAvailable(ServiceItem item) {
        return !Boolean.FALSE.equals(item.getAvailable());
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
