package com.studdybuddy.server.data;

import com.studdybuddy.model.Grade;
import com.studdybuddy.model.Submission;
import com.studdybuddy.model.SubmissionBox;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class SubmissionRepository implements Repository<Submission> {
    private final AtomicLong ID_GENERATOR = new AtomicLong(0);
    private final List<Submission> submissions = new ArrayList<>();
    private final GradeRepository gradeRepository;

    public SubmissionRepository(GradeRepository gradeRepository) {
        this.gradeRepository = gradeRepository;
    }

    public synchronized List<Submission> all() {
        return List.copyOf(submissions);
    }

    public long nextId() {
        return ID_GENERATOR.get();
    }

    public synchronized void restoreIds(long saved) {
        long next = saved;
        for (Submission submission : submissions) next = Math.max(next, submission.id + 1);
        ID_GENERATOR.set(next);
    }

    @Override
    public synchronized Submission findById(long id) {
        for (Submission submission : submissions) {
            if (submission.id == id) {
                return submission;
            }
        }
        return null;
    }

    public synchronized Submission createSubmission(SubmissionBox submissionBox, String text, boolean withFile) {
        if ((text == null || text.isEmpty()) && !withFile) throw new IllegalArgumentException("Missing text or file.");
        final Submission submission = new Submission(ID_GENERATOR.getAndIncrement(), submissionBox, text, Instant.now(), List.of());
        submissions.add(submission);
        submissionBox.addSubmission(submission);
        return submission;
    }

    @Override
    public synchronized Submission insert(Submission entity) {
        if (findById(entity.id) != null) return null;
        submissions.add(entity);
        entity.getSubmissionBox().addSubmission(entity);
        return entity;
    }

    @Override
    public synchronized Submission update(Submission entity) {
        return findById(entity.id);
    }

    @Override
    public synchronized Submission delete(Submission entity) {
        final Submission submission = findById(entity.id);
        if (submission == null) return null;
        submissions.remove(submission);
        submission.getSubmissionBox().removeSubmission(submission);
        final Grade grade = submission.getGrade();
        if (grade != null) gradeRepository.delete(grade);
        return submission;
    }
}
