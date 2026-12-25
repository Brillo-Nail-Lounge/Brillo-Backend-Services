package com.brillo.catalog.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonBackReference;

@Entity
@Table(name = "services")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String description;
    private Double price;
    private Integer durationMinutes;
    private String imageUrl;
    private String stylistName;
    private Integer sortOrder;

    /** Stable key for the customer-facing category (makeup, nail-extensions, ...). */
    private String categoryKey;

    /** Groups selectable variants of the same brochure service. */
    private String groupKey;

    /** Display name of the grouped service, e.g. "Bridal Makeup". */
    private String groupName;

    /** Variant label, e.g. "Light Eye & Lip" or "With Extensions". */
    private String variantLabel;

    /** Order of this variant inside its service group. */
    private Integer variantOrder;

    /** MAIN for bookable services, ADD_ON for included/paid extras. */
    private String kind;

    /** False for brochure options marked NA (not bookable). */
    private Boolean available;

    /** True when the option is included at no extra cost. */
    private Boolean included;

    /** Optional display override such as "NA / ₹99". */
    private String priceLabel;

    /** Extra qualifier for add-ons/cosmetics, e.g. "Sweat & Waterproof". */
    private String detail;

    @ManyToOne
    @JoinColumn(name = "category_id")
    @JsonBackReference
    private Category category;
}
