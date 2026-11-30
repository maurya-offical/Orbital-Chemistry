package com.orbitalchemistry.service;

import com.orbitalchemistry.dto.FeatureDtos.*;
import com.orbitalchemistry.exception.ResourceNotFoundException;
import com.orbitalchemistry.model.Course;
import com.orbitalchemistry.model.Lesson;
import com.orbitalchemistry.model.LessonProgress;
import com.orbitalchemistry.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ProgressService {

    private final LessonProgressRepository progress;
    private final LessonRepository lessons;
    private final EnrollmentRepository enrollments;
    private final UserRepository users;

    public ProgressService(LessonProgressRepository progress, LessonRepository lessons,
                           EnrollmentRepository enrollments, UserRepository users) {
        this.progress = progress; this.lessons = lessons; this.enrollments = enrollments; this.users = users;
    }

    @Transactional(readOnly = true)
    public ProgressView get(String email, Long courseId) {
        requireEnrolled(email, courseId);
        return view(email, courseId);
    }

    public ProgressView set(String email, Long lessonId, boolean completed) {
        Lesson l = lessons.findById(lessonId).orElseThrow(() -> new ResourceNotFoundException("Lesson not found"));
        Long courseId = l.section.course.id;
        requireEnrolled(email, courseId);
        boolean exists = progress.existsByUserEmailAndLessonId(email, lessonId);
        if (completed && !exists) {
            LessonProgress p = new LessonProgress();
            p.user = users.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("User not found"));
            p.lesson = l;
            progress.save(p);
        } else if (!completed && exists) {
            progress.deleteByUserEmailAndLessonId(email, lessonId);
        }
        return view(email, courseId);
    }

    @Transactional(readOnly = true)
    public List<ProgressSummary> summary(String email) {
        return enrollments.findByUserEmail(email).stream().map(e -> {
            Course c = e.course;
            int total = c.sections.stream().mapToInt(s -> s.lessons.size()).sum();
            int done = (int) progress.countByUserEmailAndLessonSectionCourseId(email, c.id);
            return new ProgressSummary(c.id, Math.min(done, total), total);
        }).toList();
    }

    private ProgressView view(String email, Long courseId) {
        return new ProgressView(courseId, progress.findByUserEmailAndLessonSectionCourseId(email, courseId)
                .stream().map(p -> p.lesson.id).toList());
    }

    private void requireEnrolled(String email, Long courseId) {
        if (!enrollments.existsByUserEmailAndCourseId(email, courseId))
            throw new ResourceNotFoundException("Course not found");
    }
}
