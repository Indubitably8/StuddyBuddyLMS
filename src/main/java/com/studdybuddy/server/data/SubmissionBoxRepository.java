package com.studdybuddy.server.data;

import com.studdybuddy.model.Assignment;
import com.studdybuddy.model.Submission;
import com.studdybuddy.model.SubmissionBox;
import com.studdybuddy.model.User;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class SubmissionBoxRepository implements Repository<SubmissionBox> {
    private final AtomicLong ID_GENERATOR = new AtomicLong(0);
    private final List<SubmissionBox> submissionBoxes = new ArrayList<>();
    private final SubmissionRepository submissionRepository;

    public SubmissionBoxRepository(SubmissionRepository submissionRepository) {
        this.submissionRepository = submissionRepository;
    }

    public synchronized List<SubmissionBox> all() {
        return List.copyOf(submissionBoxes);
    }

    public long nextId() {
        return ID_GENERATOR.get();
    }

    public synchronized void restoreIds(long saved) {
        long next = saved;
        for (SubmissionBox submissionBox : submissionBoxes) next = Math.max(next, submissionBox.id + 1);
        ID_GENERATOR.set(next);
    }

    @Override
    public synchronized SubmissionBox findById(long id) {
        for (SubmissionBox submissionBox : submissionBoxes) {
            if (submissionBox.id == id) {
                return submissionBox;
            }
        }
        return null;
    }

    public synchronized void removeUserFromAll(User user) {
        for (SubmissionBox submissionBox : submissionBoxes) {
            if (submissionBox.hasUser(user)) submissionBox.removeUser(user);
        }
    }

    public synchronized SubmissionBox createSubmissionBox(Assignment assignment, List<User> users) {
        final SubmissionBox submissionBox = new SubmissionBox(ID_GENERATOR.getAndIncrement(), assignment, users);
        submissionBoxes.add(submissionBox);
        assignment.addSubmissionBox(submissionBox);
        return submissionBox;
    }

    @Override
    public synchronized SubmissionBox insert(SubmissionBox entity) {
        if (findById(entity.id) != null) return null;
        submissionBoxes.add(entity);
        entity.getAssignment().addSubmissionBox(entity);
        return entity;
    }

    @Override
    public synchronized SubmissionBox update(SubmissionBox entity) {
        return findById(entity.id);
    }

    @Override
    public synchronized SubmissionBox delete(SubmissionBox entity) {
        final SubmissionBox submissionBox = findById(entity.id);
        if (submissionBox == null) return null;
        submissionBoxes.remove(submissionBox);
        submissionBox.getAssignment().removeSubmissionBox(submissionBox);
        for (Submission submission : submissionBox.getSubmissions()) submissionRepository.delete(submission);
        return submissionBox;
    }
}
