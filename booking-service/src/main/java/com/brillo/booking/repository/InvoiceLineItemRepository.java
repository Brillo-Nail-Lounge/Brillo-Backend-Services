package com.brillo.booking.repository;

import com.brillo.booking.entity.InvoiceLineItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface InvoiceLineItemRepository extends JpaRepository<InvoiceLineItem, Long> {

    List<InvoiceLineItem> findByInvoiceIdInOrderByInvoiceIdAscSortOrderAscIdAsc(
            Collection<String> invoiceIds);
}
