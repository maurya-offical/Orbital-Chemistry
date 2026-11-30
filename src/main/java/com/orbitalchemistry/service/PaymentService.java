package com.orbitalchemistry.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orbitalchemistry.dto.CouponDtos.PriceQuote;
import com.orbitalchemistry.dto.PaymentDtos.*;
import com.orbitalchemistry.exception.BadRequestException;
import com.orbitalchemistry.exception.ResourceNotFoundException;
import com.orbitalchemistry.model.*;
import com.orbitalchemistry.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final OrderRepository orders;
    private final CourseRepository courses;
    private final UserRepository users;
    private final EnrollmentRepository enrollments;
    private final CouponRepository coupons;
    private final CouponService couponService;
    private final ObjectMapper mapper;
    private final String keyId, keySecret, webhookSecret;
    private final RestClient http;

    public PaymentService(OrderRepository orders, CourseRepository courses, UserRepository users,
                          EnrollmentRepository enrollments, CouponRepository coupons, CouponService couponService,
                          ObjectMapper mapper,
                          @Value("${razorpay.key-id:}") String keyId,
                          @Value("${razorpay.key-secret:}") String keySecret,
                          @Value("${razorpay.webhook-secret:}") String webhookSecret) {
        this.orders = orders; this.courses = courses; this.users = users; this.enrollments = enrollments;
        this.coupons = coupons; this.couponService = couponService; this.mapper = mapper;
        this.keyId = keyId; this.keySecret = keySecret; this.webhookSecret = webhookSecret;
        this.http = RestClient.builder().baseUrl("https://api.razorpay.com/v1")
                .defaultHeaders(h -> { if (!keyId.isBlank()) h.setBasicAuth(keyId, keySecret); }).build();
    }

    // ---------- step 1: create an order ----------
    public CreateOrderResponse createOrder(String email, CreateOrderRequest r) {
        User user = users.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Course course = courses.findById(r.courseId()).filter(c -> c.published)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));
        if (enrollments.existsByUserEmailAndCourseId(email, course.id))
            throw new BadRequestException("You are already enrolled in this course");

        // The price is ALWAYS calculated here on the server, never taken from the browser.
        int price = course.price;
        String couponCode = null;
        if (r.couponCode() != null && !r.couponCode().isBlank()) {
            Coupon cp = coupons.findByCode(r.couponCode().trim().toUpperCase())
                    .orElseThrow(() -> new BadRequestException("Invalid coupon code"));
            PriceQuote q = couponService.quote(course, cp);
            price = q.finalPrice();
            couponCode = cp.code;
        }

        CourseOrder o = new CourseOrder();
        o.user = user; o.course = course; o.couponCode = couponCode; o.amountPaise = price * 100;
        orders.save(o);

        if (price == 0) {                       // fully discounted: no payment needed
            fulfil(o, null);
            return new CreateOrderResponse(true, null, 0, "INR", null, course.title);
        }
        if (keyId.isBlank() || keySecret.isBlank())
            throw new BadRequestException("Payments are not configured yet");

        try {
            Map<String, Object> resp = http.post().uri("/orders").contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amount", o.amountPaise, "currency", "INR", "receipt", "oc_" + o.id))
                    .retrieve().body(new ParameterizedTypeReference<Map<String, Object>>() {});
            o.razorpayOrderId = String.valueOf(resp.get("id"));
        } catch (RestClientException ex) {
            log.error("Razorpay order creation failed", ex);
            throw new BadRequestException("Could not start the payment. Please try again.");
        }
        return new CreateOrderResponse(false, o.razorpayOrderId, o.amountPaise, "INR", keyId, course.title);
    }

    // ---------- step 2: the browser reports a successful payment ----------
    public void verify(String email, VerifyRequest r) {
        CourseOrder o = orders.findByRazorpayOrderId(r.razorpayOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if (!o.user.getEmail().equals(email)) throw new ResourceNotFoundException("Order not found");
        String expected = hmacHex(keySecret, r.razorpayOrderId() + "|" + r.razorpayPaymentId());
        if (!safeEquals(expected, r.razorpaySignature()))
            throw new BadRequestException("Payment verification failed");
        fulfil(o, r.razorpayPaymentId());
    }

    // ---------- step 3 (safety net): Razorpay calls us even if the student closes the tab ----------
    public void webhook(String body, String signature) {
        if (webhookSecret.isBlank() || signature == null
                || !safeEquals(hmacHex(webhookSecret, body), signature))
            throw new BadRequestException("Invalid webhook signature");
        try {
            JsonNode root = mapper.readTree(body);
            String event = root.path("event").asText();
            if (!event.equals("payment.captured") && !event.equals("order.paid")) return;
            JsonNode pay = root.path("payload").path("payment").path("entity");
            orders.findByRazorpayOrderId(pay.path("order_id").asText()).ifPresent(o -> {
                if (o.amountPaise == pay.path("amount").asInt()) fulfil(o, pay.path("id").asText());
                else log.warn("Webhook amount mismatch for order {}", o.id);
            });
        } catch (Exception ex) {
            log.error("Webhook processing failed", ex);
        }
    }

    // ---------- shared ----------
    /** Safe to call more than once (verify and webhook can both arrive). */
    private void fulfil(CourseOrder o, String paymentId) {
        if ("PAID".equals(o.status)) return;
        o.status = "PAID";
        o.paidAt = Instant.now();
        o.razorpayPaymentId = paymentId;
        if (!enrollments.existsByUserEmailAndCourseId(o.user.getEmail(), o.course.id)) {
            Enrollment e = new Enrollment();
            e.user = o.user; e.course = o.course;
            enrollments.save(e);
        }
        if (o.couponCode != null) couponService.markUsed(o.couponCode);
    }

    @Transactional(readOnly = true)
    public List<Long> myCourseIds(String email) {
        return enrollments.findByUserEmail(email).stream().map(e -> e.course.id).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderView> recentOrders() {
        return orders.findTop100ByOrderByIdDesc().stream().map(o -> new OrderView(o.id, o.user.getEmail(),
                o.course.title, o.couponCode, o.amountPaise / 100, o.status, o.createdAt)).toList();
    }

    private static String hmacHex(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean safeEquals(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
