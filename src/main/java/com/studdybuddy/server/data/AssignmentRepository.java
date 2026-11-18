package com.studdybuddy.server.data;

import com.studdybuddy.model.Assignment;
import com.studdybuddy.model.Course;
import com.studdybuddy.model.SubmissionBox;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class AssignmentRepository implements Repository<Assignment> {
    private final AtomicLong ID_GENERATOR = new AtomicLong(0);
    private final List<Assignment> assignments = new ArrayList<>();
    private final SubmissionBoxRepository submissionBoxRepository;

    public AssignmentRepository(SubmissionBoxRepository submissionBoxRepository) {
        this.submissionBoxRepository = submissionBoxRepository;
    }

    @Override
    public synchronized Assignment findById(long id) {
        for (Assignment assignment : assignments) {
            if (assignment.id == id) {
                return assignment;
            }
        }
        return null;
    }

    public synchronized Assignment createAssignment(Course course, String name, String description, Instant dueDate) {
        if (name == null || name.isEmpty()) throw new IllegalArgumentException("Missing name.");
        final String text = description == null ? "" : description;
        final Assignment assignment = new Assignment(ID_GENERATOR.getAndIncrement(), course, name, text, dueDate);
        assignments.add(assignment);
        course.addAssignment(assignment);
        return assignment;
    }

    @Override
    public synchronized Assignment insert(Assignment entity) {
        if (findById(entity.id) != null) return null;
        assignments.add(entity);
        entity.getCourse().addAssignment(entity);
        return entity;
    }

    @Override
    public synchronized Assignment update(Assignment entity) {
        final Assignment assignment = findById(entity.id);
        if (assignment == null) return null;
        return assignment.update(entity);
    }

    @Override
    public synchronized Assignment delete(Assignment entity) {
        final Assignment assignment = findById(entity.id);
        if (assignment == null) return null;
        assignments.remove(assignment);
        assignment.getCourse().removeAssignment(assignment);
        for (SubmissionBox submissionBox : assignment.getSubmissionBoxes()) submissionBoxRepository.delete(submissionBox);
        return assignment;
    }
}
