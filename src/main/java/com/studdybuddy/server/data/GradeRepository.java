package com.studdybuddy.server.data;

import com.studdybuddy.model.Grade;
import com.studdybuddy.model.Submission;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class GradeRepository implements Repository<Grade> {
    private final AtomicLong ID_GENERATOR = new AtomicLong(0);
    private final List<Grade> grades = new ArrayList<>();

    public synchronized List<Grade> all() {
        return List.copyOf(grades);
    }

    public long nextId() {
        return ID_GENERATOR.get();
    }

    public synchronized void restoreIds(long saved) {
        long next = saved;
        for (Grade grade : grades) next = Math.max(next, grade.id + 1);
        ID_GENERATOR.set(next);
    }

    @Override
    public synchronized Grade findById(long id) {
        for (Grade grade : grades) {
            if (grade.id == id) {
                return grade;
            }
        }
        return null;
    }

    public synchronized Grade createGrade(Submission submission, String value, String comment) {
        if (value == null || value.isEmpty()) throw new IllegalArgumentException("Missing value.");
        if (submission.getGrade() != null) return null;
        final Grade grade = new Grade(ID_GENERATOR.getAndIncrement(), submission, value, comment);
        grades.add(grade);
        submission.setGrade(grade);
        return grade;
    }

    @Override
    public synchronized Grade insert(Grade entity) {
        if (findById(entity.id) != null) return null;
        if (entity.getSubmission().getGrade() != null) return null;
        grades.add(entity);
        entity.getSubmission().setGrade(entity);
        return entity;
    }

    @Override
    public synchronized Grade update(Grade entity) {
        final Grade grade = findById(entity.id);
        if (grade == null) return null;
        return grade.update(entity);
    }

    @Override
    public synchronized Grade delete(Grade entity) {
        final Grade grade = findById(entity.id);
        if (grade == null) return null;
        grades.remove(grade);
        if (grade.getSubmission().getGrade() == grade) grade.getSubmission().setGrade(null);
        return grade;
    }
}
