package com.orbitalchemistry.service;

import com.orbitalchemistry.dto.AdminDtos.OrderPage;
import com.orbitalchemistry.dto.PaymentDtos.OrderView;
import com.orbitalchemistry.model.CourseOrder;
import com.orbitalchemistry.repository.OrderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

@Service
@Transactional(readOnly = true)
public class OrderAdminService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private final OrderRepository orders;
    public OrderAdminService(OrderRepository orders) { this.orders = orders; }

    /** from / to are inclusive calendar dates in Indian time; either may be null. */
    public OrderPage search(String q, String status, LocalDate from, LocalDate to, int page, int size) {
        Instant f = from == null ? Instant.EPOCH : from.atStartOfDay(IST).toInstant();
        Instant t = to == null ? Instant.parse("3000-01-01T00:00:00Z") : to.plusDays(1).atStartOfDay(IST).toInstant();
        Page<CourseOrder> p = orders.search(status == null ? "" : status.trim().toUpperCase(),
                q == null ? "" : q.trim(), f, t, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
        return new OrderPage(p.getContent().stream().map(o -> new OrderView(o.id, o.user.getEmail(), o.course.title,
                o.couponCode, o.amountPaise / 100, o.status, o.createdAt)).toList(),
                p.getNumber(), p.getTotalPages(), p.getTotalElements());
    }
}
