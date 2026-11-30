package com.orbitalchemistry.service;

import com.orbitalchemistry.dto.CouponDtos.*;
import com.orbitalchemistry.exception.BadRequestException;
import com.orbitalchemistry.exception.ResourceNotFoundException;
import com.orbitalchemistry.model.Coupon;
import com.orbitalchemistry.model.Course;
import com.orbitalchemistry.repository.CouponRepository;
import com.orbitalchemistry.repository.CourseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@Transactional
public class CouponService {

    private final CouponRepository coupons;
    private final CourseRepository courses;

    public CouponService(CouponRepository coupons, CourseRepository courses) {
        this.coupons = coupons;
        this.courses = courses;
    }

    // ---------- student side ----------
    /** Price preview. The final price must be recalculated on the server again when an order is created. */
    @Transactional(readOnly = true)
    public PriceQuote validate(ValidateRequest r) {
        Course c = courses.findById(r.courseId()).filter(x -> x.published)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));
        Coupon cp = coupons.findByCode(norm(r.code()))
                .orElseThrow(() -> new BadRequestException("Invalid coupon code"));
        return quote(c, cp);
    }

    /** Reusable by the payment step. Throws BadRequestException when the coupon cannot be used. */
    public PriceQuote quote(Course c, Coupon cp) {
        if (!cp.active) throw new BadRequestException("This coupon is not active");
        if (cp.expiresAt != null && LocalDate.now(ZoneId.of("Asia/Kolkata")).isAfter(cp.expiresAt))
            throw new BadRequestException("This coupon has expired");
        if (cp.maxUses != null && cp.usedCount >= cp.maxUses)
            throw new BadRequestException("This coupon has reached its usage limit");
        if (cp.courseId != null && !cp.courseId.equals(c.id))
            throw new BadRequestException("This coupon does not apply to this course");
        long discount = cp.type.equals("PERCENT") ? (long) c.price * cp.value / 100 : Math.min(cp.value, c.price);
        int finalPrice = (int) Math.max(0, c.price - discount);
        return new PriceQuote(cp.code, c.price, c.price - finalPrice, finalPrice);
    }

    /** Call this once when an order is paid, so usage limits are enforced. */
    public void markUsed(String code) {
        coupons.findByCode(norm(code)).ifPresent(cp -> cp.usedCount++);
    }

    // ---------- admin ----------
    @Transactional(readOnly = true)
    public List<CouponView> listAll() {
        return coupons.findAllByOrderByIdDesc().stream().map(this::view).toList();
    }

    public CouponView create(CouponRequest r) {
        String code = norm(r.code());
        if (coupons.existsByCode(code)) throw new BadRequestException("A coupon with this code already exists");
        Coupon cp = new Coupon();
        cp.code = code;
        return view(coupons.save(apply(cp, r)));
    }

    public CouponView update(Long id, CouponRequest r) {
        Coupon cp = find(id);
        String code = norm(r.code());
        if (!cp.code.equals(code) && coupons.existsByCode(code))
            throw new BadRequestException("A coupon with this code already exists");
        cp.code = code;
        return view(apply(cp, r));
    }

    public void delete(Long id) { coupons.delete(find(id)); }

    // ---------- helpers ----------
    private Coupon find(Long id) { return coupons.findById(id).orElseThrow(() -> new ResourceNotFoundException("Coupon not found")); }
    private static String norm(String code) { return code.trim().toUpperCase(); }

    private Coupon apply(Coupon cp, CouponRequest r) {
        if (r.type().equals("PERCENT") && r.value() > 100)
            throw new BadRequestException("A percentage cannot be more than 100");
        if (r.courseId() != null && !courses.existsById(r.courseId()))
            throw new BadRequestException("That course does not exist");
        cp.type = r.type();
        cp.value = r.value();
        cp.active = r.active();
        cp.expiresAt = r.expiresAt();
        cp.maxUses = r.maxUses();
        cp.courseId = r.courseId();
        return cp;
    }

    private CouponView view(Coupon c) {
        return new CouponView(c.id, c.code, c.type, c.value, c.active, c.expiresAt, c.maxUses, c.usedCount, c.courseId);
    }
}
