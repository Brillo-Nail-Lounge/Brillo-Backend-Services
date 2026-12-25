package com.brillo.staff.security;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Permissions {

    public static final String QUEUE_READ = "queue:read";
    public static final String QUEUE_WRITE = "queue:write";
    public static final String QUEUE_ASSIGN = "queue:assign";
    public static final String PAYMENT_RECORD = "payment:record";
    public static final String DISCOUNT_APPLY = "discount:apply";
    public static final String REFUND_CREATE = "refund:create";
    public static final String DEVICE_MANAGE = "device:manage";
    public static final String STAFF_MANAGE = "staff:manage";
    public static final String AUDIT_READ = "audit:read";
    public static final String CATALOG_MANAGE = "catalog:manage";

    public static final List<String> ROLES =
            List.of("OWNER", "MANAGER", "FRONT_DESK", "STYLIST");

    public static final List<String> ALL = List.of(
            QUEUE_READ,
            QUEUE_WRITE,
            QUEUE_ASSIGN,
            PAYMENT_RECORD,
            DISCOUNT_APPLY,
            REFUND_CREATE,
            DEVICE_MANAGE,
            STAFF_MANAGE,
            AUDIT_READ,
            CATALOG_MANAGE);

    public static final Map<String, List<String>> ROLE_PERMISSIONS = buildMatrix();

    private Permissions() {
    }

    private static Map<String, List<String>> buildMatrix() {
        Map<String, List<String>> matrix = new LinkedHashMap<>();
        matrix.put("OWNER", ALL);
        matrix.put("MANAGER", List.of(
                QUEUE_READ,
                QUEUE_WRITE,
                QUEUE_ASSIGN,
                PAYMENT_RECORD,
                DISCOUNT_APPLY,
                REFUND_CREATE,
                DEVICE_MANAGE,
                STAFF_MANAGE,
                AUDIT_READ));
        matrix.put("FRONT_DESK", List.of(
                QUEUE_READ,
                QUEUE_WRITE,
                QUEUE_ASSIGN,
                PAYMENT_RECORD));
        matrix.put("STYLIST", List.of(QUEUE_READ, QUEUE_WRITE));
        return Collections.unmodifiableMap(matrix);
    }

    public static boolean can(String role, String permission) {
        List<String> granted = ROLE_PERMISSIONS.get(role);
        return granted != null && granted.contains(permission);
    }

    public static List<String> forRole(String role) {
        return ROLE_PERMISSIONS.getOrDefault(role, List.of());
    }
}
