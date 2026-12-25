package com.brillo.catalog.service;

import com.brillo.catalog.dto.AdminCatalogDtos.AddOnRequest;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminAddOn;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminCatalogResponse;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminCategory;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminOffer;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminService;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminStudio;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminVariant;
import com.brillo.catalog.dto.AdminCatalogDtos.AvailabilityRequest;
import com.brillo.catalog.dto.AdminCatalogDtos.CategoryRequest;
import com.brillo.catalog.dto.AdminCatalogDtos.OfferRequest;
import com.brillo.catalog.dto.AdminCatalogDtos.ServiceRequest;
import com.brillo.catalog.dto.AdminCatalogDtos.StudioRequest;
import com.brillo.catalog.dto.AdminCatalogDtos.VariantRequest;
import com.brillo.catalog.entity.CatalogOffer;
import com.brillo.catalog.entity.Category;
import com.brillo.catalog.entity.ServiceItem;
import com.brillo.catalog.entity.StudioProfile;
import com.brillo.catalog.exception.AdminApiException;
import com.brillo.catalog.repository.CatalogOfferRepository;
import com.brillo.catalog.repository.CategoryRepository;
import com.brillo.catalog.repository.ServiceItemRepository;
import com.brillo.catalog.repository.StudioProfileRepository;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Owner-facing catalog management. Every mutation is atomic and returns the
 * saved projection; customer-facing assembly remains in CatalogViewService.
 */
@Service
public class AdminCatalogService {

    private static final long STUDIO_ID = 1L;

    private final ServiceItemRepository serviceItemRepository;
    private final CategoryRepository categoryRepository;
    private final CatalogOfferRepository offerRepository;
    private final StudioProfileRepository studioRepository;

    public AdminCatalogService(
            ServiceItemRepository serviceItemRepository,
            CategoryRepository categoryRepository,
            CatalogOfferRepository offerRepository,
            StudioProfileRepository studioRepository) {
        this.serviceItemRepository = serviceItemRepository;
        this.categoryRepository = categoryRepository;
        this.offerRepository = offerRepository;
        this.studioRepository = studioRepository;
    }

    // MARK: - Read

    @Transactional(readOnly = true)
    public AdminCatalogResponse getCatalog() {
        List<Category> categories = categoryRepository.findAll(
                Sort.by(Sort.Direction.ASC, "sortOrder", "id"));
        Map<String, String> categoryNames = categories.stream()
                .filter(category -> category.getCategoryKey() != null)
                .collect(Collectors.toMap(
                        Category::getCategoryKey,
                        Category::getName,
                        (first, second) -> first,
                        LinkedHashMap::new));

        List<ServiceItem> items = serviceItemRepository.findAll(
                Sort.by(Sort.Direction.ASC, "sortOrder", "id"));
        Map<String, List<ServiceItem>> groups = new LinkedHashMap<>();
        for (ServiceItem item : items) {
            if (!isMain(item)) {
                continue;
            }
            String groupKey = groupKeyOf(item);
            groups.computeIfAbsent(groupKey, ignored -> new ArrayList<>()).add(item);
        }
        List<AdminService> services = groups.entrySet().stream()
                .map(entry -> toAdminService(entry.getKey(), entry.getValue(), categoryNames))
                .sorted(Comparator.comparingInt(service -> intValue(service.sortOrder())))
                .toList();

        List<AdminAddOn> addOns = items.stream()
                .filter(this::isAddOn)
                .map(item -> toAdminAddOn(item, categoryNames))
                .toList();

        List<AdminOffer> offers = offerRepository.findAll(
                        Sort.by(Sort.Direction.ASC, "sortOrder", "id"))
                .stream()
                .map(this::toAdminOffer)
                .toList();

        AdminStudio studio = studioRepository.findById(STUDIO_ID)
                .map(this::toAdminStudio)
                .orElse(null);

        List<AdminCategory> categoryDtos = categories.stream()
                .map(this::toAdminCategory)
                .toList();

        return new AdminCatalogResponse(categoryDtos, services, addOns, offers, studio);
    }

    // MARK: - Services (grouped variants)

    @Transactional
    public AdminService createService(ServiceRequest request) {
        if (request == null) {
            throw badRequest("Request body is required.");
        }
        String name = requiredText(request.name(), "Service name");
        Category category = requireCategory(request.categoryKey());
        List<NormalizedVariant> variants = normalizeVariants(request.variants());
        int sortOrder = request.sortOrder() != null
                ? request.sortOrder()
                : nextServiceSortOrder();
        int duration = validDuration(request.durationMinutes());
        String description = cleanedOrEmpty(request.description());
        String imageUrl = imageOrCategory(request.imageUrl(), category);
        String stylist = stylistOrDefault(request.stylistName());
        String groupKey = uniqueGroupKey(name);

        List<ServiceItem> rows = new ArrayList<>();
        for (int index = 0; index < variants.size(); index++) {
            ServiceItem row = new ServiceItem();
            applyServiceFields(
                    row, groupKey, name, description, category, imageUrl, duration,
                    stylist, sortOrder, index, variants.get(index));
            rows.add(row);
        }
        rows = serviceItemRepository.saveAll(rows);
        return toAdminService(groupKey, rows, categoryNames());
    }

    @Transactional
    public AdminService updateService(String groupKey, ServiceRequest request) {
        List<ServiceItem> existingRows = requireServiceRows(groupKey);
        if (request == null) {
            throw badRequest("Request body is required.");
        }
        String name = requiredText(request.name(), "Service name");
        Category category = requireCategory(request.categoryKey());
        List<NormalizedVariant> variants = normalizeVariants(request.variants());
        int sortOrder = request.sortOrder() != null
                ? request.sortOrder()
                : existingRows.stream()
                        .map(ServiceItem::getSortOrder)
                        .filter(Objects::nonNull)
                        .min(Integer::compareTo)
                        .orElseGet(this::nextServiceSortOrder);
        int duration = validDuration(request.durationMinutes());
        String description = cleanedOrEmpty(request.description());
        String imageUrl = imageOrCategory(request.imageUrl(), category);
        String stylist = stylistOrDefault(request.stylistName());

        Map<Long, ServiceItem> existingById = existingRows.stream()
                .filter(row -> row.getId() != null)
                .collect(Collectors.toMap(
                        ServiceItem::getId, Function.identity(), (first, second) -> first));
        Set<Long> keptIds = new HashSet<>();
        List<ServiceItem> saved = new ArrayList<>();
        for (int index = 0; index < variants.size(); index++) {
            NormalizedVariant variant = variants.get(index);
            ServiceItem row;
            if (variant.id() != null) {
                row = existingById.get(variant.id());
                if (row == null) {
                    throw badRequest("One of the variants does not belong to this service.");
                }
                keptIds.add(variant.id());
            } else {
                row = new ServiceItem();
            }
            applyServiceFields(
                    row, groupKey, name, description, category, imageUrl, duration,
                    stylist, sortOrder, index, variant);
            saved.add(row);
        }

        List<ServiceItem> removed = existingRows.stream()
                .filter(row -> row.getId() != null && !keptIds.contains(row.getId()))
                .toList();
        if (!removed.isEmpty()) {
            serviceItemRepository.deleteAll(removed);
        }
        saved = serviceItemRepository.saveAll(saved);
        serviceItemRepository.flush();
        return toAdminService(groupKey, saved, categoryNames());
    }

    @Transactional
    public AdminService updateServiceAvailability(String groupKey, AvailabilityRequest request) {
        if (request == null || request.available() == null) {
            throw badRequest("available is required.");
        }
        List<ServiceItem> rows = requireServiceRows(groupKey);
        for (ServiceItem row : rows) {
            row.setAvailable(request.available());
        }
        rows = serviceItemRepository.saveAll(rows);
        return toAdminService(groupKey, rows, categoryNames());
    }

    @Transactional
    public void deleteService(String groupKey) {
        List<ServiceItem> rows = requireServiceRows(groupKey);
        serviceItemRepository.deleteAll(rows);
    }

    // MARK: - Add-ons & products

    @Transactional
    public AdminAddOn createAddOn(AddOnRequest request) {
        if (request == null) {
            throw badRequest("Request body is required.");
        }
        ServiceItem row = new ServiceItem();
        applyAddOnFields(row, request, nextServiceSortOrder());
        row = serviceItemRepository.save(row);
        return toAdminAddOn(row, categoryNames());
    }

    @Transactional
    public AdminAddOn updateAddOn(Long id, AddOnRequest request) {
        ServiceItem row = requireAddOn(id);
        if (request == null) {
            throw badRequest("Request body is required.");
        }
        applyAddOnFields(row, request, row.getSortOrder() != null
                ? row.getSortOrder()
                : nextServiceSortOrder());
        row = serviceItemRepository.save(row);
        return toAdminAddOn(row, categoryNames());
    }

    @Transactional
    public void deleteAddOn(Long id) {
        ServiceItem row = requireAddOn(id);
        serviceItemRepository.delete(row);
    }

    // MARK: - Categories

    @Transactional
    public AdminCategory createCategory(CategoryRequest request) {
        if (request == null) {
            throw badRequest("Request body is required.");
        }
        String name = requiredText(request.name(), "Category name");
        Category category = Category.builder()
                .categoryKey(uniqueCategoryKey(name))
                .name(name)
                .description(cleanedOrEmpty(request.description()))
                .imageUrl(imageOrDefault(request.imageUrl()))
                .sortOrder(request.sortOrder() != null
                        ? request.sortOrder()
                        : nextCategorySortOrder())
                .build();
        return toAdminCategory(categoryRepository.save(category));
    }

    @Transactional
    public AdminCategory updateCategory(String categoryKey, CategoryRequest request) {
        Category category = categoryRepository.findByCategoryKey(categoryKey)
                .orElseThrow(() -> notFound("Category not found."));
        if (request == null) {
            throw badRequest("Request body is required.");
        }
        String name = requiredText(request.name(), "Category name");
        category.setName(name);
        category.setDescription(cleanedOrEmpty(request.description()));
        category.setImageUrl(imageOrDefault(request.imageUrl()));
        if (request.sortOrder() != null) {
            category.setSortOrder(request.sortOrder());
        }
        return toAdminCategory(categoryRepository.save(category));
    }

    @Transactional
    public void deleteCategory(String categoryKey) {
        Category category = categoryRepository.findByCategoryKey(categoryKey)
                .orElseThrow(() -> notFound("Category not found."));
        long itemCount = serviceItemRepository.countByCategoryKey(categoryKey);
        if (itemCount > 0) {
            throw new AdminApiException(
                    HttpStatus.CONFLICT,
                    "Move or delete this category's services and add-ons first.");
        }
        categoryRepository.delete(category);
    }

    // MARK: - Offers / discounts

    @Transactional
    public AdminOffer createOffer(OfferRequest request) {
        if (request == null) {
            throw badRequest("Request body is required.");
        }
        NormalizedOffer offer = normalizeOffer(request);
        CatalogOffer entity = CatalogOffer.builder()
                .badge(offer.badge())
                .title(offer.title())
                .description(offer.description())
                .discountPercent(offer.discountPercent())
                .minServices(offer.minServices())
                .minOrderAmount(offer.minOrderAmount())
                .firstBookingOnly(offer.firstBookingOnly())
                .categoryKeys(joinKeys(offer.categoryKeys()))
                .active(offer.active())
                .sortOrder(request.sortOrder() != null
                        ? request.sortOrder()
                        : nextOfferSortOrder())
                .build();
        return toAdminOffer(offerRepository.save(entity));
    }

    @Transactional
    public AdminOffer updateOffer(Long id, OfferRequest request) {
        CatalogOffer entity = requireOffer(id);
        if (request == null) {
            throw badRequest("Request body is required.");
        }
        NormalizedOffer offer = normalizeOffer(request);
        entity.setBadge(offer.badge());
        entity.setTitle(offer.title());
        entity.setDescription(offer.description());
        entity.setDiscountPercent(offer.discountPercent());
        entity.setMinServices(offer.minServices());
        entity.setMinOrderAmount(offer.minOrderAmount());
        entity.setFirstBookingOnly(offer.firstBookingOnly());
        entity.setCategoryKeys(joinKeys(offer.categoryKeys()));
        entity.setActive(offer.active());
        if (request.sortOrder() != null) {
            entity.setSortOrder(request.sortOrder());
        }
        return toAdminOffer(offerRepository.save(entity));
    }

    @Transactional
    public void deleteOffer(Long id) {
        CatalogOffer offer = requireOffer(id);
        offerRepository.delete(offer);
    }

    // MARK: - Studio

    @Transactional
    public AdminStudio updateStudio(StudioRequest request) {
        if (request == null) {
            throw badRequest("Request body is required.");
        }
        StudioProfile studio = studioRepository.findById(STUDIO_ID)
                .orElseGet(() -> StudioProfile.builder().id(STUDIO_ID).build());
        studio.setName(requiredText(request.name(), "Studio name"));
        studio.setTagline(cleanedOrEmpty(request.tagline()));
        studio.setArtist(requiredText(request.artist(), "Artist name"));
        studio.setPhone(cleanedOrEmpty(request.phone()));
        studio.setInstagram(cleanedOrEmpty(request.instagram()));
        studio.setSpecialties(joinKeys(cleanList(request.specialties())));
        return toAdminStudio(studioRepository.save(studio));
    }

    // MARK: - Service mapping & validation

    private void applyServiceFields(
            ServiceItem row,
            String groupKey,
            String name,
            String description,
            Category category,
            String imageUrl,
            int duration,
            String stylist,
            int sortOrder,
            int variantOrder,
            NormalizedVariant variant) {
        row.setName(displayName(name, variant.label()));
        row.setDescription(description);
        row.setPrice(roundMoney(variant.price()));
        row.setPriceLabel(variant.priceLabel());
        row.setDurationMinutes(duration);
        row.setImageUrl(imageUrl);
        row.setStylistName(stylist);
        row.setSortOrder(sortOrder);
        row.setCategoryKey(category.getCategoryKey());
        row.setGroupKey(groupKey);
        row.setGroupName(name);
        row.setVariantLabel(variant.label());
        row.setVariantOrder(variantOrder);
        row.setKind("MAIN");
        row.setAvailable(variant.available());
        row.setIncluded(variant.included());
        row.setCategory(category);
    }

    private void applyAddOnFields(ServiceItem row, AddOnRequest request, int fallbackSortOrder) {
        String name = requiredText(request.name(), "Add-on name");
        Category category = requireCategory(request.categoryKey());
        boolean included = Boolean.TRUE.equals(request.included());
        boolean available = request.available() == null || request.available();
        double price = validPrice(request.price(), included, available, "Add-on");
        String detail = cleanedOrEmpty(request.detail());

        row.setName(name);
        row.setDescription(detail);
        row.setDetail(detail);
        row.setPrice(roundMoney(price));
        row.setPriceLabel(included ? "Included" : null);
        row.setDurationMinutes(null);
        row.setImageUrl(imageOrCategory(null, category));
        row.setStylistName(stylistOrDefault(null));
        row.setSortOrder(request.sortOrder() != null ? request.sortOrder() : fallbackSortOrder);
        row.setCategoryKey(category.getCategoryKey());
        row.setGroupKey(null);
        row.setGroupName(null);
        row.setVariantLabel(null);
        row.setVariantOrder(null);
        row.setKind("ADD_ON");
        row.setAvailable(available);
        row.setIncluded(included);
        row.setCategory(category);
    }

    private List<NormalizedVariant> normalizeVariants(List<VariantRequest> rawVariants) {
        if (rawVariants == null || rawVariants.isEmpty()) {
            throw badRequest("At least one variant or option is required.");
        }
        boolean multiple = rawVariants.size() > 1;
        Set<Long> ids = new HashSet<>();
        Set<String> labels = new HashSet<>();
        List<NormalizedVariant> normalized = new ArrayList<>();
        for (VariantRequest raw : rawVariants) {
            if (raw == null) {
                throw badRequest("Variant details are required.");
            }
            if (raw.id() != null && !ids.add(raw.id())) {
                throw badRequest("Each variant can only appear once.");
            }
            String label = cleaned(raw.label());
            if (multiple && label == null) {
                throw badRequest("Every variant needs a label when a service has multiple options.");
            }
            if (label != null && !labels.add(label.toLowerCase(Locale.ROOT))) {
                throw badRequest("Variant labels must be unique within a service.");
            }
            boolean included = Boolean.TRUE.equals(raw.included());
            boolean available = raw.available() == null || raw.available();
            double price = validPrice(raw.price(), included, available,
                    label == null ? "Variant" : label);
            String priceLabel = cleaned(raw.priceLabel());
            if (included && priceLabel == null) {
                priceLabel = "Included";
            }
            normalized.add(new NormalizedVariant(
                    raw.id(), label, roundMoney(price), priceLabel, included, available));
        }
        return normalized;
    }

    private List<ServiceItem> requireServiceRows(String groupKey) {
        List<ServiceItem> rows = serviceItemRepository.findByGroupKey(groupKey);
        if (rows.isEmpty()) {
            throw notFound("Service not found.");
        }
        return rows;
    }

    private ServiceItem requireAddOn(Long id) {
        ServiceItem row = serviceItemRepository.findById(id)
                .orElseThrow(() -> notFound("Add-on not found."));
        if (!isAddOn(row)) {
            throw notFound("Add-on not found.");
        }
        return row;
    }

    // MARK: - Offer & category validation

    private NormalizedOffer normalizeOffer(OfferRequest request) {
        String title = requiredText(request.title(), "Offer title");
        String description = requiredText(request.description(), "Offer description");
        Double percentRaw = request.discountPercent();
        if (percentRaw == null
                || percentRaw.isNaN()
                || percentRaw.isInfinite()
                || percentRaw <= 0
                || percentRaw > 100) {
            throw badRequest("Discount percent must be greater than 0 and at most 100.");
        }
        double percent = roundMoney(percentRaw);
        int minServices = request.minServices() == null ? 1 : request.minServices();
        if (minServices < 1) {
            throw badRequest("Minimum main services must be at least 1.");
        }
        double minOrderAmount = request.minOrderAmount() == null
                ? 0.0
                : request.minOrderAmount();
        if (minOrderAmount < 0) {
            throw badRequest("Minimum order amount cannot be negative.");
        }
        List<String> categoryKeys = new ArrayList<>();
        if (request.categoryKeys() != null) {
            for (String rawKey : request.categoryKeys()) {
                String key = cleaned(rawKey);
                if (key == null) {
                    continue;
                }
                String canonical = requireCategory(key).getCategoryKey();
                if (!categoryKeys.contains(canonical)) {
                    categoryKeys.add(canonical);
                }
            }
        }
        String badge = cleaned(request.badge());
        if (badge == null) {
            badge = autoBadge(percent);
        }
        return new NormalizedOffer(
                badge,
                title,
                description,
                percent,
                minServices,
                roundMoney(minOrderAmount),
                Boolean.TRUE.equals(request.firstBookingOnly()),
                categoryKeys,
                request.active() == null || request.active());
    }

    private Category requireCategory(String rawKey) {
        String key = cleaned(rawKey);
        if (key == null) {
            throw badRequest("Category is required.");
        }
        return categoryRepository.findByCategoryKey(key)
                .orElseThrow(() -> badRequest("Category not found."));
    }

    private CatalogOffer requireOffer(Long id) {
        return offerRepository.findById(id)
                .orElseThrow(() -> notFound("Offer not found."));
    }

    // MARK: - Projection helpers

    private AdminService toAdminService(
            String groupKey,
            List<ServiceItem> rows,
            Map<String, String> categoryNames) {
        List<ServiceItem> ordered = rows.stream()
                .sorted(variantComparator())
                .toList();
        ServiceItem representative = ordered.stream()
                .filter(row -> !Boolean.FALSE.equals(row.getAvailable())
                        && !Boolean.TRUE.equals(row.getIncluded())
                        && row.getPrice() != null)
                .min(Comparator.comparingDouble(ServiceItem::getPrice))
                .orElse(ordered.get(0));

        String name = ordered.stream()
                .map(ServiceItem::getGroupName)
                .filter(Objects::nonNull)
                .filter(text -> !text.isBlank())
                .findFirst()
                .orElse(representative.getName());
        String description = ordered.stream()
                .map(ServiceItem::getDescription)
                .filter(Objects::nonNull)
                .filter(text -> !text.isBlank())
                .findFirst()
                .orElse("");
        String imageUrl = ordered.stream()
                .map(ServiceItem::getImageUrl)
                .filter(Objects::nonNull)
                .filter(text -> !text.isBlank())
                .findFirst()
                .orElse(null);
        String categoryKey = ordered.stream()
                .map(ServiceItem::getCategoryKey)
                .filter(Objects::nonNull)
                .filter(text -> !text.isBlank())
                .findFirst()
                .orElse(null);
        Integer duration = ordered.stream()
                .map(ServiceItem::getDurationMinutes)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
        String stylist = ordered.stream()
                .map(ServiceItem::getStylistName)
                .filter(Objects::nonNull)
                .filter(text -> !text.isBlank())
                .findFirst()
                .orElse(null);
        Integer sortOrder = ordered.stream()
                .map(ServiceItem::getSortOrder)
                .filter(Objects::nonNull)
                .min(Integer::compareTo)
                .orElse(null);
        boolean available = ordered.stream()
                .anyMatch(row -> !Boolean.FALSE.equals(row.getAvailable()));

        List<AdminVariant> variants = ordered.stream()
                .map(row -> new AdminVariant(
                        row.getId(),
                        row.getVariantLabel(),
                        row.getPrice() == null ? 0.0 : row.getPrice(),
                        row.getPriceLabel(),
                        Boolean.TRUE.equals(row.getIncluded()),
                        !Boolean.FALSE.equals(row.getAvailable())))
                .toList();

        return new AdminService(
                groupKey,
                name,
                description,
                representative.getPrice() == null ? 0.0 : representative.getPrice(),
                imageUrl,
                categoryKey,
                categoryKey == null ? null : categoryNames.get(categoryKey),
                duration,
                stylist,
                sortOrder,
                available,
                variants);
    }

    private AdminAddOn toAdminAddOn(ServiceItem row, Map<String, String> categoryNames) {
        boolean included = Boolean.TRUE.equals(row.getIncluded());
        return new AdminAddOn(
                row.getId(),
                row.getName(),
                included || row.getPrice() == null ? 0.0 : row.getPrice(),
                row.getDetail() == null ? row.getDescription() : row.getDetail(),
                row.getCategoryKey(),
                row.getCategoryKey() == null ? null : categoryNames.get(row.getCategoryKey()),
                included,
                !Boolean.FALSE.equals(row.getAvailable()),
                row.getSortOrder());
    }

    private AdminCategory toAdminCategory(Category category) {
        return new AdminCategory(
                category.getId(),
                category.getCategoryKey(),
                category.getName(),
                category.getDescription(),
                category.getImageUrl(),
                category.getSortOrder());
    }

    private AdminOffer toAdminOffer(CatalogOffer offer) {
        double percent = offer.getDiscountPercent() == null ? 0.0 : offer.getDiscountPercent();
        return new AdminOffer(
                offer.getId(),
                offer.getBadge() == null ? autoBadge(percent) : offer.getBadge(),
                offer.getTitle(),
                offer.getDescription(),
                percent,
                offer.getMinServices() == null ? 1 : offer.getMinServices(),
                offer.getMinOrderAmount() == null ? 0.0 : offer.getMinOrderAmount(),
                Boolean.TRUE.equals(offer.getFirstBookingOnly()),
                splitKeys(offer.getCategoryKeys()),
                offer.getActive() == null || offer.getActive(),
                offer.getSortOrder());
    }

    private AdminStudio toAdminStudio(StudioProfile studio) {
        return new AdminStudio(
                studio.getName(),
                studio.getTagline(),
                studio.getArtist(),
                studio.getPhone(),
                studio.getInstagram(),
                splitKeys(studio.getSpecialties()));
    }

    private Map<String, String> categoryNames() {
        Map<String, String> names = new LinkedHashMap<>();
        for (Category category : categoryRepository.findAll()) {
            if (category.getCategoryKey() != null) {
                names.putIfAbsent(category.getCategoryKey(), category.getName());
            }
        }
        return names;
    }

    // MARK: - Small helpers

    private int nextServiceSortOrder() {
        return serviceItemRepository.findAll().stream()
                .map(ServiceItem::getSortOrder)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0) + 1;
    }

    private int nextCategorySortOrder() {
        return categoryRepository.findAll().stream()
                .map(Category::getSortOrder)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0) + 1;
    }

    private int nextOfferSortOrder() {
        return offerRepository.findAll().stream()
                .map(CatalogOffer::getSortOrder)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0) + 1;
    }

    private String uniqueGroupKey(String name) {
        String base = slugify(name, "service");
        String candidate = base;
        int suffix = 2;
        while (serviceItemRepository.existsByGroupKey(candidate)) {
            candidate = base + "-" + suffix;
            suffix++;
        }
        return candidate;
    }

    private String uniqueCategoryKey(String name) {
        String base = slugify(name, "category");
        String candidate = base;
        int suffix = 2;
        while (categoryRepository.existsByCategoryKey(candidate)) {
            candidate = base + "-" + suffix;
            suffix++;
        }
        return candidate;
    }

    private static String slugify(String input, String fallback) {
        String decomposed = Normalizer.normalize(input == null ? "" : input, Normalizer.Form.NFD);
        String slug = decomposed.replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        if (slug.isBlank()) {
            slug = fallback;
        }
        if (slug.length() > 60) {
            slug = slug.substring(0, 60).replaceAll("-+$", "");
        }
        return slug.isBlank() ? fallback : slug;
    }

    private static String autoBadge(double percent) {
        double rounded = Math.rint(percent);
        String value = Math.abs(percent - rounded) < 0.0001
                ? String.valueOf((long) rounded)
                : BigDecimal.valueOf(percent).stripTrailingZeros().toPlainString();
        return value + "% OFF";
    }

    private static String displayName(String groupName, String label) {
        return label == null || label.isBlank() ? groupName : groupName + " (" + label + ")";
    }

    private static String imageOrCategory(String imageUrl, Category category) {
        String cleaned = cleaned(imageUrl);
        if (cleaned != null) {
            return cleaned;
        }
        String categoryImage = category == null ? null : cleaned(category.getImageUrl());
        return categoryImage == null ? "service_makeup" : categoryImage;
    }

    private static String imageOrDefault(String imageUrl) {
        String cleaned = cleaned(imageUrl);
        return cleaned == null ? "service_makeup" : cleaned;
    }

    private String stylistOrDefault(String stylistName) {
        String cleaned = cleaned(stylistName);
        if (cleaned != null) {
            return cleaned;
        }
        return studioRepository.findById(STUDIO_ID)
                .map(StudioProfile::getArtist)
                .map(AdminCatalogService::cleaned)
                .orElse("Smriti Bhaskaram");
    }

    private static int validDuration(Integer value) {
        int duration = value == null ? 60 : value;
        if (duration <= 0) {
            throw badRequest("Duration must be greater than 0 minutes.");
        }
        return duration;
    }

    private static double validPrice(
            Double price, boolean included, boolean available, String label) {
        if (included) {
            return 0.0;
        }
        if (price == null) {
            if (available) {
                throw badRequest(label + " price is required.");
            }
            return 0.0;
        }
        if (price.isNaN() || price.isInfinite() || price < 0) {
            throw badRequest(label + " price must be 0 or more.");
        }
        return roundMoney(price);
    }

    private static double roundMoney(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static String requiredText(String raw, String label) {
        String value = cleaned(raw);
        if (value == null) {
            throw badRequest(label + " is required.");
        }
        return value;
    }

    private static String cleaned(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        return value.isEmpty() ? null : value;
    }

    private static String cleanedOrEmpty(String raw) {
        String value = cleaned(raw);
        return value == null ? "" : value;
    }

    private static List<String> cleanList(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        Set<String> values = new LinkedHashSet<>();
        for (String item : raw) {
            String value = cleaned(item);
            if (value != null) {
                values.add(value);
            }
        }
        return new ArrayList<>(values);
    }

    private static String joinKeys(List<String> keys) {
        return keys == null ? "" : String.join(",", keys);
    }

    private static List<String> splitKeys(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (String part : raw.split(",")) {
            String value = part.trim();
            if (!value.isEmpty() && !values.contains(value)) {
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

    private static String groupKeyOf(ServiceItem item) {
        return item.getGroupKey() != null && !item.getGroupKey().isBlank()
                ? item.getGroupKey()
                : "item-" + item.getId();
    }

    private static int intValue(Integer value) {
        return value == null ? Integer.MAX_VALUE : value;
    }

    private boolean isMain(ServiceItem item) {
        return item.getKind() == null || "MAIN".equalsIgnoreCase(item.getKind());
    }

    private boolean isAddOn(ServiceItem item) {
        return "ADD_ON".equalsIgnoreCase(item.getKind());
    }

    private static AdminApiException badRequest(String message) {
        return new AdminApiException(HttpStatus.BAD_REQUEST, message);
    }

    private static AdminApiException notFound(String message) {
        return new AdminApiException(HttpStatus.NOT_FOUND, message);
    }

    private record NormalizedVariant(
            Long id,
            String label,
            double price,
            String priceLabel,
            boolean included,
            boolean available) {
    }

    private record NormalizedOffer(
            String badge,
            String title,
            String description,
            double discountPercent,
            int minServices,
            double minOrderAmount,
            boolean firstBookingOnly,
            List<String> categoryKeys,
            boolean active) {
    }
}
