package com.brillo.booking.repository;

import com.brillo.booking.entity.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface InvoiceRepository extends JpaRepository<Invoice, String> {

    List<Invoice> findByTreatmentIdIn(Collection<String> treatmentIds);
}
