package com.studdybuddy.server.data;

import com.studdybuddy.model.Assignment;
import com.studdybuddy.model.Course;
import com.studdybuddy.model.CourseMembership;
import com.studdybuddy.model.Organization;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class CourseRepository implements Repository<Course> {
    private final AtomicLong ID_GENERATOR = new AtomicLong(0);
    private final List<Course> courses = new ArrayList<>();
    private final CourseMemberRepository courseMemberRepository;
    private final AssignmentRepository assignmentRepository;

    public CourseRepository(CourseMemberRepository courseMemberRepository, AssignmentRepository assignmentRepository) {
        this.courseMemberRepository = courseMemberRepository;
        this.assignmentRepository = assignmentRepository;
    }

    public synchronized List<Course> all() {
        return List.copyOf(courses);
    }

    public long nextId() {
        return ID_GENERATOR.get();
    }

    public synchronized void restoreIds(long saved) {
        long next = saved;
        for (Course course : courses) next = Math.max(next, course.id + 1);
        ID_GENERATOR.set(next);
    }

    @Override
    public synchronized Course findById(long id) {
        for (Course course : courses) {
            if (course.id == id) {
                return course;
            }
        }
        return null;
    }

    public synchronized Course createCourse(Organization organization, String name) {
        if (name == null || name.isEmpty()) throw new IllegalArgumentException("Missing name.");
        final Course course = new Course(ID_GENERATOR.getAndIncrement(), organization, name);
        courses.add(course);
        organization.addCourse(course);
        return course;
    }

    @Override
    public synchronized Course insert(Course entity) {
        if (findById(entity.id) != null) return null;
        courses.add(entity);
        entity.getOrganization().addCourse(entity);
        return entity;
    }

    @Override
    public synchronized Course update(Course entity) {
        final Course course = findById(entity.id);
        if (course == null) return null;
        return course.update(entity);
    }

    @Override
    public synchronized Course delete(Course entity) {
        final Course course = findById(entity.id);
        if (course == null) return null;
        courses.remove(course);
        course.getOrganization().removeCourse(course);
        for (CourseMembership member : course.getMembers()) courseMemberRepository.delete(member);
        for (Assignment assignment : course.getAssignments()) assignmentRepository.delete(assignment);
        return course;
    }
}
