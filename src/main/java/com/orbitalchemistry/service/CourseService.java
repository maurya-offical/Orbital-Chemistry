package com.orbitalchemistry.service;

import com.orbitalchemistry.dto.CourseDtos.*;
import com.orbitalchemistry.exception.BadRequestException;
import com.orbitalchemistry.exception.EmailAlreadyUsedException;
import com.orbitalchemistry.exception.ResourceNotFoundException;
import com.orbitalchemistry.model.*;
import com.orbitalchemistry.repository.*;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class CourseService {

    private final CourseRepository courses;
    private final SectionRepository sections;
    private final LessonRepository lessons;
    private final EnrollmentRepository enrollments;
    private final UserRepository users;
    private final OrderRepository orders;

    public CourseService(CourseRepository courses, SectionRepository sections, LessonRepository lessons,
                         EnrollmentRepository enrollments, UserRepository users, OrderRepository orders) {
        this.courses = courses; this.sections = sections; this.lessons = lessons;
        this.enrollments = enrollments; this.users = users; this.orders = orders;
    }

    // ---------- public ----------
    @Transactional(readOnly = true)
    public List<CourseSummary> listPublished() {
        return courses.findByPublishedTrueOrderByIdDesc().stream().map(this::summary).toList();
    }

    /** Video links are included only for admins, enrolled students, or free-preview lessons. */
    @Transactional(readOnly = true)
    public CourseDetail detail(Long id, Authentication auth) {
        Course c = course(id);
        boolean admin = isAdmin(auth);
        if (!c.published && !admin) throw new ResourceNotFoundException("Course not found");
        boolean enrolled = isAuthenticated(auth) && enrollments.existsByUserEmailAndCourseId(auth.getName(), id);
        return view(c, admin || enrolled);
    }

    // ---------- admin: courses ----------
    @Transactional(readOnly = true)
    public List<CourseSummary> listAll() {
        return courses.findAllByOrderByIdDesc().stream().map(this::summary).toList();
    }

    public CourseSummary createCourse(CourseRequest r) {
        Course c = new Course();
        apply(c, r);
        return summary(courses.save(c));
    }

    public CourseSummary updateCourse(Long id, CourseRequest r) {
        Course c = course(id);
        apply(c, r);
        return summary(c);
    }

    public void deleteCourse(Long id) {
        Course c = course(id);
        if (orders.existsByCourseId(id))
            throw new BadRequestException("This course has orders. Unpublish it instead of deleting it.");
        enrollments.deleteByCourseId(id);
        courses.delete(c);
    }

    // ---------- admin: sections ----------
    public CourseDetail addSection(Long courseId, SectionRequest r) {
        Course c = course(courseId);
        Section s = new Section();
        s.course = c;
        s.title = r.title().trim();
        s.position = r.position() != null ? r.position() : c.sections.size() + 1;
        c.sections.add(s);
        sections.save(s);
        return view(c, true);
    }

    public CourseDetail updateSection(Long id, SectionRequest r) {
        Section s = section(id);
        s.title = r.title().trim();
        if (r.position() != null) s.position = r.position();
        return view(s.course, true);
    }

    public CourseDetail deleteSection(Long id) {
        Section s = section(id);
        Course c = s.course;
        c.sections.remove(s);
        return view(c, true);
    }

    // ---------- admin: lessons ----------
    public CourseDetail addLesson(Long sectionId, LessonRequest r) {
        Section s = section(sectionId);
        Lesson l = new Lesson();
        l.section = s;
        applyLesson(l, r, s.lessons.size() + 1);
        s.lessons.add(l);
        lessons.save(l);
        return view(s.course, true);
    }

    public CourseDetail updateLesson(Long id, LessonRequest r) {
        Lesson l = lesson(id);
        applyLesson(l, r, l.position);
        return view(l.section.course, true);
    }

    public CourseDetail deleteLesson(Long id) {
        Lesson l = lesson(id);
        Section s = l.section;
        s.lessons.remove(l);
        return view(s.course, true);
    }

    // ---------- admin: enrollments (manual until payments are added) ----------
    public void enroll(EnrollRequest r) {
        User u = users.findByEmail(r.email().trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("No user with that email"));
        Course c = course(r.courseId());
        if (enrollments.existsByUserEmailAndCourseId(u.getEmail(), c.id)) {
            throw new EmailAlreadyUsedException(u.getEmail());   // handled as 409
        }
        Enrollment e = new Enrollment();
        e.user = u;
        e.course = c;
        enrollments.save(e);
    }

    // ---------- helpers ----------
    private Course course(Long id) { return courses.findById(id).orElseThrow(() -> new ResourceNotFoundException("Course not found")); }
    private Section section(Long id) { return sections.findById(id).orElseThrow(() -> new ResourceNotFoundException("Section not found")); }
    private Lesson lesson(Long id) { return lessons.findById(id).orElseThrow(() -> new ResourceNotFoundException("Lesson not found")); }

    private void apply(Course c, CourseRequest r) {
        c.title = r.title().trim();
        c.category = r.category().trim();
        c.description = r.description();
        c.price = r.price();
        c.originalPrice = r.originalPrice();
        c.color = (r.color() == null || r.color().isBlank()) ? "#2D4BFF" : r.color();
        c.badge = r.badge();
        c.thumbnailUrl = (r.thumbnailUrl() == null || r.thumbnailUrl().isBlank()) ? null : r.thumbnailUrl();
        c.published = r.published();
    }

    private void applyLesson(Lesson l, LessonRequest r, int defaultPosition) {
        l.title = r.title().trim();
        l.videoUrl = r.videoUrl().trim();
        l.durationMinutes = r.durationMinutes() == null ? 0 : r.durationMinutes();
        l.position = r.position() != null ? r.position() : defaultPosition;
        l.freePreview = r.freePreview();
    }

    private CourseSummary summary(Course c) {
        int n = c.sections.stream().mapToInt(s -> s.lessons.size()).sum();
        return new CourseSummary(c.id, c.title, c.category, c.description, c.price, c.originalPrice,
                c.color, c.badge, c.thumbnailUrl, c.published, n);
    }

    private CourseDetail view(Course c, boolean seeAll) {
        List<SectionView> secs = c.sections.stream().map(s -> new SectionView(s.id, s.title, s.position,
                s.lessons.stream().map(l -> {
                    boolean open = seeAll || l.freePreview;
                    return new LessonView(l.id, l.title, l.durationMinutes, l.position, l.freePreview,
                            open ? l.videoUrl : null, !open);
                }).toList())).toList();
        return new CourseDetail(c.id, c.title, c.category, c.description, c.price, c.originalPrice,
                c.color, c.badge, c.thumbnailUrl, c.published, secs);
    }

    private static boolean isAuthenticated(Authentication a) {
        return a != null && a.isAuthenticated() && !(a instanceof AnonymousAuthenticationToken);
    }

    private static boolean isAdmin(Authentication a) {
        return isAuthenticated(a) && a.getAuthorities().stream().anyMatch(g -> g.getAuthority().equals("ROLE_ADMIN"));
    }
}
