package com.orbitalchemistry.service;

import com.orbitalchemistry.dto.OfferDtos.*;
import com.orbitalchemistry.exception.BadRequestException;
import com.orbitalchemistry.exception.ResourceNotFoundException;
import com.orbitalchemistry.model.Offer;
import com.orbitalchemistry.repository.CouponRepository;
import com.orbitalchemistry.repository.CourseRepository;
import com.orbitalchemistry.repository.OfferRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@Transactional
public class OfferService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private final OfferRepository offers;
    private final CourseRepository courses;
    private final CouponRepository coupons;

    public OfferService(OfferRepository offers, CourseRepository courses, CouponRepository coupons) {
        this.offers = offers; this.courses = courses; this.coupons = coupons;
    }

    /** What visitors see: the newest live offer whose course (if any) still exists and is published. */
    @Transactional(readOnly = true)
    public List<OfferView> active() {
        return offers.findActive(LocalDate.now(IST), PageRequest.of(0, 5)).stream()
                .filter(o -> o.courseId == null || courses.findById(o.courseId).filter(c -> c.published).isPresent())
                .limit(1).map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public List<OfferView> listAll() { return offers.findAllByOrderByIdDesc().stream().map(this::view).toList(); }

    public OfferView create(OfferRequest r) { return view(offers.save(apply(new Offer(), r))); }

    public OfferView update(Long id, OfferRequest r) { return view(apply(find(id), r)); }

    public void delete(Long id) { offers.delete(find(id)); }

    private Offer apply(Offer o, OfferRequest r) {
        if (r.startsAt() != null && r.endsAt() != null && r.endsAt().isBefore(r.startsAt()))
            throw new BadRequestException("The end date cannot be before the start date");
        if (r.courseId() != null && !courses.existsById(r.courseId()))
            throw new BadRequestException("That course does not exist");
        String code = (r.couponCode() == null || r.couponCode().isBlank()) ? null : r.couponCode().trim().toUpperCase();
        if (code != null && !coupons.existsByCode(code))
            throw new BadRequestException("That coupon code does not exist. Create it in Coupons first.");
        String thumb = (r.thumbnail() == null || r.thumbnail().isBlank()) ? null : r.thumbnail().trim();
        if (thumb != null && !(thumb.startsWith("data:image/jpeg;base64,") || thumb.startsWith("data:image/png;base64,")
                || thumb.startsWith("data:image/webp;base64,") || thumb.startsWith("data:image/gif;base64,")
                || thumb.startsWith("https://")))
            throw new BadRequestException("Thumbnail must be an uploaded image");
        o.title = r.title().trim();
        o.message = r.message();
        o.buttonText = (r.buttonText() == null || r.buttonText().isBlank()) ? null : r.buttonText().trim();
        o.courseId = r.courseId();
        o.couponCode = code;
        o.active = r.active();
        o.startsAt = r.startsAt();
        o.endsAt = r.endsAt();
        o.thumbnail = thumb;
        o.updatedAt = Instant.now();   // a changed offer is shown again to people who already dismissed the old one
        return o;
    }

    private Offer find(Long id) { return offers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Offer not found")); }

    private OfferView view(Offer o) {
        return new OfferView(o.id, o.title, o.message, o.buttonText, o.courseId, o.couponCode, o.active, o.startsAt, o.endsAt, o.updatedAt, o.thumbnail);
    }
}
